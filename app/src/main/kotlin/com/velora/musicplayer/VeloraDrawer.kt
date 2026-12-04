package com.velora.musicplayer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.frostedBar

/** Hamburger menu: grouped like other music players (listen / library / app). */
@Composable
fun VeloraDrawer(
    versionName: String,
    onAudioStudio: () -> Unit,
    onMusicDna: () -> Unit,
    onScan: () -> Unit,
    onLanguage: () -> Unit,
    onSettings: () -> Unit,
) {
    val sheetShape = androidx.compose.foundation.shape.RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    ModalDrawerSheet(
        modifier = Modifier.frostedBar(sheetShape, opacity = 0.95f),
        drawerShape = sheetShape,
        drawerContainerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("V E L O R A", color = MaterialTheme.colorScheme.primary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp))
            Section(stringResource(R.string.drawer_section_listen))
            Item(Icons.Rounded.GraphicEq, stringResource(R.string.fx_title), onAudioStudio)
            Item(Icons.Rounded.Fingerprint, stringResource(R.string.dna_title), onMusicDna)
            Section(stringResource(R.string.drawer_section_library))
            Item(Icons.Rounded.Refresh, stringResource(R.string.action_scan), onScan)
            Section(stringResource(R.string.drawer_section_app))
            Item(Icons.Rounded.Translate, stringResource(R.string.drawer_language), onLanguage, supporting = stringResource(R.string.drawer_language_value))
            Item(Icons.Rounded.Settings, stringResource(R.string.settings_title), onSettings)
            Spacer(Modifier.height(16.dp))
            Text(
                "VELORA $versionName",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 28.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun Item(icon: ImageVector, label: String, onClick: () -> Unit, supporting: String? = null) {
    NavigationDrawerItem(
        icon = { Icon(icon, null) },
        label = {
            Column {
                Text(label)
                if (supporting != null) Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        selected = false,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        colors = NavigationDrawerItemDefaults.colors(
            unselectedIconColor = MaterialTheme.colorScheme.primary,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}
