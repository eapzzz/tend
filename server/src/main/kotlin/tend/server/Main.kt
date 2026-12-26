package tend.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.io.File
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.concurrent.thread
import org.slf4j.LoggerFactory
import tend.server.cash.Cash

fun main() {
    val config = Config.fromEnv()
    val db = Db(config.dbPath)
    startNightlyBackup(db, File(File(config.dbPath).absoluteFile.parentFile, "backups"))
    val cash = Cash.open(config.dbPath)
    cash.startDaily()
    embeddedServer(Netty, port = System.getenv("PORT")?.toIntOrNull() ?: 8080) { tend(config, db, cash) }.start(wait = true)
}

/** Daily SQLite copy at 04:00 local time into <data>/backups, keeping two weeks. */
private fun startNightlyBackup(db: Db, dir: File) = thread(isDaemon = true, name = "backup") {
    val log = LoggerFactory.getLogger("backup")
    while (true) {
        val now = LocalDateTime.now()
        var next = now.with(LocalTime.of(4, 0))
        if (!next.isAfter(now)) next = next.plusDays(1)
        Thread.sleep(Duration.between(now, next).toMillis())
        runCatching { db.backup(dir) }
            .onSuccess { log.info("Backup written: ${it.name}") }
            .onFailure { log.error("Backup failed: ${it.message}") }
    }
}
