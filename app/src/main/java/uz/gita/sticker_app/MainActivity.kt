package uz.gita.sticker_app

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import uz.gita.sticker_app.ads.Ads
import uz.gita.sticker_app.draw.Paper
import uz.gita.sticker_app.ui.CanvasScreen
import uz.gita.sticker_app.ui.CanvasViewModel
import uz.gita.sticker_app.ui.Export
import uz.gita.sticker_app.ui.GalleryScreen
import uz.gita.sticker_app.ui.SketchTheme
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {
    private var permissionResult: ((Boolean) -> Unit)? = null
    private val askWrite = registerForActivityResult(ActivityResultContracts.RequestPermission()) { permissionResult?.invoke(it) }

    private suspend fun canWrite(): Boolean {
        if (Build.VERSION.SDK_INT >= 29) return true
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) return true
        return suspendCancellableCoroutine { c -> permissionResult = { c.resume(it) }; askWrite.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        Ads.start(this)
        setContent {
            SketchTheme {
                val nav = rememberNavController()
                val scope = rememberCoroutineScope()
                val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri == null) return@rememberLauncherForActivityResult
                    val id = System.currentTimeMillis()
                    scope.launch {
                        if (app.store.importPhoto(this@MainActivity, id, uri)) nav.navigate("draw/$id/${Paper.Photo.name}")
                    }
                }
                NavHost(nav, "gallery", enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
                    composable("gallery") {
                        GalleryScreen(
                            onNew = { p ->
                                if (p == Paper.Photo) pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                else nav.navigate("draw/${System.currentTimeMillis()}/${p.name}")
                            },
                            onOpen = { nav.navigate("draw/$it/${Paper.White.name}") },
                        )
                    }
                    composable("draw/{id}/{paper}", listOf(navArgument("id") { type = NavType.LongType })) { e ->
                        val id = e.arguments!!.getLong("id")
                        val paper = Paper.valueOf(e.arguments!!.getString("paper")!!)
                        val application = LocalContext.current.applicationContext as Application
                        val vm: CanvasViewModel = viewModel { CanvasViewModel(application, id, paper) }
                        CanvasScreen(vm, onBack = { nav.popBackStack() }, onSave = { bmp ->
                            val ok = canWrite() && withContext(Dispatchers.IO) { Export.toGallery(this@MainActivity, bmp) } != null
                            Toast.makeText(this@MainActivity, if (ok) R.string.saved else R.string.save_failed, Toast.LENGTH_SHORT).show()
                            ok
                        })
                    }
                }
            }
        }
    }
}
