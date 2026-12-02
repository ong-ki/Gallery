package com.example.gallery.ui.settings

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.lock.AppLockRepository
import com.example.gallery.data.lock.LockTimeout
import com.example.gallery.data.lock.SecretKind
import com.example.gallery.data.settings.SettingsRepository
import com.example.gallery.data.settings.ThemeMode
import com.example.gallery.ui.components.RowDivider
import com.example.gallery.ui.components.SectionLabel
import com.example.gallery.ui.components.Segment
import com.example.gallery.ui.components.SegmentedControl
import com.example.gallery.ui.components.SettingsCard
import com.example.gallery.ui.components.SettingsRow
import com.example.gallery.ui.components.SwitchSettingsRow
import com.example.gallery.ui.lock.LockSetupDialog
import com.example.gallery.ui.lock.VerifyCurrentDialog
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

private const val REPO_URL = "https://github.com/ong-ki/Gallery"

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    val lock: AppLockRepository,
) : ViewModel() {
    val themeMode = repo.themeMode
    val lockConfig = lock.config
    fun setThemeMode(mode: ThemeMode) = repo.setThemeMode(mode)
    fun createSecret(kind: SecretKind, secret: String) = viewModelScope.launch { lock.setSecret(kind, secret) }
    fun disableLock() = viewModelScope.launch { lock.disable() }
    fun setBiometric(on: Boolean) = viewModelScope.launch { lock.setBiometric(on) }
    fun setTimeout(t: LockTimeout) = viewModelScope.launch { lock.setTimeout(t) }
    fun setHideInRecents(on: Boolean) = viewModelScope.launch { lock.setHideInRecents(on) }
}

private enum class LockDialog { SETUP, VERIFY_DISABLE, VERIFY_CHANGE }

/** Settings sheet (opened from Home): Appearance, Privacy & Security, About. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(viewModel: SettingsViewModel, onDismiss: () -> Unit) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val lock by viewModel.lockConfig.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val bioStatus = remember(lock.enabled) { BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) }
    val bioOk = bioStatus == BiometricManager.BIOMETRIC_SUCCESS
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—"
    }
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.9f).dp
    val noun = if (lock.kind == SecretKind.PIN) "PIN" else "password"
    var dialog by remember { mutableStateOf<LockDialog?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.heightIn(max = maxH).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Settings", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 24.dp),
            ) {
                // ---- Appearance
                SectionLabel("Appearance")
                SettingsCard {
                    SettingsRow(
                        icon = Icons.Outlined.Palette,
                        title = "Theme",
                        subtitle = "Applied instantly",
                        below = {
                            val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
                            SegmentedControl(
                                listOf(
                                    Segment("System", Icons.Outlined.PhoneAndroid),
                                    Segment("Light", Icons.Outlined.LightMode),
                                    Segment("Dark", Icons.Outlined.DarkMode),
                                ),
                                selected = modes.indexOf(mode).coerceAtLeast(0),
                            ) { viewModel.setThemeMode(modes[it]) }
                        },
                    )
                }

                // ---- Privacy & Security
                Spacer(Modifier.height(12.dp))
                SectionLabel("Privacy & Security", Modifier.padding(top = 8.dp))
                SettingsCard {
                    SwitchSettingsRow(
                        Icons.Outlined.Lock,
                        "App lock",
                        if (lock.enabled) "On · $noun" else "Require a PIN or password",
                        lock.enabled,
                    ) { dialog = if (lock.enabled) LockDialog.VERIFY_DISABLE else LockDialog.SETUP }
                    AnimatedVisibility(
                        visible = lock.enabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column {
                            RowDivider()
                            SwitchSettingsRow(
                                Icons.Outlined.Fingerprint,
                                "Use fingerprint",
                                when (bioStatus) {
                                    BiometricManager.BIOMETRIC_SUCCESS -> "Unlock with your fingerprint"
                                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No fingerprint enrolled. Add one in system Settings"
                                    else -> "Not available on this device"
                                },
                                checked = bioOk && lock.biometric,
                                enabled = bioOk,
                            ) { viewModel.setBiometric(it) }
                            RowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Timer,
                                title = "Auto-lock",
                                subtitle = "Lock after leaving the app",
                                below = {
                                    val opts = LockTimeout.entries
                                    SegmentedControl(opts.map { Segment(it.label) }, selected = opts.indexOf(lock.timeout)) { viewModel.setTimeout(opts[it]) }
                                },
                            )
                            RowDivider()
                            SwitchSettingsRow(
                                Icons.Outlined.VisibilityOff,
                                "Hide in recent apps",
                                "Blank preview in recents and block screenshots",
                                lock.hideInRecents,
                            ) { viewModel.setHideInRecents(it) }
                            RowDivider()
                            SettingsRow(
                                icon = Icons.Outlined.Key,
                                title = "Change $noun",
                                subtitle = "Verify the current one first",
                                modifier = Modifier.clickable { dialog = LockDialog.VERIFY_CHANGE },
                                trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            )
                        }
                    }
                }

                // ---- About
                Spacer(Modifier.height(12.dp))
                SectionLabel("About", Modifier.padding(top = 8.dp))
                SettingsCard {
                    SettingsRow(icon = Icons.Outlined.Info, title = "Gallery", subtitle = "Version $version")
                    RowDivider()
                    SettingsRow(
                        icon = Icons.Outlined.Code,
                        title = "Source code",
                        subtitle = "github.com/ong-ki/Gallery",
                        modifier = Modifier.clickable { runCatching { uri.openUri(REPO_URL) } },
                        trailing = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                }
            }
        }
    }
    when (dialog) {
        LockDialog.SETUP -> LockSetupDialog(onDismiss = { dialog = null }) { kind, secret ->
            viewModel.createSecret(kind, secret)
            dialog = null
        }
        LockDialog.VERIFY_DISABLE -> VerifyCurrentDialog(viewModel.lock, lock, "Turn off app lock", onDismiss = { dialog = null }) {
            viewModel.disableLock()
            dialog = null
        }
        LockDialog.VERIFY_CHANGE -> VerifyCurrentDialog(viewModel.lock, lock, "Change $noun", onDismiss = { dialog = null }) {
            dialog = LockDialog.SETUP
        }
        null -> Unit
    }
}
