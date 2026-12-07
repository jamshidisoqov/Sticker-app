package uz.gita.sticker_app.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.gita.sticker_app.app
import uz.gita.sticker_app.draw.Drawing
import uz.gita.sticker_app.draw.Paper
import uz.gita.sticker_app.draw.Stroke
import uz.gita.sticker_app.draw.Tool

data class CanvasUi(
    val drawing: Drawing? = null,
    val photo: Bitmap? = null,
    val live: Stroke? = null,
    val tool: Tool = Tool.Pen,
    val color: Int = 0xFF1F2937.toInt(),
    val width: Float = 14f,
    val symmetry: Int = 1,
    val recent: List<Int> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val proUnlocked: Boolean = false,
)

class CanvasViewModel(app: Application, id: Long, paper: Paper) : AndroidViewModel(app) {
    private val store = app.app.store
    private val _ui = MutableStateFlow(CanvasUi())
    val ui: StateFlow<CanvasUi> = _ui
    private val redo = ArrayDeque<Stroke>()
    private var dirty = false

    init {
        viewModelScope.launch {
            val d = store.load(id) ?: Drawing(id, paper)
            val photo = withContext(Dispatchers.IO) { store.photo(id) }
            val dark = d.paper == Paper.Dark
            _ui.update { it.copy(drawing = d, photo = photo, canUndo = d.strokes.isNotEmpty(), color = if (dark) 0xFFFFFFFF.toInt() else it.color) }
        }
    }

    fun tool(t: Tool) = _ui.update { it.copy(tool = t) }
    fun width(w: Float) = _ui.update { it.copy(width = w) }
    fun symmetry() = _ui.update { it.copy(symmetry = when (it.symmetry) { 1 -> 2; 2 -> 4; 4 -> 6; 6 -> 8; else -> 1 }) }
    fun unlockPro() = _ui.update { it.copy(proUnlocked = true) }
    fun color(c: Int) = _ui.update { s ->
        s.copy(color = c, tool = if (s.tool == Tool.Eraser) Tool.Pen else s.tool, recent = (listOf(c) + s.recent.filter { it != c }).take(6))
    }

    fun begin(x: Float, y: Float) {
        val s = _ui.value
        val width = if (s.tool == Tool.Eraser) s.width * 2.5f else s.width
        _ui.update { it.copy(live = Stroke(s.tool, s.color, width, listOf(x), listOf(y), s.symmetry, (System.nanoTime() % 100000).toInt())) }
    }

    fun move(x: Float, y: Float) = _ui.update { s ->
        val l = s.live ?: return@update s
        // Shapes only need their start and current point.
        if (l.tool.shape) s.copy(live = l.copy(xs = listOf(l.xs.first(), x), ys = listOf(l.ys.first(), y)))
        else s.copy(live = l.copy(xs = l.xs + x, ys = l.ys + y))
    }

    fun end() = _ui.update { s ->
        val l = s.live ?: return@update s
        val d = s.drawing ?: return@update s
        redo.clear(); dirty = true
        s.copy(live = null, drawing = d.copy(strokes = d.strokes + l), canUndo = true, canRedo = false)
    }

    fun cancel() = _ui.update { it.copy(live = null) }

    fun undo() = _ui.update { s ->
        val d = s.drawing ?: return@update s
        val last = d.strokes.lastOrNull() ?: return@update s
        redo.addLast(last); dirty = true
        s.copy(drawing = d.copy(strokes = d.strokes.dropLast(1)), canUndo = d.strokes.size > 1, canRedo = true)
    }

    fun redo() = _ui.update { s ->
        val d = s.drawing ?: return@update s
        val st = redo.removeLastOrNull() ?: return@update s
        dirty = true
        s.copy(drawing = d.copy(strokes = d.strokes + st), canUndo = true, canRedo = redo.isNotEmpty())
    }

    fun clear() = _ui.update { s ->
        val d = s.drawing ?: return@update s
        redo.clear(); redo.addAll(d.strokes.reversed()); dirty = true
        s.copy(drawing = d.copy(strokes = emptyList()), canUndo = false, canRedo = redo.isNotEmpty())
    }

    fun paper(p: Paper) = _ui.update { s -> dirty = true; s.copy(drawing = s.drawing?.copy(paper = p)) }

    /** Saves only when something changed and the drawing is not empty. */
    suspend fun persist() {
        val s = _ui.value
        val d = s.drawing ?: return
        if (!dirty) return
        if (d.strokes.isEmpty() && d.paper != Paper.Photo) return
        store.save(d.copy(updatedAt = System.currentTimeMillis()), s.photo)
        dirty = false
    }

    override fun onCleared() {
        // Last-chance autosave (e.g. system back). Runs on a scope that outlives the ViewModel.
        val s = _ui.value
        if (dirty && s.drawing != null) kotlinx.coroutines.GlobalScope.launch { runCatching { store.save(s.drawing, s.photo) } }
    }
}
