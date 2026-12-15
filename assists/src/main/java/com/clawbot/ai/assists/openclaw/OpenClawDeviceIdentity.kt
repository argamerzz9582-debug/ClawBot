package com.clawbot.ai.assists.openclaw

import android.util.Base64
import com.clawbot.ai.baselib.util.ClawBotLog
import com.tencent.mmkv.MMKV
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * OpenClaw Device Identity Manager (Ed25519)
 *
 * Responsible for:
 * 1. Generates and persists the Ed25519 key pair (stable multiplexing within the same installation)
 * 2. derived from public key to stable device fingerprint (device.id)
 * 3. to Gateway challenge nonce with v3 canonical payload signature
 * 4. provides a raw public key encoded by Base64URL (32 bytes)
 */
object OpenClawDeviceIdentity {
    private const val TAG = "OpenClawDeviceIdentity"

    // Use the new MMKV key to avoid conflicts with old ECDSA keys
    private const val KEY_PRIVATE = "openclaw_ed25519_private_key"
    private const val KEY_FINGERPRINT = "openclaw_ed25519_fingerprint"

    private var cachedPrivateKey: Ed25519PrivateKeyParameters? = null
    private var cachedPublicKey: Ed25519PublicKeyParameters? = null
    private var cachedFingerprint: String? = null

    private val mmkv: MMKV by lazy { MMKV.defaultMMKV() }

    /**
     * Get (or generate) the Ed25519 private key for the first time
     */
    @Synchronized
    private fun getPrivateKey(): Ed25519PrivateKeyParameters {
        cachedPrivateKey?.let { return it }

        val privBytes = mmkv.decodeBytes(KEY_PRIVATE)
        if (privBytes != null && privBytes.size == 32) {
            try {
                val priv = Ed25519PrivateKeyParameters(privBytes, 0)
                cachedPrivateKey = priv
                cachedPublicKey = priv.generatePublicKey()
                ClawBotLog.i(TAG, "loaded existing Ed25519 keypair")
                return priv
            } catch (e: Exception) {
                ClawBotLog.e(TAG, "failed to load Ed25519 key, regenerating: ${e.message}")
            }
        }

        return generateAndPersistKeyPair()
    }

    /**
     * Get the Ed25519 public key
     */
    @Synchronized
    private fun getPublicKey(): Ed25519PublicKeyParameters {
        cachedPublicKey?.let { return it }
        getPrivateKey()
        return cachedPublicKey!!
    }

    /**
     * Get the device fingerprint: SHA-256(raw public key bytes) → hex
     */
    @Synchronized
    fun getFingerprint(): String {
        cachedFingerprint?.let { return it }

        val stored = mmkv.decodeString(KEY_FINGERPRINT)
        if (!stored.isNullOrBlank()) {
            cachedFingerprint = stored
            return stored
        }

        val pubBytes = getPublicKey().encoded // 32 bytes
        val fp = deriveFingerprint(pubBytes)
        mmkv.encode(KEY_FINGERPRINT, fp)
        cachedFingerprint = fp
        return fp
    }

    /**
     * Get the base64URL encoded public key (raw 32 bytes)
     */
    fun getPublicKeyBase64Url(): String {
        val pubBytes = getPublicKey().encoded // 32 bytes
        ClawBotLog.d(TAG, "publicKey raw Ed25519: ${pubBytes.size} bytes")
        return Base64.encodeToString(
            pubBytes,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
    }

    /**
     * Signed by Ed25519 for challenge nonce
     *
     * The signature payload is in v3 canonical format (pipe-port holder separation):
     * "v3|<deviceId>|<client.id>|<client.mode>|<role>|<scopesCsv>|<signedAt>|<token>|<nonce>|<platform>|<deviceFamily>"
     *
     * @param nonce received from connect.challenge nonce
     * @param signedAt Signature timestamp (ms)
     * @param deviceId device fingerprint (device.id)
     * @param clientId connect.params.client.id
     * @param clientMode connect.params.client.mode
     * @param role connect.params.role
     * @param scopes connect.params.scopes (will be sorted)
     * @param token Currently used auth token(deviceToken or gateway token), no-no-no-empty string
     * @param platform client.platform, such as "android"
     * @param deviceFamily Device type, such as "mobile"
     * @return Base64URL Encoded signature (raw 64 bytes)
     */
    fun signChallenge(
        nonce: String,
        signedAt: Long,
        deviceId: String,
        clientId: String,
        clientMode: String,
        role: String,
        scopes: List<String>,
        token: String,
        platform: String,
        deviceFamily: String,
    ): String {
        val priv = getPrivateKey()

        // Build v3 canonical payload — fixed order, piping character | separation
        val scopesCsv = scopes.sorted().joinToString(",")
        val payload = listOf(
            "v3",
            deviceId,
            clientId,
            clientMode,
            role,
            scopesCsv,
            signedAt.toString(),
            token,
            nonce,
            platform.trim().lowercase(),
            deviceFamily.trim().lowercase(),
        ).joinToString("|")

        val payloadBytes = payload.toByteArray(Charsets.UTF_8)

        ClawBotLog.d(TAG, "sign payload size=${payloadBytes.size}b")

        // Ed25519 Signature (output fixed 64 bytes, no DER package)
        val signer = Ed25519Signer()
        signer.init(true, priv)
        signer.update(payloadBytes, 0, payloadBytes.size)
        val signatureBytes = signer.generateSignature() // 64 bytes

        ClawBotLog.d(TAG, "Ed25519 signature: ${signatureBytes.size} bytes")

        return Base64.encodeToString(
            signatureBytes,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
    }

    /**
     * Generate and persist in the new Ed25519 key pair
     */
    private fun generateAndPersistKeyPair(): Ed25519PrivateKeyParameters {
        val kpg = Ed25519KeyPairGenerator()
        kpg.init(Ed25519KeyGenerationParameters(SecureRandom()))
        val pair = kpg.generateKeyPair()

        val priv = pair.private as Ed25519PrivateKeyParameters
        val pub = pair.public as Ed25519PublicKeyParameters

        val privBytes = priv.encoded // 32 bytes
        val pubBytes = pub.encoded // 32 bytes

        mmkv.encode(KEY_PRIVATE, privBytes)
        val fp = deriveFingerprint(pubBytes)
        mmkv.encode(KEY_FINGERPRINT, fp)

        cachedPrivateKey = priv
        cachedPublicKey = pub
        cachedFingerprint = fp

        ClawBotLog.i(TAG, "generated new Ed25519 keypair fingerprint=$fp pubKeySize=${pubBytes.size}")
        return priv
    }

    /**
     * Fingerprints derived from public key byte: SHA-256(publicKey) → hex
     */
    private fun deriveFingerprint(publicKeyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(publicKeyBytes)
        return hash.joinToString("") { "%02x".format(it) }
    }
}
