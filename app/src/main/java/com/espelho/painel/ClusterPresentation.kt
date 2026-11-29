package com.espelho.painel

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.DisplayMetrics
import android.view.Display
import android.view.Gravity
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import kotlin.math.min

/**
 * Janela que aparece no display do painel de instrumentos e mostra o vídeo
 * da tela da central. A janela tem só o tamanho da área escolhida e é
 * transparente fora dela, então o resto do painel continua visível.
 */
class ClusterPresentation(
    ctx: Context,
    private val target: Display,
    private val pct: IntArray,       // x, y, w, h em %
    private val capW: Int,
    private val capH: Int,
    private val onSurface: (Surface?) -> Unit
) : Presentation(ctx, target) {

    init {
        // Janela de overlay: funciona em displays que não são "presentation" puros.
        window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val m = DisplayMetrics()
        @Suppress("DEPRECATION")
        target.getRealMetrics(m)

        val boxX = m.widthPixels * pct[0] / 100
        val boxY = m.heightPixels * pct[1] / 100
        val boxW = (m.widthPixels * pct[2] / 100).coerceAtLeast(16)
        val boxH = (m.heightPixels * pct[3] / 100).coerceAtLeast(16)

        // Mantém a proporção da tela da central dentro da caixa (sem esticar).
        val scale = min(boxW.toFloat() / capW, boxH.toFloat() / capH)
        val w = (capW * scale).toInt().coerceAtLeast(16)
        val h = (capH * scale).toInt().coerceAtLeast(16)
        val left = boxX + (boxW - w) / 2
        val top = boxY + (boxH - h) / 2

        val win = window ?: return
        win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        win.setFormat(PixelFormat.TRANSLUCENT)
        win.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        win.addFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        val lp = win.attributes
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = left
        lp.y = top
        lp.width = w
        lp.height = h
        win.attributes = lp

        val sv = SurfaceView(context)
        sv.setZOrderMediaOverlay(true)
        sv.holder.setFixedSize(capW, capH)
        sv.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = onSurface(holder.surface)
            override fun surfaceChanged(holder: SurfaceHolder, f: Int, w: Int, h: Int) {}
            override fun surfaceDestroyed(holder: SurfaceHolder) = onSurface(null)
        })
        setContentView(sv)
    }
}
