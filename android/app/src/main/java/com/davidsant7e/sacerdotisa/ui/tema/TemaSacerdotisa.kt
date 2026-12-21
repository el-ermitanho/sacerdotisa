package com.davidsant7e.sacerdotisa.ui.tema

import androidx.compose.runtime.Composable
import com.davidsant7e.sacerdotisa.R
import io.github.el_ermitanho.arcanos.ui.ArcanosTema
import io.github.el_ermitanho.arcanos.ui.arcanosFamiliasGoogle

/** Las fuentes de Arcanos (Inter, Cormorant, JetBrains Mono); sin Play Services caen a las del sistema. */
private val familias by lazy { arcanosFamiliasGoogle(R.array.arcanos_fuentes_certs) }

/** ArcanosTema con las fuentes de la marca: el único tema de las pantallas de la app. */
@Composable
fun TemaSacerdotisa(contenido: @Composable () -> Unit) {
    ArcanosTema(familias = familias, contenido = contenido)
}
