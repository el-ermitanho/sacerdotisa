package com.davidsant7e.sacerdotisa.servicio

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DimenRes
import com.davidsant7e.sacerdotisa.R
import com.davidsant7e.sacerdotisa.motor.Aviso

/**
 * Piezas de la burbuja, en vistas de Android (corre en la ventana de accesibilidad, fuera de Compose).
 * Colores y medidas salen de Arcanos UI (R.color.arcanos_*, R.dimen.arcanos_*), con su variante oscura.
 */
internal object PiezasBurbuja {

    fun color(c: Context, @ColorRes id: Int): Int = c.getColor(id)

    fun px(c: Context, @DimenRes id: Int): Int = c.resources.getDimensionPixelSize(id)

    fun dp(c: Context, v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), c.resources.displayMetrics).toInt()

    fun fondo(c: Context, @ColorRes relleno: Int, @DimenRes radio: Int = R.dimen.arcanos_radio_l, @ColorRes borde: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color(c, relleno))
            cornerRadius = c.resources.getDimension(radio)
            if (borde != null) setStroke(dp(c, 1), color(c, borde))
        }

    /** Texto con un tamaño de Arcanos UI (por defecto el cuerpo, 16 sp) y un color de la paleta. */
    fun texto(
        c: Context,
        t: CharSequence,
        @DimenRes tamano: Int = R.dimen.arcanos_texto_cuerpo,
        @ColorRes tinta: Int = R.color.arcanos_tinta,
        negrita: Boolean = false,
    ): TextView = TextView(c).apply {
        text = t
        setTextSize(TypedValue.COMPLEX_UNIT_PX, c.resources.getDimension(tamano))
        setTextColor(color(c, tinta))
        if (negrita) setTypeface(typeface, Typeface.BOLD)
    }

    /** Encabezado pequeño en oración (no MAYÚSCULAS), en el durazno que sirve como texto. */
    fun etiqueta(c: Context, t: String): TextView =
        texto(c, t, R.dimen.arcanos_texto_etiqueta, R.color.arcanos_acento_texto, negrita = true)

    /** Botón principal (relleno primario) o secundario (contorno), con el área mínima tocable. */
    fun boton(c: Context, t: String, principal: Boolean, alPulsar: () -> Unit): Button =
        Button(c).apply {
            text = t
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_PX, c.resources.getDimension(R.dimen.arcanos_texto_etiqueta))
            setTextColor(color(c, if (principal) R.color.arcanos_sobre_primario else R.color.arcanos_primario))
            background = if (principal) fondo(c, R.color.arcanos_primario, R.dimen.arcanos_radio_pill)
            else fondo(c, android.R.color.transparent, R.dimen.arcanos_radio_pill, R.color.arcanos_borde_control)
            minHeight = px(c, R.dimen.arcanos_toque_min)
            minimumHeight = px(c, R.dimen.arcanos_toque_min)
            setPadding(px(c, R.dimen.arcanos_esp_4), 0, px(c, R.dimen.arcanos_esp_4), 0)
            stateListAnimator = null
            setOnClickListener { alPulsar() }
        }

    fun columna(c: Context): LinearLayout = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }

    fun fila(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    /** Margen superior con un espacio de Arcanos UI. */
    fun margen(v: View, c: Context, @DimenRes arriba: Int): View {
        val lp = (v.layoutParams as? LinearLayout.LayoutParams)
            ?: LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, px(c, arriba), 0, 0)
        v.layoutParams = lp
        return v
    }

    /** Tarjeta de un aviso: tipo, «original» → «sugerencia», el porqué y (si hay) el botón «Corregir». */
    fun tarjeta(c: Context, a: Aviso, alCorregir: ((Aviso) -> Unit)?): View {
        val e = a.explicacion
        val col = columna(c)
        col.background = fondo(c, R.color.arcanos_superficie_alta, R.dimen.arcanos_radio_m)
        val p = px(c, R.dimen.arcanos_esp_3)
        col.setPadding(p, p, p, p)
        col.addView(etiqueta(c, if (a.deIA) "${e.titulo} · Gemini" else e.titulo))
        val cambio = if (a.sugerencia != null) "«${e.original.trim()}»  →  «${a.sugerencia}»" else "«${e.original.trim()}»"
        col.addView(margen(texto(c, cambio, R.dimen.arcanos_texto_cuerpo_fuerte, negrita = true), c, R.dimen.arcanos_esp_1))
        // Lo que explica Gemini es una cita de la IA, no la voz de la app: cursiva.
        val porque = texto(c, e.porque)
        if (a.deIA) porque.setTypeface(porque.typeface, Typeface.ITALIC)
        col.addView(margen(porque, c, R.dimen.arcanos_esp_1))
        // Si la explicación es la general de la categoría, el mensaje de LanguageTool dice más.
        if (a.deLanguageTool && e.mensaje.isNotBlank() && e.mensaje != e.porque) {
            col.addView(margen(texto(c, "LanguageTool: ${e.mensaje}", R.dimen.arcanos_texto_secundario, R.color.arcanos_tinta_tenue), c, R.dimen.arcanos_esp_1))
        }
        if (alCorregir != null && a.sugerencia != null) {
            val f = fila(c)
            f.gravity = Gravity.END
            // Secundario: el principal del panel es «Corregir todo».
            f.addView(boton(c, "Corregir", false) { alCorregir(a) })
            col.addView(margen(f, c, R.dimen.arcanos_esp_2))
        }
        return col
    }
}
