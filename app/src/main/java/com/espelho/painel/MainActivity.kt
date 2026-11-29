package com.espelho.painel

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Ao abrir, pede a captura de tela (ou usa a permissão já concedida via ADB)
 * e começa a espelhar sozinho. Também mostra os displays encontrados e permite
 * ajustar a área do espelho.
 */
class MainActivity : Activity() {

    private val reqCapture = 100
    private lateinit var status: TextView
    private lateinit var displaysBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyExtras(intent)
        buildUi()
        ensureStarted()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyExtras(intent)
        if (MirrorService.running) MirrorService.send(this, MirrorService.ACTION_RELAYOUT)
        refreshDisplays()
    }

    /** Permite configurar por ADB: am start ... --ei display_id 2 --ei x 20 --ei y 15 --ei w 60 --ei h 70 */
    private fun applyExtras(i: Intent?) {
        if (i == null) return
        if (i.hasExtra("display_id")) Config.setDisplayId(this, i.getIntExtra("display_id", -1))
        if (i.hasExtra("x") || i.hasExtra("y") || i.hasExtra("w") || i.hasExtra("h")) {
            val r = Config.rect(this)
            Config.setRect(
                this,
                i.getIntExtra("x", r[0]), i.getIntExtra("y", r[1]),
                i.getIntExtra("w", r[2]), i.getIntExtra("h", r[3])
            )
        }
    }

    private fun ensureStarted() {
        if (!Settings.canDrawOverlays(this)) {
            setStatus(
                "Falta a permissão de sobreposição. Conceda na tela que abriu, ou rode:\n" +
                    "adb shell appops set $packageName SYSTEM_ALERT_WINDOW allow"
            )
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            }
            return
        }
        if (MirrorService.running) {
            setStatus("Espelhando.")
            return
        }
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mpm.createScreenCaptureIntent(), reqCapture)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != reqCapture) return
        if (resultCode == RESULT_OK && data != null) {
            val svc = Intent(this, MirrorService::class.java)
                .putExtra(MirrorService.EXTRA_CODE, resultCode)
                .putExtra(MirrorService.EXTRA_DATA, data)
            startForegroundService(svc)
            setStatus("Espelhando. Se o painel não mostrar nada, veja a lista de displays abaixo.")
        } else {
            setStatus("Captura de tela negada. Toque em Iniciar para tentar de novo.")
        }
    }

    // ---------------- Interface ----------------

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        root.addView(TextView(this).apply { text = "Espelho Painel"; textSize = 26f })
        status = TextView(this).apply { textSize = 16f; setPadding(0, 16, 0, 16) }
        root.addView(status)

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Button(this).apply {
            text = "Iniciar"
            setOnClickListener { ensureStarted() }
        })
        row.addView(Button(this).apply {
            text = "Parar"
            setOnClickListener {
                MirrorService.send(this@MainActivity, MirrorService.ACTION_STOP)
                setStatus("Parado.")
            }
        })
        row.addView(Button(this).apply {
            text = "Reaplicar"
            setOnClickListener {
                if (MirrorService.running) MirrorService.send(this@MainActivity, MirrorService.ACTION_RELAYOUT)
                else ensureStarted()
            }
        })
        root.addView(row)

        root.addView(TextView(this).apply {
            text = "\nDisplay do painel (toque para escolher):"
            textSize = 16f
        })
        displaysBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(displaysBox)

        root.addView(TextView(this).apply { text = "\nÁrea do espelho no painel (%):"; textSize = 16f })
        val r = Config.rect(this)
        val names = arrayOf("Posição X", "Posição Y", "Largura", "Altura")
        val bars = Array(4) { i ->
            SeekBar(this).apply { max = 100; progress = r[i] }
        }
        for (i in 0 until 4) {
            root.addView(TextView(this).apply { text = names[i] })
            root.addView(bars[i])
            bars[i].setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {
                    Config.setRect(
                        this@MainActivity,
                        bars[0].progress, bars[1].progress, bars[2].progress, bars[3].progress
                    )
                    if (MirrorService.running) MirrorService.send(this@MainActivity, MirrorService.ACTION_RELAYOUT)
                }
            })
        }

        setContentView(ScrollView(this).apply { addView(root) })
        refreshDisplays()
    }

    private fun refreshDisplays() {
        displaysBox.removeAllViews()
        val dm = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val chosen = Config.displayId(this)
        displaysBox.addView(Button(this).apply {
            text = (if (chosen < 0) "● " else "○ ") + "Automático"
            setOnClickListener { chooseDisplay(-1) }
        })
        for (d in dm.displays) {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            d.getRealMetrics(m)
            val main = if (d.displayId == Display.DEFAULT_DISPLAY) "  [central - origem]" else ""
            displaysBox.addView(Button(this).apply {
                text = (if (chosen == d.displayId) "● " else "○ ") +
                    "Display ${d.displayId}: ${d.name} ${m.widthPixels}x${m.heightPixels}$main"
                isEnabled = d.displayId != Display.DEFAULT_DISPLAY
                setOnClickListener { chooseDisplay(d.displayId) }
            })
        }
        if (dm.displays.size <= 1) {
            displaysBox.addView(TextView(this).apply {
                text = "Só a tela da central foi encontrada. O painel não aparece como display para apps comuns."
                visibility = View.VISIBLE
            })
        }
    }

    private fun chooseDisplay(id: Int) {
        Config.setDisplayId(this, id)
        refreshDisplays()
        if (MirrorService.running) MirrorService.send(this, MirrorService.ACTION_RELAYOUT)
    }

    private fun setStatus(s: String) {
        status.text = s
    }
}
