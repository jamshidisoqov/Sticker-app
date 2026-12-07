package uz.gita.sticker_app.draw

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

data class Saved(val id: Long, val updatedAt: Long, val thumb: File)

/** Each drawing is a JSON file plus a PNG thumbnail (and an optional background photo). */
class DrawingStore(context: Context) {
    private val dir = File(context.filesDir, "drawings").apply { mkdirs() }
    private val json = Json { ignoreUnknownKeys = true }
    private val _list = MutableStateFlow(scan())
    val list: StateFlow<List<Saved>> = _list

    private fun scan() = dir.listFiles { f -> f.name.endsWith(".json") }.orEmpty().mapNotNull { f ->
        val id = f.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
        Saved(id, f.lastModified(), File(dir, "$id.png"))
    }.sortedByDescending { it.updatedAt }

    fun photoFile(id: Long) = File(dir, "${id}_bg.jpg")

    suspend fun load(id: Long): Drawing? = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString(Drawing.serializer(), File(dir, "$id.json").readText()) }.getOrNull()
    }

    fun photo(id: Long): Bitmap? = photoFile(id).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    suspend fun save(d: Drawing, photo: Bitmap?) = withContext(Dispatchers.IO) {
        File(dir, "${d.id}.json").writeText(json.encodeToString(Drawing.serializer(), d))
        val thumb = Painter.render(d, photo, 360)
        File(dir, "${d.id}.png").outputStream().use { thumb.compress(Bitmap.CompressFormat.PNG, 90, it) }
        thumb.recycle()
        _list.value = scan()
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        listOf("$id.json", "$id.png", "${id}_bg.jpg").forEach { File(dir, it).delete() }
        _list.value = scan()
    }

    /** Copies a picked photo (downscaled) so the drawing keeps working after the picker grant ends. */
    suspend fun importPhoto(ctx: Context, id: Long, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var sample = 1
            while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= 1600) sample *= 2
            val b = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return@runCatching false
            photoFile(id).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        }.getOrDefault(false)
    }
}
