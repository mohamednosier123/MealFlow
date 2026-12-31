package com.app.mealflow.core.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import android.util.Base64

private val Context.dataStore by preferencesDataStore(name = "session")

data class Session(val token: String, val roles: Set<String>, val refreshToken: String? = null) {
    val isCompanyAdmin get() = "COMPANY_ADMIN" in roles
    val isVendorManager get() = "VENDOR_MANAGER" in roles
    val isPlatformAdmin get() = "SUPER_ADMIN" in roles
    val isDriver get() = "DRIVER" in roles
    val isFinanceAdmin get() = "FINANCE_ADMIN" in roles
    /** Runs one buffet: their own vendor's sessions, items and prices, and nothing else in Admin. */
    val isBuffetOperator get() = "BUFFET_OPERATOR" in roles
    /** Runs Office Services for the company: its requests, stock and tab. */
    val isOfficeProvider get() = "OFFICE_PROVIDER" in roles
    val isStaff get() = isCompanyAdmin || isVendorManager
    /** Anyone whose job has a management side: the admin tab and the "my work" door both follow this one flag. */
    val canManage get() = isStaff || isPlatformAdmin || isFinanceAdmin || isBuffetOperator || isServiceCoordinator

    /** The person who answers for office services. He gets the management tab, so it must have his work in it. */
    val isServiceCoordinator get() = "SERVICE_COORDINATOR" in roles
}

/** Access and refresh credentials are encrypted with an AES-256 key protected by Android Keystore. */
class SessionStore(private val context: Context) {
    private val tokenKey = stringPreferencesKey("access_token")
    private val rolesKey = stringPreferencesKey("roles")
    private val refreshKey = stringPreferencesKey("refresh_token")
    private val serverKey = stringPreferencesKey("server_url")
    private val lastUserKey = stringPreferencesKey("last_user_id")
    private val alias = "mealflow.session.aes.v1"

    val session: Flow<Session?> = context.dataStore.data.map { prefs ->
        val stored = prefs[tokenKey] ?: return@map null
        val token = runCatching { decryptIfNeeded(stored) }.getOrNull() ?: return@map null
        val refresh = prefs[refreshKey]?.let { runCatching { decryptIfNeeded(it) }.getOrNull() }
        Session(token, prefs[rolesKey].orEmpty().split(",").filter { it.isNotBlank() }.toSet(), refresh)
    }

    private val _expired = kotlinx.coroutines.flow.MutableStateFlow(false)

    /** True when the last session ended because the server refused it, so the login screen can say why. */
    val expired: kotlinx.coroutines.flow.StateFlow<Boolean> = _expired

    /** Kept after sign-out so the next sign-in can tell whether it is the same person. */
    suspend fun lastUserId(): String? = context.dataStore.data.first()[lastUserKey]

    suspend fun setLastUserId(id: String) { context.dataStore.edit { it[lastUserKey] = id } }

    val serverUrl: Flow<String?> = context.dataStore.data.map { it[serverKey] }

    suspend fun setServerUrl(url: String?) {
        context.dataStore.edit { if (url.isNullOrBlank()) it.remove(serverKey) else it[serverKey] = url }
        // photos are shown from the server the person signed in to, so the image loader follows the same address
        com.app.mealflow.core.ui.ImageBase.base = url.orEmpty()
    }

    suspend fun save(token: String, roles: List<String>, refreshToken: String? = null) {
        _expired.value = false
        context.dataStore.edit {
            it[tokenKey] = encrypt(token)
            it[rolesKey] = roles.joinToString(",")
            if (refreshToken != null) it[refreshKey] = encrypt(refreshToken) else it.remove(refreshKey)
        }
    }

    /** The session ran out or the server refused it: clear it and remember why, so the login screen explains itself. */
    suspend fun expire() {
        clear()
        _expired.value = true
    }

    suspend fun clear() { context.dataStore.edit { it.remove(tokenKey); it.remove(rolesKey); it.remove(refreshKey) } }

    private fun decryptIfNeeded(value: String): String = if (value.startsWith("enc:")) decrypt(value.removePrefix("enc:")) else value

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size)
            .putInt(cipher.iv.size).put(cipher.iv).put(encrypted).array()
        return "enc:" + Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val packed = ByteBuffer.wrap(Base64.decode(encoded, Base64.NO_WRAP))
        val ivLength = packed.int
        require(ivLength in 12..16 && packed.remaining() > ivLength) { "Invalid encrypted session value" }
        val iv = ByteArray(ivLength)
        packed.get(iv)
        val encrypted = ByteArray(packed.remaining())
        packed.get(encrypted)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}
