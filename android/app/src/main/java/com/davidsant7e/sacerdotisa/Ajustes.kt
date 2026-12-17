package com.davidsant7e.sacerdotisa

import android.content.Context
import android.content.SharedPreferences
import com.davidsant7e.sacerdotisa.motor.Filtros

/** Preferencias del usuario (se leen en cada revisión: los cambios aplican al instante). */
class Ajustes(context: Context) {
    private val p: SharedPreferences = context.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    var burbuja: Boolean
        get() = p.getBoolean("burbuja", true)
        set(v) = p.edit().putBoolean("burbuja", v).apply()

    /** Enviar el texto a LanguageTool (encuentra muchos más errores; necesita internet). Apagado por defecto: el texto sale del celular. */
    var languageTool: Boolean
        get() = p.getBoolean("languageTool", false)
        set(v) = p.edit().putBoolean("languageTool", v).apply()

    /** "es" o "auto" (detecta español o inglés). */
    var idioma: String
        get() = p.getString("idioma", "es") ?: "es"
        set(v) = p.edit().putString("idioma", v).apply()

    var mayusculaInicio: Boolean
        get() = p.getBoolean("mayusculaInicio", true)
        set(v) = p.edit().putBoolean("mayusculaInicio", v).apply()

    var puntuacion: Boolean
        get() = p.getBoolean("puntuacion", false)
        set(v) = p.edit().putBoolean("puntuacion", v).apply()

    /** Comas mal puestas o que faltan (reglas de la frase completa). */
    var comas: Boolean
        get() = p.getBoolean("comas", true)
        set(v) = p.edit().putBoolean("comas", v).apply()

    var estilo: Boolean
        get() = p.getBoolean("estilo", false)
        set(v) = p.edit().putBoolean("estilo", v).apply()

    /** Modelo de Gemini para «Revisar texto completo». */
    var modeloGemini: String
        get() = p.getString("modeloGemini", null)?.takeIf { it.isNotBlank() } ?: com.davidsant7e.sacerdotisa.motor.Gemini.MODELO
        set(v) = p.edit().putString("modeloGemini", v.trim()).apply()

    /** Apps donde no se revisa (paquetes). */
    var excluidas: Set<String>
        get() = p.getStringSet("excluidas", DEFECTO_EXCLUIDAS) ?: DEFECTO_EXCLUIDAS
        set(v) = p.edit().putStringSet("excluidas", HashSet(v)).apply()

    /** Apps de bancos: al abrirlas, la burbuja se apaga sola para que el banco no la bloquee. */
    var protegidas: Set<String>
        get() = p.getStringSet("protegidas", DEFECTO_PROTEGIDAS) ?: DEFECTO_PROTEGIDAS
        set(v) = p.edit().putStringSet("protegidas", HashSet(v)).apply()

    /** Avisa cuando cambia cualquier ajuste (guardar la referencia: Android solo la guarda débilmente). */
    fun alCambiar(oyente: SharedPreferences.OnSharedPreferenceChangeListener) = p.registerOnSharedPreferenceChangeListener(oyente)
    fun dejarDeAvisar(oyente: SharedPreferences.OnSharedPreferenceChangeListener) = p.unregisterOnSharedPreferenceChangeListener(oyente)

    var apagarConBancos: Boolean
        get() = p.getBoolean("apagarConBancos", true)
        set(v) = p.edit().putBoolean("apagarConBancos", v).apply()

    fun excluir(paquete: String) { excluidas = excluidas + paquete }
    fun incluir(paquete: String) { excluidas = excluidas - paquete }

    fun filtros() = Filtros(
        puntuacion = puntuacion,
        comas = comas,
        estilo = estilo,
        ignorarReglas = if (mayusculaInicio) emptySet() else setOf("SACERDOTISA_INICIO", "UPPERCASE_SENTENCE_START"),
    )

    companion object {
        /** Donde nunca tiene sentido revisar: el teclado, la configuración y el propio sistema. */
        val DEFECTO_EXCLUIDAS = setOf("com.android.settings", "com.android.systemui")

        /**
         * Apps de bancos de Colombia, confirmadas en su página de Google Play
         * (play.google.com/store/apps/details?id=<paquete>, 6 dic 2026).
         */
        val DEFECTO_PROTEGIDAS = setOf(
            "co.com.bancolombia.personas.superapp", // Mi Bancolombia
            "com.nequi.MobileApp",                  // Nequi Colombia
            "com.davivienda.daviplataapp",          // DaviPlata
            "co.com.bbva.mb",                       // BBVA Colombia | Banca Móvil
            "com.bancodebogota.bancamovil",         // Banco de Bogotá
            "co.com.lulobank.production",           // Lulo
        )
    }
}
