package com.espelho.painel

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Surface
import android.widget.Toast
import kotlin.math.max
import kotlin.math.min

/**
 * Captura a tela principal da central (MediaProjection) e a desenha, em tempo
 * real, em uma janela no display do painel de instrumentos.
 */
class MirrorService : Service() {

    companion object {
        const val TAG = "EspelhoPainel"
        const val ACTION_STOP = "com.espelho.painel.STOP"
        const val ACTION_RELAYOUT = "com.espelho.painel.RELAYOUT"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val CHANNEL = "espelho"
        private const val NOTIF_ID = 1

        @Volatile
        var running = false

        fun send(ctx: Context, action: String) {
            ctx.startService(Intent(ctx, MirrorService::class.java).setAction(action))
        }

        /** Escolhe o display do painel: o escolhido pelo usuário, ou o primeiro que não é o principal. */
        fun pickDisplay(ctx: Context): Display? {
            val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val all = dm.displays
            val pref = Config.displayId(ctx)
            if (pref >= 0) all.firstOrNull { it.displayId == pref }?.let { return it }
            dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
                .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }?.let { return it }
            return all.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: ClusterPresentation? = null
    private var capW = 0
    private var capH = 0
    private var tearingDown = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                teardown()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RELAYOUT -> {
                if (projection != null) showPresentation() else stopSelf()
                return START_NOT_STICKY
            }
        }

        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>(EXTRA_DATA)
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        begin(intent.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED), data)
        return START_NOT_STICKY
    }

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Espelho do painel", NotificationManager.IMPORTANCE_LOW)
        )
        val n = buildNotification("Espelhando a tela no painel")
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun buildNotification(text: String): Notification =
        Notification.Builder(this, CHANNEL)
            .setContentTitle("Espelho Painel")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

    private fun begin(resultCode: Int, data: Intent) {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val proj = mpm.getMediaProjection(resultCode, data)
        if (proj == null) {
            toast("Não foi possível iniciar a captura de tela.")
            stopSelf()
            return
        }
        projection = proj
        // Obrigatório registrar o callback antes de criar o display virtual (Android 14+).
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                handler.post {
                    teardown()
                    stopSelf()
                }
            }
        }, handler)

        // Tamanho da captura: tela principal, reduzida para no máximo 1280 px (leve para a CPU da central).
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val real = DisplayMetrics()
        @Suppress("DEPRECATION")
        dm.getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(real)
        val scale = min(1f, 1280f / max(real.widthPixels, real.heightPixels))
        capW = ((real.widthPixels * scale).toInt() and 1.inv()).coerceAtLeast(2)
        capH = ((real.heightPixels * scale).toInt() and 1.inv()).coerceAtLeast(2)

        virtualDisplay = proj.createVirtualDisplay(
            "espelho-painel",
            capW, capH, real.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR or DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC,
            null, null, handler
        )
        running = true
        showPresentation()
    }

    private fun showPresentation() {
        presentation?.let { runCatching { it.dismiss() } }
        presentation = null
        virtualDisplay?.setSurface(null)

        val target = pickDisplay(this)
        if (target == null) {
            val msg = "Nenhum display secundário (painel) encontrado."
            Log.w(TAG, msg)
            toast(msg)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .notify(NOTIF_ID, buildNotification(msg))
            return
        }
        Log.i(TAG, "Usando display ${target.displayId} (${target.name})")

        try {
            val p = ClusterPresentation(this, target, Config.rect(this), capW, capH) { surface: Surface? ->
                virtualDisplay?.setSurface(surface)
            }
            p.show()
            presentation = p
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao abrir janela no display ${target.displayId}", e)
            toast("Falha no display ${target.displayId}: ${e.javaClass.simpleName}")
        }
    }

    private fun teardown() {
        if (tearingDown) return
        tearingDown = true
        running = false
        presentation?.let { runCatching { it.dismiss() } }
        presentation = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { projection?.stop() }
        projection = null
        tearingDown = false
    }

    private fun toast(msg: String) {
        handler.post { Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show() }
    }

    override fun onDestroy() {
        teardown()
        super.onDestroy()
    }
}
