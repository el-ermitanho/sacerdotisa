package com.davidsant7e.sacerdotisa.servicio

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.database.ContentObserver
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.content.SharedPreferences
import android.widget.Toast
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.davidsant7e.sacerdotisa.Ajustes
import com.davidsant7e.sacerdotisa.Boveda
import com.davidsant7e.sacerdotisa.Motor
import com.davidsant7e.sacerdotisa.motor.Aviso
import com.davidsant7e.sacerdotisa.motor.Revisor
import com.davidsant7e.sacerdotisa.motor.debeApagarse
import com.davidsant7e.sacerdotisa.motor.LanguageTool
import com.davidsant7e.sacerdotisa.motor.esCampoSensible
import com.davidsant7e.sacerdotisa.registro.Registro
import java.util.concurrent.Executors

/**
 * Lee lo que escribes en el campo de texto que tiene el foco (WhatsApp, Notas, Messenger…),
 * lo revisa y muestra la burbuja. Nunca lee campos de contraseña ni guarda el texto.
 *
 * Revisión: reglas locales a los 0,4 s de dejar de escribir; LanguageTool a los 1,5 s
 * (si está activado), sin pasar de 10 consultas por minuto.
 */
class SacerdotisaService : AccessibilityService() {

    private val principal = Handler(Looper.getMainLooper())
    /** Red (LanguageTool, Gemini): puede tardar decenas de segundos. */
    private val trabajo = Executors.newSingleThreadExecutor()
    /** Reglas locales: cuadráticas en textos largos, así que nunca corren en el hilo principal. */
    private val calculo = Executors.newSingleThreadExecutor()
    private lateinit var ajustes: Ajustes
    private lateinit var burbuja: Burbuja

    private var nodo: AccessibilityNodeInfo? = null
    /** Con qué se identificó el campo al leerlo, para comprobar que sigue siendo el mismo antes de escribir. */
    private var campoId: String? = null
    private var campoClase: CharSequence? = null
    private var campoVentana = -1
    private var paquete = ""
    private var texto = ""
    private var avisos: List<Aviso> = emptyList()
    /** Avisos de las reglas y LanguageTool (sin los de la IA). */
    private var avisosBase: List<Aviso> = emptyList()
    /** Avisos de «Revisar texto completo» (Gemini) para el texto actual. */
    private var avisosIA: List<Aviso> = emptyList()
    private var mensajeIA: String? = null
    private var revisandoIA = false
    private var version = 0
    private var apagando = false
    /** Copias de los ajustes que se leen en cada evento (SharedPreferences en cada evento es caro); se refrescan al cambiar. */
    @Volatile private var protegidas: Set<String> = emptySet()
    @Volatile private var apagarConBancos = true
    @Volatile private var excluidas: Set<String> = emptySet()
    /** Paquetes de los teclados instalados y activados (no «cualquier nombre con keyboard»). */
    @Volatile private var teclados: Set<String> = emptySet()
    private val alCambiarAjustes = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> cargarAjustes() }
    private val observadorTeclados = object : ContentObserver(principal) {
        override fun onChange(selfChange: Boolean) { cargarTeclados() }
    }

    private val revisarLocal = Runnable { revisarAhora() }
    private val revisarConLanguageTool = Runnable { consultarLanguageTool() }

    override fun onServiceConnected() {
        super.onServiceConnected()
        ajustes = Ajustes(this)
        cargarAjustes()
        cargarTeclados()
        ajustes.alCambiar(alCambiarAjustes)
        contentResolver.registerContentObserver(Settings.Secure.getUriFor(Settings.Secure.ENABLED_INPUT_METHODS), false, observadorTeclados)
        burbuja = Burbuja(
            this,
            alCorregir = { corregir(it) },
            alCorregirTodo = { corregirTodo(it) },
            vistaPrevia = { Motor.revisor(this).vistaPrevia(texto, it) },
            alExcluirApp = {
                ajustes.excluir(paquete)
                avisos = emptyList()
            },
            alRevisarCompleto = { revisarTextoCompleto() },
        )
        Interruptor.instancia = java.lang.ref.WeakReference(this)
        Log.i(TAG, "Servicio conectado")
        Registro.evento("SERVICIO", "conectado")
        // Al reactivarse (botón rápido) puede que ya estés dentro de un banco: no se espera a un cambio de ventana.
        val primerPlano = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
        if (enAppProtegida(primerPlano)) protegerse(primerPlano!!)
    }

    private fun cargarAjustes() {
        protegidas = ajustes.protegidas
        apagarConBancos = ajustes.apagarConBancos
        excluidas = ajustes.excluidas
    }

    private fun cargarTeclados() {
        teclados = runCatching {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).enabledInputMethodList.map { it.packageName }.toSet()
        }.getOrDefault(teclados)
    }

    /** ¿Esta app está en la lista de bancos y la protección está activada? */
    private fun enAppProtegida(pkg: String?): Boolean = debeApagarse(pkg, protegidas, apagarConBancos)

    /** Se abrió (o estás dentro de) una app de banco de la lista: no se lee nada y el servicio se apaga. */
    private fun protegerse(pkg: String) {
        if (apagando) return // ya se pidió apagar; llegan más eventos mientras tanto
        apagando = true
        Log.i(TAG, "App protegida ($pkg): la burbuja se apaga")
        Registro.evento("BANCO", "detectado", "app" to pkg)
        val app = applicationContext
        principal.post {
            android.widget.Toast.makeText(app, "La Sacerdotisa se apagó para ${nombreDeApp(pkg)}. Enciéndela con el botón rápido.", android.widget.Toast.LENGTH_LONG).show()
        }
        apagarse()
    }

    /** Se apaga del todo (sale de la lista de Accesibilidad); se vuelve a encender con el botón rápido. */
    fun apagarse() {
        Registro.evento("SERVICIO", "apagado")
        olvidar()
        Interruptor.instancia = null
        disableSelf()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (!::burbuja.isInitialized) return
        val pkg = e.packageName?.toString() ?: return
        // Con cualquier evento (no solo al cambiar de ventana): si la app en primer plano es un banco, no se lee.
        if (enAppProtegida(pkg)) { protegerse(pkg); return }
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                // Cambió de app o de pantalla: si no es el teclado, se esconde hasta que vuelvas a escribir.
                if (pkg != paquete && pkg != packageName && !esTeclado(pkg)) olvidar()
            }
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED -> {
                val n = e.source ?: return
                val prohibido = n.isPassword || esCampoSensible(n.inputType) || !ajustes.burbuja || pkg in excluidas
                if (pkg == packageName || !n.isEditable || prohibido) {
                    // Un campo sensible o excluido en cualquier evento (no solo al enfocarlo): se olvida lo que hubiera.
                    if (e.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED || (n.isEditable && prohibido)) olvidar()
                    return
                }
                val actual = leerTexto(n)
                nodo = n
                campoId = n.viewIdResourceName
                campoClase = n.className
                campoVentana = n.windowId
                paquete = pkg
                if (actual != texto || e.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
                    if (actual != texto) olvidarIA()
                    texto = actual
                    version++
                    principal.removeCallbacks(revisarLocal)
                    principal.removeCallbacks(revisarConLanguageTool)
                    if (texto.isBlank()) { avisos = emptyList(); avisosBase = emptyList(); burbuja.ocultar(); return }
                    principal.postDelayed(revisarLocal, 400)
                    if (ajustes.languageTool) principal.postDelayed(revisarConLanguageTool, 1500)
                } else if (burbuja.visible) {
                    mostrar() // mismo texto, pero el campo pudo moverse (se abrió el teclado): reubicar
                }
            }
        }
    }

    private fun leerTexto(n: AccessibilityNodeInfo): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && n.isShowingHintText) return ""
        return n.text?.toString() ?: ""
    }

    private fun olvidar() {
        principal.removeCallbacks(revisarLocal)
        principal.removeCallbacks(revisarConLanguageTool)
        version++
        texto = ""
        avisos = emptyList()
        avisosBase = emptyList()
        olvidarIA()
        nodo = null
        campoId = null
        campoClase = null
        campoVentana = -1
        if (::burbuja.isInitialized) burbuja.ocultar()
    }

    private fun olvidarIA() {
        avisosIA = emptyList()
        mensajeIA = null
        revisandoIA = false
    }

    /** Reglas locales en un hilo de fondo y con tope de largo; el resultado se descarta si el texto ya cambió. */
    private fun revisarAhora() {
        val t = texto
        val v = version
        val filtros = ajustes.filtros()
        val revisor = Motor.revisor(this)
        calculo.execute {
            val r = runCatching { revisor.locales(Revisor.recortar(t, Revisor.LIMITE_LOCAL), filtros) }.getOrDefault(emptyList())
            principal.post {
                if (v != version || t != texto) return@post
                avisosBase = r
                juntar()
                mostrar()
            }
        }
    }

    private fun juntar() {
        avisos = Motor.revisor(this).conIA(avisosBase, avisosIA)
    }

    /** «Revisar texto completo»: Gemini lee todo el texto (comas, concordancia, sentido). */
    private fun revisarTextoCompleto() {
        val t = texto
        val v = version
        if (t.isBlank() || revisandoIA) return
        if (!Boveda.hay(this)) {
            mensajeIA = "Para revisar el texto completo, abre La Sacerdotisa y pega tu clave de Gemini."
            mostrar()
            return
        }
        revisandoIA = true
        mensajeIA = "Revisando el texto completo…"
        mostrar()
        val modelo = ajustes.modeloGemini
        trabajo.execute {
            val r = runCatching { Motor.gemini.revisar(t, Boveda.leer(this), modelo) }
            principal.post {
                if (v != version || t != texto) return@post // ya escribiste otra cosa
                revisandoIA = false
                r.onSuccess { revision ->
                    avisosIA = Motor.revisor(this).deIA(revision.hallazgos)
                    val descartadas = revision.descartadas
                    val nota = if (descartadas > 0) " ($descartadas ${if (descartadas == 1) "sugerencia descartada" else "sugerencias descartadas"} por no ser seguras)" else ""
                    if (descartadas > 0) Registro.evento("GEMINI", "descartadas", "cantidad" to descartadas)
                    mensajeIA = if (avisosIA.isEmpty()) "✓ Gemini leyó todo el texto y no encontró más errores.$nota" else
                        "Gemini encontró ${avisosIA.size} ${if (avisosIA.size == 1) "detalle" else "detalles"} en el texto completo.$nota"
                }.onFailure { x ->
                    mensajeIA = "No se pudo revisar con Gemini: ${x.message}"
                }
                juntar()
                mostrar() // no abre el panel: solo se abre si lo abriste tú
            }
        }
    }

    /** Se ofrece la revisión completa en textos de varias palabras (no en un «ok» o un «jaja»). */
    private fun ofrecerIA(): Boolean = Regex("\\p{L}+").findAll(texto).count() >= 6

    private fun consultarLanguageTool() {
        val lt = Motor.languageTool
        val t = texto
        val v = version
        if (t.isBlank() || t.length > 5000 || !lt.puedeConsultar()) return
        val idioma = ajustes.idioma
        val filtros = ajustes.filtros()
        val revisor = Motor.revisor(this)
        trabajo.execute {
            val respuesta = try {
                lt.revisar(t, idioma)
            } catch (x: LanguageTool.LimiteException) {
                null
            } catch (x: Exception) {
                Log.i(TAG, "LanguageTool no respondió: ${x.message}")
                Registro.error("LANGUAGETOOL", x)
                null
            } ?: return@execute
            val combinados = runCatching { revisor.combinados(t, respuesta, filtros) }.getOrNull() ?: return@execute // reglas locales: en el hilo de fondo
            principal.post {
                if (v != version || t != texto) return@post // ya escribiste otra cosa
                avisosBase = combinados
                juntar()
                mostrar()
            }
        }
    }

    private fun mostrar() {
        val n = nodo ?: return
        val r = Rect()
        n.getBoundsInScreen(r)
        burbuja.mostrar(avisos, r, nombreDeApp(paquete), ofrecerIA(), mensajeIA, revisandoIA)
    }

    /**
     * Antes de escribir: el nodo sigue vivo, es el mismo campo (app, ventana, clase e id) que se leyó,
     * sigue siendo editable y no sensible, y tiene el foco. Devuelve el texto actual, o null si no.
     */
    private fun campoVigente(n: AccessibilityNodeInfo): String? {
        if (!n.refresh()) return null
        if (n.packageName?.toString() != paquete || n.windowId != campoVentana) return null
        if (n.viewIdResourceName != campoId || n.className != campoClase) return null
        if (!n.isEditable || n.isPassword || esCampoSensible(n.inputType) || !n.isFocused) return null
        if (enAppProtegida(paquete) || paquete in ajustes.excluidas) return null
        return leerTexto(n)
    }

    /** No se pudo comprobar que sigue siendo el mismo campo: no se escribe y se avisa. */
    private fun campoCambio() {
        olvidar()
        Toast.makeText(applicationContext, "El campo cambió; vuelve a tocar.", Toast.LENGTH_LONG).show()
    }

    private fun corregir(a: Aviso) {
        val n = nodo ?: return
        val actual = campoVigente(n)
        // Otro campo o el texto ya cambió: no se escribe; se vuelve a revisar y se muestran avisos nuevos.
        if (actual == null) { campoCambio(); return }
        if (actual != texto) { revisarDeNuevo(actual); return }
        val (nuevo, cursor) = Motor.revisor(this).corregir(actual, a) ?: run { revisarDeNuevo(actual); return }
        escribir(n, nuevo, cursor)
    }

    /** Solo después de que el usuario confirmó la vista previa; [previstos] son los avisos que vio. */
    private fun corregirTodo(previstos: List<Aviso>) {
        val n = nodo ?: return
        val actual = campoVigente(n)
        if (actual == null) { campoCambio(); return }
        if (actual != texto || previstos != avisos) { revisarDeNuevo(actual); return } // cambió algo desde la vista previa
        val nuevo = Motor.revisor(this).corregirTodo(actual, previstos)
        if (nuevo == actual) return
        escribir(n, nuevo, nuevo.length)
    }

    /** Reemplaza el texto del campo (como si lo hubieras escrito) y deja el cursor después del cambio. */
    private fun escribir(n: AccessibilityNodeInfo, nuevo: String, cursor: Int) {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, nuevo)
        }
        if (!n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            Log.i(TAG, "Esta app no deja reemplazar el texto")
            Registro.evento("CORREGIR", "rechazado", "app" to n.packageName)
            return
        }
        val sel = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, cursor)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, cursor)
        }
        n.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, sel)
        texto = nuevo
        version++
        // Los avisos de la IA siguen valiendo: se vuelven a ubicar en el texto nuevo.
        avisosIA = Motor.revisor(this).reubicarIA(nuevo, avisosIA)
        revisarAhora()
        if (ajustes.languageTool) {
            principal.removeCallbacks(revisarConLanguageTool)
            principal.postDelayed(revisarConLanguageTool, 1500)
        }
    }

    private fun revisarDeNuevo(actual: String) {
        texto = actual
        version++
        revisarAhora()
    }

    private fun nombreDeApp(pkg: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun esTeclado(pkg: String): Boolean = pkg in teclados

    override fun onInterrupt() {
        if (::burbuja.isInitialized) burbuja.ocultar()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (Interruptor.instancia?.get() === this) Interruptor.instancia = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        Registro.evento("SERVICIO", "detenido")
        if (Interruptor.instancia?.get() === this) Interruptor.instancia = null
        principal.removeCallbacksAndMessages(null)
        if (::ajustes.isInitialized) ajustes.dejarDeAvisar(alCambiarAjustes)
        runCatching { contentResolver.unregisterContentObserver(observadorTeclados) }
        if (::burbuja.isInitialized) burbuja.ocultar()
        trabajo.shutdownNow()
        calculo.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val TAG = "Sacerdotisa"
    }
}
