package com.privateaddressbook.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.Room
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val ALIAS = "pab_db_key"

private fun masterKey(): SecretKey {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
    return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
        init(KeyGenParameterSpec.Builder(ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        generateKey()
    }
}

private fun passphrase(context: Context): ByteArray {
    val prefs = context.getSharedPreferences("key", Context.MODE_PRIVATE)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    prefs.getString("wrapped", null)?.let {
        val (iv, data) = it.split(":").map { s -> Base64.decode(s, Base64.NO_WRAP) }
        cipher.init(Cipher.DECRYPT_MODE, masterKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(data)
    }
    val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
    cipher.init(Cipher.ENCRYPT_MODE, masterKey())
    val wrapped = listOf(cipher.iv, cipher.doFinal(fresh))
        .joinToString(":") { Base64.encodeToString(it, Base64.NO_WRAP) }
    check(prefs.edit().putString("wrapped", wrapped).commit()) { "Could not save key" }
    return fresh
}

fun openDatabase(context: Context): AppDatabase {
    System.loadLibrary("sqlcipher")
    return Room.databaseBuilder(context, AppDatabase::class.java, "contacts.db")
        .openHelperFactory(SupportOpenHelperFactory(passphrase(context)))
        .build()
}
