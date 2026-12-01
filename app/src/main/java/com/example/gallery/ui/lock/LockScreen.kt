package com.example.gallery.ui.lock

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.example.gallery.R
import com.example.gallery.data.lock.AppLockRepository
import com.example.gallery.data.lock.LockConfig
import com.example.gallery.data.lock.SecretKind
import com.example.gallery.data.lock.VerifyResult
import com.example.gallery.ui.theme.LocalAppColors
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val MIN_LEN = 4
const val MAX_PIN = 8
const val MAX_PASSWORD = 64

fun biometricAvailable(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

/** Shows the system BiometricPrompt (strong biometrics only); the PIN/password is the fallback. */
fun promptBiometric(activity: FragmentActivity, title: String, negative: String, onSuccess: () -> Unit) {
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setNegativeButtonText(negative)
        .setAllowedAuthenticators(BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info)
}

private fun formatWait(ms: Long): String {
    val s = ((ms + 999) / 1000).toInt()
    return if (s >= 60) "%d:%02d".format(s / 60, s % 60) else "${s}s"
}

/** Full-screen lock shown before any app content is composed. */
@Composable
fun LockScreen(repo: AppLockRepository, config: LockConfig) {
    val context = LocalContext.current
    val activity = context as FragmentActivity
    val c = LocalAppColors.current
    val canBio = config.biometric && remember { biometricAvailable(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // Auto-prompt once each time the lock screen appears (after the window is resumed).
    LaunchedEffect(Unit) {
        if (canBio) {
            lifecycle.withResumed {}
            delay(250)
            promptBiometric(activity, "Unlock Gallery", if (config.kind == SecretKind.PIN) "Use PIN" else "Use password") {
                repo.unlockWithBiometric()
            }
        }
    }

    Box(Modifier.fillMaxSize().background(c.backgroundBrush)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.6f))
            Image(painterResource(R.drawable.ic_app_mark), null, Modifier.size(76.dp))
            Spacer(Modifier.height(18.dp))
            Text("Gallery is locked", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(4.dp))
            Text(
                if (config.kind == SecretKind.PIN) "Enter your PIN" else "Enter your password",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(22.dp))
            CredentialEntry(
                kind = config.kind,
                repoLockoutUntil = config.lockoutUntil,
                verify = { repo.verify(it) },
                onSuccess = {},
            )
            Spacer(Modifier.weight(0.4f))
            if (canBio) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(c.accent)
                        .clickable {
                            promptBiometric(activity, "Unlock Gallery", "Cancel") { repo.unlockWithBiometric() }
                        }
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Fingerprint, null, tint = c.onAccent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Use fingerprint", color = c.onAccent, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * PIN pad or password field with attempt / lockout feedback. [verify] decides; on Success the
 * caller is notified. Lockout state is persisted in the repository, so it survives restarts.
 */
@Composable
fun CredentialEntry(
    kind: SecretKind,
    repoLockoutUntil: Long,
    verify: suspend (String) -> VerifyResult,
    onSuccess: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var value by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var lockoutUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val shake = remember { Animatable(0f) }
    val until = maxOf(lockoutUntil, repoLockoutUntil)
    val lockedOut = until > now

    LaunchedEffect(until) {
        while (until > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(250)
        }
        now = System.currentTimeMillis()
    }

    fun submit() {
        if (busy || lockedOut || value.length < MIN_LEN) return
        busy = true
        val attempt = value
        scope.launch {
            when (val r = verify(attempt)) {
                VerifyResult.Success -> { message = null; onSuccess() }
                is VerifyResult.Wrong -> {
                    value = ""
                    lockoutUntil = r.lockoutUntil
                    message = if (r.lockoutUntil > 0) null else "Wrong ${if (kind == SecretKind.PIN) "PIN" else "password"} · ${r.remaining} attempt${if (r.remaining == 1) "" else "s"} left"
                    for (x in listOf(18f, -14f, 10f, -6f, 0f)) shake.animateTo(x, spring(stiffness = 3000f))
                }
                is VerifyResult.LockedOut -> { value = ""; lockoutUntil = r.until }
            }
            busy = false
        }
    }

    Column(
        Modifier.offset { IntOffset(shake.value.roundToInt(), 0) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val c = LocalAppColors.current
        if (kind == SecretKind.PIN) {
            PinDots(value.length)
        } else {
            PasswordField(value, enabled = !lockedOut, onChange = { if (it.length <= MAX_PASSWORD) value = it }, onDone = ::submit)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            when {
                lockedOut -> "Too many attempts. Try again in ${formatWait(until - now)}"
                else -> message ?: " "
            },
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        if (kind == SecretKind.PIN) {
            PinPad(
                enabled = !lockedOut && !busy,
                canSubmit = value.length >= MIN_LEN,
                onDigit = { if (value.length < MAX_PIN) { value += it; message = null } },
                onDelete = { value = value.dropLast(1) },
                onSubmit = ::submit,
            )
        } else {
            Text(
                "Unlock",
                color = c.onAccent,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (!lockedOut && value.length >= MIN_LEN) c.accent else c.accent.copy(alpha = 0.4f))
                    .clickable(enabled = !lockedOut && !busy) { submit() }
                    .padding(horizontal = 40.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun PinDots(count: Int) {
    val c = LocalAppColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(18.dp)) {
        val shown = maxOf(MIN_LEN, count)
        repeat(shown) { i ->
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (i < count) c.accent else androidx.compose.ui.graphics.Color.Transparent)
                    .border(1.5.dp, if (i < count) c.accent else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
            )
        }
    }
}

@Composable
private fun PasswordField(value: String, enabled: Boolean, onChange: (String) -> Unit, onDone: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val c = LocalAppColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        singleLine = true,
        placeholder = { Text("Password") },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            Icon(
                if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                if (visible) "Hide" else "Show",
                modifier = Modifier.clip(CircleShape).clickable { visible = !visible }.padding(8.dp),
            )
        },
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, cursorColor = c.accent),
        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().focusRequester(focus),
    )
}

@Composable
private fun PinPad(enabled: Boolean, canSubmit: Boolean, onDigit: (String) -> Unit, onDelete: () -> Unit, onSubmit: () -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        rows.forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { r.forEach { d -> PinKey(d, enabled) { onDigit(d) } } } }
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            PinKey(icon = Icons.AutoMirrored.Outlined.Backspace, enabled = enabled, description = "Delete", onClick = onDelete)
            PinKey("0", enabled) { onDigit("0") }
            PinKey(icon = Icons.Outlined.Check, enabled = enabled && canSubmit, description = "OK", accent = true, onClick = onSubmit)
        }
    }
}

@Composable
private fun PinKey(
    label: String? = null,
    enabled: Boolean,
    icon: ImageVector? = null,
    description: String? = null,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    val bg = if (accent) c.accent.copy(alpha = if (enabled) 1f else 0.35f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
    val fg = if (accent) c.onAccent else MaterialTheme.colorScheme.onSurface
    Box(
        Modifier
            .size(70.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (accent) 0f else 0.6f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) Icon(icon, description, tint = fg, modifier = Modifier.size(24.dp))
        else Text(label.orEmpty(), color = fg, fontSize = 26.sp, fontWeight = FontWeight.Medium)
    }
}

// ---------------------------------------------------------------- Setup / verify dialogs

@Composable
private fun FullDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(LocalAppColors.current.backgroundBrush)) { content() }
    }
}

/** Create a PIN (4–8 digits) or password, entered twice. Shows the no-recovery warning. */
@Composable
fun LockSetupDialog(onDismiss: () -> Unit, onCreate: (SecretKind, String) -> Unit) {
    var kind by remember { mutableStateOf(SecretKind.PIN) }
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) } // resets entry after mismatch / kind change
    FullDialog(onDismiss) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))
            Icon(Icons.Outlined.Lock, null, tint = LocalAppColors.current.accent, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                if (first == null) "Create ${if (kind == SecretKind.PIN) "a PIN" else "a password"}" else "Confirm ${if (kind == SecretKind.PIN) "PIN" else "password"}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            if (first == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KindChip("PIN", kind == SecretKind.PIN) { kind = SecretKind.PIN; attempt++ }
                    KindChip("Password", kind == SecretKind.PASSWORD) { kind = SecretKind.PASSWORD; attempt++ }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "There is no recovery. If you forget it, the only way back in is to clear the app's data " +
                        "(this resets albums, favorites and trash in the app; your photos stay on the device).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            } else {
                Text("Enter it again", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(18.dp))
            androidx.compose.runtime.key(kind, first, attempt) {
                CredentialEntry(
                    kind = kind,
                    repoLockoutUntil = 0,
                    verify = { v ->
                        val f = first
                        when {
                            f == null -> { first = v; error = null; VerifyResult.Success }
                            f == v -> { onCreate(kind, v); VerifyResult.Success }
                            else -> { first = null; error = "Didn't match. Start again."; attempt++; VerifyResult.Success }
                        }
                    },
                    onSuccess = {},
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.weight(1f))
            Text(
                "Cancel",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onDismiss).padding(horizontal = 20.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun KindChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Text(
        label,
        color = if (selected) c.onAccent else MaterialTheme.colorScheme.onSurface,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) c.accent else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    )
}

/** Asks for the current PIN/password (or fingerprint) before changing or disabling the lock. */
@Composable
fun VerifyCurrentDialog(repo: AppLockRepository, config: LockConfig, title: String, onDismiss: () -> Unit, onVerified: () -> Unit) {
    val context = LocalContext.current
    val activity = context as FragmentActivity
    val canBio = config.biometric && remember { biometricAvailable(context) }
    FullDialog(onDismiss) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            Icon(Icons.Outlined.Lock, null, tint = LocalAppColors.current.accent, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(4.dp))
            Text(
                "Enter your current ${if (config.kind == SecretKind.PIN) "PIN" else "password"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(22.dp))
            CredentialEntry(
                kind = config.kind,
                repoLockoutUntil = config.lockoutUntil,
                verify = { repo.checkCurrent(it) },
                onSuccess = onVerified,
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (canBio) {
                    Text(
                        "Use fingerprint",
                        color = LocalAppColors.current.onAccent,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(LocalAppColors.current.accent)
                            .clickable { promptBiometric(activity, title, "Cancel", onVerified) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
                Text(
                    "Cancel",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onDismiss).padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
