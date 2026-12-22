package id.uqi.ytmmobile.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class AuthState {
    UNDECIDED,
    GUEST,
    SIGNED_IN,
}

object SessionStore {
    private const val PREFS = "ytm_session"
    private const val KEY_ALIAS = "ytm_mobile_cookie_key"
    private const val KEY_MODE = "auth_mode"
    private const val KEY_COOKIE_ENC = "cookie_enc"
    private const val KEY_COOKIE_IV = "cookie_iv"
    private const val KEY_ACCT_NAME = "acct_name"
    private const val KEY_ACCT_PHOTO = "acct_photo"
    private const val ORIGIN = "https://music.youtube.com"

    private val _authState = MutableStateFlow(AuthState.UNDECIDED)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _accountName = MutableStateFlow<String?>(null)
    val accountName: StateFlow<String?> = _accountName.asStateFlow()

    private val _accountPhotoUrl = MutableStateFlow<String?>(null)
    val accountPhotoUrl: StateFlow<String?> = _accountPhotoUrl.asStateFlow()

    @Volatile
    private var cachedCookie: String? = null

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val mode = prefs.getString(KEY_MODE, null)
        if (mode == "signed_in") {
            val dec = decryptCookie(
                prefs.getString(KEY_COOKIE_ENC, null),
                prefs.getString(KEY_COOKIE_IV, null),
            )
            if (!dec.isNullOrBlank() && extractSapisid(dec) != null) {
                cachedCookie = dec
                _accountName.value = prefs.getString(KEY_ACCT_NAME, null)
                _accountPhotoUrl.value = prefs.getString(KEY_ACCT_PHOTO, null)
                _authState.value = AuthState.SIGNED_IN
                return
            }
        }
        _authState.value = if (mode == "guest") AuthState.GUEST else AuthState.UNDECIDED
    }

    fun continueAsGuest(context: Context) {
        cachedCookie = null
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, "guest")
            .remove(KEY_COOKIE_ENC)
            .remove(KEY_COOKIE_IV)
            .remove(KEY_ACCT_NAME)
            .remove(KEY_ACCT_PHOTO)
            .apply()
        _authState.value = AuthState.GUEST
    }

    /** Returns true if cookie contains SAPISID/__Secure-3PAPISID and was saved encrypted. */
    fun saveSignedInCookie(context: Context, cookie: String): Boolean {
        if (extractSapisid(cookie) == null) return false
        val enc = encryptCookie(cookie) ?: return false
        cachedCookie = cookie
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, "signed_in")
            .putString(KEY_COOKIE_ENC, enc.first)
            .putString(KEY_COOKIE_IV, enc.second)
            .apply()
        _authState.value = AuthState.SIGNED_IN
        return true
    }

    fun saveAccountProfile(context: Context, name: String?, photoUrl: String?) {
        _accountName.value = name
        _accountPhotoUrl.value = photoUrl
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCT_NAME, name)
            .putString(KEY_ACCT_PHOTO, photoUrl)
            .apply()
    }

    fun signOut(context: Context) {
        cachedCookie = null
        _accountName.value = null
        _accountPhotoUrl.value = null
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_MODE)
            .remove(KEY_COOKIE_ENC)
            .remove(KEY_COOKIE_IV)
            .remove(KEY_ACCT_NAME)
            .remove(KEY_ACCT_PHOTO)
            .apply()
        runCatching {
            android.webkit.CookieManager.getInstance().removeAllCookies(null)
            android.webkit.CookieManager.getInstance().flush()
        }
        _authState.value = AuthState.UNDECIDED
    }

    fun hasAuthCookie(): Boolean = !cachedCookie.isNullOrBlank() && extractSapisid(cachedCookie!!) != null

    /** Generates `Cookie`, `Authorization: SAPISIDHASH ...`, `X-Origin`, and `X-Goog-AuthUser` headers. */
    fun authHeaders(): List<Pair<String, String>> {
        val cookie = cachedCookie ?: return emptyList()
        val sapisid = extractSapisid(cookie) ?: return emptyList()
        val ts = System.currentTimeMillis() / 1000L
        val raw = "$ts $sapisid $ORIGIN"
        val sha1 = MessageDigest.getInstance("SHA-1")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return listOf(
            "Cookie" to cookie,
            "Authorization" to "SAPISIDHASH ${ts}_${sha1}",
            "X-Origin" to ORIGIN,
            "X-Goog-AuthUser" to "0",
        )
    }

    private fun extractSapisid(cookie: String): String? {
        val pairs = cookie.split(";").map { it.trim() }
        for (name in listOf("__Secure-3PAPISID", "SAPISID")) {
            val found = pairs.firstOrNull { it.startsWith("$name=") }
                ?.substringAfter("=")
                ?.trim()
            if (!found.isNullOrEmpty()) return found
        }
        return null
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun encryptCookie(plain: String): Pair<String, String>? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        Base64.encodeToString(ct, Base64.NO_WRAP) to Base64.encodeToString(iv, Base64.NO_WRAP)
    }.getOrNull()

    private fun decryptCookie(ctB64: String?, ivB64: String?): String? {
        if (ctB64.isNullOrBlank() || ivB64.isNullOrBlank()) return null
        return runCatching {
            val ct = Base64.decode(ctB64, Base64.NO_WRAP)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrNull()
    }
}
