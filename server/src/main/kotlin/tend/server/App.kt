package tend.server

import com.auth0.jwk.JwkProviderBuilder
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.http.content.staticFiles
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import java.io.File
import java.net.URI
import java.time.LocalDate
import kotlinx.datetime.toKotlinLocalDate
import java.util.concurrent.TimeUnit
import kotlinx.serialization.Serializable
import org.slf4j.LoggerFactory
import tend.core.PushRequest
import tend.core.PushResponse
import tend.core.QuickAdd
import tend.core.TendJson
import tend.server.cash.Cash

data class Config(
    val dbPath: String = "/data/tend.db",
    val accessTeamDomain: String? = null,
    val accessAud: String? = null,
    val devNoAuth: Boolean = false,
    val webDir: String = "/app/web",
    val sureUrl: String? = null,
    val sureApiKey: String = "",
    val sureAccountId: String = "",
    val haUrl: String? = null,
    val haToken: String = "",
    /** Entity names: the lesson and test calendars, and Daybreak's status sensor. Each is optional. */
    val haTimetable: String = "",
    val haAgenda: String = "",
    val haWake: String = "",
) {
    companion object {
        fun fromEnv(env: Map<String, String> = System.getenv()) = Config(
            dbPath = env["TEND_DB_PATH"] ?: "/data/tend.db",
            accessTeamDomain = env["TEND_ACCESS_TEAM_DOMAIN"]?.ifBlank { null },
            accessAud = env["TEND_ACCESS_AUD"]?.ifBlank { null },
            devNoAuth = env["TEND_DEV_NO_AUTH"] == "true",
            webDir = env["TEND_WEB_DIR"] ?: "/app/web",
            sureUrl = env["TEND_SURE_URL"]?.ifBlank { null },
            sureApiKey = env["TEND_SURE_API_KEY"].orEmpty(),
            sureAccountId = env["TEND_SURE_ACCOUNT_ID"].orEmpty(),
            haUrl = env["TEND_HA_URL"]?.ifBlank { null },
            haToken = env["TEND_HA_TOKEN"].orEmpty(),
            haTimetable = env["TEND_HA_TIMETABLE"].orEmpty(),
            haAgenda = env["TEND_HA_AGENDA"].orEmpty(),
            haWake = env["TEND_HA_WAKE"].orEmpty(),
        )
    }
}

@Serializable
data class ParseRequest(val text: String)

private val log = LoggerFactory.getLogger("tend")

fun Application.tend(config: Config, db: Db = Db(config.dbPath), cash: Cash = Cash.open(config.dbPath)) {
    val accessConfigured = config.accessTeamDomain != null && config.accessAud != null
    // Fail closed: never serve personal data publicly because a variable was forgotten.
    require(config.devNoAuth || accessConfigured) {
        "Set TEND_ACCESS_TEAM_DOMAIN and TEND_ACCESS_AUD, or TEND_DEV_NO_AUTH=true for local development."
    }
    if (config.devNoAuth) log.warn("Authentication disabled (TEND_DEV_NO_AUTH=true). Local development only.")

    val http = HttpClient(CIO)
    val sure = Sure(http, config)
    val home = HomeAssistant(http, config)

    install(ContentNegotiation) { json(TendJson) }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            log.error("Request failed: ${cause::class.simpleName}")
            call.respond(HttpStatusCode.InternalServerError, mapOf("error" to "internal"))
        }
    }
    if (accessConfigured && !config.devNoAuth) {
        val team = "https://${config.accessTeamDomain}"
        val keys = JwkProviderBuilder(URI("$team/cdn-cgi/access/certs").toURL())
            .cached(10, 24, TimeUnit.HOURS)
            .rateLimited(10, 1, TimeUnit.MINUTES)
            .build()
        install(Authentication) {
            jwt("access") {
                // Cloudflare Access puts its signed token in this header for browser and service-token requests.
                authHeader { call -> call.request.headers["Cf-Access-Jwt-Assertion"]?.let { HttpAuthHeader.Single("Bearer", it) } }
                verifier(keys, team) { acceptLeeway(30); withAudience(config.accessAud) }
                validate { JWTPrincipal(it.payload) }
                challenge { _, _ -> call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "unauthorized")) }
            }
        }
    }

    routing {
        get("/healthz") { call.respondText("ok") }
        protectedRoutes(config) {
            route("/api") {
                post("/sync/push") {
                    val req = call.receive<PushRequest>()
                    call.respond(PushResponse(db.push(req.records), db.maxSeq()))
                }
                get("/sync/pull") {
                    val since = call.request.queryParameters["since"]?.toLongOrNull() ?: 0
                    val limit = (call.request.queryParameters["limit"]?.toIntOrNull() ?: 500).coerceIn(1, 2000)
                    call.respond(db.pull(since, limit))
                }
                post("/parse") {
                    val today = call.request.queryParameters["today"]?.let { kotlinx.datetime.LocalDate.parse(it) } ?: LocalDate.now().toKotlinLocalDate()
                    call.respond(QuickAdd.parse(call.receive<ParseRequest>().text, today))
                }
                get("/balance") { call.respond(sure.balance()) }
                get("/day") { call.respond(home.day()) }
                cash.routes(this)
                get("/export") {
                    call.response.header(HttpHeaders.ContentDisposition, "attachment; filename=\"tend-export-${LocalDate.now()}.json\"")
                    call.respond(db.all())
                }
            }
            val web = File(config.webDir)
            if (web.isDirectory) staticFiles("/", web) { default("index.html") }
            else get("/") { call.respondText("Tend server is running. The web app is not built into this image yet.") }
        }
    }
}

private fun Route.protectedRoutes(config: Config, body: Route.() -> Unit) =
    if (config.devNoAuth) body() else authenticate("access", build = body)
