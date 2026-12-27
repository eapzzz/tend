package tend.core.cash

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

/** One machine that takes cash in, gives it out or both, merged from every list that names it. */
@Serializable
data class CashPoint(
    /** The operator's device number with its register, e.g. "itcard:RNET0001"; never reused by Tend. */
    val id: String,
    /** Key into [CashRules.networks]; decides which banks may use it and for how much. */
    val network: String,
    /** The shop, mall or branch it stands in. */
    val place: String,
    val address: String,
    val city: String,
    val lat: Double,
    val lon: Double,
    /** See [WeekHours]; null when nobody says. */
    val hours: String? = null,
    /** Who gave [hours]: "operator", "bank" or "osm" (matched by name to a shop nearby). */
    val hoursFrom: String? = null,
    /** The list says only "in the opening hours of the building". */
    val siteHours: Boolean = false,
    /** Works with a card in the phone or watch; about the deposit, where it takes one. */
    val phone: Boolean = false,
    /** The same with a BLIK code. */
    val blik: Boolean = false,
    /** The operator itself reports it as not working. No flag is not a promise that it works. */
    val out: Boolean = false,
    /** Where inside the building. */
    val inside: String? = null,
    /** Its list drew it far from its own address; the position is that of the address. */
    val byAddress: Boolean = false,
    /** Metres between where it is drawn and its own address, when nobody knows which is right. */
    val apart: Int? = null,
    /** Which lists name it, see [CashSource.id]; their dates say how fresh this is. */
    val sources: List<String> = emptyList(),
    /** Takes cash in. */
    val deposit: Boolean = true,
    /** Gives cash out. */
    val withdraw: Boolean = false,
)

/** What the owner wants from a machine. */
enum class Op { DEPOSIT, WITHDRAW }

fun CashPoint.does(op: Op) = if (op == Op.DEPOSIT) deposit else withdraw

/** Networks whose machines stand in a bank's own branches and kiosks, with the bank. */
val BRANCHES = mapOf(
    "mbank" to "mbank", "euronet-mbank" to "mbank", "ing" to "ing", "erste" to "erste", "euronet-alior" to "alior", "euronet-millennium" to "millennium",
    "velo" to "velo", "bnpp" to "bnpp", "creditagricole" to "creditagricole",
)

/** A page of changes after a sequence number; [gone] are ids to delete. */
@Serializable
data class CashFeed(
    /** "ok", "loading" on a server that has nothing yet. */
    val status: String = "ok",
    /** The pages from 0 on are the whole set, not changes: replace what the phone has. */
    val full: Boolean = false,
    val points: List<CashPoint> = emptyList(),
    val gone: List<String> = emptyList(),
    val seq: Long = 0,
    val hasMore: Boolean = false,
    val sources: List<CashSource> = emptyList(),
    val rules: CashRules = CashRules(),
    /** Malls with a plan of the inside, on the last page. */
    val malls: List<CashMall> = emptyList(),
)

@Serializable
data class CashSource(
    val id: String,
    val name: String,
    val url: String,
    /** Last accepted load, epoch ms. */
    val fetchedAt: Long? = null,
    /** The date the source prints on its own list, ISO. */
    val asOf: String? = null,
    val count: Int = 0,
    /** "ok"; "stale" when the newest load failed or looked incomplete and the last good one is still used; "none". */
    val status: String = "none",
)

@Serializable
data class CashPlace(val name: String, val detail: String = "", val lat: Double, val lon: Double)

/** Which bank may use which network and what it costs; travels apart from the machines. */
@Serializable
data class CashRules(
    val version: Int = 0,
    /** When a person last compared the rules with the banks' documents. */
    val checked: String = "",
    val networks: Map<String, CashNetwork> = emptyMap(),
    val banks: List<CashBank> = emptyList(),
)

@Serializable
data class CashNetwork(val name: String, val note: String? = null)

@Serializable
data class CashBank(
    val id: String,
    val name: String,
    val accounts: List<CashAccount> = emptyList(),
    val accepts: Map<String, Accept> = emptyMap(),
    /** The same for taking cash out; "*" stands for every other network, as a card works in all of them. */
    val withdraws: Map<String, Accept> = emptyMap(),
    /** The document the fees come from, and the first day it is valid. */
    val tariff: String? = null,
    val validFrom: String? = null,
    /** The bank has published a newer tariff than the one these fees were read from. */
    val outdated: Boolean = false,
    val note: String? = null,
)

@Serializable
data class CashAccount(val id: String, val name: String)

/** A network missing from [CashBank.accepts] does not work with that bank. */
@Serializable
data class Accept(
    /** False: some list names it, but no document says a deposit to this bank works there. Hidden by default. */
    val sure: Boolean = true,
    /** By account id; "*" stands for every other account. Missing means nobody published the fee. */
    val fees: Map<String, Fee> = emptyMap(),
    val note: String? = null,
    /** False: the operator's list of banks for deposits with a BLIK code leaves this one out, so it takes the card itself. Null: not checked. */
    val blik: Boolean? = null,
)

/** Amounts are in grosze. */
@Serializable
data class Fee(
    val percent: Double = 0.0, val min: Long = 0, val freePerMonth: Int = 0,
    /** From this amount on it costs nothing. */
    val freeFrom: Long? = null,
) {
    /** Costs nothing, or nothing from an everyday amount on. */
    val free get() = percent == 0.0 && min == 0L || freeFrom != null

    /** What is left of the rule once the amount is known. */
    fun at(amount: Long?): Fee = if (amount == null || freeFrom == null) this else if (amount >= freeFrom) Fee() else copy(freeFrom = null)

    /** Without an amount: the least it can cost. */
    fun of(amount: Long?): Long = if (amount == null) (if (freeFrom != null) 0 else min) else at(amount).let { max(it.min, (amount * it.percent / 100).roundToLong()) }
}

/** Null: the machine does not do it, or not for this bank. */
fun CashBank.accept(point: CashPoint, op: Op = Op.DEPOSIT): Accept? = when {
    !point.does(op) -> null
    op == Op.DEPOSIT -> accepts[point.network]
    else -> withdraws[point.network] ?: withdraws["*"] ?: Accept()
}

/** Null: nobody published it. */
fun CashBank.fee(point: CashPoint, account: String, op: Op = Op.DEPOSIT): Fee? = accept(point, op)?.fees?.let { it[account] ?: it["*"] }

private const val METRES_PER_DEGREE = 111_195.0

/** Straight line; exact enough inside one country. */
fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double =
    hypot((lat2 - lat1) * METRES_PER_DEGREE, (lon2 - lon1) * METRES_PER_DEGREE * cos((lat1 + lat2) / 2 * PI / 180))
