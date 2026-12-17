package org.chessora.app.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.first

private val Context.savedLoginDataStore by preferencesDataStore(name = "chessora_saved_login")

/**
 * "Ricorda le credenziali su questo telefono" delle schermate di accesso con password
 * (email + password, ID FIDE + password). La password è cifrata con una chiave AES del
 * Keystore Android, che non lascia mai il telefono: nel DataStore c'è solo il testo cifrato.
 * Store separato da [AuthPreferences], così le credenziali restano anche dopo il logout
 * (che azzera la sessione) e si tolgono solo togliendo la spunta.
 */
class SavedCredentials(context: Context) {
    data class Credentials(val user: String, val password: String)

    private val store = context.applicationContext.savedLoginDataStore

    /** [kind]: "email" o "fide" - una coppia di credenziali per ciascun tipo di accesso. */
    suspend fun load(kind: String): Credentials? {
        val prefs = store.data.first()
        val user = prefs[userKey(kind)] ?: return null
        val password = prefs[passwordKey(kind)]?.let(::decrypt) ?: return null
        return Credentials(user, password)
    }

    suspend fun save(kind: String, user: String, password: String) {
        val encrypted = runCatching { encrypt(password) }.getOrNull() ?: return
        store.edit {
            it[userKey(kind)] = user
            it[passwordKey(kind)] = encrypted
        }
    }

    suspend fun clear(kind: String) {
        store.edit {
            it.remove(userKey(kind))
            it.remove(passwordKey(kind))
        }
    }

    private fun userKey(kind: String) = stringPreferencesKey("${kind}_user")
    private fun passwordKey(kind: String) = stringPreferencesKey("${kind}_password")

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    /** Null se il dato non si decifra più (es. chiave rigenerata dopo un ripristino del telefono). */
    private fun decrypt(stored: String): String? = runCatching {
        val (iv, encrypted) = stored.split(":").map { Base64.decode(it, Base64.NO_WRAP) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "chessora_saved_login"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
