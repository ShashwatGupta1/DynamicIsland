package com.shashwat.island.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.shashwat.island.core.EventKind
import com.shashwat.island.core.IslandBus
import com.shashwat.island.data.IslandSettings
import com.shashwat.island.data.SettingsRepo
import com.shashwat.island.services.SystemEventMonitor
import com.shashwat.island.ui.IslandRoot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class IslandService : Service(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val vmStore = ViewModelStore()
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = vmStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var wm: WindowManager
    private var view: ComposeView? = null
    private var params: WindowManager.LayoutParams? = null
    private var settings = IslandSettings()
    private var shrinkJob: Job? = null
    private var monitor: SystemEventMonitor? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        startForegroundCompat()

        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        running = true

        scope.launch {
            SettingsRepo.flow(this@IslandService).collectLatest { s ->
                settings = s
                IslandBus.disabledKinds = s.disabledKinds.mapNotNull {
                    runCatching { EventKind.valueOf(it) }.getOrNull()
                }.toSet()
                if (!s.enabled) { stopSelf(); return@collectLatest }
                applyLayout()
            }
        }
        scope.launch {
            IslandController.expanded.collectLatest { exp ->
                shrinkJob?.cancel()
                if (exp) applyLayout() else {
                    // keep the window large until the collapse animation has played
                    shrinkJob = launch { delay((450 / settings.animSpeed).toLong()); applyLayout() }
                }
            }
        }
        scope.launch { IslandController.hidden.collectLatest { applyLayout() } }
        scope.launch { IslandController.needsInput.collectLatest { applyLayout() } }
        // When nothing is showing the window must not swallow touches meant for the app underneath.
        scope.launch { IslandBus.activities.collectLatest { applyLayout() } }

        if (Settings.canDrawOverlays(this)) attach()
        monitor = SystemEventMonitor(this).also { it.start() }
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    private fun attach() {
        if (view != null) return
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        params = lp
        val cv = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@IslandService)
            setViewTreeSavedStateRegistryOwner(this@IslandService)
            setViewTreeViewModelStoreOwner(this@IslandService)
            setContent { IslandRoot() }
        }
        view = cv
        runCatching { wm.addView(cv, lp) }
        applyLayout()
    }

    private fun applyLayout() {
        val lp = params ?: return
        val v = view ?: return
        val d = resources.displayMetrics.density
        val land = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val big = IslandController.expanded.value || shrinkJob?.isActive == true
        val w = if (big) settings.expandedW else settings.compactW
        val h = if (big) settings.expandedH else settings.compactH
        // Window is a little larger than the pill so glow and shadow are not clipped.
        lp.width = ((w + 32) * d).toInt()
        lp.height = ((h + 32) * d).toInt()
        lp.x = (settings.xOffset * d).toInt()
        lp.y = ((settings.topMargin + (if (land) settings.landscapeYOffset else settings.yOffset)) * d).toInt()
        val idle = IslandBus.activities.value.isEmpty()
        var f = lp.flags
        f = if (idle) f or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else f and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        f = if (IslandController.needsInput.value) f and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            else f or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        lp.flags = f
        v.visibility = if (IslandController.hidden.value) View.GONE else View.VISIBLE
        runCatching { wm.updateViewLayout(v, lp) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyLayout()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Settings.canDrawOverlays(this)) attach()   // handles permission granted after start
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Dynamic Island running", NotificationManager.IMPORTANCE_MIN)
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Dynamic Island is running")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else startForeground(1, n)
    }

    override fun onDestroy() {
        running = false
        monitor?.stop()
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        vmStore.clear()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL = "island_fg"
        @Volatile var running = false
        fun start(c: Context) {
            val i = Intent(c, IslandService::class.java)
            c.startForegroundService(i)
        }
        fun stop(c: Context) { c.stopService(Intent(c, IslandService::class.java)) }
    }
}
