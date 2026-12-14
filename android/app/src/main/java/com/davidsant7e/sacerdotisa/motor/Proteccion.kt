package com.davidsant7e.sacerdotisa.motor

/**
 * ¿Hay que apagarse (y no leer nada) porque la app en primer plano es un banco de la lista?
 * Función pura para probarla en JVM. [activo] es el ajuste «apagar con bancos».
 */
fun debeApagarse(pkg: String?, protegidas: Set<String>, activo: Boolean): Boolean =
    pkg != null && activo && pkg in protegidas
