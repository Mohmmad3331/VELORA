package com.velora.musicplayer.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.CollectionKind
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.displayAlbum
import com.velora.musicplayer.core.designsystem.displayArtist
import com.velora.musicplayer.core.ui.TrackActions
import com.velora.musicplayer.core.ui.TrackListScreen

@Composable
fun CollectionScreen(
    kind: String,
    viewModel: CollectionViewModel,
    actions: TrackActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val title = when (kind) {
        CollectionKind.FAVORITES -> stringResource(R.string.collection_favorites)
        CollectionKind.RECENTLY_PLAYED -> stringResource(R.string.collection_recent)
        CollectionKind.MOST_PLAYED -> stringResource(R.string.collection_most)
        CollectionKind.RECENTLY_ADDED -> stringResource(R.string.collection_added)
        CollectionKind.ALBUM -> displayAlbum(tracks?.firstOrNull()?.album.orEmpty())
        CollectionKind.ARTIST -> displayArtist(viewModel.arg)
        CollectionKind.FOLDER -> viewModel.arg
        else -> ""
    }
    TrackListScreen(
        title = title,
        tracks = tracks,
        actions = actions,
        onBack = onBack,
        emptyMessage = stringResource(R.string.collection_empty),
        modifier = modifier,
    )
}
