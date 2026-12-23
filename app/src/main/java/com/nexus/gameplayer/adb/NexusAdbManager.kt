package com.nexus.gameplayer.adb

import android.content.Context
import android.os.Build
import android.sun.security.x509.*
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import java.io.BufferedReader
import java.net.InetSocketAddress
import java.net.Socket
import java.io.File
import java.io.InputStreamReader
import java.math.BigInteger
import java.security.*
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.*
import java.util.concurrent.Executors

class NexusAdbManager private constructor(private val appCtx: Context) : AbsAdbConnectionManager() {
    private val keyFile = File(appCtx.filesDir, "nexus_adb.key")
    private val certFile = File(appCtx.filesDir, "nexus_adb.cert")
    private var mPrivateKey: PrivateKey
    private var mCertificate: Certificate
    private var shellStream: AdbStream? = null
    private var keyStream: AdbStream? = null
    @Volatile private var readingKeys = false
    private var daemonInputSock: Socket? = null
    val isListening: Boolean get() = readingKeys && ((daemonInputSock != null && !daemonInputSock!!.isClosed) || (keyStream != null && !keyStream!!.isClosed))
    val isEngineReady: Boolean get() = isConnected || InputInjector.daemonReady

    init {
        api = Build.VERSION.SDK_INT
        if (keyFile.exists() && certFile.exists()) {
            val kf = KeyFactory.getInstance("RSA")
            mPrivateKey = kf.generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
            val cf = CertificateFactory.getInstance("X.509")
            mCertificate = cf.generateCertificate(certFile.inputStream())
        } else {
            val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048, SecureRandom()) }
            val kp = kpg.generateKeyPair()
            mPrivateKey = kp.private
            mCertificate = generateCert(kp)
            keyFile.writeBytes(mPrivateKey.encoded)
            certFile.writeBytes(mCertificate.encoded)
        }
    }

    private fun generateCert(kp: KeyPair): Certificate {
        val now = Date()
        val expiry = Date(now.time + 10L * 365 * 24 * 3600 * 1000)
        val info = X509CertInfo().apply {
            set(X509CertInfo.VERSION, CertificateVersion(CertificateVersion.V3))
            set(X509CertInfo.SERIAL_NUMBER, CertificateSerialNumber(BigInteger(64, SecureRandom())))
            set(X509CertInfo.ALGORITHM_ID, CertificateAlgorithmId(AlgorithmId.get("SHA512withRSA")))
            set(X509CertInfo.SUBJECT, CertificateSubjectName(X500Name("CN=NexusGamePlayer")))
            set(X509CertInfo.ISSUER, CertificateIssuerName(X500Name("CN=NexusGamePlayer")))
            set(X509CertInfo.VALIDITY, CertificateValidity(now, expiry))
            set(X509CertInfo.KEY, CertificateX509Key(kp.public))
        }
        return X509CertImpl(info).apply { sign(kp.private, "SHA512withRSA") }
    }

    override fun getPrivateKey(): PrivateKey = mPrivateKey
    override fun getCertificate(): Certificate = mCertificate
    override fun getDeviceName(): String = "NexusGamePlayer"

    fun pairDevice(port: Int, code: String): Boolean = runCatching { pair("127.0.0.1", port, code) }.getOrDefault(false)

    fun connectAndOpenShell(port: Int): Boolean = runCatching {
        if (isConnected && (shellStream == null || shellStream!!.isClosed)) {
            runCatching { disconnect() }
        }
        if (!isConnected) {
            val ok = runCatching { connect("127.0.0.1", port) }.getOrDefault(false)
            if (!ok) connect("127.0.0.1", 5555)
        }
        if (isConnected) {
            shellStream = openStream("shell:")
            true
        } else false
    }.getOrDefault(false)

    @Synchronized
    fun execShell(cmd: String) {
        if (!isConnected) return
        runCatching {
            if (shellStream == null || shellStream!!.isClosed) shellStream = openStream("shell:")
            shellStream?.openOutputStream()?.apply {
                write("$cmd\n".toByteArray())
                flush()
            }
        }
    }

    private fun linuxCodeToKey(c: Int): String = when (c) {
        272 -> "Mouse-L"; 273 -> "Mouse-R"; 274 -> "Mouse-M"; 275 -> "Mouse-4"; 276 -> "Mouse-5"
        1 -> "ESC"; 2 -> "1"; 3 -> "2"; 4 -> "3"; 5 -> "4"; 6 -> "5"; 7 -> "6"; 8 -> "7"; 9 -> "8"; 10 -> "9"; 11 -> "0"
        12 -> "-"; 13 -> "="; 14 -> "BACKSPACE"; 15 -> "TAB"
        16 -> "Q"; 17 -> "W"; 18 -> "E"; 19 -> "R"; 20 -> "T"; 21 -> "Y"; 22 -> "U"; 23 -> "I"; 24 -> "O"; 25 -> "P"
        26 -> "["; 27 -> "]"; 28 -> "ENTER"; 29 -> "CTRL_LEFT"
        30 -> "A"; 31 -> "S"; 32 -> "D"; 33 -> "F"; 34 -> "G"; 35 -> "H"; 36 -> "J"; 37 -> "K"; 38 -> "L"
        39 -> ";"; 40 -> "'"; 41 -> "~"; 42 -> "SHIFT_LEFT"; 43 -> "\\"
        44 -> "Z"; 45 -> "X"; 46 -> "C"; 47 -> "V"; 48 -> "B"; 49 -> "N"; 50 -> "M"
        51 -> ","; 52 -> "."; 53 -> "/"; 54 -> "SHIFT_RIGHT"; 56 -> "ALT_LEFT"; 57 -> "SPACE"; 58 -> "CAPS"
        59 -> "F1"; 60 -> "F2"; 61 -> "F3"; 62 -> "F4"; 63 -> "F5"; 64 -> "F6"
        65 -> "F7"; 66 -> "F8"; 67 -> "F9"; 68 -> "F10"; 87 -> "F11"; 88 -> "F12"
        97 -> "CTRL_RIGHT"; 100 -> "ALT_RIGHT"
        103 -> "DPAD_UP"; 108 -> "DPAD_DOWN"; 105 -> "DPAD_LEFT"; 106 -> "DPAD_RIGHT"
        else -> "KEY_$c"
    }

    fun startInputListener(
        onKey: (key: String, isDown: Boolean) -> Unit,
        onMouseMove: (dx: Int, dy: Int) -> Unit,
        onMouseWheel: (delta: Int) -> Unit,
        onStatus: (String) -> Unit = {}
    ) {
        stopKeyListener(killRemote = false)
        if (!isConnected && !InputInjector.daemonReady) return
        readingKeys = true
        val binPath = "${appCtx.applicationInfo.nativeLibraryDir}/libnexus_grab.so"
        Executors.newSingleThreadExecutor().execute {
            runCatching {
                var reader: BufferedReader? = null
                if (InputInjector.daemonReady) for (attempt in 1..3) {
                    val ok = runCatching {
                        val ds = Socket()
                        ds.connect(InetSocketAddress("127.0.0.1", 27184), 300)
                        ds.tcpNoDelay = true
                        val br = BufferedReader(InputStreamReader(ds.getInputStream()))
                        ds.soTimeout = 400
                        val first = br.readLine()
                        if (first == "READY") {
                            ds.soTimeout = 0
                            daemonInputSock = ds
                            InputInjector.daemonReady = true
                            reader = br
                            true
                        } else { ds.close(); false }
                    }.getOrDefault(false)
                    if (ok) break
                    Thread.sleep(200L)
                }
                if (reader == null) {
                    if (!isConnected) { readingKeys = false; return@execute }
                    val stream = openStream("shell:")
                    keyStream = stream
                    val out = stream.openOutputStream()
                    val cmd = "if [ -f /data/local/tmp/nexus_grab.pid ]; then kill \$(cat /data/local/tmp/nexus_grab.pid) 2>/dev/null; sleep 0.08; fi; " +
                        "if [ -f \"$binPath\" ]; then cp -f \"$binPath\" /data/local/tmp/nexus_grab 2>/dev/null; chmod 755 /data/local/tmp/nexus_grab 2>/dev/null; fi; " +
                        "if [ -x /data/local/tmp/nexus_grab ]; then exec /data/local/tmp/nexus_grab; " +
                        "elif [ -x \"$binPath\" ]; then exec \"$binPath\"; " +
                        "else exec getevent -l; fi\n"
                    out.write(cmd.toByteArray())
                    out.flush()
                    reader = BufferedReader(InputStreamReader(stream.openInputStream()))
                }
                onStatus("Nexus Input Active")
                var accX = 0
                var accY = 0
                var usedDaemon = (daemonInputSock != null)
                while (readingKeys) {
                    val line = reader!!.readLine()
                    if (line == null) {
                        if (usedDaemon && isConnected && readingKeys) {
                            usedDaemon = false
                            runCatching { daemonInputSock?.close() }; daemonInputSock = null
                            val fbStream = openStream("shell:")
                            keyStream = fbStream
                            val fbOut = fbStream.openOutputStream()
                            fbOut.write("exec getevent -l\n".toByteArray())
                            fbOut.flush()
                            reader = BufferedReader(InputStreamReader(fbStream.openInputStream()))
                            continue
                        }
                        break
                    }
                    val p = line.trim().split(Regex("\\s+"))
                    if (p.size < 2) continue
                    when (p[0]) {
                        "K" -> if (p.size >= 3) onKey(linuxCodeToKey(p[1].toIntOrNull() ?: 0), p[2] == "1")
                        "R" -> if (p.size >= 3) onMouseMove(p[1].toIntOrNull() ?: 0, p[2].toIntOrNull() ?: 0)
                        "W" -> onMouseWheel(p[1].toIntOrNull() ?: 0)
                        "S" -> if (p.size >= 3) onStatus("Grab ${p[2]}/${p[1]}")
                        else -> {
                            // Fallback parser for getevent -l
                            if (p.size >= 4) {
                                when (p[1]) {
                                    "EV_KEY" -> {
                                        val isDown = p[3] == "DOWN"
                                        val isUp = p[3] == "UP"
                                        if (isDown || isUp) {
                                            val k = when (p[2]) {
                                                "BTN_LEFT" -> "Mouse-L"
                                                "BTN_RIGHT" -> "Mouse-R"
                                                "BTN_MIDDLE" -> "Mouse-M"
                                                else -> p[2].removePrefix("KEY_")
                                            }
                                            onKey(k, isDown)
                                        }
                                    }
                                    "EV_REL" -> {
                                        val v = p[3].toLongOrNull(16)?.toInt() ?: 0
                                        when (p[2]) {
                                            "REL_X" -> accX += v
                                            "REL_Y" -> accY += v
                                            "REL_WHEEL" -> if (v != 0) onMouseWheel(v)
                                        }
                                    }
                                    "EV_SYN" -> {
                                        if (accX != 0 || accY != 0) {
                                            onMouseMove(accX, accY)
                                            accX = 0; accY = 0
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }.onFailure { if (readingKeys) { readingKeys = false } }
        }
    }

    fun stopKeyListener(killRemote: Boolean = true) {
        readingKeys = false
        runCatching { daemonInputSock?.close() }; daemonInputSock = null
        runCatching { keyStream?.close() }
        keyStream = null
        if (killRemote && isConnected) {
            Executors.newSingleThreadExecutor().execute {
                runCatching { openStream("shell:if [ -f /data/local/tmp/nexus_grab.pid ]; then kill \$(cat /data/local/tmp/nexus_grab.pid) 2>/dev/null; fi").close() }
            }
        }
    }

    companion object {
        @Volatile private var INSTANCE: NexusAdbManager? = null
        fun getInstance(ctx: Context): NexusAdbManager =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: NexusAdbManager(ctx.applicationContext).also { INSTANCE = it }
            }
    }
}
