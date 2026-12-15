package com.example.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.GameProfile
import com.example.data.model.GlobalTurboSettings
import com.example.data.model.InstalledAppInfo
import com.example.data.model.SidebarEdge
import com.example.data.model.TurboProfileMode
import com.example.data.model.TurboSessionStatus
import com.example.data.model.VoicePreset
import com.example.data.repository.TurboPreferencesRepository
import com.example.data.system.MemoryCleaner
import com.example.data.system.SystemControlManager
import com.example.data.system.SystemTelemetryMonitor
import com.example.data.system.TurboSoundEngine
import com.example.data.system.VoiceChangerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object GameTurboSessionState {
    private val _status = MutableStateFlow(TurboSessionStatus())
    val status: StateFlow<TurboSessionStatus> = _status.asStateFlow()

    internal fun update(transform: (TurboSessionStatus) -> TurboSessionStatus) {
        _status.value = transform(_status.value)
    }
}

private enum class SidebarPage {
    MAIN,
    VOICE_DSP,
    QUICK_APPS,
    AUDIO
}

/**
 * Custom Canvas speedometer / tachometer gauge View for live FPS in the floating sidebar & launch HUD.
 */
private class SidebarSpeedometerView(context: Context) : View(context) {
    private var currentFps: Int = 60
    private var maxFps: Int = 120
    private var redMode: Boolean = false
    private var labelText: String = "FPS"

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#243044")
    }
    private val redlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
        color = Color.parseColor("#55FF3D57")
    }
    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val valueTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
        color = Color.parseColor("#94A3B8")
    }
    private val arcBounds = RectF()

    fun updateReading(fps: Int, maxScaleFps: Int, performanceRed: Boolean, label: String = "FPS") {
        currentFps = fps.coerceAtLeast(0)
        maxFps = maxScaleFps.coerceAtLeast(60)
        redMode = performanceRed
        labelText = label
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val dim = minOf(w, h)
        if (dim <= 0f) return

        val strokeW = dim * 0.11f
        val pad = strokeW * 1.1f
        val left = (w - dim) / 2f + pad
        val top = (h - dim) / 2f + pad
        arcBounds.set(left, top, left + dim - pad * 2f, top + dim - pad * 2f)

        trackPaint.strokeWidth = strokeW
        redlinePaint.strokeWidth = strokeW * 0.55f
        activePaint.strokeWidth = strokeW
        needlePaint.strokeWidth = (dim * 0.045f).coerceAtLeast(2.5f)

        val accentColor = Color.parseColor(if (redMode) "#FF3D57" else "#00E5FF")
        val sweepColor = Color.parseColor(if (redMode) "#FF3D57" else "#00E676")
        activePaint.color = sweepColor
        needlePaint.color = accentColor
        hubPaint.color = accentColor

        val startAngle = 145f
        val totalSweep = 250f
        val frac = (currentFps.toFloat() / maxFps.toFloat()).coerceIn(0f, 1f)

        canvas.drawArc(arcBounds, startAngle, totalSweep, false, trackPaint)
        canvas.drawArc(arcBounds, startAngle + totalSweep * 0.78f, totalSweep * 0.22f, false, redlinePaint)
        canvas.drawArc(arcBounds, startAngle, (totalSweep * frac).coerceAtLeast(5f), false, activePaint)

        val cx = w / 2f
        val cy = h / 2f
        val outerR = (dim / 2f) - pad - strokeW * 0.8f
        val ticks = 8
        for (i in 0..ticks) {
            val f = i.toFloat() / ticks
            val deg = startAngle + totalSweep * f
            val rad = deg * (PI / 180.0)
            val innerR = outerR - strokeW * 0.7f
            tickPaint.strokeWidth = if (i % 2 == 0) 2.5f else 1.5f
            tickPaint.color = if (f <= frac) accentColor else Color.parseColor("#475569")
            canvas.drawLine(
                cx + (cos(rad) * innerR).toFloat(),
                cy + (sin(rad) * innerR).toFloat(),
                cx + (cos(rad) * outerR).toFloat(),
                cy + (sin(rad) * outerR).toFloat(),
                tickPaint
            )
        }

        val needleRad = (startAngle + totalSweep * frac) * (PI / 180.0)
        val needleLen = outerR * 0.78f
        canvas.drawLine(
            cx,
            cy,
            cx + (cos(needleRad) * needleLen).toFloat(),
            cy + (sin(needleRad) * needleLen).toFloat(),
            needlePaint
        )
        canvas.drawCircle(cx, cy, strokeW * 0.35f, hubPaint)

        valueTextPaint.textSize = dim * 0.23f
        valueTextPaint.color = if (redMode) Color.parseColor("#FF3D57") else Color.parseColor("#F2F6FC")
        labelTextPaint.textSize = dim * 0.13f
        canvas.drawText("$currentFps", cx, cy + dim * 0.26f, valueTextPaint)
        canvas.drawText(labelText, cx, cy + dim * 0.40f, labelTextPaint)
    }
}

class GameTurboOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var repository: TurboPreferencesRepository
    private lateinit var controlManager: SystemControlManager
    private lateinit var telemetryMonitor: SystemTelemetryMonitor
    private lateinit var memoryCleaner: MemoryCleaner
    private lateinit var windowManager: WindowManager

    private var pinnedPackages: Set<String> = emptySet()
    private var gameProfiles: Map<String, GameProfile> = emptyMap()
    private var globalSettings: GlobalTurboSettings = GlobalTurboSettings()
    private var quickAppPackages: List<String> = emptyList()
    private var cachedInstalledApps: List<InstalledAppInfo> = emptyList()

    private var monitorJob: Job? = null
    private var panelRefreshJob: Job? = null
    private var bannerHideJob: Job? = null

    private var lastDetectedForegroundPkg: String? = null
    private var lastActivatedGamePkg: String? = null
    private var previewOverlayActive: Boolean = false

    // Overlay Views (STRICTLY 2 panels total: rail + mainBox)
    private var edgeHandleView: View? = null
    private var slimEdgePillView: View? = null
    private var edgeHandleParams: WindowManager.LayoutParams? = null
    private var sidebarScrimView: FrameLayout? = null
    private var sidebarRootView: LinearLayout? = null
    private var appsRailCardView: LinearLayout? = null
    private var quickAppsRailList: LinearLayout? = null
    private var mainBarCardView: LinearLayout? = null

    // Inline pages inside mainBarCardView
    private var currentPage: SidebarPage = SidebarPage.MAIN
    private var pageMainContainer: LinearLayout? = null
    private var pageVoiceContainer: LinearLayout? = null
    private var pageQuickAppsContainer: LinearLayout? = null
    private var pageAudioContainer: LinearLayout? = null

    private var activationBannerView: View? = null
    private var sidebarExpanded: Boolean = false
    private var handleOffsetY: Int = 360

    private var liveOverlayFps: Int = 60
    private var fpsCallback: Choreographer.FrameCallback? = null

    // Main page refs
    private var tvGameTitle: TextView? = null
    private var tvFeedbackBanner: TextView? = null
    private var ivSettingsBtn: ImageView? = null
    private var sidebarSpeedometer: SidebarSpeedometerView? = null
    private var statsStripCard: LinearLayout? = null
    private var tvHeatStat: TextView? = null
    private var tvRamStat: TextView? = null

    private var perfSwitchBanner: LinearLayout? = null
    private var ivPerfIcon: ImageView? = null
    private var tvPerfTitle: TextView? = null
    private var tvPerfSub: TextView? = null

    private var tileClean: ActionTileRefs? = null
    private var tileRecord: ActionTileRefs? = null
    private var tileVoice: ActionTileRefs? = null
    private var tileVolume: ActionTileRefs? = null
    private var tileDnd: ActionTileRefs? = null
    private var tileFps: ActionTileRefs? = null

    // Inline Voice DSP page refs
    private val voiceButtons = mutableMapOf<VoicePreset, LinearLayout>()
    private var btnVoiceTrial: LinearLayout? = null
    private var ivVoiceTrialIcon: ImageView? = null
    private var tvVoiceTrialLabel: TextView? = null
    private var voiceLevelBar: ProgressBar? = null

    // Inline Quick Apps (20-app drag-and-drop & picker) page refs
    private var tvQuickAppsHeader: TextView? = null
    private var quickAppsScroll: ScrollView? = null
    private var quickAppsManagerList: LinearLayout? = null
    private val pinnedRowViews = mutableListOf<LinearLayout>()
    private val pinnedRowPackages = mutableListOf<String>()

    // Inline Audio page refs
    private var seekVolumeInline: SeekBar? = null
    private var tvVolumeInlinePct: TextView? = null

    private data class ActionTileRefs(
        val root: LinearLayout,
        val icon: ImageView,
        val title: TextView,
        val sub: TextView
    )

    override fun onCreate() {
        super.onCreate()
        repository = TurboPreferencesRepository(this)
        controlManager = SystemControlManager(this)
        telemetryMonitor = SystemTelemetryMonitor(this)
        memoryCleaner = MemoryCleaner(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        observePreferences()
        serviceScope.launch {
            cachedInstalledApps = telemetryMonitor.loadLaunchableApps()
            repository.ensureDefaultSidebarQuickApps(cachedInstalledApps.take(6).map { it.packageName })
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForegroundNotification("Standby — Watching for game launches")

        when (intent?.action) {
            ACTION_STOP_MONITOR -> {
                previewOverlayActive = false
                removeAllOverlayViews()
                GameTurboSessionState.update { TurboSessionStatus() }
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_GAME_LAUNCHED -> {
                val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME)
                val label = intent.getStringExtra(EXTRA_APP_LABEL)
                if (!pkg.isNullOrBlank()) {
                    val resolvedLabel = label ?: resolveAppLabel(pkg)
                    lastActivatedGamePkg = pkg
                    activateTurboForGame(pkg, resolvedLabel)
                }
            }
            ACTION_SHOW_PREVIEW -> {
                previewOverlayActive = true
                GameTurboSessionState.update {
                    it.copy(serviceRunning = true, previewOverlayActive = true)
                }
                if (Settings.canDrawOverlays(this)) {
                    showActivationBanner("GAME TURBO ACTIVE", "Drag thin edge bar inward")
                    showEdgeHandleIfNeeded()
                }
            }
            ACTION_HIDE_PREVIEW -> {
                previewOverlayActive = false
                GameTurboSessionState.update { it.copy(previewOverlayActive = false) }
                if (!GameTurboSessionState.status.value.turboActivated) {
                    removeAllOverlayViews()
                }
            }
            ACTION_REFRESH_EDGE -> {
                if (edgeHandleView != null || sidebarExpanded) {
                    val wasExpanded = sidebarExpanded
                    removeAllOverlayViews()
                    if (Settings.canDrawOverlays(this) &&
                        (previewOverlayActive || GameTurboSessionState.status.value.turboActivated)
                    ) {
                        showEdgeHandleIfNeeded()
                        if (wasExpanded) expandCompactSidebar()
                    }
                }
            }
            else -> {
                GameTurboSessionState.update { it.copy(serviceRunning = true) }
            }
        }

        startForegroundDetectionLoop()
        return START_STICKY
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        panelRefreshJob?.cancel()
        bannerHideJob?.cancel()
        stopFpsTracking()
        removeAllOverlayViews()
        GameTurboSessionState.update { TurboSessionStatus() }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun accentHex(): String = if (globalSettings.performanceModeEnabled) "#FF3D57" else "#00E5FF"
    private fun accentSoftBgHex(): String = if (globalSettings.performanceModeEnabled) "#3A101B" else "#103542"

    private fun observePreferences() {
        serviceScope.launch {
            repository.pinnedPackagesFlow.collectLatest { pkgs -> pinnedPackages = pkgs }
        }
        serviceScope.launch {
            repository.gameProfilesFlow.collectLatest { profiles -> gameProfiles = profiles }
        }
        serviceScope.launch {
            repository.sidebarQuickAppsFlow.collectLatest { quickApps ->
                quickAppPackages = quickApps
                if (sidebarExpanded) {
                    rebuildQuickAppsRail()
                    if (currentPage == SidebarPage.QUICK_APPS) {
                        rebuildQuickAppsManagerList()
                    }
                }
            }
        }
        serviceScope.launch {
            repository.globalSettingsFlow.collectLatest { settings ->
                val edgeChanged = globalSettings.sidebarEdge != settings.sidebarEdge
                globalSettings = settings
                updateEdgeHandleColor()
                if (edgeChanged && (edgeHandleView != null || sidebarExpanded)) {
                    val wasExpanded = sidebarExpanded
                    removeAllOverlayViews()
                    if (Settings.canDrawOverlays(this@GameTurboOverlayService) &&
                        (previewOverlayActive || GameTurboSessionState.status.value.turboActivated)
                    ) {
                        showEdgeHandleIfNeeded()
                        if (wasExpanded) expandCompactSidebar()
                    }
                } else if (sidebarExpanded) {
                    refreshCompactSidebar()
                }
            }
        }
    }

    private fun updateEdgeHandleColor() {
        val pill = slimEdgePillView ?: return
        val density = resources.displayMetrics.density
        pill.background = GradientDrawable().apply {
            setColor(Color.parseColor(if (globalSettings.performanceModeEnabled) "#CCFF3D57" else "#9900E5FF"))
            setStroke((0.8f * density).toInt(), Color.parseColor("#550B0E14"))
            cornerRadius = 4 * density
        }
    }

    private fun startForegroundDetectionLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            while (isActive) {
                if (controlManager.isUsageStatsGranted() && globalSettings.autoDetectGames) {
                    val fgPkg = queryCurrentForegroundPackage()
                    if (!fgPkg.isNullOrBlank()) {
                        handleForegroundPackage(fgPkg)
                    }
                }
                delay(900L)
            }
        }
    }

    private fun queryCurrentForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 15_000L
        val events = usm.queryEvents(startTime, endTime)
        val event = UsageEvents.Event()
        var latestPkg = lastDetectedForegroundPkg
        var latestTs = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            if (isForegroundEvent && event.timeStamp >= latestTs) {
                latestTs = event.timeStamp
                latestPkg = event.packageName
            }
        }
        lastDetectedForegroundPkg = latestPkg
        return latestPkg
    }

    private fun handleForegroundPackage(pkg: String) {
        if (pkg == packageName || pkg == "com.android.systemui") return

        val isTrackedGame = pkg in pinnedPackages
        if (isTrackedGame) {
            val label = resolveAppLabel(pkg)
            if (lastActivatedGamePkg != pkg) {
                lastActivatedGamePkg = pkg
                activateTurboForGame(pkg, label)
            } else {
                if (Settings.canDrawOverlays(this)) {
                    showEdgeHandleIfNeeded()
                }
                GameTurboSessionState.update {
                    it.copy(
                        serviceRunning = true,
                        detectedPackageName = pkg,
                        detectedAppLabel = label,
                        turboActivated = true,
                        isOverlayVisible = edgeHandleView != null || sidebarExpanded
                    )
                }
            }
        } else if (lastActivatedGamePkg != null) {
            lastActivatedGamePkg = null
            val currentLabel = resolveAppLabel(pkg)
            if (!previewOverlayActive) {
                removeAllOverlayViews()
            }
            ensureForegroundNotification("Standby — Watching for game launches")
            GameTurboSessionState.update {
                it.copy(
                    serviceRunning = true,
                    detectedPackageName = pkg,
                    detectedAppLabel = currentLabel,
                    turboActivated = false,
                    activatedAtMillis = null,
                    isOverlayVisible = edgeHandleView != null || sidebarExpanded
                )
            }
        } else {
            val currentLabel = resolveAppLabel(pkg)
            GameTurboSessionState.update {
                it.copy(
                    serviceRunning = true,
                    detectedPackageName = pkg,
                    detectedAppLabel = currentLabel,
                    turboActivated = false,
                    isOverlayVisible = edgeHandleView != null || sidebarExpanded
                )
            }
        }
    }

    private fun activateTurboForGame(pkg: String, label: String) {
        val profile = gameProfiles[pkg]
        val mode = if (globalSettings.performanceModeEnabled) {
            TurboProfileMode.ESPORTS
        } else {
            profile?.profileMode ?: globalSettings.activeMode
        }

        if (globalSettings.autoApplyProfileOnLaunch) {
            val targetVol = profile?.mediaVolumePercent ?: mode.defaultVolumePercent
            controlManager.setMediaVolumePercent(targetVol)
            val enableDnd = profile?.enableDndOnLaunch ?: mode.defaultDnd
            if (enableDnd && controlManager.isDndAccessGranted()) {
                controlManager.setDndEnabled(true)
            }
        }

        if (globalSettings.autoCleanOnGameLaunch || globalSettings.performanceModeEnabled) {
            serviceScope.launch {
                memoryCleaner.cleanMemoryAndCache(protectedPackages = setOf(pkg))
            }
        }

        if (globalSettings.launchSoundEnabled) {
            TurboSoundEngine.playTurboRev(this)
        }

        val maxSupported = telemetryMonitor.readSnapshot().supportedRefreshRates.maxOrNull() ?: 60
        val targetFps = when {
            globalSettings.performanceModeEnabled -> maxSupported
            (profile?.targetFps ?: 0) > 0 -> profile?.targetFps ?: maxSupported
            globalSettings.targetFpsLock > 0 -> globalSettings.targetFpsLock
            else -> mode.preferredFps
        }.coerceAtMost(maxSupported)

        if (Settings.canDrawOverlays(this)) {
            showActivationBanner("GAME TURBO • $label", "${mode.title.uppercase()} • $targetFps FPS", targetFps, maxSupported)
            showEdgeHandleIfNeeded()
        }

        ensureForegroundNotification("Turbo Active: $label (${mode.title})")
        GameTurboSessionState.update {
            it.copy(
                serviceRunning = true,
                detectedPackageName = pkg,
                detectedAppLabel = label,
                turboActivated = true,
                activatedAtMillis = System.currentTimeMillis(),
                isOverlayVisible = edgeHandleView != null || sidebarExpanded
            )
        }
    }

    /**
     * Animated Game Launch HUD with sweeping Speedometer Tachometer Needle + Exhaust Roar sound sync.
     */
    private fun showActivationBanner(
        title: String,
        subtitle: String,
        targetFps: Int = 120,
        maxScaleFps: Int = 120
    ) {
        if (!Settings.canDrawOverlays(this)) return
        bannerHideJob?.cancel()
        activationBannerView?.let { runCatching { windowManager.removeView(it) } }
        activationBannerView = null

        val density = resources.displayMetrics.density
        val isPerfRed = globalSettings.performanceModeEnabled
        val borderHex = accentHex()

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F00B0E14"))
                setStroke((1.6f * density).toInt(), Color.parseColor(borderHex))
                cornerRadius = 24 * density
            }
            setPadding((14 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), (8 * density).toInt())
        }

        val hudGauge = SidebarSpeedometerView(this).apply {
            updateReading(0, maxScaleFps, isPerfRed, "REV")
        }
        card.addView(hudGauge, LinearLayout.LayoutParams((48 * density).toInt(), (48 * density).toInt()))

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = (10 * density).toInt() }
        }
        val tvTitle = TextView(this).apply {
            text = title
            setTextColor(Color.parseColor(borderHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
        }
        val tvSub = TextView(this).apply {
            text = subtitle
            setTextColor(Color.parseColor("#00E676"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.MONOSPACE
        }
        textCol.addView(tvTitle)
        textCol.addView(tvSub)
        card.addView(textCol)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (32 * density).toInt()
        }

        runCatching {
            windowManager.addView(card, params)
            activationBannerView = card
            card.translationY = -90 * density
            card.alpha = 0f
            card.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(260L)
                .setInterpolator(DecelerateInterpolator())
                .start()

            // Sweep tachometer needle smoothly from 0 -> targetFps
            ValueAnimator.ofInt(0, targetFps).apply {
                duration = 950L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    hudGauge.updateReading(anim.animatedValue as Int, maxScaleFps, isPerfRed, "FPS")
                }
                start()
            }

            bannerHideJob = serviceScope.launch {
                delay(2200L)
                card.animate()
                    .translationY(-60 * density)
                    .alpha(0f)
                    .setDuration(250L)
                    .withEndAction {
                        runCatching { windowManager.removeView(card) }
                        if (activationBannerView === card) activationBannerView = null
                    }
                    .start()
            }
        }
    }

    /**
     * Ultra-thin translucent edge handle (4dp visual indicator).
     * NEVER opens on tap/click — ONLY opens on intentional inward horizontal drag!
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun showEdgeHandleIfNeeded() {
        if (edgeHandleView != null || !Settings.canDrawOverlays(this)) return

        val isLeft = globalSettings.sidebarEdge == SidebarEdge.LEFT
        val density = resources.displayMetrics.density
        val touchWidth = (12 * density).toInt()
        val handleHeight = (58 * density).toInt()

        val container = FrameLayout(this)
        val slimPill = View(this).apply {
            alpha = 0.68f
        }.also { slimEdgePillView = it }
        updateEdgeHandleColor()

        val pillLp = FrameLayout.LayoutParams(
            (4 * density).toInt(),
            (44 * density).toInt()
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or if (isLeft) Gravity.START else Gravity.END
            if (isLeft) marginStart = (1.5f * density).toInt() else marginEnd = (1.5f * density).toInt()
        }
        container.addView(slimPill, pillLp)

        val params = WindowManager.LayoutParams(
            touchWidth,
            handleHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or if (isLeft) Gravity.START else Gravity.END
            x = 0
            y = handleOffsetY
        }

        var downRawX = 0f
        var downRawY = 0f
        var initialY = handleOffsetY
        var openedByDrag = false

        container.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    initialY = params.y
                    openedByDrag = false
                    slimPill.animate().alpha(1f).scaleX(1.3f).setDuration(80L).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    val draggedInward = if (isLeft) dx > 28 * density else dx < -28 * density
                    if (draggedInward && abs(dx) > abs(dy) * 1.15f) {
                        if (!openedByDrag) {
                            openedByDrag = true
                            slimPill.animate().alpha(0.68f).scaleX(1f).setDuration(80L).start()
                            expandCompactSidebar()
                        }
                        return@setOnTouchListener true
                    }
                    if (!openedByDrag && abs(dy) > 12 * density && abs(dy) > abs(dx)) {
                        val screenHeight = resources.displayMetrics.heightPixels
                        params.y = (initialY + dy.toInt()).coerceIn(80, screenHeight - handleHeight - 80)
                        handleOffsetY = params.y
                        runCatching { windowManager.updateViewLayout(container, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    slimPill.animate().alpha(0.68f).scaleX(1f).setDuration(120L).start()
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(container, params)
            edgeHandleView = container
            edgeHandleParams = params
            GameTurboSessionState.update { it.copy(isOverlayVisible = true) }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun expandCompactSidebar() {
        if (sidebarExpanded || !Settings.canDrawOverlays(this)) return
        sidebarExpanded = true
        currentPage = SidebarPage.MAIN
        edgeHandleView?.visibility = View.INVISIBLE
        startFpsTracking()

        val isLeft = globalSettings.sidebarEdge == SidebarEdge.LEFT
        val density = resources.displayMetrics.density
        val barWidth = (224 * density).toInt()

        val scrim = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#4D000000"))
        }

        val containerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // PANEL 1: Slim Scrollable Quick-Apps Rail (up to 20 customizable apps + "+" icon at bottom)
        val appsRailCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = roundRectDrawable("#F00C111A", "#283449", 16 * density)
            setPadding((6 * density).toInt(), (8 * density).toInt(), (6 * density).toInt(), (8 * density).toInt())
        }.also { appsRailCardView = it }

        val appsScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                (44 * density).toInt(),
                (276 * density).toInt()
            )
        }
        val appsColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }.also { quickAppsRailList = it }
        appsScroll.addView(appsColumn)
        appsRailCard.addView(appsScroll)

        // PANEL 2: Main Game Turbo Box (holds MAIN, VOICE_DSP, QUICK_APPS, AUDIO inline — NO 3rd side panel!)
        val mainBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundRectDrawable("#F20C111A", accentHex(), 18 * density)
            setPadding((10 * density).toInt(), (10 * density).toInt(), (10 * density).toInt(), (10 * density).toInt())
        }.also { mainBarCardView = it }

        // Build all 4 inline pages inside mainBar
        val pageMain = buildMainPage(density).also { pageMainContainer = it }
        val pageVoice = buildInlineVoicePage(density).also {
            pageVoiceContainer = it
            it.visibility = View.GONE
        }
        val pageQuickApps = buildInlineQuickAppsPage(density).also {
            pageQuickAppsContainer = it
            it.visibility = View.GONE
        }
        val pageAudio = buildInlineAudioPage(density).also {
            pageAudioContainer = it
            it.visibility = View.GONE
        }

        mainBar.addView(pageMain)
        mainBar.addView(pageVoice)
        mainBar.addView(pageQuickApps)
        mainBar.addView(pageAudio)

        val railLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            if (isLeft) marginEnd = (6 * density).toInt() else marginStart = (6 * density).toInt()
        }
        val barLp = LinearLayout.LayoutParams(barWidth, LinearLayout.LayoutParams.WRAP_CONTENT)

        if (isLeft) {
            containerRow.addView(appsRailCard, railLp)
            containerRow.addView(mainBar, barLp)
        } else {
            containerRow.addView(mainBar, barLp)
            containerRow.addView(appsRailCard, railLp)
        }

        // Swipe sidebar back toward the edge to close
        var panelDownX = 0f
        mainBar.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    panelDownX = event.rawX
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - panelDownX
                    val swipedBack = if (isLeft) dx < -42 * density else dx > 42 * density
                    if (swipedBack) collapseCompactSidebar()
                    true
                }
                else -> false
            }
        }

        scrim.setOnClickListener { collapseCompactSidebar() }

        val rowLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or if (isLeft) Gravity.START else Gravity.END
            if (isLeft) marginStart = (8 * density).toInt() else marginEnd = (8 * density).toInt()
        }
        scrim.addView(containerRow, rowLp)

        val scrimParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            windowManager.addView(scrim, scrimParams)
            sidebarScrimView = scrim
            sidebarRootView = containerRow

            val startTx = if (isLeft) -280f * density else 280f * density
            containerRow.translationX = startTx
            containerRow.alpha = 0f
            containerRow.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(200L)
                .setInterpolator(DecelerateInterpolator())
                .start()

            rebuildQuickAppsRail()
            refreshCompactSidebar()
            startPanelTelemetryLoop()
        }.onFailure {
            sidebarExpanded = false
            stopFpsTracking()
            edgeHandleView?.visibility = View.VISIBLE
        }
    }

    private fun switchSidebarPage(target: SidebarPage) {
        currentPage = target
        pageMainContainer?.visibility = if (target == SidebarPage.MAIN) View.VISIBLE else View.GONE
        pageVoiceContainer?.visibility = if (target == SidebarPage.VOICE_DSP) View.VISIBLE else View.GONE
        pageQuickAppsContainer?.visibility = if (target == SidebarPage.QUICK_APPS) View.VISIBLE else View.GONE
        pageAudioContainer?.visibility = if (target == SidebarPage.AUDIO) View.VISIBLE else View.GONE

        if (target == SidebarPage.QUICK_APPS) {
            rebuildQuickAppsManagerList()
        }
        refreshCompactSidebar()
    }

    private fun buildBackHeader(titleText: String, density: Float): LinearLayout {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (8 * density).toInt() }
        }

        val backBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundRectDrawable("#182232", "#2D3D56", 10 * density)
            setPadding((7 * density).toInt(), (5 * density).toInt(), (9 * density).toInt(), (5 * density).toInt())
            setOnClickListener { switchSidebarPage(SidebarPage.MAIN) }
        }
        val arrowIv = ImageView(this).apply {
            setImageResource(R.drawable.ic_turbo_back)
            setColorFilter(Color.parseColor(accentHex()))
            contentDescription = "Back"
        }
        val backTv = TextView(this).apply {
            text = "Back"
            setTextColor(Color.parseColor("#F2F6FC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = (4 * density).toInt() }
        }
        backBtn.addView(arrowIv, LinearLayout.LayoutParams((14 * density).toInt(), (14 * density).toInt()))
        backBtn.addView(backTv)

        val titleTv = TextView(this).apply {
            text = titleText
            setTextColor(Color.parseColor(accentHex()))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        if (titleText.startsWith("APPS")) {
            tvQuickAppsHeader = titleTv
        }

        header.addView(backBtn)
        header.addView(titleTv)
        return header
    }

    private fun buildMainPage(density: Float): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            // Header Row (Game Title + Vector Settings Gear)
            val headerRow = LinearLayout(this@GameTurboOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val titleCol = LinearLayout(this@GameTurboOverlayService).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val gameNameTv = TextView(this@GameTurboOverlayService).apply {
                text = GameTurboSessionState.status.value.detectedAppLabel ?: "Game Turbo"
                setTextColor(Color.parseColor("#F2F6FC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }.also { tvGameTitle = it }

            val feedbackTv = TextView(this@GameTurboOverlayService).apply {
                text = "TURBO READY"
                setTextColor(Color.parseColor("#00E676"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                typeface = Typeface.MONOSPACE
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }.also { tvFeedbackBanner = it }

            titleCol.addView(gameNameTv)
            titleCol.addView(feedbackTv)

            val settingsBtn = ImageView(this@GameTurboOverlayService).apply {
                setImageResource(R.drawable.ic_turbo_settings)
                setColorFilter(Color.parseColor(accentHex()))
                setPadding((7 * density).toInt(), (7 * density).toInt(), (7 * density).toInt(), (7 * density).toInt())
                background = roundRectDrawable("#182232", "#2D3D56", 10 * density)
                contentDescription = "Settings"
                setOnClickListener {
                    collapseCompactSidebar()
                    val intent = Intent(this@GameTurboOverlayService, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        putExtra(MainActivity.EXTRA_OPEN_TAB, "settings")
                    }
                    startActivity(intent)
                }
            }.also { ivSettingsBtn = it }

            headerRow.addView(titleCol)
            headerRow.addView(settingsBtn, LinearLayout.LayoutParams((32 * density).toInt(), (32 * density).toInt()))
            addView(headerRow)

            // Car Speedometer FPS Gauge + Heat & RAM strip
            val statsRow = LinearLayout(this@GameTurboOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundRectDrawable("#131A26", "#233044", 12 * density)
                setPadding((8 * density).toInt(), (6 * density).toInt(), (8 * density).toInt(), (6 * density).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (7 * density).toInt()
                    bottomMargin = (7 * density).toInt()
                }
            }.also { statsStripCard = it }

            val speedo = SidebarSpeedometerView(this@GameTurboOverlayService).also {
                sidebarSpeedometer = it
            }
            statsRow.addView(speedo, LinearLayout.LayoutParams((68 * density).toInt(), (60 * density).toInt()))

            val heatPair = compactStatCell("HEAT", "35°C", "#FFB300").also { tvHeatStat = it.second }
            val ramPair = compactStatCell("FREE RAM", "--M", "#00E5FF").also { tvRamStat = it.second }
            statsRow.addView(heatPair.first)
            statsRow.addView(ramPair.first)
            addView(statsRow)

            // Prominent Performance Mode Switch (Turns RED when ON and turns all blue UI RED!)
            val perfBanner = LinearLayout(this@GameTurboOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding((9 * density).toInt(), (7 * density).toInt(), (9 * density).toInt(), (7 * density).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (7 * density).toInt() }
                setOnClickListener { togglePerformanceModeFromSidebar() }
            }.also { perfSwitchBanner = it }

            val perfIcon = ImageView(this@GameTurboOverlayService).apply {
                setImageResource(R.drawable.ic_turbo_perf)
            }.also { ivPerfIcon = it }
            val perfTextCol = LinearLayout(this@GameTurboOverlayService).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (8 * density).toInt()
                }
            }
            val perfTitleTv = TextView(this@GameTurboOverlayService).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
            }.also { tvPerfTitle = it }
            val perfSubTv = TextView(this@GameTurboOverlayService).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }.also { tvPerfSub = it }
            perfTextCol.addView(perfTitleTv)
            perfTextCol.addView(perfSubTv)
            perfBanner.addView(perfIcon, LinearLayout.LayoutParams((18 * density).toInt(), (18 * density).toInt()))
            perfBanner.addView(perfTextCol)
            addView(perfBanner)

            // 2x3 Vector Icon Action Grid
            val grid = GridLayout(this@GameTurboOverlayService).apply {
                columnCount = 2
                rowCount = 3
            }

            tileClean = createIconActionTile(R.drawable.ic_turbo_clean, "Clean", "MEM", density) {
                performRealCleanFromSidebar()
            }
            tileRecord = createIconActionTile(R.drawable.ic_turbo_record, "Record", "REC", density) {
                handleRecordToggleFromSidebar()
            }
            tileVoice = createIconActionTile(R.drawable.ic_turbo_voice, "Voice", "DSP", density) {
                switchSidebarPage(SidebarPage.VOICE_DSP)
            }
            tileVolume = createIconActionTile(R.drawable.ic_turbo_audio, "Audio", "VOL", density) {
                switchSidebarPage(SidebarPage.AUDIO)
            }
            tileDnd = createIconActionTile(R.drawable.ic_turbo_dnd, "Focus", "DND", density) {
                toggleDndFromSidebar()
            }
            tileFps = createIconActionTile(R.drawable.ic_turbo_miniwindow, "FPS", "60Hz", density) {
                cycleFpsLockFromSidebar()
            }

            val tiles = listOf(tileClean!!, tileRecord!!, tileVoice!!, tileVolume!!, tileDnd!!, tileFps!!)
            tiles.forEachIndexed { idx, refs ->
                val lp = GridLayout.LayoutParams().apply {
                    width = (98 * density).toInt()
                    height = (54 * density).toInt()
                    setMargins(
                        if (idx % 2 == 1) (6 * density).toInt() else 0,
                        if (idx >= 2) (6 * density).toInt() else 0,
                        0,
                        0
                    )
                }
                grid.addView(refs.root, lp)
            }
            addView(grid)
        }
    }

    private fun buildInlineVoicePage(density: Float): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(buildBackHeader("VOICE DSP", density))

            // Live Trial / Mic Test button + level meter right inside the same box
            val trialBtn = LinearLayout(this@GameTurboOverlayService).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = roundRectDrawable("#182232", accentHex(), 10 * density)
                setPadding((8 * density).toInt(), (7 * density).toInt(), (8 * density).toInt(), (7 * density).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * density).toInt() }
                setOnClickListener { toggleVoiceTrialFromSidebar() }
            }.also { btnVoiceTrial = it }

            val trialIcon = ImageView(this@GameTurboOverlayService).apply {
                setImageResource(R.drawable.ic_turbo_mic_on)
                setColorFilter(Color.parseColor(accentHex()))
            }.also { ivVoiceTrialIcon = it }

            val trialLabel = TextView(this@GameTurboOverlayService).apply {
                text = "Start Live Voice Trial"
                setTextColor(Color.parseColor("#F2F6FC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = (6 * density).toInt() }
            }.also { tvVoiceTrialLabel = it }

            trialBtn.addView(trialIcon, LinearLayout.LayoutParams((16 * density).toInt(), (16 * density).toInt()))
            trialBtn.addView(trialLabel)
            addView(trialBtn)

            val levelPb = ProgressBar(this@GameTurboOverlayService, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = 0
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (5 * density).toInt()
                ).apply { bottomMargin = (6 * density).toInt() }
            }.also { voiceLevelBar = it }
            addView(levelPb)

            val scroll = ScrollView(this@GameTurboOverlayService).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (205 * density).toInt()
                )
            }
            val listCol = LinearLayout(this@GameTurboOverlayService).apply {
                orientation = LinearLayout.VERTICAL
            }
            voiceButtons.clear()
            VoicePreset.entries.forEach { preset ->
                val row = LinearLayout(this@GameTurboOverlayService).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding((8 * density).toInt(), (7 * density).toInt(), (8 * density).toInt(), (7 * density).toInt())
                    setOnClickListener { selectVoicePresetFromSidebar(preset) }
                }
                val vIcon = ImageView(this@GameTurboOverlayService).apply {
                    setImageResource(
                        if (preset == VoicePreset.ORIGINAL) R.drawable.ic_turbo_mic_off else R.drawable.ic_turbo_voice
                    )
                }
                val vLabel = TextView(this@GameTurboOverlayService).apply {
                    text = preset.label
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = (6 * density).toInt()
                    }
                }
                val vBadge = TextView(this@GameTurboOverlayService).apply {
                    text = preset.badge
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                    typeface = Typeface.MONOSPACE
                }
                row.addView(vIcon, LinearLayout.LayoutParams((14 * density).toInt(), (14 * density).toInt()))
                row.addView(vLabel)
                row.addView(vBadge)
                voiceButtons[preset] = row
                listCol.addView(
                    row,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (5 * density).toInt() }
                )
            }
            scroll.addView(listCol)
            addView(scroll)
        }
    }

    private fun buildInlineQuickAppsPage(density: Float): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(buildBackHeader("APPS (${quickAppPackages.size}/20)", density))

            val hintTv = TextView(this@GameTurboOverlayService).apply {
                text = "Drag handle to reorder • Tap to add/remove"
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * density).toInt() }
            }
            addView(hintTv)

            val scroll = ScrollView(this@GameTurboOverlayService).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (244 * density).toInt()
                )
            }.also { quickAppsScroll = it }

            val listCol = LinearLayout(this@GameTurboOverlayService).apply {
                orientation = LinearLayout.VERTICAL
            }.also { quickAppsManagerList = it }

            scroll.addView(listCol)
            addView(scroll)
        }
    }

    private fun buildInlineAudioPage(density: Float): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(buildBackHeader("MEDIA AUDIO", density))

            val pctTv = TextView(this@GameTurboOverlayService).apply {
                text = "${controlManager.getMediaVolumePercent()}%"
                setTextColor(Color.parseColor(accentHex()))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = Typeface.MONOSPACE
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (8 * density).toInt()
                    bottomMargin = (8 * density).toInt()
                }
            }.also { tvVolumeInlinePct = it }
            addView(pctTv)

            val sb = SeekBar(this@GameTurboOverlayService).apply {
                max = 100
                progress = controlManager.getMediaVolumePercent()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                        if (fromUser) {
                            controlManager.setMediaVolumePercent(p)
                            tvVolumeInlinePct?.text = "$p%"
                        }
                    }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {}
                })
            }.also { seekVolumeInline = it }
            addView(
                sb,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (12 * density).toInt() }
            )

            val muteBtn = TextView(this@GameTurboOverlayService).apply {
                text = "Mute / 70%"
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#F2F6FC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                background = roundRectDrawable("#192130", accentHex(), 10 * density)
                setPadding(0, (9 * density).toInt(), 0, (9 * density).toInt())
                setOnClickListener {
                    val next = if (controlManager.getMediaVolumePercent() == 0) 70 else 0
                    controlManager.setMediaVolumePercent(next)
                    seekVolumeInline?.progress = next
                    tvVolumeInlinePct?.text = "$next%"
                }
            }
            addView(muteBtn)
        }
    }

    private fun rebuildQuickAppsRail() {
        val list = quickAppsRailList ?: return
        val density = resources.displayMetrics.density
        val accent = accentHex()
        list.removeAllViews()

        val iconSize = (36 * density).toInt()
        quickAppPackages.take(TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS).forEach { pkg ->
            val appInfo = cachedInstalledApps.firstOrNull { it.packageName == pkg }
            val drawable: Drawable? = appInfo?.icon ?: runCatching {
                packageManager.getApplicationIcon(pkg)
            }.getOrNull()

            val iv = ImageView(this).apply {
                if (drawable != null) {
                    setImageDrawable(drawable)
                } else {
                    setImageResource(R.drawable.ic_turbo_miniwindow)
                    setColorFilter(Color.parseColor(accent))
                }
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = roundRectDrawable("#161E2C", "#283449", 10 * density)
                setPadding((4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt(), (4 * density).toInt())
                contentDescription = appInfo?.label ?: pkg
                setOnClickListener {
                    collapseCompactSidebar()
                    if (globalSettings.miniWindowLaunchEnabled) {
                        controlManager.launchAppInMiniWindow(pkg)
                    } else {
                        controlManager.launchInstalledApp(pkg)
                    }
                }
            }
            list.addView(
                iv,
                LinearLayout.LayoutParams(iconSize, iconSize).apply {
                    bottomMargin = (7 * density).toInt()
                }
            )
        }

        // "+" Add/Customize Apps button at the bottom ONLY while under 20 apps (tap opens inline inside main box!)
        if (quickAppPackages.size < TurboPreferencesRepository.MAX_SIDEBAR_QUICK_APPS) {
            val addBtn = ImageView(this).apply {
                setImageResource(R.drawable.ic_turbo_add)
                setColorFilter(Color.parseColor(accent))
                background = roundRectDrawable("#182232", accent, 10 * density)
                setPadding((7 * density).toInt(), (7 * density).toInt(), (7 * density).toInt(), (7 * density).toInt())
                contentDescription = "Customize quick apps"
                setOnClickListener {
                    val target = if (currentPage == SidebarPage.QUICK_APPS) SidebarPage.MAIN else SidebarPage.QUICK_APPS
                    switchSidebarPage(target)
                }
            }
            list.addView(addBtn, LinearLayout.LayoutParams(iconSize, iconSize))
        }
    }

    /**
     * Builds the inline Quick Apps manager INSIDE the main sidebar box:
     * - Top section: Pinned apps (up to 20) with touch Drag-and-Drop reordering + Move Up/Down + Remove.
     * - Bottom section: All installed device apps to tap-add up to 20.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun rebuildQuickAppsManagerList() {
        val list = quickAppsManagerList ?: return
        val density = resources.displayMetrics.density
        val accent = accentHex()
        tvQuickAppsHeader?.text = "APPS (${quickAppPackages.size}/20)"
        tvQuickAppsHeader?.setTextColor(Color.parseColor(accent))
        list.removeAllViews()
        pinnedRowViews.clear()
        pinnedRowPackages.clear()

        if (cachedInstalledApps.isEmpty()) {
            serviceScope.launch {
                cachedInstalledApps = telemetryMonitor.loadLaunchableApps()
                rebuildQuickAppsManagerList()
            }
            return
        }

        val appMap = cachedInstalledApps.associateBy { it.packageName }

        if (quickAppPackages.isNotEmpty()) {
            val sectionPinned = TextView(this).apply {
                text = "SIDEBAR ORDER (DRAG TO MOVE)"
                setTextColor(Color.parseColor(accent))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                typeface = Typeface.MONOSPACE
                setPadding(0, 0, 0, (4 * density).toInt())
            }
            list.addView(sectionPinned)

            quickAppPackages.forEachIndexed { idx, pkg ->
                val app = appMap[pkg]
                val label = app?.label ?: resolveAppLabel(pkg)
                val iconDrawable = app?.icon ?: runCatching { packageManager.getApplicationIcon(pkg) }.getOrNull()

                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundRectDrawable(accentSoftBgHex(), accent, 9 * density)
                    setPadding((6 * density).toInt(), (5 * density).toInt(), (6 * density).toInt(), (5 * density).toInt())
                }

                val dragHandle = ImageView(this).apply {
                    setImageResource(R.drawable.ic_turbo_drag)
                    setColorFilter(Color.parseColor("#CBD5E1"))
                    setPadding((3 * density).toInt(), (4 * density).toInt(), (5 * density).toInt(), (4 * density).toInt())
                    contentDescription = "Drag to reorder $label"
                }

                // Touch drag-and-drop reordering on the drag handle
                var dragStartRawY = 0f
                var currentDragIndex = idx
                dragHandle.setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            quickAppsScroll?.requestDisallowInterceptTouchEvent(true)
                            dragStartRawY = event.rawY
                            currentDragIndex = pinnedRowPackages.indexOf(pkg).coerceAtLeast(0)
                            row.alpha = 0.78f
                            row.scaleX = 1.03f
                            row.scaleY = 1.03f
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val rowHeight = (row.height.takeIf { it > 0 } ?: (34 * density).toInt()) + (5 * density)
                            val dy = event.rawY - dragStartRawY
                            val stepMove = (dy / rowHeight).toInt()
                            if (stepMove != 0) {
                                val targetIdx = (currentDragIndex + stepMove).coerceIn(0, pinnedRowPackages.lastIndex)
                                if (targetIdx != currentDragIndex) {
                                    val movedPkg = pinnedRowPackages.removeAt(currentDragIndex)
                                    pinnedRowPackages.add(targetIdx, movedPkg)
                                    val movedView = pinnedRowViews.removeAt(currentDragIndex)
                                    pinnedRowViews.add(targetIdx, movedView)
                                    // Re-order views cleanly in parent starting after header
                                    val startOffset = 1
                                    list.removeView(movedView)
                                    list.addView(movedView, startOffset + targetIdx)
                                    currentDragIndex = targetIdx
                                    dragStartRawY = event.rawY
                                }
                            }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            quickAppsScroll?.requestDisallowInterceptTouchEvent(false)
                            row.alpha = 1f
                            row.scaleX = 1f
                            row.scaleY = 1f
                            val updatedOrder = pinnedRowPackages.toList()
                            serviceScope.launch {
                                repository.setSidebarQuickApps(updatedOrder)
                            }
                            true
                        }
                        else -> false
                    }
                }

                val icon = ImageView(this).apply {
                    if (iconDrawable != null) setImageDrawable(iconDrawable)
                    else setImageResource(R.drawable.ic_turbo_miniwindow)
                }

                val nameTv = TextView(this).apply {
                    text = label
                    setTextColor(Color.parseColor("#F2F6FC"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = (6 * density).toInt()
                    }
                }

                val upBtn = TextView(this).apply {
                    text = "▲"
                    setTextColor(Color.parseColor("#CBD5E1"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    setPadding((4 * density).toInt(), (2 * density).toInt(), (4 * density).toInt(), (2 * density).toInt())
                    setOnClickListener {
                        serviceScope.launch { repository.moveSidebarQuickApp(pkg, -1) }
                    }
                }
                val downBtn = TextView(this).apply {
                    text = "▼"
                    setTextColor(Color.parseColor("#CBD5E1"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    setPadding((4 * density).toInt(), (2 * density).toInt(), (4 * density).toInt(), (2 * density).toInt())
                    setOnClickListener {
                        serviceScope.launch { repository.moveSidebarQuickApp(pkg, +1) }
                    }
                }
                val removeIv = ImageView(this).apply {
                    setImageResource(R.drawable.ic_turbo_close)
                    setColorFilter(Color.parseColor("#FF3D57"))
                    setPadding((4 * density).toInt(), (3 * density).toInt(), (2 * density).toInt(), (3 * density).toInt())
                    contentDescription = "Remove $label"
                    setOnClickListener {
                        serviceScope.launch { repository.toggleSidebarQuickApp(pkg) }
                    }
                }

                row.addView(dragHandle, LinearLayout.LayoutParams((18 * density).toInt(), (20 * density).toInt()))
                row.addView(icon, LinearLayout.LayoutParams((20 * density).toInt(), (20 * density).toInt()))
                row.addView(nameTv)
                row.addView(upBtn)
                row.addView(downBtn)
                row.addView(removeIv, LinearLayout.LayoutParams((18 * density).toInt(), (18 * density).toInt()))

                pinnedRowViews.add(row)
                pinnedRowPackages.add(pkg)

                list.addView(
                    row,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (5 * density).toInt() }
                )
            }
        }

        val otherApps = cachedInstalledApps.filter { it.packageName !in quickAppPackages }
        if (otherApps.isNotEmpty()) {
            val sectionAll = TextView(this).apply {
                text = "ALL INSTALLED APPS"
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                typeface = Typeface.MONOSPACE
                setPadding(0, (6 * density).toInt(), 0, (4 * density).toInt())
            }
            list.addView(sectionAll)

            otherApps.forEach { app ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundRectDrawable("#141B29", "#283449", 9 * density)
                    setPadding((7 * density).toInt(), (6 * density).toInt(), (7 * density).toInt(), (6 * density).toInt())
                    setOnClickListener {
                        serviceScope.launch {
                            repository.toggleSidebarQuickApp(app.packageName)
                        }
                    }
                }
                val icon = ImageView(this).apply {
                    if (app.icon != null) setImageDrawable(app.icon)
                    else setImageResource(R.drawable.ic_turbo_miniwindow)
                }
                val nameTv = TextView(this).apply {
                    text = app.label
                    setTextColor(Color.parseColor("#E2E8F0"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = (7 * density).toInt()
                    }
                }
                val addIv = ImageView(this).apply {
                    setImageResource(R.drawable.ic_turbo_add)
                    setColorFilter(Color.parseColor(accent))
                }
                row.addView(icon, LinearLayout.LayoutParams((20 * density).toInt(), (20 * density).toInt()))
                row.addView(nameTv)
                row.addView(addIv, LinearLayout.LayoutParams((18 * density).toInt(), (18 * density).toInt()))
                list.addView(
                    row,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (5 * density).toInt() }
                )
            }
        }
    }

    private fun togglePerformanceModeFromSidebar() {
        val nextEnabled = !globalSettings.performanceModeEnabled
        val maxHz = telemetryMonitor.readSnapshot().supportedRefreshRates.maxOrNull() ?: 60
        serviceScope.launch {
            repository.updateGlobalSettings {
                it.copy(
                    performanceModeEnabled = nextEnabled,
                    activeMode = if (nextEnabled) TurboProfileMode.ESPORTS else TurboProfileMode.BALANCED,
                    targetFpsLock = if (nextEnabled) maxHz else 60,
                    keepScreenOnInApp = true
                )
            }
            if (nextEnabled) {
                val protected = lastActivatedGamePkg?.let { setOf(it) } ?: emptySet()
                memoryCleaner.cleanMemoryAndCache(protectedPackages = protected)
                tvFeedbackBanner?.text = "PERFORMANCE ON • HIGH DRAIN"
            } else {
                tvFeedbackBanner?.text = "BALANCED STABILITY"
            }
            refreshCompactSidebar()
        }
    }

    private fun toggleVoiceTrialFromSidebar() {
        val voice = VoiceChangerEngine.state.value
        if (voice.isMonitorActive) {
            VoiceChangerEngine.stopAndSaveIfRecording(this)
            tvFeedbackBanner?.text = "VOICE TRIAL STOPPED"
        } else if (VoiceChangerEngine.hasRecordPermission(this)) {
            VoiceChangerEngine.startVoiceMonitor(this, recordClip = false)
            tvFeedbackBanner?.text = "VOICE TRIAL LIVE (${voice.activePreset.badge})"
        } else {
            collapseCompactSidebar()
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_OPEN_TAB, "recorder")
            }
            startActivity(intent)
        }
        refreshCompactSidebar()
    }

    private fun selectVoicePresetFromSidebar(preset: VoicePreset) {
        VoiceChangerEngine.setPreset(preset)
        serviceScope.launch {
            repository.updateGlobalSettings { it.copy(voicePreset = preset) }
        }
        if (preset == VoicePreset.ORIGINAL) {
            VoiceChangerEngine.stopAndSaveIfRecording(this)
            tvFeedbackBanner?.text = "VOICE: ORIGINAL"
        } else if (VoiceChangerEngine.hasRecordPermission(this)) {
            VoiceChangerEngine.startVoiceMonitor(this, recordClip = false)
            tvFeedbackBanner?.text = "VOICE: ${preset.label.uppercase()}"
        } else {
            tvFeedbackBanner?.text = "GRANT MIC IN RECORDER"
        }
        refreshCompactSidebar()
    }

    private fun performRealCleanFromSidebar() {
        tvFeedbackBanner?.text = "CLEANING RAM & CACHE..."
        serviceScope.launch {
            val protected = lastActivatedGamePkg?.let { setOf(it) } ?: emptySet()
            val res = memoryCleaner.cleanMemoryAndCache(protectedPackages = protected)
            tvFeedbackBanner?.text = "FREED ${res.freedRamMb}MB • ${res.clearedCacheKb}KB"
            refreshCompactSidebar()
        }
    }

    private fun handleRecordToggleFromSidebar() {
        if (ScreenRecordState.status.value.isRecording) {
            ScreenRecordService.stopRecording(this)
            tvFeedbackBanner?.text = "RECORDING SAVED"
        } else {
            collapseCompactSidebar()
            ScreenRecordConsentActivity.launch(this)
        }
    }

    private fun toggleDndFromSidebar() {
        if (!controlManager.isDndAccessGranted()) {
            collapseCompactSidebar()
            controlManager.openDndAccessSettings()
        } else {
            val next = !controlManager.isDndEnabled()
            controlManager.setDndEnabled(next)
            tvFeedbackBanner?.text = if (next) "FOCUS DND: ON" else "FOCUS DND: OFF"
            refreshCompactSidebar()
        }
    }

    private fun cycleFpsLockFromSidebar() {
        val supported = telemetryMonitor.readSnapshot().supportedRefreshRates.ifEmpty { listOf(60) }
        val current = globalSettings.targetFpsLock
        val idx = supported.indexOf(current)
        val next = supported[(idx + 1) % supported.size]
        serviceScope.launch {
            repository.updateGlobalSettings { it.copy(targetFpsLock = next) }
            tvFeedbackBanner?.text = "FPS LOCK: ${next}Hz"
            refreshCompactSidebar()
        }
    }

    private fun collapseCompactSidebar() {
        val scrim = sidebarScrimView ?: return
        val root = sidebarRootView
        panelRefreshJob?.cancel()
        stopFpsTracking()

        val isLeft = globalSettings.sidebarEdge == SidebarEdge.LEFT
        val density = resources.displayMetrics.density
        val targetTx = if (isLeft) -280f * density else 280f * density

        if (root != null) {
            ObjectAnimator.ofFloat(root, "translationX", root.translationX, targetTx).apply {
                duration = 170L
                interpolator = DecelerateInterpolator()
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        finishCollapse(scrim)
                    }
                })
                start()
            }
        } else {
            finishCollapse(scrim)
        }
    }

    private fun finishCollapse(scrim: FrameLayout) {
        runCatching { windowManager.removeView(scrim) }
        sidebarScrimView = null
        sidebarRootView = null
        appsRailCardView = null
        mainBarCardView = null
        pageMainContainer = null
        pageVoiceContainer = null
        pageQuickAppsContainer = null
        pageAudioContainer = null
        quickAppsRailList = null
        quickAppsManagerList = null
        pinnedRowViews.clear()
        pinnedRowPackages.clear()
        sidebarExpanded = false
        currentPage = SidebarPage.MAIN
        edgeHandleView?.visibility = View.VISIBLE
        GameTurboSessionState.update {
            it.copy(isOverlayVisible = edgeHandleView != null)
        }
    }

    private fun removeAllOverlayViews() {
        panelRefreshJob?.cancel()
        bannerHideJob?.cancel()
        stopFpsTracking()
        activationBannerView?.let { runCatching { windowManager.removeView(it) } }
        sidebarScrimView?.let { runCatching { windowManager.removeView(it) } }
        edgeHandleView?.let { runCatching { windowManager.removeView(it) } }
        activationBannerView = null
        sidebarScrimView = null
        sidebarRootView = null
        appsRailCardView = null
        mainBarCardView = null
        pageMainContainer = null
        pageVoiceContainer = null
        pageQuickAppsContainer = null
        pageAudioContainer = null
        quickAppsRailList = null
        quickAppsManagerList = null
        pinnedRowViews.clear()
        pinnedRowPackages.clear()
        edgeHandleView = null
        slimEdgePillView = null
        edgeHandleParams = null
        sidebarExpanded = false
        currentPage = SidebarPage.MAIN
        GameTurboSessionState.update { it.copy(isOverlayVisible = false) }
    }

    private fun startFpsTracking() {
        if (fpsCallback != null) return
        val choreographer = Choreographer.getInstance()
        var frameCount = 0
        var startNs = 0L
        val cb = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!sidebarExpanded) return
                if (startNs == 0L) {
                    startNs = frameTimeNanos
                } else {
                    frameCount++
                    val elapsed = frameTimeNanos - startNs
                    if (elapsed >= 500_000_000L && frameCount > 0) {
                        liveOverlayFps = ((frameCount * 1_000_000_000.0) / elapsed).toInt().coerceAtLeast(1)
                        frameCount = 0
                        startNs = frameTimeNanos
                    }
                }
                choreographer.postFrameCallback(this)
            }
        }
        fpsCallback = cb
        choreographer.postFrameCallback(cb)
    }

    private fun stopFpsTracking() {
        fpsCallback?.let { runCatching { Choreographer.getInstance().removeFrameCallback(it) } }
        fpsCallback = null
    }

    private fun startPanelTelemetryLoop() {
        panelRefreshJob?.cancel()
        panelRefreshJob = serviceScope.launch {
            while (isActive && sidebarExpanded) {
                refreshCompactSidebar()
                delay(280L)
            }
        }
    }

    private fun refreshCompactSidebar() {
        val snapshot = telemetryMonitor.readSnapshot()
        val session = GameTurboSessionState.status.value
        val rec = ScreenRecordState.status.value
        val voice = VoiceChangerEngine.state.value
        val density = resources.displayMetrics.density
        val perfOn = globalSettings.performanceModeEnabled
        val accent = accentHex()
        val maxScale = snapshot.supportedRefreshRates.maxOrNull() ?: snapshot.displayRefreshHz

        mainBarCardView?.background = roundRectDrawable("#F20C111A", accent, 18 * density)
        appsRailCardView?.background = roundRectDrawable("#F00C111A", if (perfOn) "#77FF3D57" else "#283449", 16 * density)
        ivSettingsBtn?.setColorFilter(Color.parseColor(accent))

        tvGameTitle?.text = when {
            session.turboActivated && session.detectedAppLabel != null -> session.detectedAppLabel
            session.previewOverlayActive -> "Turbo Sidebar"
            else -> "Game Turbo"
        }

        // Update speedometer gauge + heat + RAM (all turn red on performance mode!)
        sidebarSpeedometer?.updateReading(liveOverlayFps, maxScale, perfOn, "FPS")
        statsStripCard?.background = roundRectDrawable("#131A26", if (perfOn) "#66FF3D57" else "#233044", 12 * density)
        tvHeatStat?.text = String.format(Locale.US, "%.0f°C", snapshot.batteryTempCelsius)
        tvHeatStat?.setTextColor(
            Color.parseColor(
                when {
                    perfOn || snapshot.batteryTempCelsius >= 41f -> "#FF3D57"
                    snapshot.batteryTempCelsius >= 37f -> "#FFB300"
                    else -> "#00E676"
                }
            )
        )
        tvRamStat?.text = "${snapshot.ramAvailableMb}M"
        tvRamStat?.setTextColor(Color.parseColor(accent))

        // Performance Switch Banner (RED when ON!)
        perfSwitchBanner?.background = roundRectDrawable(
            if (perfOn) "#3B0D18" else "#151D2B",
            if (perfOn) "#FF3D57" else "#283449",
            12 * density
        )
        ivPerfIcon?.setColorFilter(Color.parseColor(accent))
        tvPerfTitle?.text = if (perfOn) "PERFORMANCE: ON" else "Performance Boost"
        tvPerfTitle?.setTextColor(Color.parseColor(if (perfOn) "#FF3D57" else "#F2F6FC"))
        tvPerfSub?.text = if (perfOn) "Max boost • Higher heat & battery drain" else "Tap for max gaming performance"
        tvPerfSub?.setTextColor(Color.parseColor(if (perfOn) "#FFB4BE" else "#94A3B8"))

        val vol = controlManager.getMediaVolumePercent()
        seekVolumeInline?.progress = vol
        tvVolumeInlinePct?.text = "$vol%"
        tvVolumeInlinePct?.setTextColor(Color.parseColor(accent))

        updateIconTileStyle(
            tileClean,
            title = "Clean",
            sub = "RAM",
            active = perfOn,
            activeHex = if (perfOn) "#FF3D57" else "#00E676",
            density = density
        )
        updateIconTileStyle(
            tileRecord,
            title = if (rec.isRecording) String.format("%02d:%02d", rec.elapsedSeconds / 60, rec.elapsedSeconds % 60) else "Record",
            sub = if (rec.isRecording) (if (rec.isPaused) "PAUSED" else "REC") else "MP4",
            active = rec.isRecording,
            activeHex = "#FF3D57",
            density = density
        )
        updateIconTileStyle(
            tileVoice,
            title = "Voice",
            sub = voice.activePreset.badge,
            active = voice.isMonitorActive,
            activeHex = accent,
            density = density
        )
        updateIconTileStyle(
            tileVolume,
            title = "Audio",
            sub = "$vol%",
            active = false,
            activeHex = accent,
            density = density
        )
        val dndOn = controlManager.isDndEnabled()
        updateIconTileStyle(
            tileDnd,
            title = "Focus",
            sub = if (dndOn) "ON" else "OFF",
            active = dndOn,
            activeHex = if (perfOn) "#FF3D57" else "#00E676",
            density = density
        )
        val fpsLabel = if (globalSettings.targetFpsLock > 0) "${globalSettings.targetFpsLock}Hz" else "${snapshot.displayRefreshHz}Hz"
        updateIconTileStyle(
            tileFps,
            title = "FPS",
            sub = fpsLabel,
            active = globalSettings.targetFpsLock > 0,
            activeHex = accent,
            density = density
        )

        // Voice DSP inline trial button + meter + preset styles
        btnVoiceTrial?.background = roundRectDrawable(
            if (voice.isMonitorActive) accentSoftBgHex() else "#182232",
            if (voice.isMonitorActive) accent else "#2D3D56",
            10 * density
        )
        ivVoiceTrialIcon?.setImageResource(
            if (voice.isMonitorActive) R.drawable.ic_turbo_stop else R.drawable.ic_turbo_mic_on
        )
        ivVoiceTrialIcon?.setColorFilter(Color.parseColor(if (voice.isMonitorActive) "#FF3D57" else accent))
        tvVoiceTrialLabel?.text = if (voice.isMonitorActive) "Stop Voice Trial" else "Test Live Voice"
        voiceLevelBar?.progress = (voice.inputLevel * 100f).toInt().coerceIn(0, 100)

        voiceButtons.forEach { (preset, row) ->
            val selected = voice.activePreset == preset
            row.background = roundRectDrawable(
                if (selected) accentSoftBgHex() else "#161E2C",
                if (selected) accent else "#283449",
                9 * density
            )
            val icon = row.getChildAt(0) as? ImageView
            val label = row.getChildAt(1) as? TextView
            val badge = row.getChildAt(2) as? TextView
            icon?.setColorFilter(Color.parseColor(if (selected) accent else "#94A3B8"))
            label?.setTextColor(Color.parseColor(if (selected) accent else "#E2E8F0"))
            badge?.setTextColor(Color.parseColor(if (selected) "#00E676" else "#94A3B8"))
        }
    }

    private fun compactStatCell(label: String, initialValue: String, hex: String): Pair<LinearLayout, TextView> {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvVal = TextView(this).apply {
            text = initialValue
            setTextColor(Color.parseColor(hex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }
        val tvLbl = TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
        }
        col.addView(tvVal)
        col.addView(tvLbl)
        return col to tvVal
    }

    private fun createIconActionTile(
        iconRes: Int,
        title: String,
        sub: String,
        density: Float,
        onClick: () -> Unit
    ): ActionTileRefs {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundRectDrawable("#161E2C", "#283449", 12 * density)
            setPadding((4 * density).toInt(), (5 * density).toInt(), (4 * density).toInt(), (5 * density).toInt())
            setOnClickListener { onClick() }
        }
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(Color.parseColor(accentHex()))
        }
        val tvTitle = TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#F2F6FC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 1
        }
        val tvSub = TextView(this).apply {
            text = sub
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f)
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            maxLines = 1
        }
        root.addView(icon, LinearLayout.LayoutParams((18 * density).toInt(), (18 * density).toInt()))
        root.addView(tvTitle)
        root.addView(tvSub)
        return ActionTileRefs(root, icon, tvTitle, tvSub)
    }

    private fun updateIconTileStyle(
        refs: ActionTileRefs?,
        title: String,
        sub: String,
        active: Boolean,
        activeHex: String,
        density: Float
    ) {
        if (refs == null) return
        val perfOn = globalSettings.performanceModeEnabled
        val strokeHex = if (active) activeHex else if (perfOn) "#55FF3D57" else "#283449"
        refs.title.text = title
        refs.sub.text = sub
        refs.root.background = roundRectDrawable(
            if (active) accentSoftBgHex() else "#161E2C",
            strokeHex,
            12 * density
        )
        refs.icon.setColorFilter(Color.parseColor(if (active) activeHex else if (perfOn) "#FF8A9B" else "#CBD5E1"))
        refs.title.setTextColor(Color.parseColor(if (active) activeHex else "#F2F6FC"))
        refs.sub.setTextColor(Color.parseColor(if (active) "#F2F6FC" else "#94A3B8"))
    }

    private fun roundRectDrawable(fillHex: String, strokeHex: String, radiusPx: Float): GradientDrawable {
        val density = resources.displayMetrics.density
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            setStroke((1 * density).toInt(), Color.parseColor(strokeHex))
            cornerRadius = radiusPx
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
            packageManager.getApplicationLabel(info).toString()
        }.getOrElse { pkg }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Game Turbo Monitor",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Monitors foreground game launches and hosts the thin Game Turbo edge sidebar"
        }
        manager.createNotificationChannel(channel)
    }

    private fun ensureForegroundNotification(statusText: String) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Game Turbo")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "game_turbo_monitor_channel"
        private const val NOTIFICATION_ID = 4091

        const val ACTION_START_MONITOR = "com.example.action.START_MONITOR"
        const val ACTION_STOP_MONITOR = "com.example.action.STOP_MONITOR"
        const val ACTION_GAME_LAUNCHED = "com.example.action.GAME_LAUNCHED"
        const val ACTION_SHOW_PREVIEW = "com.example.action.SHOW_PREVIEW"
        const val ACTION_HIDE_PREVIEW = "com.example.action.HIDE_PREVIEW"
        const val ACTION_REFRESH_EDGE = "com.example.action.REFRESH_EDGE"

        const val EXTRA_PACKAGE_NAME = "extra_pkg"
        const val EXTRA_APP_LABEL = "extra_label"

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, GameTurboOverlayService::class.java).apply {
                this.action = action
            }
            if (action == ACTION_STOP_MONITOR) {
                context.startService(intent)
            } else {
                context.startForegroundService(intent)
            }
        }

        fun notifyGameLaunched(context: Context, packageName: String, label: String) {
            val intent = Intent(context, GameTurboOverlayService::class.java).apply {
                action = ACTION_GAME_LAUNCHED
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_APP_LABEL, label)
            }
            context.startForegroundService(intent)
        }
    }
}
