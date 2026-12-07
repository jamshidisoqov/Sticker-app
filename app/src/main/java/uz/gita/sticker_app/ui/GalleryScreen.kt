package uz.gita.sticker_app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import uz.gita.sticker_app.R
import uz.gita.sticker_app.ads.Ads
import uz.gita.sticker_app.ads.BannerAd
import uz.gita.sticker_app.ads.findActivity
import uz.gita.sticker_app.app
import uz.gita.sticker_app.draw.Drawing
import uz.gita.sticker_app.draw.Painter
import uz.gita.sticker_app.draw.Paper
import uz.gita.sticker_app.draw.Saved
import uz.gita.sticker_app.ui.kit.Tile

@get:androidx.annotation.StringRes
val Paper.label get() = when (this) {
    Paper.White -> R.string.p_white; Paper.Cream -> R.string.p_cream; Paper.Grid -> R.string.p_grid; Paper.Dots -> R.string.p_dots
    Paper.Lined -> R.string.p_lined; Paper.Dark -> R.string.p_dark; Paper.Photo -> R.string.p_photo
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(onNew: (Paper) -> Unit, onOpen: (Long) -> Unit) {
    val ctx = LocalContext.current
    val list by ctx.app.store.list.collectAsState()
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf<Saved?>(null) }

    Column(Modifier.fillMaxSize().background(Desk)) {
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.weight(1f),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                Column(Modifier.statusBarsPadding().padding(top = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium)
                            Text(stringResource(R.string.tagline), color = Pencil)
                        }
                        if (Ads.privacyOptionsRequired(ctx)) IconButton({ ctx.findActivity()?.let(Ads::showPrivacyOptions) }) { Icon(Icons.Rounded.PrivacyTip, null, tint = Pencil) }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(stringResource(R.string.new_drawing), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                }
            }
            item(span = { GridItemSpan(2) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(Paper.entries.filter { it != Paper.Cream }) { p -> PaperCard(p) { onNew(p) } }
                }
            }
            item(span = { GridItemSpan(2) }) {
                Text(
                    if (list.isEmpty()) stringResource(R.string.empty) else stringResource(R.string.my_drawings, list.size),
                    style = if (list.isEmpty()) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
                    color = if (list.isEmpty()) Pencil else Graphite, modifier = Modifier.padding(top = 10.dp),
                )
            }
            items(list, key = { it.id }) { s ->
                // Slight alternating tilt, like sketches pinned to a board.
                Box(
                    Modifier.fillMaxWidth().aspectRatio(Drawing.W / Drawing.H).rotate(if (s.id % 2 == 0L) -1.2f else 1.2f)
                        .shadow(6.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).background(Sheet)
                        .combinedClickable(onClick = { onOpen(s.id) }, onLongClick = { deleting = s }),
                ) {
                    AsyncImage(model = coil.request.ImageRequest.Builder(ctx).data(s.thumb).memoryCacheKey("${s.id}-${s.updatedAt}").diskCacheKey("${s.id}-${s.updatedAt}").build(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        BannerAd(Modifier.navigationBarsPadding())
    }
    deleting?.let { s ->
        AlertDialog(
            onDismissRequest = { deleting = null }, containerColor = Sheet,
            title = { Text(stringResource(R.string.delete_q)) },
            confirmButton = { TextButton({ scope.launch { ctx.app.store.delete(s.id) }; deleting = null }) { Text(stringResource(R.string.delete), color = Color(0xFFDC2626)) } },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun PaperCard(p: Paper, onClick: () -> Unit) {
    val preview = remember(p) { Painter.render(Drawing(0, p), null, 120).asImageBitmap() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Tile(onClick, Modifier.width(96.dp).height(128.dp), color = Sheet, border = Rule, corner = 14.dp) {
            androidx.compose.foundation.Image(preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Icon(
                if (p == Paper.Photo) Icons.Rounded.AddPhotoAlternate else Icons.Rounded.Gesture, null,
                Modifier.size(34.dp).border(0.dp, Color.Transparent), tint = if (p == Paper.Dark) Color.White else Cobalt,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(p.label), style = MaterialTheme.typography.labelLarge)
    }
}
