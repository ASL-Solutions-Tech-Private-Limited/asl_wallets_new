package com.asl.wallet.feature.auth.data

import com.asl.wallet.core.common.session.DeviceIdentity
import com.asl.wallet.core.common.session.SessionTokens
import com.asl.wallet.core.common.session.TokenStore
import com.asl.wallet.core.network.NetworkResult
import com.asl.wallet.core.network.safeApiCall
import com.asl.wallet.feature.auth.domain.ActionResult
import com.asl.wallet.feature.auth.domain.AuthError
import com.asl.wallet.feature.auth.domain.DeviceRequestResult
import com.asl.wallet.feature.auth.domain.LoginId
import com.asl.wallet.feature.auth.domain.LoginOutcome
import com.asl.wallet.feature.auth.domain.User
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

interface AuthRepository {
    suspend fun login(id: LoginId, password: String): LoginOutcome
    /** Needs the pending login from [login] (the API asks for the password again). */
    suspend fun verifyOtp(otp: String): LoginOutcome
    /** Ask an admin to approve this device (sent after a login refused for a new device). */
    suspend fun sendDeviceRequest(phone: String, reason: String): DeviceRequestResult
    suspend fun resendOtp(): ActionResult
    fun hasPendingOtp(): Boolean
    fun clearPending()
    suspend fun forgotPassword(mobile: String): ActionResult
    suspend fun resetPassword(mobile: String, otp: String, newPassword: String): ActionResult
    /** Best effort: tells the server to revoke the refresh token. Local data is cleared by SessionManager. */
    suspend fun logout()
}

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val api: AuthApi,
    private val json: Json,
    private val tokenStore: TokenStore,
    private val local: AuthLocalStore,
    private val device: DeviceIdentity,
) : AuthRepository {

    /**
     * The verify-otp and resend-otp APIs need the password again, so it is kept in memory only,
     * for at most [PENDING_TTL_MS], and wiped on success, failure to resume, or [clearPending].
     * It is never written to disk or logged. (Backend change requested: otpSessionToken.)
     */
    private class Pending(val id: LoginId, val password: CharArray, val userType: String?, val createdAt: Long)
    @Volatile private var pending: Pending? = null
    internal var now: () -> Long = System::currentTimeMillis

    override suspend fun login(id: LoginId, password: String): LoginOutcome {
        // Every login also registers this device for push and identifies the client to the backend.
        val fcm = device.fcmToken()
        val deviceId = device.deviceId()
        val deviceName = device.deviceName()
        val req = when (id) {
            is LoginId.Mobile -> LoginRequest(
                userid = id.raw, phone = id.raw, password = password,
                deviceId = deviceId, fcmToken = fcm, deviceType = DEVICE_TYPE, deviceName = deviceName, source = SOURCE,
            )
            is LoginId.Email -> LoginRequest(
                userid = id.raw, email = id.raw, password = password,
                deviceId = deviceId, fcmToken = fcm, deviceType = DEVICE_TYPE, deviceName = deviceName, source = SOURCE,
            )
        }
        return when (val r = safeApiCall(json, authenticated = false) { api.login(req) }) {
            is NetworkResult.Success -> {
                local.saveLastLoginId(id.raw)
                // Retailers and distributors only: block super distributor / white-level before an OTP is ever
                // sent (the role is already in the login response). completeSignIn gates the verify path too.
                if (isBlockedRole(r.data.userType)) LoginOutcome.Failed(AuthError.NotRetailer)
                else if (r.data.requiresOtp || r.data.accessToken == null) {
                    pending = Pending(id, password.toCharArray(), r.data.userType, now())
                    LoginOutcome.OtpRequired
                } else {
                    completeSignIn(r.data)
                }
            }
            is NetworkResult.Failure -> r.asDeviceBlock(id.raw) ?: r.toLoginFailure()
        }
    }

    override suspend fun verifyOtp(otp: String): LoginOutcome {
        val p = livePending() ?: return LoginOutcome.Failed(AuthError.OtpSessionExpired)
        val req = VerifyOtpRequest(
            userid = p.id.raw,
            phone = (p.id as? LoginId.Mobile)?.raw,
            password = String(p.password),
            otp = otp,
            userType = p.userType,
            deviceId = device.deviceId(),
            fcmToken = device.fcmToken(),
            deviceType = DEVICE_TYPE,
            deviceName = device.deviceName(),
            source = SOURCE,
        )
        return when (val r = safeApiCall(json, authenticated = false) { api.verifyOtp(req) }) {
            is NetworkResult.Success -> {
                if (r.data.accessToken == null) LoginOutcome.Failed(AuthError.Unknown)
                else completeSignIn(r.data).also { clearPending() }
            }
            is NetworkResult.Failure -> r.asDeviceBlock(p.id.raw) ?: r.toLoginFailure()
        }
    }

    override suspend fun sendDeviceRequest(phone: String, reason: String): DeviceRequestResult {
        val body = DeviceRequestBody(
            phone = phone,
            deviceId = device.deviceId(),
            deviceType = DEVICE_REQUEST_TYPE,
            deviceName = device.deviceName(),
            source = DEVICE_REQUEST_SOURCE,
            reason = reason.trim(),
            status = "pending",
        )
        return when (val r = safeApiCall(json, allowEmptyData = true, authenticated = false) { api.sendDeviceRequest(body) }) {
            is NetworkResult.Success -> DeviceRequestResult.Submitted(r.message ?: DEVICE_REQUEST_OK)
            is NetworkResult.Failure -> {
                // The backend answers "already exists / approved" with status:false, which arrives here as Api.
                val msg = (r as? NetworkResult.Failure.Api)?.let { safeServerMessage(it.message) }
                when {
                    msg != null && msg.contains("already approved", ignoreCase = true) -> DeviceRequestResult.AlreadyApproved(msg)
                    msg != null && (msg.contains("already exists", ignoreCase = true) ||
                        msg.contains("wait for", ignoreCase = true) ||
                        msg.contains("pending", ignoreCase = true)) -> DeviceRequestResult.Pending(msg)
                    else -> DeviceRequestResult.Failed(r.toAuthError())
                }
            }
        }
    }

    override suspend fun resendOtp(): ActionResult {
        val p = livePending() ?: return ActionResult.Failed(AuthError.OtpSessionExpired)
        return safeApiCall(json, allowEmptyData = true, authenticated = false) {
            api.resendOtp(ResendOtpRequest(p.id.raw, String(p.password)))
        }.toAction()
    }

    override fun hasPendingOtp() = livePending() != null

    override fun clearPending() {
        pending?.password?.fill('\u0000')
        pending = null
    }

    override suspend fun forgotPassword(mobile: String): ActionResult =
        safeApiCall(json, allowEmptyData = true, authenticated = false) { api.forgotPassword(ForgotPasswordRequest(mobile)) }.toAction()

    override suspend fun resetPassword(mobile: String, otp: String, newPassword: String): ActionResult =
        safeApiCall(json, allowEmptyData = true, authenticated = false) {
            api.resetPassword(ResetPasswordRequest(mobile, otp, newPassword, newPassword))
        }.toAction()

    override suspend fun logout() {
        val refresh = tokenStore.read()?.refreshToken
        runCatching { safeApiCall(json, allowEmptyData = true) { api.logout(LogoutRequest(refresh)) } }
    }

    private fun livePending(): Pending? {
        val p = pending ?: return null
        if (now() - p.createdAt > PENDING_TTL_MS) { clearPending(); return null }
        return p
    }

    private suspend fun completeSignIn(data: LoginData): LoginOutcome {
        val access = data.accessToken ?: return LoginOutcome.Failed(AuthError.Unknown)
        val refresh = data.refreshToken ?: return LoginOutcome.Failed(AuthError.Unknown)
        // This app serves retailers and distributors. Super distributors / white-level users have their own app,
        // so we refuse the sign-in before saving any token or profile. (user, 2 Dec 2026)
        if (isBlockedRole(data.userType)) return LoginOutcome.Failed(AuthError.NotRetailer)
        tokenStore.save(SessionTokens(access, refresh))
        val user = data.data.toUser(data.userType)
        local.saveUser(user)
        device.onFcmSynced() // the token was just sent with login; don't re-send it needlessly
        return LoginOutcome.SignedIn(user)
    }

    companion object {
        const val PENDING_TTL_MS = 5 * 60_000L
        /** Client identifiers the backend expects on auth requests. */
        private const val DEVICE_TYPE = "ANDROID"
        private const val SOURCE = "ASL Payzones"
        /** send-device-request payload values (match the backend sample exactly). */
        private const val DEVICE_REQUEST_TYPE = "android"
        private const val DEVICE_REQUEST_SOURCE = "ANDROID"
        private const val DEVICE_REQUEST_OK = "Device request submitted. Please wait for admin approval."
    }
}

/**
 * True when a login failure is a device block (login returns 401 with the generic UNAUTHORIZED code, so we match
 * on the message). Covers both "Device is not registered or approved…" and "Device approval status is pending…".
 */
internal fun isDeviceBlockError(message: String): Boolean {
    val m = message.lowercase()
    return m.contains("device") && (
        m.contains("not registered") || m.contains("not approved") || m.contains("approval") ||
            m.contains("device request") || m.contains("register your device") ||
            m.contains("pending") || m.contains("wait for admin")
        )
}

/** True when the device block is "already requested, awaiting approval" (vs a brand-new device). */
internal fun isDevicePending(message: String): Boolean {
    val m = message.lowercase()
    return m.contains("pending") || m.contains("wait for admin") || m.contains("awaiting")
}

/** A login failure turned into [LoginOutcome.NewDevice] when it's a device block, else null. */
private fun NetworkResult.Failure.asDeviceBlock(phone: String): LoginOutcome? =
    (this as? NetworkResult.Failure.Api)?.takeIf { isDeviceBlockError(it.message) }
        ?.let { LoginOutcome.NewDevice(phone, it.message, pending = isDevicePending(it.message)) }

/**
 * True for the roles this app must keep out. The app serves Retailers and Distributors; Super Distributors and
 * White-level users have their own app, so they are blocked. Matches the backend's own normalisation (lowercase,
 * strip spaces/_/-). Retailer, Distributor and an absent/unknown role are allowed, so a valid user is never locked
 * out by a role-string variation; only the known blocked roles are refused.
 */
internal fun isBlockedRole(userType: String?): Boolean {
    val n = userType?.lowercase()?.replace(Regex("[\\s_-]+"), "") ?: return false
    return n in setOf("superdistributor", "superdistributer", "whitelevel", "whitelabel", "whitelable")
}

internal fun UserDto?.toUser(userType: String?): User {
    val first = this?.fname.orEmpty().trim()
    val last = this?.lname.orEmpty().trim()
    val name = listOf(first, last).filter { it.isNotEmpty() }.joinToString(" ").ifBlank { "Retailer" }
    return User(
        id = this?.id ?: 0,
        regno = this?.regno ?: 0,
        name = name,
        shopName = this?.companyName?.trim().orEmpty().ifBlank { name },
        phone = this?.phone.orEmpty(),
        email = this?.email.orEmpty(),
        userType = userType ?: "Retailer",
        kycDone = this?.kycStatus == 1,
    )
}

/** Server text is shown only if it looks like a user-facing message (never internal errors such as Prisma traces). */
internal fun safeServerMessage(message: String): String? {
    val m = message.trim()
    val internal = listOf("prisma", "invocation", "column", "database", "sql", "exception", "stack", "undefined", "validation error:")
    if (m.isEmpty() || m.length > 160 || internal.any { m.contains(it, ignoreCase = true) }) return null
    return m
}

internal fun NetworkResult.Failure.toAuthError(): AuthError = when (this) {
    is NetworkResult.Failure.Api -> safeServerMessage(message)?.let { AuthError.Server(it) } ?: AuthError.Unknown
    NetworkResult.Failure.NoInternet -> AuthError.NoInternet
    NetworkResult.Failure.Timeout -> AuthError.Timeout
    NetworkResult.Failure.InsecureConnection -> AuthError.Insecure
    NetworkResult.Failure.Unauthorized, is NetworkResult.Failure.Unexpected -> AuthError.Unknown
}

private fun NetworkResult.Failure.toLoginFailure(): LoginOutcome {
    if (this is NetworkResult.Failure.Api) {
        val msg = safeServerMessage(message)
        val locked = msg != null && (msg.contains("locked", ignoreCase = true) || msg.contains("too many", ignoreCase = true)) &&
            !msg.contains("remaining", ignoreCase = true)
        if (locked) return LoginOutcome.Locked(msg!!)
    }
    return LoginOutcome.Failed(toAuthError())
}

private fun NetworkResult<*>.toAction(): ActionResult = when (this) {
    is NetworkResult.Success -> ActionResult.Ok
    is NetworkResult.Failure -> ActionResult.Failed(toAuthError())
}
