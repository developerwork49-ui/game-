package com.oddoneout.brainpuzzle.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.oddoneout.brainpuzzle.BuildConfig
import com.oddoneout.brainpuzzle.OddOneOutApp
import com.oddoneout.brainpuzzle.R
import com.oddoneout.brainpuzzle.ui.components.ParentalGate
import com.oddoneout.brainpuzzle.ui.components.TopBar
import com.oddoneout.brainpuzzle.ui.theme.Palette

@Composable
fun SettingsScreen(onBack: () -> Unit, onHelp: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as OddOneOutApp
    val settings by app.settingsStore.settings.collectAsState()
    var confirmReset by remember { mutableStateOf(false) }
    var gateForPrivacy by remember { mutableStateOf(false) }
    val privacyUrl = stringResource(R.string.privacy_policy_url)

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.settings), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsGroup {
                ToggleRow(stringResource(R.string.sound), settings.sound, "toggle-sound") { on ->
                    app.settingsStore.update { it.copy(sound = on) }
                }
                ToggleRow(stringResource(R.string.vibration), settings.haptics, "toggle-haptics") { on ->
                    app.settingsStore.update { it.copy(haptics = on) }
                }
            }
            SettingsGroup {
                LinkRow(stringResource(R.string.how_to_play), onClick = onHelp)
                LinkRow(stringResource(R.string.privacy_policy)) { gateForPrivacy = true }
                LinkRow(stringResource(R.string.reset_progress), color = Palette.Wrong) { confirmReset = true }
            }
            SettingsGroup {
                Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleMedium, color = Palette.Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.about_body, BuildConfig.VERSION_NAME, app.catalog.levels.size, app.catalog.packs.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.InkSoft,
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.ads_notice), style = MaterialTheme.typography.bodySmall, color = Palette.InkSoft)
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_progress)) },
            text = { Text(stringResource(R.string.reset_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    app.progressStore.reset()
                    confirmReset = false
                }, modifier = Modifier.testTag("confirm-reset")) {
                    Text(stringResource(R.string.reset), color = Palette.Wrong)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (gateForPrivacy) {
        ParentalGate(
            onPassed = {
                gateForPrivacy = false
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, privacyUrl.toUri())) }
            },
            onDismiss = { gateForPrivacy = false },
        )
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = Palette.Ink, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Palette.Violet),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun LinkRow(label: String, color: Color = Palette.Ink, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.titleMedium,
        color = color,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
    )
}

@Composable
fun HowToPlayDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.how_to_play)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HelpLine("👀", stringResource(R.string.help_1))
                HelpLine("👆", stringResource(R.string.help_2))
                HelpLine("⭐", stringResource(R.string.help_3))
                HelpLine("💡", stringResource(R.string.help_4))
                HelpLine("⏱️", stringResource(R.string.help_5))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("help-ok")) {
                Text(stringResource(R.string.lets_play))
            }
        },
    )
}

@Composable
private fun HelpLine(emoji: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(emoji, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.Ink)
    }
}
