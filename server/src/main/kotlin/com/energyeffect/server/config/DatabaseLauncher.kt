package com.energyeffect.server.config

import org.slf4j.LoggerFactory
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/** Портативная MariaDB не стартует сама — сервер поднимает её и следит за ней. */
object DatabaseLauncher {

    private val log = LoggerFactory.getLogger("com.energyeffect.server.DatabaseLauncher")

    private val home: String
        get() = System.getenv("MARIADB_HOME")
            ?: "C:\\Users\\Lenovo\\AppData\\Local\\PowerToys\\Tools\\mariadb-11.4.7-winx64"

    /** Поднимать mysqld имеет смысл только для локальной базы; на хостинге она в контейнере. */
    private val isLocalDb: Boolean
        get() = (System.getenv("DB_HOST") ?: "127.0.0.1").let {
            it == "127.0.0.1" || it == "localhost"
        }

    private val dbPort: Int
        get() = (System.getenv("DB_PORT") ?: "3306").toIntOrNull() ?: 3306

    fun isRunning(): Boolean {
        if (!isLocalDb) return true
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress("127.0.0.1", dbPort), 1500)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun ensureRunning(timeoutSeconds: Int = 30): Boolean {
        if (!isLocalDb) return true
        if (isRunning()) return true

        val exe = File(home, "bin/mysqld.exe")
        val ini = File(home, "my.ini")
        if (!exe.exists()) {
            log.warn("MariaDB не найдена в {} — задайте переменную MARIADB_HOME", home)
            return false
        }

        log.warn("База данных не отвечает — запускаю mysqld из {}", home)
        return try {
            // Отдельный процесс: он должен пережить завершение сервера.
            ProcessBuilder(exe.absolutePath, "--defaults-file=${ini.absolutePath}")
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(File(home, "mysqld.out")))
                .start()

            val deadline = System.currentTimeMillis() + timeoutSeconds * 1000L
            while (System.currentTimeMillis() < deadline) {
                Thread.sleep(500)
                if (isRunning()) {
                    log.info("База данных поднята и отвечает на порту {}", dbPort)
                    return true
                }
            }
            log.error("База данных не поднялась за {} секунд", timeoutSeconds)
            false
        } catch (e: Exception) {
            log.error("Не удалось запустить базу данных: {}", e.message)
            false
        }
    }
}
