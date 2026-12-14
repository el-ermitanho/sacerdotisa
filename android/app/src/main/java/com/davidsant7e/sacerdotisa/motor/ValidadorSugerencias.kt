package com.davidsant7e.sacerdotisa.motor

/**
 * Valida lo que devuelve Gemini ANTES de mostrarlo o aplicarlo. El texto que se revisa viene de un chat
 * (puede traer instrucciones escondidas) y la respuesta es texto libre: no se le puede dar confianza.
 * Función pura (sin Android) para poder probarla en JVM.
 *
 * Una sugerencia solo pasa si:
 *  - apunta a un fragmento que existe: posición y largo dentro del texto, y el texto original en esa
 *    posición es exactamente el fragmento;
 *  - el reemplazo no está vacío, mide ≤ 3× el fragmento y ≤ 200 caracteres;
 *  - el reemplazo no trae saltos de línea, tabulaciones ni caracteres de control (ni invisibles, como
 *    los de dirección de texto) que el fragmento no tuviera;
 *  - ni el reemplazo ni la explicación traen un enlace o un número de teléfono que el original no tuviera;
 *  - el reemplazo tiene exactamente los mismos dígitos, en el mismo orden, que el fragmento: una corrección
 *    de ortografía nunca cambia un monto, una cuenta o una fecha (auditoría del 6 dic: la prueba de concepto
 *    cambiaba «cuenta 123456» por «999999»). Sí se permite cambiar el formato («1000» → «1.000»).
 */
object ValidadorSugerencias {

    const val FACTOR_LARGO = 3
    const val LARGO_MAXIMO = 200
    const val LARGO_PORQUE = 300

    /** Una sugerencia sin validar: dónde dice que está, qué copió y por qué cosa lo cambia. */
    data class Candidata(val offset: Int, val length: Int, val original: String, val sugerencia: String, val porque: String)

    /** Qué quedó: las que pasan (con la explicación ya limpia) y cuántas se descartaron. */
    data class Resultado(val aceptadas: List<Candidata>, val descartadas: Int)

    fun validar(texto: String, candidatas: List<Candidata>): Resultado {
        val buenas = candidatas.mapNotNull { limpiar(texto, it) }
        return Resultado(buenas, candidatas.size - buenas.size)
    }

    /** La sugerencia (con la explicación saneada) si pasa todas las comprobaciones; null si hay que descartarla. */
    fun limpiar(texto: String, c: Candidata): Candidata? {
        if (!ubicada(texto, c)) return null
        val sug = c.sugerencia
        if (sug.isBlank() || sug == c.original) return null
        if (sug.length > LARGO_MAXIMO || sug.length > FACTOR_LARGO * c.original.length) return null
        if (controlNuevo(c.original, sug)) return null
        if (digitos(sug) != digitos(c.original)) return null
        val enlacesOriginal = enlaces(c.original)
        if (!enlacesOriginal.containsAll(enlaces(sug))) return null
        val telefonosOriginal = telefonos(c.original)
        if (!telefonosOriginal.containsAll(telefonos(sug))) return null
        // La explicación también se muestra: sin enlaces ni teléfonos nuevos (respecto al texto entero).
        val porque = limpiarPorque(c.porque)
        if (!enlaces(texto).containsAll(enlaces(porque))) return null
        if (!telefonos(texto).containsAll(telefonos(porque))) return null
        return c.copy(porque = porque)
    }

    /** El fragmento existe donde dice: dentro del texto y con el mismo contenido. */
    fun ubicada(texto: String, c: Candidata): Boolean {
        if (c.original.isBlank() || c.offset < 0 || c.length <= 0) return false
        if (c.length != c.original.length) return false
        if (c.offset > texto.length || c.length > texto.length - c.offset) return false // sin desbordar el Int
        return texto.regionMatches(c.offset, c.original, 0, c.length)
    }

    /** Los dígitos del texto, en orden (cualquier sistema numérico Unicode, normalizado a 0-9). */
    fun digitos(s: String): String = s.filter { it.isDigit() }.map { Character.getNumericValue(it).toString() }.joinToString("")

    private fun esControl(ch: Char): Boolean =
        Character.isISOControl(ch) || Character.getType(ch) == Character.FORMAT.toInt() ||
            ch == ' ' || ch == ' '

    /** ¿El reemplazo trae algún carácter de control (o salto de línea) en más cantidad que el original? */
    private fun controlNuevo(original: String, sug: String): Boolean {
        val antes = original.filter { esControl(it) }.groupingBy { it }.eachCount()
        return sug.filter { esControl(it) }.groupingBy { it }.eachCount().any { (ch, n) -> n > (antes[ch] ?: 0) }
    }

    /** La explicación va en una sola línea, sin caracteres raros y con largo acotado. */
    fun limpiarPorque(p: String): String =
        p.map { if (esControl(it) || it.isWhitespace()) ' ' else it }.joinToString("")
            .replace(Regex(" {2,}"), " ").trim().take(LARGO_PORQUE)

    private val ENLACE = Regex(
        "(?i)(?:[a-z][a-z0-9+.-]{1,15}://\\S+|www\\.\\S+|\\S+@\\S+\\.\\S+|(?:mailto|tel|sms|wa\\.me|t\\.me)[:/]\\S*|" +
            "[\\p{L}\\p{N}-]+(?:\\.[\\p{L}\\p{N}-]+)*\\.(?:com|co|org|net|io|me|app|ly|gl|link|info|biz|xyz|es|mx|ar|cl|pe|ve|ec|us|ru|cn|tk|top|site|online|click)\\b\\S*)",
    )

    /** Enlaces, correos y direcciones del texto, en minúscula y sin puntuación final. */
    fun enlaces(s: String): Set<String> =
        ENLACE.findAll(s).map { it.value.lowercase().trimEnd('.', ',', ';', ':', '!', '?', ')', '»', '"') }.toSet()

    private val TELEFONO = Regex("\\+?\\d[\\d\\s().-]{4,}\\d")

    /** Números que parecen teléfono (7 dígitos o más), solo con sus dígitos. */
    fun telefonos(s: String): Set<String> =
        TELEFONO.findAll(s).map { m -> m.value.filter { it.isDigit() } }.filter { it.length >= 7 }.toSet()
}
