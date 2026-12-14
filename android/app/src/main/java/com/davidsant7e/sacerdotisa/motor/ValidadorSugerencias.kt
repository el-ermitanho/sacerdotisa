package com.davidsant7e.sacerdotisa.motor

import java.text.Normalizer

/**
 * Valida lo que devuelve Gemini ANTES de mostrarlo o aplicarlo. El texto que se revisa viene de un chat
 * (puede traer instrucciones escondidas) y la respuesta es texto libre: no se le puede dar confianza.
 * Función pura (sin Android) para poder probarla en JVM.
 *
 * Una sugerencia solo pasa si:
 *  - apunta a un fragmento que existe: posición y largo dentro del texto, y el texto original en esa
 *    posición es exactamente el fragmento;
 *  - el reemplazo no está vacío, mide <= 200 y <= 3x el fragmento (<= 1,3x si el fragmento pasa de 20 caracteres);
 *  - el reemplazo no trae caracteres de control, invisibles, privados, sin asignar ni espacios raros nuevos
 *    (se miran puntos de código, también del plano suplementario: «tag characters»);
 *  - no aparece un alfabeto que el original no tenía (cirílico donde todo era latino);
 *  - ni el reemplazo ni la explicación traen un enlace, dominio o teléfono que el original no tuviera;
 *  - el reemplazo tiene exactamente los mismos dígitos, en el mismo orden (nunca cambia un monto, una cuenta
 *    o una fecha; sí el formato: «1000» a «1.000»). Consecuencia buscada: «10 mil» a «10 000» o «2» a «dos» se descartan;
 *  - el cambio es de ortografía, no de contenido: ver [cambioDePalabras].
 */
object ValidadorSugerencias {

    const val FACTOR_LARGO = 3
    const val FACTOR_LARGO_FRAGMENTO_LARGO = 1.3
    const val UMBRAL_FRAGMENTO_LARGO = 20
    const val LARGO_MAXIMO = 200
    const val LARGO_ORIGINAL_MAXIMO = 300
    const val LARGO_PORQUE = 300
    /** Máximo de avisos de IA por respuesta; los demás cuentan como descartados. */
    const val MAX_AVISOS = 30
    /** Crecimiento total permitido: suma de (|sugerencia| - |original|) de todos los avisos aceptados. */
    const val MAX_CRECIMIENTO = 100
    /** Tope de avisos que se miran (para que 100 000 avisos no cuesten tiempo). */
    const val MAX_EXAMINADOS = 200

    /** Una sugerencia sin validar: dónde dice que está, qué copió y por qué cosa lo cambia. */
    data class Candidata(val offset: Int, val length: Int, val original: String, val sugerencia: String, val porque: String)

    /** Qué quedó: las que pasan (con la explicación ya limpia) y cuántas se descartaron. */
    data class Resultado(val aceptadas: List<Candidata>, val descartadas: Int)

    /** ¿Cabe una aceptada más? Tope de cantidad y de crecimiento total del texto. */
    fun cabe(aceptadas: Int, crecimiento: Int, c: Candidata): Boolean =
        aceptadas < MAX_AVISOS && crecimiento + (c.sugerencia.length - c.original.length) <= MAX_CRECIMIENTO

    fun validar(texto: String, candidatas: List<Candidata>): Resultado {
        val buenas = ArrayList<Candidata>()
        var crecimiento = 0
        for (c in candidatas.take(MAX_EXAMINADOS)) {
            val l = limpiar(texto, c) ?: continue
            if (!cabe(buenas.size, crecimiento, l)) continue
            buenas += l
            crecimiento += l.sugerencia.length - l.original.length
        }
        return Resultado(buenas, candidatas.size - buenas.size)
    }

    /** La sugerencia (con la explicación saneada) si pasa todas las comprobaciones; null si hay que descartarla. */
    fun limpiar(texto: String, c: Candidata): Candidata? {
        if (!ubicada(texto, c)) return null
        val sug = c.sugerencia
        val orig = c.original
        if (orig.length > LARGO_ORIGINAL_MAXIMO) return null
        if (sug.isBlank() || sug == orig) return null
        if (sug.length > LARGO_MAXIMO) return null
        val tope = if (orig.length > UMBRAL_FRAGMENTO_LARGO) orig.length * FACTOR_LARGO_FRAGMENTO_LARGO else (orig.length * FACTOR_LARGO).toDouble()
        if (sug.length > tope) return null
        if (invisibleNuevo(orig, sug)) return null
        if (alfabetoAjeno(orig, sug)) return null
        if (digitos(sug) != digitos(orig)) return null
        if (!enlaces(orig).containsAll(enlaces(sug))) return null
        if (ofuscacionDePunto(sug) > ofuscacionDePunto(orig)) return null
        if (!telefonos(orig).containsAll(telefonos(sug))) return null
        if (!cambioDePalabras(texto, c.offset, orig, sug)) return null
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

    // ---------- caracteres invisibles, de control y alfabetos ----------

    /** Control, formato (invisibles, dirección, «tag characters»), privados, sin asignar, sustitutos sueltos, separadores y espacios raros. */
    private fun esRaro(cp: Int): Boolean {
        if (cp == ' '.code) return false
        return when (Character.getType(cp).toByte()) {
            Character.CONTROL, Character.FORMAT, Character.PRIVATE_USE, Character.UNASSIGNED, Character.SURROGATE,
            Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR, Character.SPACE_SEPARATOR -> true
            else -> false
        }
    }

    /** ¿El reemplazo trae algún carácter raro en más cantidad que el original? (por punto de código) */
    fun invisibleNuevo(original: String, sug: String): Boolean {
        val antes = original.codePoints().toArray().filter { esRaro(it) }.groupingBy { it }.eachCount()
        return sug.codePoints().toArray().filter { esRaro(it) }.groupingBy { it }.eachCount().any { (cp, n) -> n > (antes[cp] ?: 0) }
    }

    private fun alfabetos(s: String): Set<Character.UnicodeScript> =
        s.codePoints().toArray().filter { Character.isLetter(it) }.map { Character.UnicodeScript.of(it) }.toSet()

    /** ¿El reemplazo usa un alfabeto que el original no tenía (o que no es latino si el original no tenía letras)? */
    fun alfabetoAjeno(original: String, sug: String): Boolean {
        val permitidos = alfabetos(original).ifEmpty { setOf(Character.UnicodeScript.LATIN) }
        return !permitidos.containsAll(alfabetos(sug))
    }

    /** La explicación va en una sola línea, sin caracteres raros y con largo acotado. */
    fun limpiarPorque(p: String): String {
        val sb = StringBuilder()
        p.codePoints().forEach { cp -> sb.appendCodePoint(if (esRaro(cp) || Character.isWhitespace(cp)) ' '.code else cp) }
        return sb.toString().replace(Regex(" {2,}"), " ").trim().take(LARGO_PORQUE)
    }

    // ---------- enlaces y teléfonos ----------

    private val ENLACE = Regex(
        "(?i)(?:[a-z][a-z0-9+.-]{1,15}://\\S+|www\\.\\S+|\\S{1,64}@\\S{1,255}\\.\\S+|(?:mailto|tel|sms|wa\\.me|t\\.me)[:/]\\S*)",
    )

    /** Cualquier «palabra.palabra» con 2 o más letras después del punto: no se confía en una lista de dominios. */
    private val DOMINIO = Regex("\\p{L}[\\p{L}\\p{N}-]*\\.\\p{L}{2,}")

    private val PUNTO_OFUSCADO = Regex("(?i)(?<!\\p{L})(?:dot|punto)(?!\\p{L})|\\[\\s*\\.\\s*]|\\(\\s*\\.\\s*\\)|\\{\\s*\\.\\s*}")

    /** Cuántos «dot», «punto», «[.]» hay (para detectar «evil dot com» nuevo). */
    fun ofuscacionDePunto(s: String): Int = PUNTO_OFUSCADO.findAll(s).count()

    /** Sin tildes y en minúscula: «Hola.Cómo» y «hola.como» son el mismo enlace. */
    fun plano(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    /** Enlaces, correos y dominios del texto, normalizados y sin puntuación final. */
    fun enlaces(s: String): Set<String> =
        (ENLACE.findAll(s).map { it.value } + DOMINIO.findAll(s).map { it.value })
            .map { plano(it).trimEnd('.', ',', ';', ':', '!', '?', ')', '»', '"') }.toSet()

    private val TELEFONO = Regex("\\+?\\d[\\d\\s().-]{4,}\\d")

    /** Números que parecen teléfono (7 dígitos o más), solo con sus dígitos. */
    fun telefonos(s: String): Set<String> =
        TELEFONO.findAll(s).map { m -> m.value.filter { it.isDigit() } }.filter { it.length >= 7 }.toSet()

    /** Los dígitos del texto, en orden (cualquier sistema numérico Unicode, normalizado a 0-9). */
    fun digitos(s: String): String = s.filter { it.isDigit() }.map { Character.getNumericValue(it).toString() }.joinToString("")

    // ---------- el cambio es de ortografía, no de contenido ----------

    private val NEGACIONES = setOf("no", "nunca", "ni", "sin", "jamas", "tampoco")

    private val NUMERALES = setOf(
        "cero", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce", "trece",
        "catorce", "quince", "dieciseis", "diecisiete", "dieciocho", "diecinueve", "veinte", "veinti", "treinta",
        "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa", "cien", "ciento", "doscientos",
        "trescientos", "cuatrocientos", "quinientos", "seiscientos", "setecientos", "ochocientos", "novecientos",
        "mil", "millon", "millones", "primero", "segundo", "tercero",
    )

    private val PALABRA = Regex("[\\p{L}\\p{N}]+")

    private class Token(val crudo: String, val plano: String, val inicio: Int)

    /** Separadores de miles: «1.000», «10 000» y «1,000» se leen como «1000» (el formato puede cambiar). */
    private val SEPARADOR_MILES = Regex("(?<=\\d)[.,\\s\\u00A0](?=\\d{3}(?!\\d))")

    private fun tokens(s: String): List<Token> = PALABRA.findAll(s).map { Token(it.value, plano(it.value), it.range.first) }.toList()

    private fun sinMiles(s: String): String = SEPARADOR_MILES.replace(s, "")

    /** Pronunciación española aproximada: «haber» y «a ver», «echo» y «hecho», «vaca» y «baca» suenan igual. */
    private fun fonetica(plano: String): String = plano
        .replace("ch", "x").replace("ll", "y").replace("qu", "k")
        .replace(Regex("c(?=[ei])"), "s").replace("c", "k").replace("z", "s")
        .replace(Regex("g(?=[ei])"), "j").replace("v", "b").replace("h", "")

    fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }

    private fun esCodigo(t: Token) = t.crudo.any { it.isDigit() } || (t.crudo.length >= 2 && t.crudo.all { it.isUpperCase() })

    private const val INF = 1_000_000

    /**
     * ¿El cambio es solo de ortografía? Compara palabra por palabra:
     *  - tildes, mayúsculas y puntuación cambian sin límite (se compara sin diacríticos y en minúsculas);
     *  - una palabra que suena igual («haber» → «a ver», «echo» → «hecho») se permite;
     *  - cualquier otro cambio de palabra: distancia de edición <= max(1, 25 % de la palabra);
     *  - códigos (con dígitos o TODO EN MAYÚSCULAS) y nombres propios (con mayúscula que no abre oración) solo cambian de tilde y mayúscula;
     *  - se puede agregar o quitar como mucho una palabra (o un cuarto de las palabras);
     *  - el conjunto de negaciones (no, nunca, ni, sin, jamás, tampoco) y de numerales escritos no cambia.
     */
    fun cambioDePalabras(texto: String, offset: Int, original: String, sug: String): Boolean {
        // Nota: tras quitar separadores de miles las posiciones se corren; solo se usan para saber si abre oración (la primera palabra).
        val a = tokens(sinMiles(original))
        val b = tokens(sinMiles(sug))
        if (a.map { it.plano } == b.map { it.plano }) return true // solo tildes, mayúsculas o puntuación
        if (conteo(a, NEGACIONES) != conteo(b, NEGACIONES) || conteo(a, NUMERALES) != conteo(b, NUMERALES)) return false
        if (a.size != b.size && fonetica(a.joinToString("") { it.plano }) == fonetica(b.joinToString("") { it.plano }) &&
            a.none { esCodigo(it) }) return true // «haber si» → «a ver si»
        fun permitida(x: Token, y: Token): Boolean {
            if (x.plano == y.plano) return true
            if (esCodigo(x)) return false
            val mayuscula = x.crudo[0].isUpperCase()
            if (mayuscula && !Explicador.inicioDeOracion(texto, offset + x.inicio)) return false // nombre propio
            if (fonetica(x.plano) == fonetica(y.plano)) return true
            return levenshtein(x.plano, y.plano) <= maxOf(1, x.plano.length / 4)
        }
        // Alineación: sustituir (solo si permitida) cuesta su distancia; agregar o quitar una palabra cuesta 1000.
        val n = a.size
        val m = b.size
        val d = Array(n + 1) { IntArray(m + 1) { INF } }
        d[0][0] = 0
        for (i in 0..n) for (j in 0..m) {
            if (d[i][j] >= INF) continue
            if (i < n && j < m && permitida(a[i], b[j])) d[i + 1][j + 1] = minOf(d[i + 1][j + 1], d[i][j] + levenshtein(a[i].plano, b[j].plano))
            if (i < n) d[i + 1][j] = minOf(d[i + 1][j], d[i][j] + 1000)
            if (j < m) d[i][j + 1] = minOf(d[i][j + 1], d[i][j] + 1000)
        }
        val costo = d[n][m]
        if (costo >= INF) return false
        val agregadasOQuitadas = costo / 1000
        if (agregadasOQuitadas > maxOf(1, n / 4)) return false
        // Una palabra agregada o quitada no puede ser un código (las negaciones y numerales ya se comprobaron).
        return true
    }

    private fun conteo(t: List<Token>, conjunto: Set<String>): Map<String, Int> =
        t.map { it.plano }.filter { it in conjunto }.groupingBy { it }.eachCount()
}
