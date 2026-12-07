package uz.gita.sticker_app

import android.app.Application
import android.content.Context
import uz.gita.sticker_app.draw.DrawingStore

class App : Application() {
    val store by lazy { DrawingStore(this) }
}

val Context.app get() = applicationContext as App
