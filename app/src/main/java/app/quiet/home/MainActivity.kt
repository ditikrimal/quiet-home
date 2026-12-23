package app.quiet.home

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.quiet.home.ui.HomeScreen
import app.quiet.home.data.HostedWidgets
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import app.quiet.home.ui.IdleVeil

class MainActivity : ComponentActivity() {
    private val vm: HomeViewModel by viewModels()
    /** photo tile: pick pictures, then copy + treat them off the main thread */
    private val photoPicker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) Thread { app.quiet.home.data.Photos.add(this, uris) }.start()
    }
    private val bindLauncher = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
        vm.onBindResult(it.resultCode == RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.quiet.home.data.Backdrop.start(this)
        enableEdgeToEdge()
        // a launcher never closes on back
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    vm.openFolder.value != null -> vm.openFolder.value = null
                    vm.settingsOpen.value -> vm.settingsOpen.value = false
                    vm.drawerOpen.value -> vm.drawerOpen.value = false
                    else -> vm.editing.value = false
                }
            }
        })
        feed = app.quiet.home.data.Feed(this).also { app.quiet.home.data.Feed.current = it; it.connect() }
        setContent { HomeScreen(vm); IdleVeil(window) }
        app.quiet.home.data.Photos.start(this)
        lifecycleScope.launch {
            app.quiet.home.data.Photos.pickRequests.collect {
                runCatching { photoPicker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            }
        }
        lifecycleScope.launch {
            vm.widgetRequests.collect { r ->
                when (r) {
                    is HomeViewModel.WidgetRequest.Bind -> runCatching { bindLauncher.launch(r.intent) }.onFailure { vm.onBindResult(false) }
                    is HomeViewModel.WidgetRequest.Configure -> runCatching {
                        HostedWidgets.host.startAppWidgetConfigureActivityForResult(this@MainActivity, r.id, 0, REQ_CONFIGURE, null)
                    }.onFailure { vm.onConfigureResult(true) } // configure screen can't start: place the widget anyway
                }
            }
        }
    }

    /** Every touch counts as use; the one that wakes a black screen does nothing else, so it can't open an app. */
    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean =
        if (app.quiet.home.ui.Idle.touch(ev)) true else super.dispatchTouchEvent(ev)
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); app.quiet.home.ui.Idle.inFront(hasFocus) }

    private var feed: app.quiet.home.data.Feed? = null
    override fun onAttachedToWindow() { super.onAttachedToWindow(); feed?.windowAttached() }
    override fun onResume() { super.onResume(); feed?.setState(3) }
    override fun onPause() { super.onPause(); feed?.setState(1) }
    override fun onDestroy() {
        feed?.detach(isChangingConfigurations); feed?.disconnect()
        if (app.quiet.home.data.Feed.current === feed) app.quiet.home.data.Feed.current = null
        super.onDestroy()
    }

    private var away = false
    override fun onStart() {
        super.onStart(); HostedWidgets.startListening()
        // back from an app: home rises back in and its items replay their entrance
        if (away || app.quiet.home.ui.Motion.launching.value) { app.quiet.home.ui.Motion.homeEnter.value++; app.quiet.home.data.Photos.advance() }
        app.quiet.home.ui.Motion.launching.value = false
        away = false
    }
    override fun onStop() { super.onStop(); HostedWidgets.stopListening(); away = true; feed?.setState(0) }

    @Deprecated("AppWidgetHost only offers the old result API for configure screens")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        @Suppress("DEPRECATION") super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CONFIGURE) vm.onConfigureResult(resultCode == RESULT_OK)
    }

    private companion object { const val REQ_CONFIGURE = 51 }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // Home pressed while already home: leave edit mode and go back to the first page
        if (intent.hasCategory(android.content.Intent.CATEGORY_HOME)) { feed?.close(); vm.homePressed.tryEmit(Unit) }
    }
}
