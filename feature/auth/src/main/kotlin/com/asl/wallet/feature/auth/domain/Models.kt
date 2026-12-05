package com.asl.wallet.feature.auth.domain

import com.asl.wallet.core.common.validation.Validators
import kotlinx.serialization.Serializable

/** The signed-in retailer, as the app needs it. No Aadhaar, PAN or secrets. */
@Serializable
data class User(
    val id: Long,
    val regno: Long,
    val name: String,
    val shopName: String,
    val phone: String,
    val email: String,
    val userType: String,
    val kycDone: Boolean,
) {
    val firstName: String get() = name.substringBefore(' ').ifBlank { name }
    val initials: String get() = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "U" }
}

/** What the retailer typed in the "Mobile number" field. Login is mobile-only (email is not accepted). */
sealed interface LoginId {
    val raw: String
    data class Mobile(override val raw: String) : LoginId
    /** Retained for the forgot/reset flow and the repository's request builder; login never produces this. */
    data class Email(override val raw: String) : LoginId

    companion object {
        /** Returns null unless the input is a valid 10-digit Indian mobile. Email sign-in is not allowed. */
        fun parse(input: String): LoginId? {
            val t = input.trim()
            val digits = t.filter(Char::isDigit).takeLast(10)
            return if (t.all { it.isDigit() || it == ' ' || it == '+' } && Validators.isMobile(digits)) Mobile(digits) else null
        }
    }
}

sealed interface LoginOutcome {
    data class SignedIn(val user: User) : LoginOutcome
    /** The server wants a 6-digit OTP before issuing tokens. */
    data object OtpRequired : LoginOutcome
    data class Locked(val message: String) : LoginOutcome
    /**
     * The credentials were correct but this device is blocked at login (401):
     * - [pending] = false: the device isn't registered yet → the app offers to send an approval request.
     * - [pending] = true: a request was already sent and is awaiting admin approval → the app just informs.
     * [phone] is the login identifier used for the request; [message] is the server's text to show.
     */
    data class NewDevice(val phone: String, val message: String, val pending: Boolean) : LoginOutcome
    data class Failed(val error: AuthError) : LoginOutcome
}

/** Result of sending a new-device approval request to the backend. */
sealed interface DeviceRequestResult {
    /** A fresh request was created and is pending admin approval. */
    data class Submitted(val message: String) : DeviceRequestResult
    /** A request for this device already exists and is still waiting for approval. */
    data class Pending(val message: String) : DeviceRequestResult
    /** This device is already approved — the user can just sign in again. */
    data class AlreadyApproved(val message: String) : DeviceRequestResult
    data class Failed(val error: AuthError) : DeviceRequestResult
}

sealed interface AuthError {
    /** Message from the server, already checked to be safe to show. */
    data class Server(val message: String) : AuthError
    data object NoInternet : AuthError
    data object Timeout : AuthError
    data object Insecure : AuthError
    data object Unknown : AuthError
    /** The OTP step lost its pending login (for example after the app was killed). */
    data object OtpSessionExpired : AuthError
    /** A blocked role (super distributor / white-level) tried to sign in. This app serves retailers and distributors. */
    data object NotRetailer : AuthError
}

sealed interface ActionResult {
    data object Ok : ActionResult
    data class Failed(val error: AuthError) : ActionResult
}
