package uz.gita.sticker_app.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import uz.gita.sticker_app.R
import uz.gita.sticker_app.ads.Ads
import uz.gita.sticker_app.ads.findActivity
import uz.gita.sticker_app.draw.Drawing
import uz.gita.sticker_app.draw.Painter
import uz.gita.sticker_app.draw.Paper
import uz.gita.sticker_app.draw.Tool

private val PRO = setOf(Tool.Neon, Tool.Spray)

private fun Tool.icon(): ImageVector = when (this) {
    Tool.Pen -> Icons.Rounded.Create; Tool.Marker -> Icons.Rounded.Brush; Tool.Neon -> Icons.Rounded.AutoAwesome
    Tool.Spray -> Icons.Rounded.Grain; Tool.Eraser -> Icons.Rounded.CleaningServices; Tool.Line -> Icons.Rounded.HorizontalRule
    Tool.Arrow -> Icons.Rounded.NorthEast; Tool.Rect -> Icons.Rounded.CropSquare; Tool.Oval -> Icons.Rounded.RadioButtonUnchecked
}

private fun Tool.label() = when (this) {
    Tool.Pen -> R.string.t_pen; Tool.Marker -> R.string.t_marker; Tool.Neon -> R.string.t_neon; Tool.Spray -> R.string.t_spray
    Tool.Eraser -> R.string.t_eraser; Tool.Line -> R.string.t_line; Tool.Arrow -> R.string.t_arrow; Tool.Rect -> R.string.t_rect; Tool.Oval -> R.string.t_oval
}

@Composable
fun CanvasScreen(vm: CanvasViewModel, onBack: () -> Unit, onSave: suspend (Bitmap) -> Boolean) {
    val s by vm.ui.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var picker by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var paperMenu by remember { mutableStateOf(false) }
    val leave: () -> Unit = { scope.launch { vm.persist(); Ads.onBreak(ctx.findActivity()) { onBack() } } }
    BackHandler(onBack = leave)
    fun render(): Bitmap? = s.drawing?.let { Painter.render(it, s.photo, 2160) }

    Column(Modifier.fillMaxSize().background(Desk)) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(leave) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) }
            IconButton(vm::undo, enabled = s.canUndo) { Icon(Icons.AutoMirrored.Rounded.Undo, null, tint = if (s.canUndo) Graphite else Rule) }
            IconButton(vm::redo, enabled = s.canRedo) { Icon(Icons.AutoMirrored.Rounded.Redo, null, tint = if (s.canRedo) Graphite else Rule) }
            // Symmetry: off → mirror → 4 → 6 → 8 kaleidoscope.
            Box(Modifier.clip(CircleShape).background(if (s.symmetry > 1) Cobalt else Color.Transparent).clickable(onClick = vm::symmetry).padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Flare, null, tint = if (s.symmetry > 1) Color.White else Graphite)
                    if (s.symmetry > 1) Text(" ×${s.symmetry}", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton({ confirmClear = true }, enabled = s.canUndo) { Icon(Icons.Rounded.DeleteSweep, null, tint = if (s.canUndo) Graphite else Rule) }
            IconButton({ render()?.let { Export.share(ctx, it) } }) { Icon(Icons.Rounded.Share, null) }
            IconButton({ scope.launch { vm.persist(); render()?.let { if (onSave(it)) Ads.onBreak(ctx.findActivity()) } } }) { Icon(Icons.Rounded.Download, null, tint = Cobalt) }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            val d = s.drawing
            if (d == null) { CircularProgressIndicator(); return@BoxWithConstraints }
            val ratio = Drawing.W / Drawing.H
            val w = if (maxWidth / maxHeight > ratio) maxHeight * ratio else maxWidth
            DrawArea(vm, s, w)
        }
        Tools(vm, s, onPicker = { picker = true }, onPaper = { paperMenu = true })
    }
    if (picker) ColorPicker(s.color, onDismiss = { picker = false }) { vm.color(it); picker = false }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false }, containerColor = Sheet,
        title = { Text(stringResource(R.string.clear_q)) },
        confirmButton = { TextButton({ vm.clear(); confirmClear = false }) { Text(stringResource(R.string.clear), color = Coral) } },
        dismissButton = { TextButton({ confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
    )
    if (paperMenu) AlertDialog(
        onDismissRequest = { paperMenu = false }, containerColor = Sheet,
        title = { Text(stringResource(R.string.paper)) },
        text = {
            Column {
                Paper.entries.filter { it != Paper.Photo || s.photo != null }.forEach { p ->
                    Text(stringResource(p.label), Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { vm.paper(p); paperMenu = false }.padding(12.dp),
                        fontWeight = if (s.drawing?.paper == p) FontWeight.Bold else FontWeight.Normal, color = if (s.drawing?.paper == p) Cobalt else Graphite)
                }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun DrawArea(vm: CanvasViewModel, s: CanvasUi, width: androidx.compose.ui.unit.Dp) {
    val d = s.drawing ?: return
    val px = with(LocalDensity.current) { width.roundToPx() }.coerceAtLeast(1)
    val hp = (px * Drawing.H / Drawing.W).toInt()
    val paperBmp = remember(d.paper, s.photo, px) {
        Bitmap.createBitmap(px, hp, Bitmap.Config.ARGB_8888).also { Painter.paper(android.graphics.Canvas(it), d.paper, s.photo, px.toFloat(), hp.toFloat()) }
    }
    // Committed ink lives in one bitmap, redrawn only when the stroke list changes.
    val ink = remember(px) { Bitmap.createBitmap(px, hp, Bitmap.Config.ARGB_8888) }
    val inkVersion = remember(d.strokes, px) {
        ink.eraseColor(android.graphics.Color.TRANSPARENT)
        Painter.strokes(android.graphics.Canvas(ink), d.strokes, px / Drawing.W)
        d.strokes.size
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val state by rememberUpdatedState(s)
    val eraserPreview = if (d.paper == Paper.Photo) android.graphics.Color.argb(160, 255, 255, 255) else Painter.paperColor(d.paper)

    Box(
        Modifier.fillMaxSize().pointerInput(px) {
            val unit = Drawing.W / px
            awaitEachGesture {
                val first = awaitFirstDown()
                val cx = size.width / 2f; val cy = size.height / 2f
                fun toCanvas(p: Offset): Offset {
                    // Undo the zoom/pan, then map into drawing units.
                    val local = (p - Offset(cx, cy) - pan) / zoom + Offset(px / 2f, hp / 2f)
                    return local * unit
                }
                var drawing = true
                toCanvas(first.position).let { vm.begin(it.x, it.y) }
                do {
                    val e = awaitPointerEvent()
                    if (e.changes.count { it.pressed } > 1) {
                        // Two fingers: zoom and move the page instead of drawing.
                        if (drawing) { vm.cancel(); drawing = false }
                        val z = e.calculateZoom(); val c = e.calculateCentroid()
                        val newZoom = (zoom * z).coerceIn(1f, 6f)
                        pan = (pan + e.calculatePan()) + (c - Offset(cx, cy) - pan) * (1 - newZoom / zoom)
                        zoom = newZoom
                        if (zoom == 1f) pan = Offset.Zero
                    } else if (drawing) {
                        e.changes.firstOrNull()?.let { ch -> if (ch.pressed) toCanvas(ch.position).let { vm.move(it.x, it.y) } }
                    }
                    e.changes.forEach { it.consume() }
                } while (e.changes.any { it.pressed })
                if (drawing) vm.end()
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier.size(width, width * (Drawing.H / Drawing.W))
                .graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y }
                .shadow(10.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)),
        ) {
            drawIntoCanvas { c ->
                val n = c.nativeCanvas
                n.drawBitmap(paperBmp, 0f, 0f, null)
                if (inkVersion >= 0) n.drawBitmap(ink, 0f, 0f, null)
                state.live?.let { l ->
                    val shown = if (l.tool == Tool.Eraser) l.copy(tool = Tool.Pen, color = eraserPreview) else l
                    Painter.stroke(n, shown, px / Drawing.W)
                }
            }
        }
        if (s.symmetry > 1) Canvas(Modifier.size(width, width * (Drawing.H / Drawing.W)).graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y; clip = true }) {
            // Faint guides so the symmetry centre is visible.
            val c = Offset(size.width / 2, size.height / 2)
            // The layer clip alone lets the lines spill past the paper, so clip the drawing too.
            clipRect {
                repeat(s.symmetry) { k ->
                    val a = Math.toRadians(360.0 / s.symmetry * k - 90)
                    drawLine(Cobalt.copy(alpha = 0.25f), c, c + Offset((kotlin.math.cos(a) * size.height).toFloat(), (kotlin.math.sin(a) * size.height).toFloat()), 2f)
                }
            }
        }
    }
}

@Composable
private fun Tools(vm: CanvasViewModel, s: CanvasUi, onPicker: () -> Unit, onPaper: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Sheet).navigationBarsPadding().padding(top = 10.dp, bottom = 6.dp)) {
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(Tool.entries) { t ->
                val locked = t in PRO && !s.proUnlocked
                val sel = s.tool == t
                Column(
                    Modifier.width(58.dp).clip(RoundedCornerShape(14.dp)).background(if (sel) Cobalt.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { if (locked) Ads.showRewarded(ctx.findActivity(), onReward = { vm.unlockPro(); vm.tool(t) }) else vm.tool(t) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        Icon(t.icon(), null, tint = if (sel) Cobalt else Graphite)
                        if (locked) Icon(Icons.Rounded.Lock, null, Modifier.size(12.dp).align(Alignment.BottomEnd).background(Sun, CircleShape).padding(1.dp), tint = Graphite)
                    }
                    Text(stringResource(t.label()), style = MaterialTheme.typography.labelSmall, color = if (sel) Cobalt else Pencil, maxLines = 1)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size((6 + s.width / 2.2f).dp.coerceAtMost(34.dp)).clip(CircleShape).background(if (s.tool == Tool.Eraser) Rule else Color(s.color)).border(1.dp, Rule, CircleShape))
            }
            Slider(
                s.width, vm::width, Modifier.weight(1f), valueRange = 3f..70f,
                colors = SliderDefaults.colors(thumbColor = Cobalt, activeTrackColor = Cobalt, inactiveTrackColor = Rule),
            )
            TextButton(onPaper) { Text(stringResource(R.string.paper), color = Cobalt) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            item {
                Box(
                    Modifier.size(34.dp).clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                        .clickable(onClick = onPicker),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Colorize, null, Modifier.size(18.dp), tint = Color.White) }
            }
            items((s.recent + InkColors).distinct()) { c ->
                val sel = c == s.color && s.tool != Tool.Eraser
                Box(Modifier.size(if (sel) 34.dp else 28.dp).clip(CircleShape).background(Color(c)).border(if (sel) 3.dp else 1.dp, if (sel) Cobalt else Rule, CircleShape).clickable { vm.color(c) })
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ColorPicker(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial, it) } }
    var h by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var v by remember { mutableFloatStateOf(hsv[2]) }
    val color = android.graphics.Color.HSVToColor(floatArrayOf(h, sat, v))
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Sheet,
        title = { Text(stringResource(R.string.pick_color)) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(color)))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.hue), style = MaterialTheme.typography.labelMedium, color = Pencil)
                Slider(h, { h = it }, valueRange = 0f..360f, colors = SliderDefaults.colors(thumbColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, 1f, 1f))), activeTrackColor = Rule, inactiveTrackColor = Rule))
                Text(stringResource(R.string.saturation), style = MaterialTheme.typography.labelMedium, color = Pencil)
                Slider(sat, { sat = it }, colors = SliderDefaults.colors(thumbColor = Cobalt, activeTrackColor = Cobalt, inactiveTrackColor = Rule))
                Text(stringResource(R.string.brightness), style = MaterialTheme.typography.labelMedium, color = Pencil)
                Slider(v, { v = it }, colors = SliderDefaults.colors(thumbColor = Cobalt, activeTrackColor = Cobalt, inactiveTrackColor = Rule))
            }
        },
        confirmButton = { TextButton({ onPick(color) }) { Text(stringResource(R.string.done), color = Cobalt, fontSize = 16.sp) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
