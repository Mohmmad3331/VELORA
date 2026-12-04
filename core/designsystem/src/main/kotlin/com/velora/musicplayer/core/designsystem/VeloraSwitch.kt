package com.velora.musicplayer.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** Switch that follows the active style (the stock one shows a black thumb on dark glass). */
@Composable
fun VeloraSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = c.primary,
            checkedBorderColor = c.primary,
            uncheckedThumbColor = c.onSurface.copy(alpha = 0.85f),
            uncheckedTrackColor = c.onSurface.copy(alpha = 0.14f),
            uncheckedBorderColor = c.onSurface.copy(alpha = 0.40f),
        ),
    )
}
