package com.movtery.zalithlauncher.ui.screens.content.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.theme.ColorThemeType
import com.movtery.zalithlauncher.utils.network.CurseForgeCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

internal const val ARIF_CHANNEL = "https://youtube.com/@arif90narif?si=nHzeFV8OpzM5A22G"

@Composable
internal fun DeveloperCredit() {
    Text(buildAnnotatedString {
        append("Made by ")
        withLink(LinkAnnotation.Url(ARIF_CHANNEL,
            styles = TextLinkStyles(style = SpanStyle(color = Color.Red, fontWeight = FontWeight.Bold)))) {
            append("Arif the gamer")
        }
        append(" and other developer")
    }, style = MaterialTheme.typography.bodyLarge)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ThemeColourPicker() {
    var selected by remember(AllSettings.launcherCustomColor.state) { mutableIntStateOf(AllSettings.launcherCustomColor.state) }
    fun applyColour(value: Int) {
        selected = value
        AllSettings.launcherCustomColor.save(value)
        AllSettings.launcherColorTheme.save(ColorThemeType.CUSTOM)
    }
    val presets = listOf(
        R.string.colour_red to 0xFFF44336.toInt(), R.string.colour_orange to 0xFFFF9800.toInt(),
        R.string.colour_yellow to 0xFFFFC107.toInt(), R.string.colour_green to 0xFF4CAF50.toInt(),
        R.string.colour_cyan to 0xFF00BCD4.toInt(), R.string.colour_blue to 0xFF2196F3.toInt(),
        R.string.colour_purple to 0xFF9C27B0.toInt(), R.string.colour_pink to 0xFFE91E63.toInt()
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { (name, value) ->
            FilterChip(
                selected = AllSettings.launcherColorTheme.state == ColorThemeType.CUSTOM && selected == value,
                onClick = { applyColour(value) },
                label = { Text(stringResource(name)) },
                leadingIcon = { Box(Modifier.size(20.dp).background(Color(value), CircleShape)) }
            )
        }
    }
    Text(stringResource(R.string.colour_custom), style = MaterialTheme.typography.titleMedium)
    Box(Modifier.fillMaxWidth().height(36.dp).background(Color(selected), MaterialTheme.shapes.small))
    val channels = listOf(R.string.colour_red to 16, R.string.colour_green to 8, R.string.colour_blue to 0)
    channels.forEach { (name, shift) ->
        Text(stringResource(name))
        Slider(
            value = ((selected ushr shift) and 255).toFloat(),
            onValueChange = { level ->
                selected = (selected and (255 shl shift).inv()) or (level.roundToInt().coerceIn(0, 255) shl shift)
            },
            onValueChangeFinished = { applyColour(selected) },
            valueRange = 0f..255f,
            modifier = Modifier.fillMaxWidth()
        )
    }
    Button(onClick = { applyColour(selected) }) { Text(stringResource(R.string.theme_apply_colour)) }
}

@Composable
internal fun CurseForgeAccessSettings() {
    // Never save the draft key to Compose saved state, MMKV, logs or crash messages.
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    Text(stringResource(R.string.curseforge_settings_title), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.curseforge_setup_summary), style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(
        value = draft, onValueChange = { draft = it.take(4096); message = 0 },
        enabled = !busy, singleLine = true,
        label = { Text(stringResource(R.string.curseforge_key_label)) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(enabled = !busy && draft.isNotBlank(), onClick = {
            busy = true
            val candidate = draft.trim()
            scope.launch {
                try {
                    message = when (CurseForgeCredentials.check(candidate)) {
                        CurseForgeCredentials.CheckResult.AUTHORIZED -> {
                            val saved = withContext(Dispatchers.IO) { runCatching { CurseForgeCredentials.save(candidate) }.isSuccess }
                            if (saved) { draft = ""; R.string.curseforge_key_saved } else R.string.curseforge_key_save_failed
                        }
                        CurseForgeCredentials.CheckResult.REJECTED -> R.string.curseforge_key_rejected
                        CurseForgeCredentials.CheckResult.RATE_LIMITED -> R.string.curseforge_key_rate_limited
                        CurseForgeCredentials.CheckResult.UNAVAILABLE -> R.string.curseforge_key_unavailable
                    }
                } finally { busy = false }
            }
        }) { Text(stringResource(R.string.curseforge_check_save)) }
        TextButton(enabled = !busy, onClick = {
            busy = true
            scope.launch {
                try {
                    val removed = withContext(Dispatchers.IO) { runCatching { CurseForgeCredentials.remove() }.isSuccess }
                    draft = ""
                    message = if (removed) R.string.curseforge_key_removed else R.string.curseforge_key_save_failed
                } finally { busy = false }
            }
        }) { Text(stringResource(R.string.curseforge_remove_key)) }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (message != 0) Text(stringResource(message))
}
