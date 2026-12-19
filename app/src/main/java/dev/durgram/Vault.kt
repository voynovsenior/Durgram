package dev.durgram

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Wrap the random TDLib key separately from the encrypted database. */
class Vault(private val context: Context) {
    private val alias = "durgram-v1"
    private val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun key(): SecretKey {
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    private fun file(name: String) = AtomicFile(File(context.noBackupFilesDir, name))

    fun read(name: String): ByteArray? {
        val bytes = try { file(name).readFully() } catch (_: java.io.FileNotFoundException) { return null }
        require(bytes.size >= 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0,12)))
        cipher.updateAAD(name.toByteArray())
        return cipher.doFinal(bytes, 12, bytes.size - 12)
    }

    fun write(name: String, data: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.updateAAD(name.toByteArray())
        val encoded = cipher.iv + cipher.doFinal(data)
        val dest = file(name)
        val out = dest.startWrite()
        try {
            out.write(encoded)
            dest.finishWrite(out)
        } catch (e: Exception) { dest.failWrite(out); throw e }
    }

    fun databaseKey() = read("session.key") ?: ByteArray(32).also {
        check(File(context.noBackupFilesDir,"telegram").listFiles().isNullOrEmpty()) { "Missing database key" }
        SecureRandom().nextBytes(it)
        write("session.key", it)
    }
}
