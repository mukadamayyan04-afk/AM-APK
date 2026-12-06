package ai.openraphael.security

import ai.openraphael.ai.ProviderCredentialStore
import android.content.Context
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts provider credentials using a non-exportable Android Keystore AES-GCM key. */
class ProviderKeyStore(context: Context) : ProviderCredentialStore {
    private val prefs = context.getSharedPreferences("raphael_provider_secrets", Context.MODE_PRIVATE)
    private val alias = "openraphael.provider.keys.v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(
            android.security.keystore.KeyGenParameterSpec.Builder(
                alias,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                    android.security.keystore.KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    @Synchronized
    fun put(provider: String, secret: String) {
        require(provider in SUPPORTED && secret.isNotBlank() && secret.length <= 4096)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val value = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(cipher.doFinal(secret.toByteArray()), Base64.NO_WRAP)
        check(prefs.edit().putString(provider, value).commit())
    }

    @Synchronized
    override fun get(provider: String): String? {
        require(provider in SUPPORTED)
        val value = prefs.getString(provider, null) ?: return null
        return runCatching {
            val parts = value.split(":", limit = 2)
            require(parts.size == 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
            )
            cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)).toString(Charsets.UTF_8)
        }.getOrNull()
    }

    fun has(provider: String): Boolean = !get(provider).isNullOrBlank()

    fun remove(provider: String) {
        require(provider in SUPPORTED)
        prefs.edit().remove(provider).apply()
    }

    private companion object {
        val SUPPORTED = setOf("gemini", "openai", "openrouter")
    }
}
