package com.sniperbot.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** API key: Android Keystore-এর AES-GCM key দিয়ে এনক্রিপ্ট করে রাখা হয়। */
class SecretStore(context: Context) {
    private val prefs = context.getSharedPreferences("secrets", Context.MODE_PRIVATE)

    fun save(service: ApiService, value: String): Boolean = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(service.name.toByteArray())
        val encrypted = cipher.doFinal(value.toByteArray())
        val stored = encode(cipher.iv) + ":" + encode(encrypted)
        prefs.edit().putString(service.name, stored).commit()
    }.getOrDefault(false)

    fun has(service: ApiService): Boolean = prefs.contains(service.name)

    /** নেই বা decrypt করা না গেলে null। */
    fun read(service: ApiService): String? = runCatching {
        val (iv, data) = prefs.getString(service.name, null)!!.split(":")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, decode(iv)))
        cipher.updateAAD(service.name.toByteArray())
        String(cipher.doFinal(decode(data)))
    }.getOrNull()

    fun delete(service: ApiService) {
        prefs.edit().remove(service.name).apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "api_keys_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
