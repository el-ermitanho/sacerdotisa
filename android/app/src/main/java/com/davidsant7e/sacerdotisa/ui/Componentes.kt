package com.davidsant7e.sacerdotisa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import com.davidsant7e.sacerdotisa.motor.Aviso
import io.github.el_ermitanho.arcanos.ui.Arcanos
import io.github.el_ermitanho.arcanos.ui.ArcanosEspacios
import io.github.el_ermitanho.arcanos.ui.ArcanosTamanos

/** Encabezado de una sección, en oración (no MAYÚSCULAS). */
@Composable
fun TituloSeccion(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier
            .padding(top = ArcanosEspacios.Esp6, bottom = ArcanosEspacios.Esp2)
            .semantics { heading() },
    )
}

/** Ayuda o metadato bajo una opción: tinta tenue, 14. */
@Composable
fun Ayuda(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** Un interruptor como fila: título y una línea de ayuda a la izquierda, el interruptor a la derecha; toda la fila se toca. */
@Composable
fun FilaInterruptor(titulo: String, ayuda: String?, valor: Boolean, alCambiar: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ArcanosTamanos.ToqueMin)
            .toggleable(value = valor, role = Role.Switch, onValueChange = alCambiar)
            .padding(vertical = ArcanosEspacios.Esp2),
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo)
            if (ayuda != null) Ayuda(ayuda, Modifier.padding(top = ArcanosEspacios.Esp1))
        }
        Spacer(Modifier.width(ArcanosEspacios.Esp3))
        // La fila ya responde al toque: el interruptor solo muestra el estado.
        Switch(checked = valor, onCheckedChange = null)
    }
}

/** Una pregunta «¿Cómo…?» que se despliega al tocarla. */
@Composable
fun Plegable(pregunta: String, contenido: @Composable () -> Unit) {
    var abierta by rememberSaveable(pregunta) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ArcanosTamanos.ToqueMin)
                .toggleable(value = abierta, role = Role.Button, onValueChange = { abierta = it })
                .semantics { stateDescription = if (abierta) "Desplegada" else "Plegada" }
                .padding(vertical = ArcanosEspacios.Esp2),
        ) {
            Text(pregunta, style = Arcanos.estilos.cuerpoFuerte, modifier = Modifier.weight(1f))
            Text(
                "›",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(if (abierta) 90f else 0f),
            )
        }
        AnimatedVisibility(abierta) {
            Column(
                verticalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp2),
                modifier = Modifier.padding(bottom = ArcanosEspacios.Esp3),
            ) { contenido() }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/**
 * Tarjeta de un aviso: tipo, «original» → «sugerencia», el porqué y (si hay) el botón «Corregir».
 * Sobre una hoja (el diálogo «Explicar») va en superficie-alta para que se distinga de ella.
 */
@Composable
fun TarjetaAviso(a: Aviso, alCorregir: ((Aviso) -> Unit)?, sobreHoja: Boolean = false) {
    val e = a.explicacion
    val colores = if (sobreHoja) CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        // superficie-alta coincide con surfaceVariant y Material daría tinta tenue: el texto va en tinta.
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) else CardDefaults.cardColors()
    Card(Modifier.fillMaxWidth(), colors = colores) {
        Column(
            verticalArrangement = Arrangement.spacedBy(ArcanosEspacios.Esp1),
            modifier = Modifier.padding(ArcanosEspacios.Esp4),
        ) {
            Text(
                if (a.deIA) "${e.titulo} · Gemini" else e.titulo,
                style = MaterialTheme.typography.labelLarge,
                color = Arcanos.colores.acentoTexto,
            )
            val cambio = if (a.sugerencia != null) "«${e.original.trim()}»  →  «${a.sugerencia}»" else "«${e.original.trim()}»"
            Text(cambio, style = Arcanos.estilos.cuerpoFuerte)
            // Lo que explica Gemini es una cita de la IA, no la voz de la app: cursiva.
            Text(e.porque, fontStyle = if (a.deIA) FontStyle.Italic else FontStyle.Normal)
            // Si la explicación es la general de la categoría, el mensaje de LanguageTool dice más.
            if (a.deLanguageTool && e.mensaje.isNotBlank() && e.mensaje != e.porque) {
                Ayuda("LanguageTool: ${e.mensaje}")
            }
            if (alCorregir != null && a.sugerencia != null) {
                Row(Modifier.fillMaxWidth().padding(top = ArcanosEspacios.Esp2), horizontalArrangement = Arrangement.End) {
                    BotonTonal(onClick = { alCorregir(a) }, texto = "Corregir")
                }
            }
        }
    }
}

/** Botón tonal de Arcanos UI: contenedor-primario (Material lo pondría en el contenedor de acento). */
@Composable
fun BotonTonal(onClick: () -> Unit, texto: String) {
    FilledTonalButton(
        onClick = onClick,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) { Text(texto) }
}
