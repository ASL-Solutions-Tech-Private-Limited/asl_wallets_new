package com.asl.wallet.feature.home.data

import com.asl.wallet.core.network.model.serviceRows
import com.asl.wallet.core.common.format.Masking
import com.asl.wallet.core.network.NetworkResult
import com.asl.wallet.core.network.map
import com.asl.wallet.core.network.safeApiCall
import com.asl.wallet.feature.home.domain.HomePromos
import com.asl.wallet.feature.home.domain.HomeService
import com.asl.wallet.feature.home.domain.HomeSnapshot
import com.asl.wallet.feature.home.domain.LedgerEntry
import com.asl.wallet.feature.home.domain.NewsItem
import com.asl.wallet.feature.home.domain.PromoBanner
import com.asl.wallet.feature.home.domain.ServiceCatalogue
import com.asl.wallet.feature.home.domain.WalletSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

fun interface WallClock { fun nowMillis(): Long }

data class ServicesResult(val services: List<HomeService>, val fromServer: Boolean)

/** Per-flavor home settings from the app module. */
data class HomeConfig(val bannerBaseUrl: String)

interface HomeRepository {
    suspend fun cached(): HomeSnapshot?
    suspend fun wallet(): NetworkResult<WalletSummary>
    suspend fun recent(): NetworkResult<List<LedgerEntry>>
    /** News + banners for the home marquee/slider; empty lists mean "keep the built-in defaults". */
    suspend fun promos(): NetworkResult<HomePromos>
    /** Never fails: falls back to the built-in list when the server can't give one. */
    suspend fun services(): ServicesResult
    fun pins(regno: Long): Flow<List<String>?>
    suspend fun savePins(regno: Long, keys: List<String>)
    fun sections(regno: Long): Flow<List<String>?>
    suspend fun saveSections(regno: Long, keys: List<String>)
}

@Singleton
class HomeRepositoryImpl @Inject constructor(
    private val api: HomeApi,
    private val local: HomeLocalStore,
    private val json: Json,
    private val clock: WallClock,
    private val config: HomeConfig,
) : HomeRepository {

    /** Last good server list for this process, so a later failure doesn't swap tiles under the user. */
    @Volatile private var lastServices: List<HomeService>? = null

    override suspend fun cached(): HomeSnapshot? = local.snapshot()

    override suspend fun wallet(): NetworkResult<WalletSummary> {
        val r = safeApiCall(json) { api.accountInfo() }
        return when (r) {
            is NetworkResult.Success -> {
                val d = r.data
                val balance = (d.availableBalanceAmt.amount() ?: d.available_balance_amt.amount())
                    ?: return NetworkResult.Failure.Unexpected("Balance missing")
                val commission = d.commissionReceived.amount() ?: d.commission_received.amount() ?: BigDecimal.ZERO
                val w = WalletSummary(balance, commission, clock.nowMillis())
                local.saveWallet(w)
                NetworkResult.Success(w, r.message)
            }
            is NetworkResult.Failure -> r
        }
    }

    override suspend fun recent(): NetworkResult<List<LedgerEntry>> {
        val r = safeApiCall(json) { api.ledger(page = 1, limit = RECENT_COUNT) }
        return when (r) {
            is NetworkResult.Success -> {
                val list = r.data.mapNotNull { it.toEntry() }.take(RECENT_COUNT)
                local.saveRecent(list)
                NetworkResult.Success(list, r.message)
            }
            is NetworkResult.Failure -> r
        }
    }

    override suspend fun services(): ServicesResult {
        val r = safeApiCall(json) { api.services() }
        if (r is NetworkResult.Success) {
            val rows = serviceRows(r.data).mapNotNull { runCatching { json.decodeFromJsonElement(ServiceDto.serializer(), it) }.getOrNull() }
            val list = ServiceCatalogue.fromServer(rows).takeIf { it.isNotEmpty() }?.let(ServiceCatalogue::withWalletServices).orEmpty()
            if (list.isNotEmpty()) { lastServices = list; return ServicesResult(list, fromServer = true) }
        }
        lastServices?.let { return ServicesResult(it, fromServer = true) }
        return ServicesResult(ServiceCatalogue.fallback(), fromServer = false)
    }

    override suspend fun promos(): NetworkResult<HomePromos> =
        safeApiCall(json) { api.profile() }.map { it.toPromos(config.bannerBaseUrl) }

    override fun pins(regno: Long) = local.pins(regno)
    override suspend fun savePins(regno: Long, keys: List<String>) = local.savePins(regno, keys)
    override fun sections(regno: Long) = local.sections(regno)
    override suspend fun saveSections(regno: Long, keys: List<String>) = local.saveSections(regno, keys)

    companion object { const val RECENT_COUNT = 3 }
}

internal fun LedgerDto.toEntry(): LedgerEntry? {
    val id = id ?: return null
    val credit = creditAmt.amount() ?: BigDecimal.ZERO
    val debit = debitAmt.amount() ?: BigDecimal.ZERO
    return LedgerEntry(
        id = id,
        title = maskLongNumbers(transdesc?.trim()?.ifEmpty { null } ?: service?.trim()?.ifEmpty { null } ?: "Transaction"),
        date = transDate?.trim().orEmpty(),
        time = transTime?.trim().orEmpty(),
        amount = if (debit.signum() > 0) debit.negate() else credit,
        closing = closingBal.amount(),
    )
}

// ---------------------------------------------------------------- news + banners (merchant/auth/profile)

/** Builds domain news/banners from the profile payload; inactive and empty rows are dropped. */
internal fun ProfileExtrasDto.toPromos(base: String): HomePromos {
    val newsItems = news.filter { it.status.statusActive() }
        .mapNotNull { n -> n.notice_dt?.trim()?.ifEmpty { null }?.let { NewsItem(n.id ?: 0L, it) } }
    val bannerItems = banner.filter { it.status.statusActive() }
        .mapNotNull { b -> b.bannerimg?.trim()?.ifEmpty { null }?.let { PromoBanner(b.id ?: 0L, bannerUrl(base, it)) } }
    return HomePromos(newsItems, bannerItems)
}

/** A bare filename becomes base + name; an already-absolute http(s) url is kept as-is. */
internal fun bannerUrl(base: String, file: String): String =
    if (file.startsWith("http://") || file.startsWith("https://")) file
    else base.trimEnd('/') + "/" + file.trimStart('/')

/** Active unless explicitly off. Handles 1/0/true/false/active/inactive and the legacy "ONE" = active. */
internal fun JsonPrimitive?.statusActive(): Boolean {
    if (this == null) return true
    flag()?.let { return it }
    val s = contentOrNull?.trim()?.lowercase()
    return s.isNullOrEmpty() || s == "one"
}

private val LONG_NUMBER = Regex("""\d[\d ]{7,22}\d""")

/**
 * The server puts account/Aadhaar/card numbers inside ledger descriptions
 * (e.g. "CHARGES FOR VERIFY (A/C : 0185104000179539)"). Any run of 9+ digits is shown as ••••last4,
 * before it is displayed or cached. Short numbers (amounts, dates, ref nos ≤ 8 digits) are left alone.
 */
internal fun maskLongNumbers(text: String): String = LONG_NUMBER.replace(text) { m ->
    val digits = m.value.filter(Char::isDigit)
    if (digits.length >= 9) Masking.account(digits) else m.value
}
