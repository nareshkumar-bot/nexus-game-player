package com.nexus.gameplayer.adb

import android.content.Context
import android.os.Build
import android.sun.security.x509.*
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import java.io.BufferedReader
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
        if (!isConnected) connect("127.0.0.1", port)
        if (isConnected) { shellStream = openStream("shell:"); true } else false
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

    fun startInputListener(
        onKey: (key: String, isDown: Boolean) -> Unit,
        onMouseMove: (dx: Int, dy: Int) -> Unit,
        onMouseWheel: (delta: Int) -> Unit
    ) {
        stopKeyListener()
        if (!isConnected) return
        readingKeys = true
        Executors.newSingleThreadExecutor().execute {
            runCatching {
                val stream = openStream("shell:getevent -l")
                keyStream = stream
                val reader = BufferedReader(InputStreamReader(stream.openInputStream()))
                var accX = 0; var accY = 0
                var lastMoveMs = 0L
                while (readingKeys) {
                    val line = reader.readLine() ?: break
                    if (line.contains("EV_KEY")) {
                        val isDown = line.contains("DOWN") || line.endsWith("00000001")
                        val isUp = line.contains("UP") || line.endsWith("00000000")
                        if (!isDown && !isUp) continue
                        val token = line.trim().split(Regex("\\s+")).firstOrNull {
                            it.startsWith("KEY_") || it.startsWith("BTN_")
                        } ?: continue
                        val mapped = when (token) {
                            "BTN_LEFT" -> "Mouse-L"
                            "BTN_RIGHT" -> "Mouse-R"
                            "BTN_MIDDLE" -> "Mouse-M"
                            "KEY_RIGHTCTRL" -> "CTRL_RIGHT"
                            "KEY_LEFTCTRL" -> "CTRL_LEFT"
                            "KEY_RIGHTALT" -> "ALT_RIGHT"
                            "KEY_LEFTALT" -> "ALT_LEFT"
                            "KEY_LEFTSHIFT" -> "SHIFT_LEFT"
                            "KEY_RIGHTSHIFT" -> "SHIFT_RIGHT"
                            "KEY_ESC" -> "ESCAPE"
                            "KEY_UP" -> "DPAD_UP"
                            "KEY_DOWN" -> "DPAD_DOWN"
                            "KEY_LEFT" -> "DPAD_LEFT"
                            "KEY_RIGHT" -> "DPAD_RIGHT"
                            else -> token.removePrefix("KEY_")
                        }
                        onKey(mapped, isDown)
                    } else if (line.contains("EV_REL")) {
                        val tokens = line.trim().split(Regex("\\s+"))
                        val hex = tokens.lastOrNull() ?: continue
                        val delta = runCatching { java.lang.Long.parseLong(hex, 16).toInt() }.getOrDefault(0)
                        when {
                            line.contains("REL_X") -> accX += delta
                            line.contains("REL_Y") -> accY += delta
                            line.contains("REL_WHEEL") && delta != 0 -> onMouseWheel(delta)
                        }
                        val now = System.currentTimeMillis()
                        if ((accX != 0 || accY != 0) && now - lastMoveMs >= 25L) {
                            onMouseMove(accX, accY)
                            accX = 0; accY = 0; lastMoveMs = now
                        }
                    }
                }
            }
        }
    }

    fun stopKeyListener() {
        readingKeys = false
        runCatching { keyStream?.close() }
        keyStream = null
    }

    companion object {
        @Volatile private var INSTANCE: NexusAdbManager? = null
        fun getInstance(ctx: Context): NexusAdbManager =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: NexusAdbManager(ctx.applicationContext).also { INSTANCE = it }
            }
    }
}
