package com.velora.musicplayer.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velora.musicplayer.core.common.ThemeMode
import com.velora.musicplayer.core.designsystem.R

private const val STEPS = 5 // welcome, language, permission, theme, finish

/** Skippable, resumable-in-session first-run flow. No account, nothing is forced. */
@Composable
fun OnboardingScreen(
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    currentLanguage: String,
    onSetLanguage: (String) -> Unit,
    themeMode: ThemeMode,
    onSetTheme: (ThemeMode) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    Column(
        modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = if (landscape) 10.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (!landscape) Spacer(Modifier.height(24.dp))
        Text("V E L O R A", color = MaterialTheme.colorScheme.primary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

        // The page scrolls if it is taller than the space left, so the buttons below are never covered.
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (step) {
                0 -> Page(stringResource(R.string.ob_welcome_title), stringResource(R.string.ob_welcome_body))
                1 -> Page(stringResource(R.string.ob_language_title), null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("fa" to R.string.lang_fa, "en" to R.string.lang_en).forEach { (tag, label) ->
                            FilterChip(
                                selected = currentLanguage == tag,
                                onClick = { if (currentLanguage != tag) onSetLanguage(tag) },
                                label = { Text(stringResource(label)) },
                                colors = chipColors(),
                            )
                        }
                    }
                }
                2 -> Page(stringResource(R.string.ob_perm_title), stringResource(R.string.empty_perm_message)) {
                    if (permissionGranted) {
                        Text(stringResource(R.string.ob_perm_granted), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    } else {
                        Button(
                            onClick = onRequestPermission,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        ) { Text(stringResource(R.string.empty_perm_action)) }
                    }
                }
                3 -> Page(stringResource(R.string.ob_theme_title), null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onSetTheme(mode) },
                                label = { Text(stringResource(when (mode) { ThemeMode.Dark -> R.string.theme_dark; ThemeMode.Light -> R.string.theme_light; ThemeMode.System -> R.string.theme_system })) },
                                colors = chipColors(),
                            )
                        }
                    }
                }
                else -> Page(stringResource(R.string.ob_finish_title), stringResource(R.string.ob_finish_body))
            }
        }
        }

        Row(Modifier.padding(vertical = if (landscape) 8.dp else 0.dp).padding(bottom = if (landscape) 0.dp else 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(STEPS) { i ->
                Box(
                    Modifier.size(if (i == step) 10.dp else 7.dp).clip(CircleShape)
                        .background(if (i == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (step < STEPS - 1) TextButton(onClick = onFinish) { Text(stringResource(R.string.ob_skip), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = { if (step < STEPS - 1) step++ else onFinish() },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            ) { Text(stringResource(if (step < STEPS - 1) R.string.ob_next else R.string.ob_start)) }
        }
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
)

@Composable
private fun Page(title: String, body: String?, extra: @Composable () -> Unit = {}) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (body != null) Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        extra()
    }
}
