package com.espelho.painel

import android.content.Context

/** Configurações salvas: qual display usar e a área (em %) onde o espelho aparece. */
object Config {
    private fun p(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    /** -1 = automático (primeiro display que não seja o principal). */
    fun displayId(c: Context): Int = p(c).getInt("display", -1)

    fun setDisplayId(c: Context, id: Int) {
        p(c).edit().putInt("display", id).apply()
    }

    /** [x, y, largura, altura] em % do display do painel. Padrão: centralizado. */
    fun rect(c: Context): IntArray {
        val s = p(c)
        return intArrayOf(
            s.getInt("x", 20),
            s.getInt("y", 15),
            s.getInt("w", 60),
            s.getInt("h", 70)
        )
    }

    fun setRect(c: Context, x: Int, y: Int, w: Int, h: Int) {
        p(c).edit()
            .putInt("x", x.coerceIn(0, 99))
            .putInt("y", y.coerceIn(0, 99))
            .putInt("w", w.coerceIn(5, 100))
            .putInt("h", h.coerceIn(5, 100))
            .apply()
    }
}
