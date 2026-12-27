package xyz.x91m0n.oxsong.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import xyz.x91m0n.oxsong.data.db.PlaylistEntity
import xyz.x91m0n.oxsong.data.db.PlaylistTrackCrossRef
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.mixes.AudioDnaReport
import xyz.x91m0n.oxsong.domain.mixes.YearReviewReport
import xyz.x91m0n.oxsong.playback.PlaybackSource
import xyz.x91m0n.oxsong.playback.PlaybackSourceKind
import xyz.x91m0n.oxsong.ui.theme.LocalOxPalette

private enum class CollectionSection(val label: String) {
    PLAYLISTS("Плейлисты"),
    ALBUMS("Альбомы"),
    ARTISTS("Исполнители"),
    FOLDERS("Папки"),
    DNA("Audio DNA")
}

@Composable
fun CollectionHubScreen(
    tracks: List<TrackEntity>,
    playlistTracksPool: List<TrackEntity> = tracks,
    folderAlbums: Map<String, List<TrackEntity>>,
    artistPhotos: Map<String, String?>,
    playlists: List<PlaylistEntity>,
    crossRefs: List<PlaylistTrackCrossRef>,
    audioDna: AudioDnaReport,
    yearReview: YearReviewReport? = null,
    onRequestArtistPhoto: (String) -> Unit,
    onPlayTracks: (List<TrackEntity>, PlaybackSource) -> Unit,
    onOpenPlaylist: (Long) -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onCreatePlaylist: (String) -> Unit,
    onOpenImportDialog: () -> Unit = {},
    onImportAutoPlaylists: () -> Unit = {},
    onOpenFolderSources: () -> Unit = {},
    onOpenYearReview: () -> Unit = {},
    onForgiveSkips: (TrackEntity) -> Unit = {},
    onExcludeFromShuffle: (TrackEntity) -> Unit
) {
    val pal = LocalOxPalette.current
    var section by remember { mutableStateOf(CollectionSection.PLAYLISTS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.background)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(CollectionSection.entries) { item ->
                val selected = item == section
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) pal.accent else pal.surface)
                        .border(1.dp, if (selected) pal.accent else pal.hairline, RoundedCornerShape(999.dp))
                        .clickable { section = item }
                        .padding(horizontal = 15.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = item.label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) pal.onAccent else pal.textSecondary
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            when (section) {
                CollectionSection.PLAYLISTS -> PlaylistsScreen(
                    playlists = playlists,
                    crossRefs = crossRefs,
                    tracks = playlistTracksPool,
                    onOpenPlaylist = onOpenPlaylist,
                    onCreatePlaylist = onCreatePlaylist,
                    onPlayTracks = { list, title -> onPlayTracks(list, PlaybackSource(PlaybackSourceKind.PLAYLIST, title)) },
                    onOpenImportDialog = onOpenImportDialog,
                    onImportAutoPlaylists = onImportAutoPlaylists
                )
                CollectionSection.ALBUMS -> AlbumsScreen(
                    tracks = tracks,
                    folderAlbums = folderAlbums,
                    onPlayAlbum = { list, title -> onPlayTracks(list, PlaybackSource(PlaybackSourceKind.ALBUM, title)) }
                )
                CollectionSection.ARTISTS -> ArtistsScreen(
                    tracks = tracks,
                    artistPhotos = artistPhotos,
                    onRequestArtistPhoto = onRequestArtistPhoto,
                    onOpenArtist = onOpenArtist,
                    onPlayArtist = { list, title -> onPlayTracks(list, PlaybackSource(PlaybackSourceKind.ARTIST, title)) }
                )
                CollectionSection.FOLDERS -> FoldersScreen(
                    tracks = tracks,
                    onBack = { section = CollectionSection.PLAYLISTS },
                    onConfigureFolders = onOpenFolderSources,
                    onPlayFolder = { list, title -> onPlayTracks(list, PlaybackSource(PlaybackSourceKind.FOLDER, title)) }
                )
                CollectionSection.DNA -> StatsScreen(
                    dna = audioDna,
                    yearReview = yearReview,
                    onBack = { section = CollectionSection.PLAYLISTS },
                    onOpenYearReview = onOpenYearReview,
                    onForgiveSkips = onForgiveSkips,
                    onExcludeFromShuffle = onExcludeFromShuffle
                )
            }
        }
    }
}
