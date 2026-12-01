package com.example.gallery.ui.settings

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.lock.AppLockRepository
import com.example.gallery.data.lock.LockTimeout
import com.example.gallery.data.lock.SecretKind
import com.example.gallery.ui.lock.LockSetupDialog
import com.example.gallery.ui.lock.VerifyCurrentDialog
import com.example.gallery.ui.lock.biometricAvailable
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.gallery.data.settings.SettingsRepository
import com.example.gallery.data.settings.ThemeMode
import com.example.gallery.ui.theme.LocalAppColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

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

/** Settings sheet (opened from Home): theme System / Light / Dark, applied instantly. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(viewModel: SettingsViewModel, onDismiss: () -> Unit) {
    val mode by viewModel.themeMode.collectAsStateWithLifecycle()
    val lock by viewModel.lockConfig.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val bioAvailable = remember { biometricAvailable(context) }
    var dialog by remember { mutableStateOf<LockDialog?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Text("Settings", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(18.dp))
            Text("Theme", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemeOption(Icons.Outlined.PhoneAndroid, "System", mode == ThemeMode.SYSTEM, Modifier.weight(1f)) { viewModel.setThemeMode(ThemeMode.SYSTEM) }
                ThemeOption(Icons.Outlined.LightMode, "Light", mode == ThemeMode.LIGHT, Modifier.weight(1f)) { viewModel.setThemeMode(ThemeMode.LIGHT) }
                ThemeOption(Icons.Outlined.DarkMode, "Dark", mode == ThemeMode.DARK, Modifier.weight(1f)) { viewModel.setThemeMode(ThemeMode.DARK) }
            }
            Spacer(Modifier.height(24.dp))
            Text("Privacy", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            SwitchRow(
                "App lock",
                if (lock.enabled) "On · ${if (lock.kind == SecretKind.PIN) "PIN" else "Password"}" else "Require a PIN or password to open Gallery",
                lock.enabled,
            ) { dialog = if (lock.enabled) LockDialog.VERIFY_DISABLE else LockDialog.SETUP }
            if (lock.enabled) {
                if (bioAvailable) {
                    SwitchRow("Use fingerprint", "Unlock with your fingerprint", lock.biometric) { viewModel.setBiometric(!lock.biometric) }
                }
                Text("Lock after leaving the app", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
                // Wraps instead of truncating with large font sizes.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LockTimeout.entries.forEach { t ->
                        ChoiceChip(t.label, lock.timeout == t, Modifier) { viewModel.setTimeout(t) }
                    }
                }
                SwitchRow("Hide in recent apps", "Blank preview in recents and block screenshots", lock.hideInRecents) { viewModel.setHideInRecents(!lock.hideInRecents) }
                Text(
                    "Change ${if (lock.kind == SecretKind.PIN) "PIN" else "password"}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { dialog = LockDialog.VERIFY_CHANGE }.padding(vertical = 14.dp),
                )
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
        LockDialog.VERIFY_CHANGE -> VerifyCurrentDialog(viewModel.lock, lock, "Change ${if (lock.kind == SecretKind.PIN) "PIN" else "password"}", onDismiss = { dialog = null }) {
            dialog = LockDialog.SETUP
        }
        null -> Unit
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    val c = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onToggle).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
        )
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Text(
        label,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) c.onAccent else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) c.accent else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@Composable
private fun ThemeOption(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalAppColors.current
    val fg = if (selected) c.onAccent else MaterialTheme.colorScheme.onSurface
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) c.accent else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}
