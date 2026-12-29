package com.surf.surfhubds.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cifra (AES-GCM) os dados do cliente gravados em SharedPreferences/DataStore.
 *
 * A chave de dados é aleatória e fica em disco embrulhada por uma chave do Android Keystore.
 * Ela é aberta uma vez por processo: o Keystore custa alguns milissegundos por operação, e a
 * Home lê estes valores na main thread.
 *
 * Um valor antigo, em texto aberto, é lido normalmente e regravado cifrado.
 */
class SurfSecureStorage internal constructor(private val loadKey: () -> SecretKey?) {

    @Volatile
    private var cachedKey: SecretKey? = null

    /** Valores que não puderam ser cifrados: valem até o processo morrer, nunca vão abertos ao disco. */
    private val unsaved = ConcurrentHashMap<Pair<SharedPreferences, String>, String>()

    private fun key(): SecretKey? = cachedKey ?: synchronized(this) {
        cachedKey ?: loadKey()?.also { cachedKey = it }
    }

    fun isEncrypted(stored: String): Boolean = stored.startsWith(HEADER)

    /**
     * Nulo se a chave estiver indisponível; quem chama não deve gravar o valor aberto.
     * [name] é autenticado junto: um valor não pode ser movido para outra chave.
     */
    fun encrypt(name: String, value: String): String? {
        val key = key() ?: return null
        return runCatching {
            val sealed = seal(key, value.toByteArray(), name.toByteArray())
            HEADER + Base64.encodeToString(sealed, Base64.NO_WRAP)
        }.getOrNull()
    }

    /** Nulo se [stored] não foi cifrado com esta chave e este nome. */
    fun decrypt(name: String, stored: String): String? {
        if (!isEncrypted(stored)) return null
        val key = key() ?: return null
        return runCatching {
            val sealed = Base64.decode(stored.substring(HEADER.length), Base64.NO_WRAP)
            String(open(key, sealed, name.toByteArray()))
        }.getOrNull()
    }

    /** Cifra um valor antigo, conferindo antes de devolver. Nulo = mantenha o original. */
    fun encryptVerified(name: String, value: String): String? =
        encrypt(name, value)?.takeIf { decrypt(name, it) == value }

    // region SharedPreferences

    fun getString(prefs: SharedPreferences, name: String): String? {
        unsaved[prefs to name]?.let { return it }
        val stored = prefs.getString(name, null) ?: return null
        if (isEncrypted(stored)) return decrypt(name, stored)
        encryptVerified(name, stored)?.let { prefs.edit().putString(name, it).apply() }
        return stored
    }

    fun putString(prefs: SharedPreferences, name: String, value: String?) {
        unsaved.remove(prefs to name)
        val sealed = value?.let { encrypt(name, it) }
        if (sealed != null) {
            prefs.edit().putString(name, sealed).apply()
        } else {
            prefs.edit().remove(name).apply()
            if (value != null) unsaved[prefs to name] = value
        }
    }

    // endregion

    companion object {
        private const val TAG = "SurfSecureStorage"
        private const val HEADER = "sse1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val TAG_BITS = 128
        private const val KEYSTORE = "AndroidKeyStore"
        internal const val KEY_ALIAS = "surf_secure_storage"
        internal const val KEY_PREFS = "surf_secure_storage_key"
        internal const val KEY_NAME = "wrapped"

        @Volatile
        private var instance: SurfSecureStorage? = null

        @JvmStatic
        fun get(context: Context): SurfSecureStorage = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        internal fun create(context: Context) = SurfSecureStorage { loadOrCreateKey(context) }

        private fun seal(key: SecretKey, plain: ByteArray, aad: ByteArray): ByteArray {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            cipher.updateAAD(aad)
            return cipher.iv + cipher.doFinal(plain)
        }

        private fun open(key: SecretKey, sealed: ByteArray, aad: ByteArray): ByteArray {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, IV_SIZE))
            cipher.updateAAD(aad)
            return cipher.doFinal(sealed, IV_SIZE, sealed.size - IV_SIZE)
        }

        private fun loadOrCreateKey(context: Context): SecretKey? {
            val prefs = context.getSharedPreferences(KEY_PREFS, Context.MODE_PRIVATE)
            repeat(2) { attempt ->
                try {
                    val wrapped = prefs.getString(KEY_NAME, null) ?: return createKey(prefs)
                    val wrapper = wrappingKey() ?: return createKey(prefs)
                    val raw = open(wrapper, Base64.decode(wrapped, Base64.NO_WRAP), KEY_ALIAS.toByteArray())
                    return SecretKeySpec(raw, KeyProperties.KEY_ALGORITHM_AES)
                } catch (e: Exception) {
                    // Só recria quando a chave antiga está comprovadamente perdida. Numa falha
                    // passageira do Keystore, recriar inutilizaria os dados já gravados.
                    if (e.isKeyLost()) return runCatching { createKey(prefs) }.getOrNull()
                    Log.w(TAG, "Keystore indisponível (tentativa ${attempt + 1}): ${e.javaClass.simpleName}")
                }
            }
            return null
        }

        private fun Exception.isKeyLost(): Boolean =
            generateSequence<Throwable>(this) { it.cause }.take(5).any {
                it is AEADBadTagException || it is KeyPermanentlyInvalidatedException ||
                    it is UnrecoverableKeyException
            }

        private fun wrappingKey(): SecretKey? =
            KeyStore.getInstance(KEYSTORE).apply { load(null) }.getKey(KEY_ALIAS, null) as? SecretKey

        private fun createKey(prefs: SharedPreferences): SecretKey? {
            KeyStore.getInstance(KEYSTORE).apply { load(null) }.deleteEntry(KEY_ALIAS)
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            val wrapper = generator.generateKey()
            val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
            val wrapped = seal(wrapper, raw, KEY_ALIAS.toByteArray())
            // commit: sem a chave em disco, o que for cifrado com ela se perde ao fechar o app.
            val saved = prefs.edit().putString(KEY_NAME, Base64.encodeToString(wrapped, Base64.NO_WRAP)).commit()
            return if (saved) SecretKeySpec(raw, KeyProperties.KEY_ALGORITHM_AES) else null
        }
    }
}
