package uz.gita.sticker_app.draw

import kotlinx.serialization.Serializable

enum class Tool(val shape: Boolean = false) { Pen, Marker, Neon, Spray, Eraser, Line(true), Arrow(true), Rect(true), Oval(true) }
enum class Paper { White, Cream, Grid, Dots, Lined, Dark, Photo }

/** Points are in canvas units: the canvas is always [Drawing.W] wide and [Drawing.H] tall. */
@Serializable
data class Stroke(
    val tool: Tool,
    val color: Int,
    val width: Float,
    val xs: List<Float>,
    val ys: List<Float>,
    /** Rotational copies around the centre: 1 = none, 2 = mirror, 4, 6, 8 = kaleidoscope. */
    val symmetry: Int = 1,
    val seed: Int = 0,
)

@Serializable
data class Drawing(
    val id: Long,
    val paper: Paper = Paper.White,
    val strokes: List<Stroke> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object { const val W = 1080f; const val H = 1440f }
}
