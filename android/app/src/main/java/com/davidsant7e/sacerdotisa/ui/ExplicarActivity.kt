package com.davidsant7e.sacerdotisa.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.davidsant7e.sacerdotisa.Ajustes
import com.davidsant7e.sacerdotisa.Boveda
import com.davidsant7e.sacerdotisa.Motor
import com.davidsant7e.sacerdotisa.motor.Aviso
import com.davidsant7e.sacerdotisa.motor.Revisor
import com.davidsant7e.sacerdotisa.ui.tema.TemaSacerdotisa
import io.github.el_ermitanho.arcanos.ui.Arcanos
import io.github.el_ermitanho.arcanos.ui.ArcanosEspacios
import java.util.concurrent.Executors

/**
 * Menú «Explicar» al seleccionar texto en cualquier app (ACTION_PROCESS_TEXT).
 * Muestra los errores con su porqué y, si la app lo permite, reemplaza el texto corregido.
 */
class ExplicarActivity : ComponentActivity() {

    private val principal = Handler(Looper.getMainLooper())
    private val trabajo = Executors.newSingleThreadExecutor()
    private var texto = ""
    private var soloLectura = true
    private var avisos by mutableStateOf<List<Aviso>>(emptyList())
    private var nota by mutableStateOf<String?>(null)
    private var revisandoIA by mutableStateOf(false)
    private var iaHecha by mutableStateOf(false)
    /** «Corregir todo» muestra primero la vista previa y espera confirmación. */
    private var confirmando by mutableStateOf(false)
    private var calculando by mutableStateOf(true)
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

        setContent { TemaSacerdotisa { Dialogo() } }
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

    /** Antes reconstruía las vistas; ahora solo cambia la nota: Compose repinta con el estado. */
    private fun pintar(n: String?) {
        nota = n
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

    // ───────────────────────── Interfaz ─────────────────────────

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun Dialogo() {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(ArcanosEspacios.Esp4)) {
                Text("II · La Sacerdotisa", style = MaterialTheme.typography.titleMedium)
                Text(
                    "«${texto.take(300)}${if (texto.length > 300) "…" else ""}»",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = ArcanosEspacios.Esp1),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp2),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(top = ArcanosEspacios.Esp3),
                ) {
                    if (confirmando) VistaPrevia() else Lista()
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp2, Alignment.End),
                    modifier = Modifier.fillMaxWidth().padding(top = ArcanosEspacios.Esp3),
                ) {
                    if (confirmando) {
                        // Vista previa de «Corregir todo»: nada vuelve a la otra app hasta confirmar.
                        val cambios = Motor.revisor(this@ExplicarActivity).vistaPrevia(texto, avisos)
                        TextButton(onClick = { confirmando = false; pintar(null) }) { Text("Cancelar") }
                        if (cambios.isNotEmpty()) Button(onClick = { devolver(Motor.revisor(this@ExplicarActivity).corregirTodo(texto, avisos)) }) {
                            Text("Aplicar ${cambios.size}")
                        }
                    } else {
                        TextButton(onClick = { finish() }) { Text("Cerrar") }
                        if (Boveda.hay(this@ExplicarActivity) && !iaHecha && !revisandoIA && texto.isNotBlank()) {
                            OutlinedButton(onClick = ::revisarCompleto) { Text("Texto completo") }
                        }
                        if (!soloLectura && avisos.any { it.sugerencia != null }) {
                            Button(onClick = { confirmando = true; pintar(null) }) { Text("Corregir todo") }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Lista() {
        nota?.let { Ayuda(it) }
        if (avisos.isEmpty() && !calculando) {
            Text("✓ No encontré errores.", style = Arcanos.estilos.cuerpoFuerte, color = Arcanos.colores.exito)
        }
        for (a in avisos) TarjetaAviso(a, if (soloLectura) null else { elegido -> corregir(elegido) }, sobreHoja = true)
    }

    @Composable
    private fun VistaPrevia() {
        Text("Revisa los cambios antes de aplicarlos:")
        for (p in Motor.revisor(this).vistaPrevia(texto, avisos)) {
            val linea = "«${p.antes.trim()}»  →  «${p.despues}»" + if (p.deIA) "  (Gemini)" else ""
            Text(linea, style = Arcanos.estilos.cuerpoFuerte)
        }
    }
}
