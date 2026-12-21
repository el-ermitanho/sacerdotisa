package com.davidsant7e.sacerdotisa.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import com.davidsant7e.sacerdotisa.Ajustes
import com.davidsant7e.sacerdotisa.Boveda
import com.davidsant7e.sacerdotisa.Motor
import com.davidsant7e.sacerdotisa.motor.Aviso
import com.davidsant7e.sacerdotisa.motor.Revisor
import com.davidsant7e.sacerdotisa.servicio.Interruptor
import com.davidsant7e.sacerdotisa.ui.tema.TemaSacerdotisa
import io.github.el_ermitanho.arcanos.ui.Arcanos
import io.github.el_ermitanho.arcanos.ui.ArcanosEspacios
import io.github.el_ermitanho.arcanos.ui.ArcanosRadios
import io.github.el_ermitanho.arcanos.ui.ArcanosTamanos
import java.util.concurrent.Executors

/** Pantalla principal: estado de la burbuja, una caja para probar, ajustes y ayuda plegada. */
class MainActivity : ComponentActivity() {

    private lateinit var ajustes: Ajustes
    private val principal = Handler(Looper.getMainLooper())
    private val trabajo = Executors.newSingleThreadExecutor()
    private val calculo = Executors.newSingleThreadExecutor()
    private var version = 0

    // Estado que pinta Compose. Se refresca en onResume y tras cada acción.
    private var activo by mutableStateOf(false)
    private var puedeEncender by mutableStateOf(false)
    private var hayClave by mutableStateOf(false)
    private val protegidas = mutableStateListOf<Pair<String, String>>()
    private val excluidas = mutableStateListOf<Pair<String, String>>()
    private var prueba by mutableStateOf(TextFieldValue(""))
    /** null: la caja está vacía y no se muestra nada. */
    private var resultados by mutableStateOf<List<Aviso>?>(null)
    private var avisosPrueba: List<Aviso> = emptyList()
    /** Resultados de la prueba guardados por separado: lo que llegue primero no pisa a lo que llegue después. */
    private var pruebaLocales: List<Aviso>? = null
    private var pruebaLanguageTool: List<Aviso>? = null
    /** Lista del diálogo «Agregar apps» (paquete, nombre); null si está cerrado. */
    private var eligiendo by mutableStateOf<List<Pair<String, String>>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ajustes = Ajustes(this)
        hayClave = Boveda.hay(this)
        setContent { TemaSacerdotisa { Pantalla() } }
    }

    override fun onResume() {
        super.onResume()
        refrescar()
    }

    override fun onDestroy() {
        trabajo.shutdownNow()
        calculo.shutdownNow()
        super.onDestroy()
    }

    private fun refrescar() {
        activo = Interruptor.activo(this)
        puedeEncender = Interruptor.puedeEncender(this)
        pintarExcluidas()
        pintarProtegidas()
    }

    private fun nombreDe(pkg: String): String =
        runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

    private fun instalada(pkg: String): Boolean =
        runCatching { packageManager.getApplicationInfo(pkg, 0) }.isSuccess

    private fun pintarProtegidas() {
        // Solo las instaladas: los bancos que vienen por defecto y no tienes no se muestran (siguen en la lista).
        val lista = ajustes.protegidas.filter { instalada(it) }.map { it to nombreDe(it) }.sortedBy { it.second.lowercase() }
        protegidas.clear()
        protegidas.addAll(lista)
    }

    private fun pintarExcluidas() {
        val lista = (ajustes.excluidas - Ajustes.DEFECTO_EXCLUIDAS).sorted().map { it to nombreDe(it) }
        excluidas.clear()
        excluidas.addAll(lista)
    }

    /** Lista de apps con ícono; las que parecen de bancos o pagos van primero. */
    private fun elegirBancos() {
        val lanzables = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0,
        ).map { it.activityInfo.packageName }.distinct().filter { it != packageName }
        eligiendo = lanzables.map { it to nombreDe(it) }
            .sortedWith(compareBy({ !Interruptor.pareceBanco(it.second, it.first) }, { it.second.lowercase() }))
    }

    private fun guardarBancos(apps: List<Pair<String, String>>, marcadas: Set<String>) {
        // Se conservan las que no aparecen en el diálogo (bancos por defecto aún no instalados).
        val fuera = ajustes.protegidas - apps.map { it.first }.toSet()
        ajustes.protegidas = marcadas + fuera
        pintarProtegidas()
    }

    private fun programarPrueba() {
        version++
        val v = version
        pruebaLocales = null
        pruebaLanguageTool = null
        val texto = prueba.text
        val revisor = Motor.revisor(this)
        val filtros = ajustes.filtros()
        // Reglas locales en un hilo de fondo y con tope de largo (algunas son cuadráticas).
        calculo.execute {
            val locales = runCatching { revisor.locales(Revisor.recortar(texto, Revisor.LIMITE_LOCAL), filtros) }.getOrDefault(emptyList())
            principal.post { if (v == version) { pruebaLocales = locales; pintarResultados(pruebaLanguageTool ?: locales, texto) } }
        }
        if (!ajustes.languageTool || texto.isBlank()) return
        principal.postDelayed({
            if (v != version) return@postDelayed
            val idioma = ajustes.idioma
            trabajo.execute {
                val r = runCatching { Motor.languageTool.revisar(texto, idioma) }.getOrNull() ?: return@execute
                val combinados = runCatching { revisor.combinados(Revisor.recortar(texto, Revisor.LIMITE_LOCAL), r, filtros) }.getOrNull() ?: return@execute
                principal.post { if (v == version) { pruebaLanguageTool = combinados; pintarResultados(combinados, texto) } }
            }
        }, 1500)
    }

    private fun revisarPruebaCompleta() {
        val texto = prueba.text
        if (texto.isBlank()) return
        if (!Boveda.hay(this)) { Toast.makeText(this, "Primero guarda la clave de Gemini.", Toast.LENGTH_LONG).show(); return }
        val v = version
        val modelo = ajustes.modeloGemini
        Toast.makeText(this, "Revisando el texto completo…", Toast.LENGTH_SHORT).show()
        trabajo.execute {
            val r = runCatching { Motor.gemini.revisar(texto, Boveda.leer(this), modelo) }
            principal.post {
                if (v != version) return@post
                r.onSuccess { rev ->
                    val h = rev.hallazgos
                    val revisor = Motor.revisor(this)
                    pintarResultados(revisor.conIA(avisosPrueba, revisor.deIA(h)), texto)
                    if (rev.descartadas > 0) Toast.makeText(this, "${rev.descartadas} sugerencias de Gemini descartadas por no ser seguras.", Toast.LENGTH_LONG).show()
                    else if (h.isEmpty()) Toast.makeText(this, "Gemini no encontró más errores.", Toast.LENGTH_LONG).show()
                }.onFailure { Toast.makeText(this, "No se pudo: ${it.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun pintarResultados(avisos: List<Aviso>, texto: String) {
        avisosPrueba = avisos
        resultados = if (texto.isBlank()) null else avisos
    }

    private fun corregirPrueba(elegido: Aviso) {
        val (nuevo, cursor) = Motor.revisor(this).corregir(prueba.text, elegido) ?: return
        prueba = TextFieldValue(nuevo, TextRange(cursor.coerceAtMost(nuevo.length)))
        programarPrueba()
    }

    private fun abrirAccesibilidad() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun apagarAhora() {
        if (!Interruptor.apagar(this)) Toast.makeText(this, "Ya está apagada.", Toast.LENGTH_SHORT).show()
        principal.postDelayed({ refrescar() }, 600)
    }

    // ───────────────────────── Interfaz ─────────────────────────

    @Composable
    private fun Pantalla() {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = ArcanosTamanos.AnchoTexto)
                        .fillMaxWidth()
                        // Primero el espacio de las barras: el contenido se desliza por debajo de ellas, no detrás.
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ArcanosEspacios.Esp4)
                        .padding(top = ArcanosEspacios.Esp4, bottom = ArcanosEspacios.Esp8),
                ) {
                    Encabezado()
                    Estado()
                    Probar()
                    AjustesRevision()
                    AjustesBancos()
                    AjustesGemini()
                    AppsSinRevisar()
                    SeccionAyuda()
                    Text(
                        "Las explicaciones son las mismas de la extensión y de la app de Windows de La Sacerdotisa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = ArcanosEspacios.Esp6),
                    )
                }
            }
        }
        eligiendo?.let { DialogoBancos(it) }
    }

    @Composable
    private fun Encabezado() {
        val icono = remember {
            val d = packageManager.getApplicationIcon(applicationInfo)
            val lado = resources.getDimensionPixelSize(android.R.dimen.app_icon_size)
            Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888).also { b ->
                d.setBounds(0, 0, lado, lado)
                d.draw(Canvas(b))
            }.asImageBitmap()
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(icono, contentDescription = null, modifier = Modifier.size(ArcanosTamanos.ToqueMin).clip(RoundedCornerShape(ArcanosRadios.RadioM)))
            Column(Modifier.padding(start = ArcanosEspacios.Esp3)) {
                Text("La Sacerdotisa", style = MaterialTheme.typography.headlineSmall)
                Ayuda("II · El corrector que explica")
            }
        }
        Text(
            "Mientras escribes en cualquier app, una burbuja te avisa de los errores y te explica por qué.",
            modifier = Modifier.padding(top = ArcanosEspacios.Esp3),
        )
    }

    @Composable
    private fun Estado() {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (activo) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.secondaryContainer,
            ),
            modifier = Modifier.fillMaxWidth().padding(top = ArcanosEspacios.Esp6),
        ) {
            Column(Modifier.padding(ArcanosEspacios.Esp4), verticalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp1)) {
                if (activo) {
                    Text("✓ La burbuja está activa", style = Arcanos.estilos.cuerpoFuerte, color = Arcanos.colores.exito)
                    Ayuda("Escribe en cualquier app: si algo está mal, aparece «II · avisos». También puedes seleccionar un texto y elegir «Explicar».")
                } else {
                    Text("La burbuja está apagada", style = Arcanos.estilos.cuerpoFuerte, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(
                        "Actívala en Accesibilidad → La Sacerdotisa. Si no sabes cómo, mira «¿Cómo la activo?» abajo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Button(onClick = ::abrirAccesibilidad, modifier = Modifier.padding(top = ArcanosEspacios.Esp2)) {
                        Text("Abrir Accesibilidad")
                    }
                }
            }
        }
    }

    @Composable
    private fun Probar() {
        TituloSeccion("Pruébala aquí")
        OutlinedTextField(
            value = prueba,
            onValueChange = { nuevo ->
                val cambioTexto = nuevo.text != prueba.text
                prueba = nuevo
                if (cambioTexto) programarPrueba()
            },
            placeholder = { Text("Escribe, por ejemplo: Si la Vida fuera facil") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(onClick = ::revisarPruebaCompleta, modifier = Modifier.padding(top = ArcanosEspacios.Esp2)) {
            Text("Revisar texto completo (Gemini)")
        }
        val r = resultados
        if (r != null) {
            Column(Modifier.padding(top = ArcanosEspacios.Esp2), verticalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp2)) {
                if (r.isEmpty()) Text("✓ Sin avisos.", color = Arcanos.colores.exito)
                for (a in r) TarjetaAviso(a, alCorregir = { corregirPrueba(it) })
            }
        }
    }

    @Composable
    private fun AjustesRevision() {
        var burbuja by remember { mutableStateOf(ajustes.burbuja) }
        var languageTool by remember { mutableStateOf(ajustes.languageTool) }
        var ingles by remember { mutableStateOf(ajustes.idioma == "auto") }
        var minuscula by remember { mutableStateOf(ajustes.mayusculaInicio) }
        var comas by remember { mutableStateOf(ajustes.comas) }
        var puntuacion by remember { mutableStateOf(ajustes.puntuacion) }
        var estilo by remember { mutableStateOf(ajustes.estilo) }

        TituloSeccion("Qué revisar")
        FilaInterruptor("Mostrar la burbuja", "Aparece junto al campo donde escribes cuando hay algo que corregir.", burbuja) {
            burbuja = it; ajustes.burbuja = it
        }
        FilaInterruptor("Usar LanguageTool", "Encuentra muchos más errores; envía el texto a languagetool.org.", languageTool) {
            languageTool = it; ajustes.languageTool = it
        }
        FilaInterruptor("Detectar inglés", "Apagado, siempre revisa en español.", ingles) {
            ingles = it; ajustes.idioma = if (it) "auto" else "es"
        }
        FilaInterruptor("Avisar si empiezo en minúscula", "La primera letra de cada frase.", minuscula) {
            minuscula = it; ajustes.mayusculaInicio = it
        }
        FilaInterruptor("Comas mal puestas o que faltan", "Sin internet: mira la frase completa.", comas) {
            comas = it; ajustes.comas = it
        }
        FilaInterruptor("Puntuación de LanguageTool", "¿ ¡ y otras. En el chat casi nadie las usa.", puntuacion) {
            puntuacion = it; ajustes.puntuacion = it
        }
        FilaInterruptor("Sugerencias de estilo", "De LanguageTool: frases que se pueden decir mejor.", estilo) {
            estilo = it; ajustes.estilo = it
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun AjustesBancos() {
        var apagarConBancos by remember { mutableStateOf(ajustes.apagarConBancos) }
        TituloSeccion("Apps de bancos")
        FilaInterruptor("Apagarse sola al abrir estas apps", "Muchos bancos no abren con un servicio de accesibilidad encendido.", apagarConBancos) {
            apagarConBancos = it; ajustes.apagarConBancos = it
        }
        if (protegidas.isEmpty()) Ayuda("Ninguna todavía.", Modifier.padding(vertical = ArcanosEspacios.Esp2))
        for ((pkg, nombre) in protegidas) {
            FilaApp(nombre, "Quitar") { ajustes.protegidas = ajustes.protegidas - pkg; pintarProtegidas() }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp2),
            modifier = Modifier.padding(top = ArcanosEspacios.Esp2),
        ) {
            OutlinedButton(onClick = ::elegirBancos) { Text("Agregar apps") }
            OutlinedButton(onClick = ::apagarAhora) { Text("Apagar ahora") }
        }
        Ayuda(
            if (puedeEncender) "✓ El botón rápido puede encenderla y apagarla sin entrar a Ajustes."
            else "El botón rápido la apaga; para encenderla te lleva a Accesibilidad.",
            Modifier.padding(top = ArcanosEspacios.Esp2),
        )
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    private fun AjustesGemini() {
        var clave by rememberSaveable { mutableStateOf("") }
        var modelo by rememberSaveable { mutableStateOf(ajustes.modeloGemini) }
        TituloSeccion("Revisar el texto completo (Gemini)")
        Ayuda("Comas, concordancia y sentido de todo el texto. Solo cuando lo pides; el texto se envía a Google.")
        Text(
            if (hayClave) "✓ Hay una clave de Gemini guardada (cifrada en el celular)." else "Sin clave de Gemini: la burbuja no ofrecerá la revisión completa.",
            style = Arcanos.estilos.cuerpoFuerte,
            color = if (hayClave) Arcanos.colores.exito else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = ArcanosEspacios.Esp3),
        )
        OutlinedTextField(
            value = clave,
            onValueChange = { clave = it },
            label = { Text("Clave de Gemini") },
            placeholder = { Text("Pega aquí la clave") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().padding(top = ArcanosEspacios.Esp2),
        )
        OutlinedTextField(
            value = modelo,
            onValueChange = { modelo = it },
            label = { Text("Modelo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = ArcanosEspacios.Esp2),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp2),
            modifier = Modifier.padding(top = ArcanosEspacios.Esp2),
        ) {
            BotonTonal(onClick = {
                if (clave.isNotBlank()) Boveda.guardar(this@MainActivity, clave.trim())
                ajustes.modeloGemini = modelo
                clave = ""
                hayClave = Boveda.hay(this@MainActivity)
                Toast.makeText(this@MainActivity, "Guardado", Toast.LENGTH_SHORT).show()
            }, texto = "Guardar")
            TextButton(onClick = { Boveda.borrar(this@MainActivity); hayClave = Boveda.hay(this@MainActivity) }) { Text("Borrar clave") }
        }
    }

    @Composable
    private fun AppsSinRevisar() {
        TituloSeccion("Apps donde no se revisa")
        if (excluidas.isEmpty()) Text("Ninguna: revisa en todas.")
        for ((pkg, nombre) in excluidas) {
            FilaApp(nombre, "Volver a revisar") { ajustes.incluir(pkg); pintarExcluidas() }
        }
        Ayuda("Se agregan desde la burbuja: «No revisar en …».", Modifier.padding(top = ArcanosEspacios.Esp1))
    }

    @Composable
    private fun FilaApp(nombre: String, accion: String, alPulsar: () -> Unit) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = ArcanosTamanos.ToqueMin),
        ) {
            Text(nombre, modifier = Modifier.weight(1f))
            TextButton(onClick = alPulsar) { Text(accion) }
        }
    }

    @Composable
    private fun SeccionAyuda() {
        TituloSeccion("Ayuda")
        Plegable("¿Cómo la activo?") {
            Text(
                "En Accesibilidad → Apps instaladas (o Servicios) → La Sacerdotisa → activar. " +
                    "Android avisa que la app puede ver lo que escribes: lo necesita para revisarlo. " +
                    "Nunca lee campos de contraseña y no guarda nada.",
            )
            Text(
                "Si el interruptor aparece gris («ajuste restringido»): Ajustes → Apps → La Sacerdotisa → ⋮ (arriba a la derecha) → " +
                    "Permitir ajustes restringidos, y vuelve a intentarlo.",
            )
        }
        Plegable("¿Cómo la uso con apps de bancos?") {
            Text(
                "Muchos bancos bloquean el ingreso (o piden desinstalar) si hay un servicio de accesibilidad encendido que no conocen. " +
                    "No hace falta desinstalar La Sacerdotisa: basta con apagarla mientras usas el banco.",
            )
            Text("• Agrega tus apps de bancos en «Apps de bancos»: al abrirlas, la burbuja se apaga sola.")
            Text(
                "• Botón rápido: baja la cortina de arriba → ✎ editar → arrastra «La Sacerdotisa». " +
                    "Con él la apagas antes de abrir el banco y la vuelves a encender después.",
            )
            Text("• Si el banco sigue quejándose, apágala con el botón rápido antes de abrirlo (algunos revisan apenas arrancan).")
        }
        Plegable("¿Cómo hago que el botón rápido también la encienda?") {
            Text(
                "Sin permiso extra, el botón rápido la apaga, pero para encenderla te lleva a Accesibilidad. " +
                    "Para que también la encienda, da este permiso una vez desde el PC (con el celular conectado):",
            )
            SelectionContainer {
                Text("adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS", style = Arcanos.estilos.codigo)
            }
        }
        Plegable("¿Cómo revisa con y sin LanguageTool?") {
            Text(
                "Con LanguageTool encendido, lo que escribes se envía a LanguageTool (api.languagetool.org) para una revisión más completa; necesita internet.",
            )
            Text(
                "Apagado, todo se revisa en el celular, con reglas de mayúsculas, tildes comunes, preguntas sin tilde, palabras repetidas y espacios.",
            )
        }
        Plegable("¿Cómo revisa las comas sin internet?") {
            Text(
                "Mira la frase completa: coma entre sujeto y verbo, antes de la «y» final de una lista, antes de «que», " +
                    "falta antes de «pero», después de «sin embargo», o con el nombre de a quien le hablas («Hola, Juan»).",
            )
        }
        Plegable("¿Cómo funciona la revisión completa con Gemini?") {
            Text(
                "En la burbuja aparece «Revisar texto completo»: Gemini lee todo lo que escribiste y explica comas, " +
                    "concordancia y frases que no se entienden, no solo palabra por palabra. Solo se usa cuando lo tocas; " +
                    "el texto se envía a Google.",
            )
            Text("La clave es la misma de La Justicia y El Sol: aistudio.google.com → Get API key.")
        }
    }

    @Composable
    private fun DialogoBancos(apps: List<Pair<String, String>>) {
        val marcadas = remember(apps) { mutableStateListOf<String>().apply { addAll(apps.map { it.first }.filter { it in ajustes.protegidas }) } }
        AlertDialog(
            onDismissRequest = { eligiendo = null },
            title = { Text("Apps de bancos y pagos") },
            text = {
                LazyColumn {
                    items(apps, key = { it.first }) { (pkg, nombre) ->
                        val marcada = pkg in marcadas
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = ArcanosTamanos.ToqueMin)
                                .clickable { if (marcada) marcadas.remove(pkg) else marcadas.add(pkg) },
                        ) {
                            Checkbox(checked = marcada, onCheckedChange = null)
                            val banco = Interruptor.pareceBanco(nombre, pkg)
                            Text(if (banco) "🏦 $nombre" else nombre, modifier = Modifier.padding(start = ArcanosEspacios.Esp3))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { guardarBancos(apps, marcadas.toSet()); eligiendo = null }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { eligiendo = null }) { Text("Cancelar") } },
        )
    }
}
