package com.vault.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import com.google.crypto.tink.Aead
import com.vault.core.common.*
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Keys are never exported. Prefix injection isolates instrumented test namespaces. */
class KeyManager(private val prefix: String = "vault.v1") {
    private val store
        get() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun alias(role: String) = "$prefix.$role"

    fun initialize(allowCreate: Boolean): KeyInitialization {
        var created = false
        for (role in listOf("documents", "metadata", "fingerprints")) {
            if (!store.containsAlias(alias(role))) {
                if (!allowCreate) throw VaultFailure(FailureCode.MissingKey)
                created = true
                try {
                    if (role == "fingerprints")
                        KeyGenerator.getInstance(
                                KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                                "AndroidKeyStore",
                            )
                            .apply {
                                init(
                                    KeyGenParameterSpec.Builder(
                                            alias(role),
                                            KeyProperties.PURPOSE_SIGN or
                                                KeyProperties.PURPOSE_VERIFY,
                                        )
                                        .setDigests(KeyProperties.DIGEST_SHA256)
                                        .setUserAuthenticationRequired(false)
                                        .build()
                                )
                            }
                            .generateKey()
                    else
                        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                            .apply {
                                init(
                                    KeyGenParameterSpec.Builder(
                                            alias(role),
                                            KeyProperties.PURPOSE_ENCRYPT or
                                                KeyProperties.PURPOSE_DECRYPT,
                                        )
                                        .setKeySize(256)
                                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                                        .setEncryptionPaddings(
                                            KeyProperties.ENCRYPTION_PADDING_NONE
                                        )
                                        .setRandomizedEncryptionRequired(true)
                                        .setUserAuthenticationRequired(false)
                                        .build()
                                )
                            }
                            .generateKey()
                } catch (_: GeneralSecurityException) {
                    throw VaultFailure(FailureCode.UnsupportedCrypto)
                }
            }
            key(role)
        }
        return if (created) KeyInitialization.Created else KeyInitialization.Existing
    }

    private fun key(role: String): SecretKey {
        if (!store.containsAlias(alias(role))) throw VaultFailure(FailureCode.MissingKey)
        return try {
            store.getKey(alias(role), null) as? SecretKey
                ?: throw VaultFailure(FailureCode.InvalidKey)
        } catch (_: GeneralSecurityException) {
            throw VaultFailure(FailureCode.KeyUnavailable)
        }
    }

    fun aead(role: String): Aead =
        object : Aead {
            override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
                try {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.ENCRYPT_MODE, key(role)) // Provider-generated randomized IV.
                    check(cipher.iv.size == 12)
                    cipher.updateAAD(associatedData)
                    return byteArrayOf(1) + cipher.iv + cipher.doFinal(plaintext)
                } catch (e: VaultFailure) {
                    throw e
                } catch (_: KeyPermanentlyInvalidatedException) {
                    throw VaultFailure(FailureCode.KeyInvalidated)
                } catch (_: UserNotAuthenticatedException) {
                    throw VaultFailure(FailureCode.KeyUnavailable)
                } catch (_: GeneralSecurityException) {
                    throw VaultFailure(FailureCode.KeyUnavailable)
                }
            }

            override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray {
                if (ciphertext.size !in 29..65536 || ciphertext[0] != 1.toByte())
                    throw VaultFailure(FailureCode.InvalidFormat)
                try {
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(
                        Cipher.DECRYPT_MODE,
                        key(role),
                        GCMParameterSpec(128, ciphertext.copyOfRange(1, 13)),
                    )
                    cipher.updateAAD(associatedData)
                    return cipher.doFinal(ciphertext, 13, ciphertext.size - 13)
                } catch (e: VaultFailure) {
                    throw e
                } catch (_: KeyPermanentlyInvalidatedException) {
                    throw VaultFailure(FailureCode.KeyInvalidated)
                } catch (_: UserNotAuthenticatedException) {
                    throw VaultFailure(FailureCode.KeyUnavailable)
                } catch (_: AEADBadTagException) {
                    throw VaultFailure(FailureCode.Integrity)
                } catch (_: GeneralSecurityException) {
                    throw VaultFailure(FailureCode.KeyUnavailable)
                }
            }
        }

    fun fingerprint(digest: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(key("fingerprints"))
            doFinal(digest)
        }
}

enum class KeyInitialization {
    Created,
    Existing,
}
