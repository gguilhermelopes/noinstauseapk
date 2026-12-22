package com.noinstause.service

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast

class InstaGuardService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val reelGuard = ReelGuard()
    private lateinit var selectors: Selectors
    private lateinit var screenReader: ScreenReader
    private lateinit var overlays: OverlayManager
    private var evaluationPending = false
    private var lastEvaluationAt = 0L
    private var lastPackage: String? = null
    // Ao ligar, a janela ativa ainda pode ser a do launcher: só desliga depois de ver o Instagram
    private var seenInstagram = false
    // Home do Instagram com o feed coberto: o post escondido continua tocando o vídeo (sem som)
    private var feedCovered = false
    private var feedMutedAt = 0L
    // Cores da barra de abas por tema (claro/escuro). Só são usadas depois de confirmadas por duas
    // leituras iguais seguidas (a barra do Instagram anima ao abrir) e ficam salvas entre sessões
    private val colorPrefs by lazy { getSharedPreferences("colors", MODE_PRIVATE) }
    private val buttonColors = mutableMapOf<String, Int>()
    private var pillColor: Int? = null
    private val candidateColors = mutableMapOf<String, Int>()
    private val confirmedColors = mutableSetOf<String>()
    private var colorsUiMode: Int? = null
    private var samplingColor = false
    private var nextSampleAt = 0L

    override fun onServiceConnected() {
        selectors = Selectors.load(this)
        screenReader = ScreenReader(selectors)
        overlays = OverlayManager(this)
        // No modo automático o serviço liga com o Instagram já na tela: avalia logo, sem esperar o
        // primeiro evento, e repete enquanto a janela do Instagram termina de aparecer
        for (delay in CONNECT_EVALUATIONS_MS) scheduleEvaluationAt(delay)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Eventos gerados pelos nossos próprios overlays não importam
        if (event.packageName == packageName) return
        scheduleEvaluation()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::overlays.isInitialized) overlays.render(emptyList())
        super.onDestroy()
    }

    // Avalia já no primeiro evento e, numa rajada (rolagem), no máximo a cada MIN_INTERVAL_MS
    private fun scheduleEvaluation() {
        if (evaluationPending || !::overlays.isInitialized) return
        evaluationPending = true
        val wait = (lastEvaluationAt + MIN_INTERVAL_MS - SystemClock.uptimeMillis()).coerceAtLeast(0)
        handler.postDelayed({
            evaluationPending = false
            lastEvaluationAt = SystemClock.uptimeMillis()
            evaluate()
        }, wait)
    }

    // Garante uma avaliação mesmo sem eventos (tela parada)
    private fun scheduleEvaluationAt(delayMs: Long) {
        handler.postDelayed(::scheduleEvaluation, delayMs)
    }

    private fun evaluate() {
        val root = rootInActiveWindow
        val pkg = root?.packageName?.toString()
        if (pkg != lastPackage) {
            lastPackage = pkg
            // Espera o Instagram assentar na tela antes de amostrar cores (evita pegar a transição)
            if (pkg == INSTAGRAM) {
                nextSampleAt = SystemClock.uptimeMillis() + SAMPLE_SETTLE_MS
                scheduleEvaluationAt(SAMPLE_SETTLE_MS)
            }
        }
        if (root == null || pkg != INSTAGRAM) {
            feedCovered = false
            overlays.render(emptyList())
            if (seenInstagram && pkg != null && leftInstagram(pkg)) disableSelf()
            return
        }
        seenInstagram = true
        guardInstagram(screenReader.read(root), root)
    }

    // No modo automático o serviço só fica ligado com o Instagram na frente (apps de banco recusam
    // abrir com ele ligado); o WatcherService religa quando o Instagram voltar. A barra de
    // notificações e o teclado aparecem por cima do Instagram sem tirá-lo da frente. O launcher
    // também: o gesto de apps recentes mostra o launcher e, se for desfeito, o Instagram nunca saiu
    // da frente. Ir de fato para a tela inicial é tratado pelo WatcherService.
    private fun leftInstagram(pkg: String): Boolean {
        if (pkg == SYSTEM_UI || !AccessibilityToggle.autoModeReady(this)) return false
        val keyboards = getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
        return pkg !in keyboards && pkg !in AccessibilityToggle.homePackages(this)
    }


    private fun guardInstagram(screen: Screen, root: AccessibilityNodeInfo) {
        loadColorsIfThemeChanged()
        feedCovered = screen.homeSelected && screen.feedList != null
        keepStoriesInView(screen, root)
        if (feedCovered) muteHiddenFeed(root)

        when (reelGuard.onFrame(SystemClock.uptimeMillis(), screen.reelViewer != null, screen.fromDm)) {
            ReelGuard.Action.BACK -> {
                performGlobalAction(GLOBAL_ACTION_BACK)
                Toast.makeText(this, "Reels só pelas mensagens, e só o reel enviado.", Toast.LENGTH_SHORT).show()
            }
            ReelGuard.Action.WAIT -> scheduleEvaluationAt(ReelGuard.CONFIRM_MS)
            ReelGuard.Action.NONE -> Unit
        }

        val density = resources.displayMetrics.density
        val blocks = BlockRules.compute(
            screen,
            pillPadX = (PILL_PAD_X_DP * density).toInt(),
            pillPadY = (PILL_PAD_Y_DP * density).toInt(),
        )
        overlays.render(blocks)
        sampleColorsIfNeeded(blocks, screen)
    }

    // O overlay do feed impede rolar de volta, então se a faixa de stories saiu da tela
    // (arrastando a própria faixa), rolamos a lista para cima até ela reaparecer
    private fun keepStoriesInView(screen: Screen, root: AccessibilityNodeInfo) {
        if (!screen.homeSelected || screen.storiesTray != null) return
        root.findVisible(selectors.feedList)
            ?.takeIf { it.isScrollable }
            ?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
    }

    // As teclas de volume chegariam ao Instagram, que liga o som do vídeo escondido sob o overlay.
    // Na Home com o feed coberto, o serviço fica com a tecla e ajusta ele mesmo o volume do sistema.
    override fun onKeyEvent(event: KeyEvent): Boolean {
        val direction = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> AudioManager.ADJUST_RAISE
            KeyEvent.KEYCODE_VOLUME_DOWN -> AudioManager.ADJUST_LOWER
            else -> return false
        }
        if (!feedCovered) return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            getSystemService(AudioManager::class.java).adjustSuggestedStreamVolume(
                direction,
                AudioManager.USE_DEFAULT_STREAM_TYPE,
                AudioManager.FLAG_SHOW_UI,
            )
        }
        return true
    }

    // Rede de segurança: se o som do Instagram foi ligado em outro lugar (num reel, por exemplo), ele
    // vale para a sessão toda e o post escondido tocaria com áudio. Então toca no botão de mudo do
    // próprio Instagram, que volta a deixar a sessão sem som.
    private fun muteHiddenFeed(root: AccessibilityNodeInfo) {
        val now = SystemClock.uptimeMillis()
        if (now - feedMutedAt < MUTE_COOLDOWN_MS) return
        val soundOn = selectors.feedSoundOn.firstNotNullOfOrNull { label ->
            root.findAccessibilityNodeInfosByText(label).firstOrNull {
                it.isVisibleToUser && it.contentDescription?.toString().equals(label, ignoreCase = true)
            }
        } ?: return
        // O rótulo pode estar num filho do botão: sobe até o primeiro nó clicável
        var target: AccessibilityNodeInfo? = soundOn
        while (target != null && !target.isClickable) target = target.parent
        if (target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) feedMutedAt = now
    }

    private fun loadColorsIfThemeChanged() {
        val uiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (uiMode == colorsUiMode) return
        colorsUiMode = uiMode
        buttonColors.clear()
        pillColor = null
        candidateColors.clear()
        confirmedColors.clear()
        for ((prefKey, value) in colorPrefs.all) {
            if (value !is Int || !prefKey.startsWith("$uiMode:")) continue
            val key = prefKey.substringAfter(':')
            if (key == PILL_KEY) pillColor = value else buttonColors[key] = value
        }
        overlays.setColors(buttonColors, pillColor)
    }

    // Amostra, num print da tela, a cor de fundo da barra de cada botão coberto e da pílula das abas.
    // O ponto fica na mesma barra, na altura do topo do botão, e fora de qualquer overlay nosso.
    // (O print só da janela não serve: a pílula é desfocada pelo sistema, fora da janela do app.)
    private fun sampleColorsIfNeeded(blocks: List<Block>, screen: Screen) {
        val now = SystemClock.uptimeMillis()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || samplingColor || now < nextSampleAt) return
        val tabBar = screen.tabBar ?: return
        val density = resources.displayMetrics.density

        val points = mutableMapOf<String, Pair<Int, Int>>()
        for (block in blocks) {
            if (block.kind != BlockKind.BUTTON || block.key in confirmedColors) continue
            uncoveredPoint(block.box, tabBar, blocks, density)?.let { points[block.key] = it }
        }
        val firstTab = screen.tabs.minByOrNull { it.left }
        if (PILL_KEY !in confirmedColors && firstTab != null) {
            uncoveredPoint(firstTab, tabBar, blocks, density)?.let { points[PILL_KEY] = it }
        }
        if (points.isEmpty()) return

        val uiMode = colorsUiMode
        samplingColor = true
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                samplingColor = false
                val buffer = result.hardwareBuffer
                val bitmap = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                buffer.close()
                if (bitmap == null || uiMode != colorsUiMode) return
                val prefs = colorPrefs.edit()
                for ((key, point) in points) {
                    val (x, y) = point
                    if (x !in 0 until bitmap.width || y !in 0 until bitmap.height) continue
                    val color = bitmap.getPixel(x, y)
                    if (candidateColors.put(key, color) != color) continue
                    confirmedColors += key
                    if (key == PILL_KEY) pillColor = color else buttonColors[key] = color
                    prefs.putInt("$uiMode:$key", color)
                }
                prefs.apply()
                overlays.setColors(buttonColors, pillColor)
                nextSampleAt = SystemClock.uptimeMillis() + SAMPLE_CONFIRM_MS
                scheduleEvaluationAt(SAMPLE_CONFIRM_MS)
            }

            override fun onFailure(errorCode: Int) {
                samplingColor = false
                nextSampleAt = SystemClock.uptimeMillis() + 1_000
                Log.w(TAG, "print para amostrar cores falhou: $errorCode")
            }
        })
    }

    // Varre a linha logo abaixo do topo do alvo, do centro para fora, até achar um ponto da barra sem overlay
    private fun uncoveredPoint(target: Box, bar: Box, blocks: List<Block>, density: Float): Pair<Int, Int>? {
        val y = target.top + (2 * density).toInt()
        val center = (target.left + target.right) / 2
        val step = (4 * density).toInt().coerceAtLeast(1)
        for (d in 0..bar.width step step) {
            for (x in intArrayOf(center - d, center + d)) {
                if (x < bar.left || x >= bar.right) continue
                if (blocks.none { x in it.box.left until it.box.right && y in it.box.top until it.box.bottom }) return x to y
            }
        }
        return null
    }

    private companion object {
        const val INSTAGRAM = "com.instagram.android"
        const val SYSTEM_UI = "com.android.systemui"
        const val MIN_INTERVAL_MS = 30L
        val CONNECT_EVALUATIONS_MS = longArrayOf(0, 40, 80, 150, 300)
        const val PILL_PAD_X_DP = 8
        const val PILL_PAD_Y_DP = 4
        const val SAMPLE_SETTLE_MS = 500L
        const val MUTE_COOLDOWN_MS = 1_000L
        const val SAMPLE_CONFIRM_MS = 700L
        const val PILL_KEY = "pill"
        const val TAG = "NoInstaUse"
    }
}
