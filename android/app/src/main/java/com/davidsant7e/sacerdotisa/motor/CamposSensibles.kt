package com.davidsant7e.sacerdotisa.motor

/**
 * Campos donde no se debe leer lo que escribes: contraseñas, PIN, números, teléfonos,
 * correos y direcciones web. Función pura (sin Android) para poder probarla en JVM.
 * Las constantes copian las de `android.text.InputType`.
 */
private const val MASCARA_CLASE = 0x0000000f
private const val MASCARA_VARIACION = 0x00000ff0
private const val CLASE_TEXTO = 0x00000001
private const val CLASE_NUMERO = 0x00000002
private const val CLASE_TELEFONO = 0x00000003
private const val VARIACION_URI = 0x00000010
private const val VARIACION_CORREO = 0x00000020
private const val VARIACION_CONTRASENA = 0x00000080
private const val VARIACION_CONTRASENA_VISIBLE = 0x00000090
private const val VARIACION_WEB_CORREO = 0x000000d0
private const val VARIACION_WEB_CONTRASENA = 0x000000e0

fun esCampoSensible(inputType: Int): Boolean = when (inputType and MASCARA_CLASE) {
    CLASE_NUMERO, CLASE_TELEFONO -> true
    CLASE_TEXTO -> when (inputType and MASCARA_VARIACION) {
        VARIACION_CONTRASENA, VARIACION_CONTRASENA_VISIBLE, VARIACION_WEB_CONTRASENA,
        VARIACION_CORREO, VARIACION_WEB_CORREO, VARIACION_URI -> true
        else -> false
    }
    else -> false
}
