package com.flowtype.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class Settings(context: Context): GoogleSignInStore {
    private val prefs = context.getSharedPreferences("flowtype", Context.MODE_PRIVATE)
    var liveMode:Boolean
        get()=prefs.getBoolean("live_transcription",true)
        set(value){prefs.edit().putBoolean("live_transcription",value).apply()}
    var endpoint: String
        get() = prefs.getString("endpoint", "https://your-server.example")!!
        set(value) { require(validEndpoint(value)) { "Use HTTPS (debug builds also allow loopback HTTP)." }; prefs.edit().putString("endpoint", value.trimEnd('/')).apply() }
    var cloudMode: Boolean
        get() = prefs.getBoolean("supabase_mode", true)
        set(value) { synchronized(sessionLock) { if (cloudMode != value) prefs.edit().remove("google_pending").putInt("cloud_epoch", cloudEpoch+1).apply(); prefs.edit().putBoolean("supabase_mode", value).apply() } }
    var cloudEmail: String
        get() = prefs.getString("cloud_email", "") ?: ""
        set(value) { prefs.edit().putString("cloud_email", value).apply() }
    override val cloudAccess: String get() = if (prefs.getString("cloud_project", "") == SupabaseConfig.url) readSecret("cloud_access") else ""
    override val cloudRefresh: String get() = if (prefs.getString("cloud_project", "") == SupabaseConfig.url) readSecret("cloud_refresh") else ""
    override val cloudEpoch: Int get() = prefs.getInt("cloud_epoch", 0)
    override fun clearCloudSession() { synchronized(sessionLock) { prefs.edit().remove("cloud_access").remove("cloud_refresh").remove("google_pending").putInt("cloud_epoch", cloudEpoch+1).apply() } }
    override fun saveCloudSession(access: String, refresh: String, epoch: Int) { synchronized(sessionLock) {
        check(cloudEpoch == epoch) { "Cloud account changed. Sign in again." }
        writeSecret("cloud_access", access); writeSecret("cloud_refresh", refresh); prefs.edit().putString("cloud_project", SupabaseConfig.url).apply()
    } }
    var googleSignInNotice: String
        get() = prefs.getString("google_notice", "") ?: ""
        set(value) { prefs.edit().putString("google_notice", value).apply() }
    override fun pendingGoogleSignIn(): PendingGoogleSignIn? = try {
        val json = org.json.JSONObject(readSecret("google_pending"))
        PendingGoogleSignIn(json.getString("verifier"), json.getString("state"), json.getLong("created"), json.getInt("epoch"), json.getString("project"))
    } catch (_: Exception) { null }
    override fun saveGoogleSignIn(flow: PendingGoogleSignIn) { synchronized(sessionLock) {
        check(flow.epoch == cloudEpoch) { "Cloud account changed. Start Google sign-in again." }
        val json = org.json.JSONObject().put("verifier", flow.verifier).put("state", flow.state).put("created", flow.created).put("epoch", flow.epoch).put("project", flow.project)
        writeSecret("google_pending", json.toString())
    } }
    override fun clearGoogleSignIn() { prefs.edit().remove("google_pending").apply() }
    var directMode: Boolean
        get() = prefs.getBoolean("direct_mode", true)
        set(value) { prefs.edit().putBoolean("direct_mode", value).apply() }
    var apiKey: String
        get() = readSecret("openai_key")
        set(value) { writeSecret("openai_key", value) }
    val credentialReady: Boolean get() = if (cloudMode) cloudRefresh.isNotBlank() else if (directMode) apiKey.isNotBlank() else token.isNotBlank()
    var consent: Boolean
        get() = prefs.getBoolean(if (cloudMode) "supabase_consent_v1" else if (directMode) "direct_consent_v1" else "cloud_consent_v1", false)
        set(value) { prefs.edit().putBoolean(if (cloudMode) "supabase_consent_v1" else if (directMode) "direct_consent_v1" else "cloud_consent_v1", value).apply() }
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("flowtype-session", null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("flowtype-session", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    var token: String
        get() = try {
            val encoded = prefs.getString("token", null)
            if (encoded == null) "" else {
                val bytes = Base64.decode(encoded, Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
                String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
            }
        } catch (_: Exception) { "" }
        set(value) {
            require(value.length <= 8192)
            if (value.isEmpty()) { prefs.edit().remove("token").apply(); return }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
            prefs.edit().putString("token", Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray()), Base64.NO_WRAP)).apply()
        }
    private fun readSecret(name: String): String = try {
        val encoded = prefs.getString(name, null)
        if (encoded == null || encoded.length > 24000) "" else {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            cipher.updateAAD(name.toByteArray(Charsets.UTF_8))
            String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
        }
    } catch (_: Exception) { "" }
    private fun writeSecret(name: String, value: String) {
        require(value.length <= 8192) { "API key is too long." }
        if (value.isBlank()) { prefs.edit().remove(name).apply(); return }
        require(value.none { it.isWhitespace() }) { "Remove spaces or line breaks from the API key." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        cipher.updateAAD(name.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(name, Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)).apply()
    }
    companion object {
        private val sessionLock = Any()
        fun validEndpoint(value: String): Boolean = try {
            val uri = URI(value)
            uri.host != null && uri.userInfo == null && uri.rawQuery == null && uri.rawFragment == null && (uri.path.isNullOrEmpty() || uri.path == "/") &&
                (uri.scheme == "https" || (BuildConfig.DEBUG && uri.scheme == "http" && uri.host in setOf("10.0.2.2", "localhost", "127.0.0.1")))
        } catch (_: Exception) { false }
    }
}
