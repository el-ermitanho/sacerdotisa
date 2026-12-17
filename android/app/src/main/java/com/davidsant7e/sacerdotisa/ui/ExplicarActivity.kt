package com.davidsant7e.sacerdotisa.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.davidsant7e.sacerdotisa.Ajustes
import com.davidsant7e.sacerdotisa.Boveda
import com.davidsant7e.sacerdotisa.Motor
import com.davidsant7e.sacerdotisa.motor.Aviso
import com.davidsant7e.sacerdotisa.motor.Revisor
import java.util.concurrent.Executors

/**
 * Menú «Explicar» al seleccionar texto en cualquier app (ACTION_PROCESS_TEXT).
 * Muestra los errores con su porqué y, si la app lo permite, reemplaza el texto corregido.
 */
class ExplicarActivity : Activity() {

    private val principal = Handler(Looper.getMainLooper())
    private val trabajo = Executors.newSingleThreadExecutor()
    private lateinit var lista: LinearLayout
    private lateinit var pie: LinearLayout
    private var texto = ""
    private var soloLectura = true
    private var avisos: List<Aviso> = emptyList()
    private var revisandoIA = false
    private var iaHecha = false
    /** «Corregir todo» muestra primero la vista previa y espera confirmación. */
    private var confirmando = false
    private var calculando = true
    /** Resultados guardados por separado: lo que llegue primero no pisa a lo que llegue después. */
    private var deLocales: List<Aviso>? = null
    private var deLanguageTool: List<Aviso>? = null
    private val calculo = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        texto = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString() ?: ""
        soloLectura = intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        val c = this
        val ajustes = Ajustes(c)

        val col = Vistas.columna(c)
        col.background = Vistas.fondo(c, Vistas.NOCHE, 18, Vistas.DURAZNO)
        col.setPadding(Vistas.dp(c, 16), Vistas.dp(c, 14), Vistas.dp(c, 16), Vistas.dp(c, 14))
        col.addView(Vistas.etiqueta(c, "II · La Sacerdotisa"))
        col.addView(Vistas.margen(Vistas.texto(c, "«${texto.take(300)}${if (texto.length > 300) "…" else ""}»", 14f, Vistas.CREMA), c, arriba = 6))
        lista = Vistas.columna(c)
        val scroll = ScrollView(c)
        scroll.addView(lista)
        col.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        pie = Vistas.fila(c)
        col.addView(Vistas.margen(pie, c, arriba = 10))
        setContentView(col)
        window.setLayout((resources.displayMetrics.widthPixels * 0.92).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)

        val revisor = Motor.revisor(c)
        val filtros = ajustes.filtros()
        pintar(if (ajustes.languageTool) "Revisando con LanguageTool…" else "Revisando…")
        // Reglas locales en un hilo de fondo y con tope de largo (algunas son cuadráticas).
        calculo.execute {
            val locales = runCatching { revisor.locales(Revisor.recortar(texto, Revisor.LIMITE_LOCAL), filtros) }.getOrDefault(emptyList())
            principal.post {
                if (isFinishing) return@post
                calculando = false
                deLocales = locales
                avisos = revisor.conIA(deLanguageTool ?: locales, avisos.filter { a -> a.deIA })
                pintar(if (ajustes.languageTool) "Revisando con LanguageTool…" else null)
            }
        }
        if (ajustes.languageTool && texto.isNotBlank()) {
            val idioma = ajustes.idioma
            trabajo.execute {
                val r = runCatching { Motor.languageTool.revisar(texto, idioma) }
                val combinados = r.getOrNull()?.let { lt -> runCatching { revisor.combinados(Revisor.recortar(texto, Revisor.LIMITE_LOCAL), lt, filtros) }.getOrNull() }
                principal.post {
                    if (isFinishing) return@post
                    if (combinados != null) { deLanguageTool = combinados; avisos = revisor.conIA(combinados, avisos.filter { a -> a.deIA }); pintar(null) }
                    else pintar("Sin conexión con LanguageTool: solo reglas del celular.")
                }
            }
        }
    }

    override fun onDestroy() {
        trabajo.shutdownNow()
        calculo.shutdownNow()
        super.onDestroy()
    }

    private fun pintar(nota: String?) {
        val c = this
        lista.removeAllViews()
        if (nota != null) lista.addView(Vistas.margen(Vistas.texto(c, nota, 12f, Vistas.DURAZNO), c, arriba = 8))
        if (avisos.isEmpty() && !calculando) {
            lista.addView(Vistas.margen(Vistas.texto(c, "✓ No encontré errores.", 15f, Vistas.BLANCO, negrita = true), c, arriba = 10))
        }
        for (a in avisos) {
            lista.addView(Vistas.margen(Vistas.tarjeta(c, a, if (soloLectura) null else { elegido -> corregir(elegido) }), c, arriba = 8))
        }
        pie.removeAllViews()
        if (confirmando) {
            // Vista previa de «Corregir todo»: nada vuelve a la otra app hasta confirmar.
            val cambios = Motor.revisor(c).vistaPrevia(texto, avisos)
            lista.removeAllViews()
            lista.addView(Vistas.margen(Vistas.texto(c, "Revisa los cambios antes de aplicarlos:", 13f, Vistas.CREMA), c, arriba = 8))
            for (p in cambios) {
                val linea = "«${p.antes.trim()}»  →  «${p.despues}»" + if (p.deIA) "  (Gemini)" else ""
                lista.addView(Vistas.margen(Vistas.texto(c, linea, 14f, Vistas.BLANCO), c, arriba = 6))
            }
            pie.addView(Vistas.boton(c, "Cancelar", false) { confirmando = false; pintar(null) })
            pie.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
            if (cambios.isNotEmpty()) pie.addView(Vistas.boton(c, "Aplicar ${cambios.size}", true) { devolver(Motor.revisor(c).corregirTodo(texto, avisos)) })
            return
        }
        pie.addView(Vistas.boton(c, "Cerrar", false) { finish() })
        pie.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        if (Boveda.hay(c) && !iaHecha && !revisandoIA && texto.isNotBlank()) {
            pie.addView(Vistas.boton(c, "Texto completo", false) { revisarCompleto() })
            pie.addView(View(c), LinearLayout.LayoutParams(Vistas.dp(c, 8), 1))
        }
        if (!soloLectura && avisos.any { it.sugerencia != null }) {
            pie.addView(Vistas.boton(c, "Corregir todo", true) { confirmando = true; pintar(null) })
        }
    }

    /** Gemini lee todo el texto: comas, concordancia, sentido. */
    private fun revisarCompleto() {
        revisandoIA = true
        pintar("Revisando el texto completo con Gemini…")
        val modelo = Ajustes(this).modeloGemini
        trabajo.execute {
            val r = runCatching { Motor.gemini.revisar(texto, Boveda.leer(this), modelo) }
            principal.post {
                if (isFinishing) return@post
                revisandoIA = false
                iaHecha = true
                r.onSuccess { rev ->
                    val h = rev.hallazgos
                    val revisor = Motor.revisor(this)
                    avisos = revisor.conIA(avisos, revisor.deIA(h))
                    val nota = if (rev.descartadas > 0) " (${rev.descartadas} sugerencias descartadas por no ser seguras)" else ""
                    pintar(if (h.isEmpty()) "✓ Gemini leyó todo el texto y no encontró más errores.$nota" else if (nota.isNotEmpty()) nota.trim() else null)
                }.onFailure { pintar("No se pudo revisar con Gemini: ${it.message}") }
            }
        }
    }

    private fun corregir(a: Aviso) {
        val (nuevo, _) = Motor.revisor(this).corregir(texto, a) ?: return
        devolver(nuevo)
    }

    /** Devuelve el texto corregido a la app: lo reemplaza en la selección. */
    private fun devolver(nuevo: String) {
        setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, nuevo))
        finish()
    }
}
