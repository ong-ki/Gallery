package com.example.gallery.data.lock

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.gallery.di.AppScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

enum class SecretKind { PIN, PASSWORD }

/** Auto-lock delay after the app goes to the background. */
enum class LockTimeout(val millis: Long, val label: String) {
    IMMEDIATELY(0, "Immediately"),
    SEC_30(30_000, "30 sec"),
    MIN_1(60_000, "1 min"),
    MIN_5(300_000, "5 min"),
}

data class LockConfig(
    val enabled: Boolean = false,
    val kind: SecretKind = SecretKind.PIN,
    val biometric: Boolean = false,
    val timeout: LockTimeout = LockTimeout.IMMEDIATELY,
    val hideInRecents: Boolean = false,
    val failures: Int = 0,
    /** Wall-clock end of the current lockout (0 = none). */
    val lockoutUntil: Long = 0,
)

sealed interface VerifyResult {
    data object Success : VerifyResult
    /** Wrong secret; [remaining] attempts before a lockout (0 when one just started). */
    data class Wrong(val remaining: Int, val lockoutUntil: Long) : VerifyResult
    data class LockedOut(val until: Long) : VerifyResult
}

private val Context.lockStore by preferencesDataStore("app_lock")

/**
 * App lock state and credentials. Only a salted PBKDF2-HMAC-SHA256 hash of the PIN/password is
 * stored (never the secret). 5 wrong attempts trigger lockouts of 30 s, 1 min, 5 min, 15 min, 30 min…
 */
@Singleton
class AppLockRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    @AppScope scope: CoroutineScope,
) {
    private object K {
        val ENABLED = booleanPreferencesKey("enabled")
        val HASH = stringPreferencesKey("hash")
        val SALT = stringPreferencesKey("salt")
        val ITER = intPreferencesKey("iterations")
        val KIND = stringPreferencesKey("kind")
        val BIO = booleanPreferencesKey("biometric")
        val TIMEOUT = stringPreferencesKey("timeout")
        val HIDE = booleanPreferencesKey("hide_recents")
        val FAILS = intPreferencesKey("failures")
        val LOCKOUT = longPreferencesKey("lockout_until")
    }

    private fun Preferences.toConfig() = LockConfig(
        enabled = this[K.ENABLED] == true && this[K.HASH] != null,
        kind = runCatching { SecretKind.valueOf(this[K.KIND] ?: "") }.getOrDefault(SecretKind.PIN),
        biometric = this[K.BIO] == true,
        timeout = runCatching { LockTimeout.valueOf(this[K.TIMEOUT] ?: "") }.getOrDefault(LockTimeout.IMMEDIATELY),
        hideInRecents = this[K.HIDE] == true,
        failures = this[K.FAILS] ?: 0,
        lockoutUntil = this[K.LOCKOUT] ?: 0,
    )

    /** Read synchronously once so the very first frame knows whether to lock. */
    private val initial: LockConfig = runBlocking { context.lockStore.data.first().toConfig() }

    val config: StateFlow<LockConfig> = context.lockStore.data
        .map { it.toConfig() }
        .stateIn(scope, SharingStarted.Eagerly, initial)

    /** True while content must be hidden. Starts locked on every cold start when enabled. */
    private val _locked = MutableStateFlow(initial.enabled)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var backgroundAt: Long? = null

    // ---- Lifecycle ----

    /** Activity stopped (not for rotation): start the timeout clock. */
    fun onBackground() {
        if (config.value.enabled && !_locked.value) backgroundAt = SystemClock.elapsedRealtime()
    }

    /** Activity started: lock if it was in the background for at least the timeout. */
    fun onForeground() {
        val since = backgroundAt ?: return
        backgroundAt = null
        val cfg = config.value
        if (cfg.enabled && SystemClock.elapsedRealtime() - since >= cfg.timeout.millis) _locked.value = true
    }

    fun unlockWithBiometric() {
        _locked.value = false
        backgroundAt = null
    }

    // ---- Credentials ----

    suspend fun verify(secret: String): VerifyResult {
        val prefs = context.lockStore.data.first()
        val now = System.currentTimeMillis()
        val until = prefs[K.LOCKOUT] ?: 0
        if (until > now) return VerifyResult.LockedOut(until)
        val ok = matches(prefs, secret)
        if (ok) {
            context.lockStore.edit { it[K.FAILS] = 0; it[K.LOCKOUT] = 0 }
            _locked.value = false
            backgroundAt = null
            return VerifyResult.Success
        }
        val fails = (prefs[K.FAILS] ?: 0) + 1
        val lockout = if (fails >= MAX_ATTEMPTS) now + lockoutMillis(fails - MAX_ATTEMPTS) else 0L
        context.lockStore.edit { it[K.FAILS] = fails; it[K.LOCKOUT] = lockout }
        return VerifyResult.Wrong((MAX_ATTEMPTS - fails).coerceAtLeast(0), lockout)
    }

    /** Checks the current secret without unlocking or counting toward lockout state changes on success. */
    suspend fun checkCurrent(secret: String): VerifyResult {
        val wasLocked = _locked.value
        val r = verify(secret)
        if (r is VerifyResult.Success) _locked.value = wasLocked
        return r
    }

    suspend fun setSecret(kind: SecretKind, secret: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(secret, salt, ITERATIONS)
        context.lockStore.edit {
            it[K.HASH] = b64(hash)
            it[K.SALT] = b64(salt)
            it[K.ITER] = ITERATIONS
            it[K.KIND] = kind.name
            it[K.ENABLED] = true
            it[K.FAILS] = 0
            it[K.LOCKOUT] = 0
        }
        _locked.value = false
    }

    suspend fun disable() {
        context.lockStore.edit {
            it.remove(K.HASH); it.remove(K.SALT); it.remove(K.ITER)
            it[K.ENABLED] = false
            it[K.BIO] = false
            it[K.FAILS] = 0
            it[K.LOCKOUT] = 0
        }
        _locked.value = false
    }

    suspend fun setBiometric(on: Boolean) = context.lockStore.edit { it[K.BIO] = on }
    suspend fun setTimeout(t: LockTimeout) = context.lockStore.edit { it[K.TIMEOUT] = t.name }
    suspend fun setHideInRecents(on: Boolean) = context.lockStore.edit { it[K.HIDE] = on }

    private suspend fun matches(prefs: Preferences, secret: String): Boolean {
        val hash = prefs[K.HASH]?.let(::unb64) ?: return false
        val salt = prefs[K.SALT]?.let(::unb64) ?: return false
        val iter = prefs[K.ITER] ?: ITERATIONS
        return MessageDigest.isEqual(hash, pbkdf2(secret, salt, iter)) // constant-time compare
    }

    private suspend fun pbkdf2(secret: String, salt: ByteArray, iterations: Int): ByteArray =
        withContext(Dispatchers.Default) {
            val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, 256)
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)

    companion object {
        const val MAX_ATTEMPTS = 5
        private const val ITERATIONS = 120_000
        private val LOCKOUTS = longArrayOf(30_000, 60_000, 300_000, 900_000, 1_800_000, 3_600_000)

        /** n-th lockout (0-based) duration: 30 s, 1 min, 5 min, 15 min, 30 min, then 1 h. */
        fun lockoutMillis(n: Int): Long = LOCKOUTS[n.coerceIn(0, LOCKOUTS.lastIndex)]
    }
}
