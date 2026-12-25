package app.kelimekarti

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.PowerManager
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Ekran açılıp telefon kilitliyken kartı gösterir; kilit açılınca, ekran kapanınca, şifre ekranı
 * gelince veya Türkçesi açıkken karta dokununca kaldırır. Erişilebilirlik servisi olmasının nedeni
 * kilit ekranının üstüne, onu kapatmadan pencere çizebilmektir.
 */
class LockCardService : AccessibilityService() {

    private val windowManager by lazy { getSystemService(WindowManager::class.java) }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val audio by lazy { getSystemService(AudioManager::class.java) }

    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val displays by lazy { getSystemService(DisplayManager::class.java) }

    private var card: LockCardView? = null
    private var started = false

    /** Kullanıcının kapattığı kart, ekran kapanıp açılmadan yeniden çıkmasın. */
    private var dismissed = false

    // Ekranın yandığını yayından yaklaşık yarım saniye önce bildirir; hızlı kilit açmada bu fark
    // kelimenin görülüp görülmemesini belirler.
    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            if (displays.getDisplay(displayId)?.state == Display.STATE_ON) showCard() else screenOff()
        }
    }

    // "Kilit açıldı" yayını 1 saniyeyi bulan gecikmeyle geliyor; kart açıkken duruma doğrudan bakılır.
    private val unlockWatch = object : Runnable {
        override fun run() {
            val view = card ?: return
            if (keyguard.isKeyguardLocked) view.postDelayed(this, UNLOCK_CHECK_MS) else hideCard()
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> showCard()
                // Yayınlar gecikebilir: ekran bu arada yeniden açıldıysa çıkan kart kalsın.
                Intent.ACTION_SCREEN_OFF -> if (power.isInteractive) dismissed = false else screenOff()
                Intent.ACTION_USER_PRESENT -> if (!keyguard.isKeyguardLocked) hideCard()
            }
        }
    }

    // Arama gelince kart, cevaplama düğmelerini kapatmasın.
    private val callListener = AudioManager.OnModeChangedListener { mode ->
        if (mode != AudioManager.MODE_NORMAL) hideCard()
    }

    override fun onServiceConnected() {
        if (started) return
        started = true
        WordStore.get(this) // Liste ilk ekran açılışında değil, şimdi yüklensin.
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        displays.registerDisplayListener(displayListener, null)
        audio.addOnModeChangedListener(mainExecutor, callListener)
    }

    override fun onDestroy() {
        if (started) {
            unregisterReceiver(screenReceiver)
            displays.unregisterDisplayListener(displayListener)
            audio.removeOnModeChangedListener(callListener)
            started = false
        }
        hideCard()
        super.onDestroy()
    }

    private fun showCard() {
        if (card != null || dismissed || !power.isInteractive || !keyguard.isKeyguardLocked) return
        if (audio.mode != AudioManager.MODE_NORMAL) return

        val themed = ContextThemeWrapper(this, R.style.AppTheme)
        val view = LockCardView(themed, WordStore.get(this).nextForLock()).apply {
            onDismiss = { dismiss() }
        }
        val metrics = resources.displayMetrics
        val width = minOf((320 * metrics.density).toInt(), (metrics.widthPixels * 0.85f).toInt())
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            title = "LokmaKart"
        }
        windowManager.addView(view, params)
        card = view
        view.postDelayed(unlockWatch, UNLOCK_CHECK_MS)
    }

    private fun screenOff() {
        hideCard()
        dismissed = false
    }

    private fun dismiss() {
        hideCard()
        dismissed = true
    }

    private fun hideCard() {
        card?.let {
            it.removeCallbacks(unlockWatch)
            windowManager.removeViewImmediate(it)
        }
        card = null
    }

    /** Şifre ekranı ya da kamera, alarm gibi bir uygulama kilit ekranının önüne geçince kart çekilir. */
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (card == null) return
        when (event.packageName) {
            packageName -> Unit
            SYSTEM_UI -> if (showsKeypad(event)) dismiss()
            // Tam ekran uygulama kendi sınıf adıyla, parmak izi simgesi gibi küçük pencereler
            // android.widget... adıyla gelir.
            else -> if (event.className?.startsWith("android.") == false) dismiss()
        }
    }

    /** Şifre ekranının penceresi, tuş takımındaki rakamları ayrı ayrı bildirir. */
    private fun showsKeypad(event: AccessibilityEvent) =
        event.text.mapNotNull { it?.toString() }.containsAll(KEYPAD)

    override fun onInterrupt() = Unit

    private companion object {
        const val UNLOCK_CHECK_MS = 50L
        const val SYSTEM_UI = "com.android.systemui"
        val KEYPAD = (1..9).map { it.toString() }
    }
}
