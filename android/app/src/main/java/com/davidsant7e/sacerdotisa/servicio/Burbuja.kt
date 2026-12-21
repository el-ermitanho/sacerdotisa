package com.davidsant7e.sacerdotisa.servicio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.davidsant7e.sacerdotisa.servicio.PiezasBurbuja as Vistas
import com.davidsant7e.sacerdotisa.R
import com.davidsant7e.sacerdotisa.motor.Aviso
import com.davidsant7e.sacerdotisa.motor.Revisor

/**
 * La burbuja flotante: pequeña («II · 2») junto al campo donde escribes; al tocarla se abre
 * el panel con cada error y su porqué. No quita el foco al teclado (FLAG_NOT_FOCUSABLE).
 * Usa la ventana de accesibilidad: no necesita el permiso «Mostrar sobre otras apps».
 */
class Burbuja(
    private val c: Context,
    private val alCorregir: (Aviso) -> Unit,
    /** Se llama solo después de que el usuario confirmó la vista previa; recibe los avisos que vio. */
    private val alCorregirTodo: (List<Aviso>) -> Unit,
    /** Qué cambiaría «Corregir todo» (antes → después), para mostrarlo antes de escribir. */
    private val vistaPrevia: (List<Aviso>) -> List<Revisor.Previa>,
    private val alExcluirApp: () -> Unit,
    private val alRevisarCompleto: () -> Unit,
) {
    private val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val raiz = FrameLayout(c)
    private var agregada = false
    /** El panel solo se abre cuando el usuario toca el chip; ningún resultado asíncrono lo abre. */
    private var abierta = false
    /** Si no es null, el panel muestra la vista previa de «Corregir todo» y espera confirmación. */
    private var confirmando: List<Aviso>? = null
    private var avisos: List<Aviso> = emptyList()
    private var campo = Rect()
    private var nombreApp = ""
    /** Mensaje de «Revisar texto completo» (revisando, sin errores, falta la clave…). */
    private var estadoIA: String? = null
    private var ofrecerIA = false
    private var revisandoIA = false

    private val lp = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        title = "La Sacerdotisa"
    }

    init {
        @SuppressLint("ClickableViewAccessibility")
        raiz.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE && abierta) { cerrarPanel(); true } else false
        }
    }

    val visible: Boolean get() = agregada

    /**
     * Muestra (o actualiza) la burbuja junto al campo de texto (coordenadas de pantalla).
     * Sin avisos se esconde, salvo que se pueda ofrecer «Revisar texto completo».
     */
    fun mostrar(
        nuevos: List<Aviso>,
        campoEnPantalla: Rect,
        app: String,
        ofrecerRevisionCompleta: Boolean = false,
        mensajeIA: String? = null,
        revisando: Boolean = false,
    ) {
        if (confirmando != null && confirmando != nuevos) confirmando = null // los avisos cambiaron: la vista previa ya no vale
        avisos = nuevos
        campo = Rect(campoEnPantalla)
        nombreApp = app
        ofrecerIA = ofrecerRevisionCompleta
        estadoIA = mensajeIA
        revisandoIA = revisando
        if (avisos.isEmpty() && !ofrecerIA && estadoIA == null) { ocultar(); return }
        dibujar()
    }

    fun ocultar() {
        abierta = false
        confirmando = null
        if (agregada) {
            runCatching { wm.removeView(raiz) }
            agregada = false
        }
    }

    private fun cerrarPanel() {
        abierta = false
        confirmando = null
        dibujar()
    }

    private fun dibujar() {
        raiz.removeAllViews()
        val pantalla = c.resources.displayMetrics
        val vista: View
        if (abierta) {
            vista = confirmando?.let { panelConfirmar(it) } ?: panel()
            val ancho = pantalla.widthPixels - Vistas.dp(c, 24)
            val maxAlto = (pantalla.heightPixels * 0.5).toInt()
            vista.measure(
                View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(maxAlto, View.MeasureSpec.AT_MOST),
            )
            lp.width = ancho
            lp.height = vista.measuredHeight
            lp.x = Vistas.dp(c, 12)
            // Campo abajo (WhatsApp, Messenger): el panel va encima. Campo arriba (Notas): debajo de su borde superior.
            val arriba = campo.top - Vistas.dp(c, 8) - lp.height
            lp.y = if (arriba > Vistas.dp(c, 32)) arriba else (campo.top + Vistas.dp(c, 48)).coerceAtMost(pantalla.heightPixels - lp.height)
        } else {
            vista = chip()
            vista.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
            lp.width = WindowManager.LayoutParams.WRAP_CONTENT
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT
            lp.x = (campo.right - vista.measuredWidth - Vistas.dp(c, 8)).coerceIn(0, pantalla.widthPixels - vista.measuredWidth)
            val arriba = campo.top - vista.measuredHeight - Vistas.dp(c, 6)
            lp.y = if (arriba > Vistas.dp(c, 32)) arriba else campo.top + Vistas.dp(c, 6)
        }
        raiz.addView(vista)
        if (agregada) runCatching { wm.updateViewLayout(raiz, lp) }
        else agregada = runCatching { wm.addView(raiz, lp) }.isSuccess
    }

    /** «II · 2» (o «II · revisar» si no hay avisos pero se puede revisar el texto completo). */
    private fun chip(): View {
        val n = avisos.size
        val etiqueta = when {
            revisandoIA -> "II  ·  revisando…"
            n == 0 -> "II  ·  revisar texto"
            else -> "II  ·  $n ${if (n == 1) "aviso" else "avisos"}"
        }
        // El chip es durazno con texto noche en claro y en oscuro: la marca, siempre igual.
        val t = Vistas.texto(c, etiqueta, R.dimen.arcanos_texto_etiqueta, R.color.arcanos_noche, negrita = true)
        t.background = Vistas.fondo(c, R.color.arcanos_durazno, R.dimen.arcanos_radio_pill)
        t.gravity = Gravity.CENTER
        t.minHeight = Vistas.px(c, R.dimen.arcanos_toque_min)
        t.setPadding(Vistas.px(c, R.dimen.arcanos_esp_4), 0, Vistas.px(c, R.dimen.arcanos_esp_4), 0)
        t.elevation = Vistas.dp(c, 6).toFloat()
        t.contentDescription = if (n == 0) "La Sacerdotisa: revisar el texto completo." else "La Sacerdotisa: $n avisos. Toca para ver por qué."
        t.setOnClickListener { abierta = true; dibujar() }
        return t
    }

    private fun panel(): View {
        val col = hoja()

        val cabeza = Vistas.fila(c)
        val titulo = Vistas.texto(c, "II · La Sacerdotisa", R.dimen.arcanos_texto_titulo_seccion, negrita = true)
        cabeza.addView(titulo, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val cerrar = Vistas.texto(c, "✕", R.dimen.arcanos_texto_titulo_seccion, R.color.arcanos_tinta_tenue)
        cerrar.gravity = Gravity.CENTER
        cerrar.minWidth = Vistas.px(c, R.dimen.arcanos_toque_min)
        cerrar.minHeight = Vistas.px(c, R.dimen.arcanos_toque_min)
        cerrar.contentDescription = "Cerrar"
        cerrar.setOnClickListener { cerrarPanel() }
        cabeza.addView(cerrar)
        col.addView(cabeza)

        // Revisión del texto completo (comas, concordancia, sentido) con Gemini, solo si la pides.
        if (ofrecerIA || estadoIA != null) {
            val fila = Vistas.fila(c)
            val nota = Vistas.texto(c, estadoIA ?: "¿Comas, concordancia o una frase rara? Revisa todo el texto.", R.dimen.arcanos_texto_secundario, R.color.arcanos_tinta_tenue)
            fila.addView(nota, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            if (ofrecerIA && !revisandoIA) {
                val b = Vistas.boton(c, "Revisar texto completo", false) { alRevisarCompleto() }
                fila.addView(b, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    .also { it.marginStart = Vistas.px(c, R.dimen.arcanos_esp_2) })
            }
            col.addView(Vistas.margen(fila, c, R.dimen.arcanos_esp_2))
        }

        val lista = Vistas.columna(c)
        for (a in avisos) lista.addView(Vistas.margen(Vistas.tarjeta(c, a) { alCorregir(it) }, c, R.dimen.arcanos_esp_2))
        val scroll = ScrollView(c)
        scroll.addView(lista)
        col.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).also {
            it.height = LinearLayout.LayoutParams.WRAP_CONTENT
        })

        val pie = Vistas.fila(c)
        pie.addView(Vistas.boton(c, "No revisar en $nombreApp", false) { ocultar(); alExcluirApp() })
        pie.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        if (avisos.count { it.sugerencia != null } > 1) pie.addView(Vistas.boton(c, "Corregir todo", true) { confirmando = avisos; dibujar() })
        col.addView(Vistas.margen(pie, c, R.dimen.arcanos_esp_3))
        return col
    }

    /** Vista previa de «Corregir todo»: cada cambio como «antes → después»; no se escribe nada hasta confirmar. */
    private fun panelConfirmar(previstos: List<Aviso>): View {
        val col = hoja()
        val cambios = vistaPrevia(previstos)
        col.addView(Vistas.texto(c, "II · Corregir todo (${cambios.size})", R.dimen.arcanos_texto_titulo_seccion, negrita = true))
        col.addView(Vistas.margen(Vistas.texto(c, "Revisa los cambios antes de aplicarlos:", R.dimen.arcanos_texto_secundario, R.color.arcanos_tinta_tenue), c, R.dimen.arcanos_esp_1))
        val lista = Vistas.columna(c)
        for (p in cambios) {
            val linea = "«${p.antes.trim()}»  →  «${p.despues}»" + if (p.deIA) "  (Gemini)" else ""
            lista.addView(Vistas.margen(Vistas.texto(c, linea, R.dimen.arcanos_texto_cuerpo_fuerte, negrita = true), c, R.dimen.arcanos_esp_2))
        }
        val scroll = ScrollView(c)
        scroll.addView(lista)
        // Con peso 1 y alto 0 la lista cede el espacio: con muchos cambios los botones no quedan cortados.
        col.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        val pie = Vistas.fila(c)
        pie.addView(Vistas.boton(c, "Cancelar", false) { confirmando = null; dibujar() })
        pie.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        if (cambios.isNotEmpty()) pie.addView(Vistas.boton(c, "Aplicar ${cambios.size}", true) {
            confirmando = null
            alCorregirTodo(previstos)
        })
        col.addView(Vistas.margen(pie, c, R.dimen.arcanos_esp_3))
        return col
    }

    /** Fondo del panel: hoja de superficie con borde y radio de 16 dp, como las tarjetas de Arcanos UI. */
    private fun hoja(): LinearLayout {
        val col = Vistas.columna(c)
        col.background = Vistas.fondo(c, R.color.arcanos_superficie, R.dimen.arcanos_radio_l, R.color.arcanos_borde)
        col.elevation = Vistas.dp(c, 8).toFloat()
        val p = Vistas.px(c, R.dimen.arcanos_esp_4)
        col.setPadding(p, Vistas.px(c, R.dimen.arcanos_esp_3), p, Vistas.px(c, R.dimen.arcanos_esp_3))
        return col
    }
}
