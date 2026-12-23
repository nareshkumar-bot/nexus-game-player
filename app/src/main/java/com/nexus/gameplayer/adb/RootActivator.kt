package com.nexus.gameplayer.adb

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

object RootActivator {
    private val exec = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile var isRootMode: Boolean = false

    fun hasSuBinary(): Boolean {
        val paths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su",
            "/su/bin/su", "/vendor/bin/su", "/data/adb/magisk", "/data/adb/ksu"
        )
        return paths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }

    private fun probeDaemonV4(apkPath: String): Boolean = runCatching {
        val s = Socket()
        s.connect(InetSocketAddress("127.0.0.1", 27183), 250)
        s.soTimeout = 350
        s.getOutputStream().apply { write("PING\n".toByteArray()); flush() }
        val pong = BufferedReader(InputStreamReader(s.getInputStream())).readLine()?.trim() ?: ""
        s.close()
        pong == "PONG_V4 $apkPath"
    }.getOrDefault(false)

    fun activate(
        ctx: Context,
        onProgress: (String) -> Unit = {},
        onResult: (Boolean, String) -> Unit
    ) {
        val appCtx = ctx.applicationContext
        exec.execute {
            mainHandler.post { onProgress("Requesting Root (su) permission...") }
            val hasRoot = runCatching {
                val p = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
                val out = BufferedReader(InputStreamReader(p.inputStream)).readText()
                p.waitFor()
                out.contains("uid=0")
            }.getOrDefault(false)

            if (!hasRoot) {
                isRootMode = false
                mainHandler.post {
                    onResult(false, "Root not granted (use Wireless ADB for non-root phones)")
                }
                return@execute
            }

            mainHandler.post { onProgress("Starting Nexus Root Engine...") }
            val apkPath = appCtx.applicationInfo.sourceDir
            val binPath = "${appCtx.applicationInfo.nativeLibraryDir}/libnexus_grab.so"
            val cmd = "if [ -f /data/local/tmp/nexus_grab.pid ]; then kill -9 \$(cat /data/local/tmp/nexus_grab.pid) 2>/dev/null; rm -f /data/local/tmp/nexus_grab.pid; fi; " +
                "if [ -f /data/local/tmp/nexus_daemon.pid ]; then kill -9 \$(cat /data/local/tmp/nexus_daemon.pid) 2>/dev/null; rm -f /data/local/tmp/nexus_daemon.pid; fi; " +
                "cp -f \"$binPath\" /data/local/tmp/nexus_grab 2>/dev/null; chmod 755 /data/local/tmp/nexus_grab 2>/dev/null; " +
                "sleep 0.12; export CLASSPATH=\"$apkPath\"; " +
                "setsid app_process / com.nexus.gameplayer.server.NexusTouchServer --daemon \"$apkPath\" \"$binPath\" </dev/null >/data/local/tmp/nexus_daemon.log 2>&1 &"

            runCatching {
                val p = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
                p.waitFor()
            }

            var ready = false
            for (i in 1..14) {
                Thread.sleep(160L)
                if (probeDaemonV4(apkPath)) { ready = true; break }
            }

            if (ready) {
                isRootMode = true
                AdbState.isActivated = true
                InputInjector.attachAdb(appCtx) { connected ->
                    mainHandler.post {
                        if (connected) onResult(true, "Root Engine Active!")
                        else onResult(false, "Root daemon started, socket attach failed")
                    }
                }
            } else {
                isRootMode = false
                mainHandler.post { onResult(false, "Root daemon failed to start") }
            }
        }
    }
}
