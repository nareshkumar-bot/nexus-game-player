package com.nexus.gameplayer.adb

import android.content.Context
import android.os.Build
import android.sun.security.x509.*
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import java.io.File
import java.math.BigInteger
import java.security.*
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.*

class NexusAdbManager private constructor(private val appCtx: Context) : AbsAdbConnectionManager() {
    private val keyFile = File(appCtx.filesDir, "nexus_adb.key")
    private val certFile = File(appCtx.filesDir, "nexus_adb.cert")
    private var mPrivateKey: PrivateKey
    private var mCertificate: Certificate
    private var shellStream: AdbStream? = null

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

    fun pairDevice(port: Int, code: String): Boolean {
        return try {
            pair("127.0.0.1", port, code)
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun connectAndOpenShell(port: Int): Boolean {
        return try {
            if (!isConnected) connect("127.0.0.1", port)
            if (isConnected) {
                shellStream = openStream("shell:")
                true
            } else false
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun execShell(cmd: String) {
        try {
            val stream = shellStream ?: return
            stream.openOutputStream().apply {
                write("$cmd\n".toByteArray())
                flush()
            }
        } catch (e: Exception) {
            e.printStackTrace()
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
