// Arcanos UI v1 — generado desde tokens.json (sha256 75ca664cba9d), no editar.
using System.Drawing;

namespace Arcanos.UI
{
    /// <summary>Colores de Arcanos UI por tema.</summary>
    public static class ArcanosColores
    {
        public static class Claro
        {
            /// <summary>Azul noche de la marca. Barra superior, tarjeta destacada, íconos y cartas. En oscuro no se usa como fondo de pantalla: para eso está fondo.</summary>
            public static readonly Color Noche = Color.FromArgb(255, 31, 42, 92);
            /// <summary>Durazno de la marca. Solo acento: la acción principal, lo seleccionado, un dato que importa. Nunca párrafos ni bordes de todo. Sobre fondo claro no sirve como texto (usa acento-texto).</summary>
            public static readonly Color Durazno = Color.FromArgb(255, 244, 165, 130);
            /// <summary>Fondo de pantalla. Es el 60 % de lo que se ve: neutro y tranquilo.</summary>
            public static readonly Color Fondo = Color.FromArgb(255, 251, 248, 246);
            /// <summary>Tarjetas, hojas y diálogos sobre fondo.</summary>
            public static readonly Color Superficie = Color.FromArgb(255, 255, 255, 255);
            /// <summary>Campos de texto, filas seleccionadas, zonas hundidas dentro de una tarjeta.</summary>
            public static readonly Color SuperficieAlta = Color.FromArgb(255, 241, 236, 232);
            /// <summary>Separadores y contorno de tarjetas cuando hace falta. Decorativo: no para controles.</summary>
            public static readonly Color Borde = Color.FromArgb(255, 228, 221, 216);
            /// <summary>Contorno de campos, interruptores apagados y casillas (≥3:1).</summary>
            public static readonly Color BordeControl = Color.FromArgb(255, 138, 143, 168);
            /// <summary>Texto principal y títulos.</summary>
            public static readonly Color Tinta = Color.FromArgb(255, 27, 32, 64);
            /// <summary>Texto secundario: ayudas, metadatos, «hace 5 min». Nunca para el texto principal.</summary>
            public static readonly Color TintaTenue = Color.FromArgb(255, 85, 91, 122);
            /// <summary>Botón principal (uno por pantalla), interruptor encendido, pestaña activa.</summary>
            public static readonly Color Primario = Color.FromArgb(255, 31, 42, 92);
            /// <summary>Texto e íconos sobre primario.</summary>
            public static readonly Color SobrePrimario = Color.FromArgb(255, 255, 255, 255);
            /// <summary>Botón tonal, chip seleccionado, tarjeta informativa.</summary>
            public static readonly Color ContenedorPrimario = Color.FromArgb(255, 221, 225, 245);
            /// <summary>Texto sobre contenedor-primario.</summary>
            public static readonly Color SobreContenedorPrimario = Color.FromArgb(255, 31, 42, 92);
            /// <summary>El durazno cuando tiene que ser texto: un enlace, un número destacado, la etiqueta «Gemini».</summary>
            public static readonly Color AcentoTexto = Color.FromArgb(255, 163, 71, 31);
            /// <summary>Fondo de un aviso amable o de lo nuevo. Poca superficie.</summary>
            public static readonly Color ContenedorAcento = Color.FromArgb(255, 253, 227, 214);
            /// <summary>Texto sobre contenedor-acento.</summary>
            public static readonly Color SobreContenedorAcento = Color.FromArgb(255, 74, 30, 10);
            /// <summary>Errores reales. Nunca durazno para un error.</summary>
            public static readonly Color Error = Color.FromArgb(255, 179, 38, 30);
            /// <summary>Fondo de un mensaje de error.</summary>
            public static readonly Color ContenedorError = Color.FromArgb(255, 249, 222, 220);
            /// <summary>Texto sobre contenedor-error.</summary>
            public static readonly Color SobreContenedorError = Color.FromArgb(255, 65, 14, 11);
            /// <summary>Confirmaciones y estados correctos (✓ sin avisos, PC en línea).</summary>
            public static readonly Color Exito = Color.FromArgb(255, 46, 107, 79);
        }

        public static class Oscuro
        {
            /// <summary>Azul noche de la marca. Barra superior, tarjeta destacada, íconos y cartas. En oscuro no se usa como fondo de pantalla: para eso está fondo.</summary>
            public static readonly Color Noche = Color.FromArgb(255, 31, 42, 92);
            /// <summary>Durazno de la marca. Solo acento: la acción principal, lo seleccionado, un dato que importa. Nunca párrafos ni bordes de todo. Sobre fondo claro no sirve como texto (usa acento-texto).</summary>
            public static readonly Color Durazno = Color.FromArgb(255, 244, 165, 130);
            /// <summary>Fondo de pantalla. Es el 60 % de lo que se ve: neutro y tranquilo.</summary>
            public static readonly Color Fondo = Color.FromArgb(255, 18, 24, 58);
            /// <summary>Tarjetas, hojas y diálogos sobre fondo.</summary>
            public static readonly Color Superficie = Color.FromArgb(255, 29, 38, 86);
            /// <summary>Campos de texto, filas seleccionadas, zonas hundidas dentro de una tarjeta.</summary>
            public static readonly Color SuperficieAlta = Color.FromArgb(255, 34, 44, 96);
            /// <summary>Separadores y contorno de tarjetas cuando hace falta. Decorativo: no para controles.</summary>
            public static readonly Color Borde = Color.FromArgb(255, 46, 58, 117);
            /// <summary>Contorno de campos, interruptores apagados y casillas (≥3:1).</summary>
            public static readonly Color BordeControl = Color.FromArgb(255, 110, 120, 174);
            /// <summary>Texto principal y títulos.</summary>
            public static readonly Color Tinta = Color.FromArgb(255, 236, 230, 242);
            /// <summary>Texto secundario: ayudas, metadatos, «hace 5 min». Nunca para el texto principal.</summary>
            public static readonly Color TintaTenue = Color.FromArgb(255, 163, 171, 214);
            /// <summary>Botón principal (uno por pantalla), interruptor encendido, pestaña activa.</summary>
            public static readonly Color Primario = Color.FromArgb(255, 244, 165, 130);
            /// <summary>Texto e íconos sobre primario.</summary>
            public static readonly Color SobrePrimario = Color.FromArgb(255, 31, 42, 92);
            /// <summary>Botón tonal, chip seleccionado, tarjeta informativa.</summary>
            public static readonly Color ContenedorPrimario = Color.FromArgb(255, 46, 59, 120);
            /// <summary>Texto sobre contenedor-primario.</summary>
            public static readonly Color SobreContenedorPrimario = Color.FromArgb(255, 253, 227, 214);
            /// <summary>El durazno cuando tiene que ser texto: un enlace, un número destacado, la etiqueta «Gemini».</summary>
            public static readonly Color AcentoTexto = Color.FromArgb(255, 244, 165, 130);
            /// <summary>Fondo de un aviso amable o de lo nuevo. Poca superficie.</summary>
            public static readonly Color ContenedorAcento = Color.FromArgb(255, 90, 52, 36);
            /// <summary>Texto sobre contenedor-acento.</summary>
            public static readonly Color SobreContenedorAcento = Color.FromArgb(255, 253, 227, 214);
            /// <summary>Errores reales. Nunca durazno para un error.</summary>
            public static readonly Color Error = Color.FromArgb(255, 242, 184, 181);
            /// <summary>Fondo de un mensaje de error.</summary>
            public static readonly Color ContenedorError = Color.FromArgb(255, 92, 26, 22);
            /// <summary>Texto sobre contenedor-error.</summary>
            public static readonly Color SobreContenedorError = Color.FromArgb(255, 249, 222, 220);
            /// <summary>Confirmaciones y estados correctos (✓ sin avisos, PC en línea).</summary>
            public static readonly Color Exito = Color.FromArgb(255, 143, 211, 176);
        }
    }

    /// <summary>Medidas en px (a 96 ppp).</summary>
    public static class ArcanosEspacios
    {
        /// <summary>Entre un título y su ayuda.</summary>
        public const int Esp1 = 4;
        /// <summary>Entre elementos de una fila, entre chips.</summary>
        public const int Esp2 = 8;
        /// <summary>Entre filas de una lista.</summary>
        public const int Esp3 = 12;
        /// <summary>Margen de pantalla y relleno de tarjetas.</summary>
        public const int Esp4 = 16;
        /// <summary>Entre secciones.</summary>
        public const int Esp6 = 24;
        /// <summary>Antes de un bloque nuevo grande o al final del scroll.</summary>
        public const int Esp8 = 32;
    }

    /// <summary>Medidas en px (a 96 ppp).</summary>
    public static class ArcanosRadios
    {
        /// <summary>Chips cuadrados, miniaturas.</summary>
        public const int RadioS = 8;
        /// <summary>Campos de texto, avisos.</summary>
        public const int RadioM = 12;
        /// <summary>Tarjetas y hojas.</summary>
        public const int RadioL = 16;
        /// <summary>Las cartas de los Arcanos (280×460) y sus miniaturas proporcionales.</summary>
        public const int RadioCarta = 20;
        /// <summary>Botones y chips redondeados (Material 3).</summary>
        public const int RadioPill = 999;
    }

    /// <summary>Medidas en px (a 96 ppp).</summary>
    public static class ArcanosTamanos
    {
        /// <summary>Área mínima tocable de cualquier control.</summary>
        public const int ToqueMin = 48;
        /// <summary>Ancho máximo de un párrafo en tableta, web o PC.</summary>
        public const int AnchoTexto = 600;
    }

    /// <summary>Un estilo de texto: familia, tamaño en puntos, peso y altura de línea en px.</summary>
    public sealed class ArcanosEstilo
    {
        public readonly string Familia;
        public readonly float TamanoPt;
        public readonly int Peso;
        public readonly int LineaPx;

        public ArcanosEstilo(string familia, float tamanoPt, int peso, int lineaPx)
        {
            Familia = familia;
            TamanoPt = tamanoPt;
            Peso = peso;
            LineaPx = lineaPx;
        }

        public bool Negrita { get { return Peso >= 600; } }
    }

    /// <summary>Estilos de texto de Arcanos UI.</summary>
    public static class ArcanosTipos
    {
        /// <summary>Un título por pantalla. Compose: headlineSmall.</summary>
        public static readonly ArcanosEstilo TituloPantalla = new ArcanosEstilo("Segoe UI Variable Text", 18f, 600, 32);
        /// <summary>Encabezado de sección o de tarjeta, en oración (no MAYÚSCULAS). Compose: titleMedium redefinido a 18.</summary>
        public static readonly ArcanosEstilo TituloSeccion = new ArcanosEstilo("Segoe UI Variable Text", 13.5f, 600, 24);
        /// <summary>El texto por defecto de toda app. Compose: bodyLarge. Es el estilo de Text() cuando no se dice nada.</summary>
        public static readonly ArcanosEstilo Cuerpo = new ArcanosEstilo("Segoe UI Variable Text", 12f, 400, 24);
        /// <summary>El dato principal de una fila o tarjeta.</summary>
        public static readonly ArcanosEstilo CuerpoFuerte = new ArcanosEstilo("Segoe UI Variable Text", 12f, 600, 24);
        /// <summary>Ayuda bajo una opción, descripción de tarjeta. Color tinta-tenue. Compose: bodyMedium.</summary>
        public static readonly ArcanosEstilo Secundario = new ArcanosEstilo("Segoe UI Variable Text", 10.5f, 400, 20);
        /// <summary>Botones, chips, pestañas. Compose: labelLarge.</summary>
        public static readonly ArcanosEstilo Etiqueta = new ArcanosEstilo("Segoe UI Variable Text", 10.5f, 500, 20);
        /// <summary>El mínimo. Solo metadatos y leyendas de gráficas; nunca instrucciones. Compose: bodySmall y labelSmall.</summary>
        public static readonly ArcanosEstilo Nota = new ArcanosEstilo("Segoe UI Variable Text", 9f, 400, 16);
        /// <summary>La cifra protagonista de un widget o monitor. Con cifras tabulares (tnum) para que no salten.</summary>
        public static readonly ArcanosEstilo NumeroGrande = new ArcanosEstilo("Segoe UI Variable Text", 30f, 600, 44);
        /// <summary>Solo en «Acerca de», la pantalla de bienvenida y el catálogo. Nunca en la interfaz de trabajo.</summary>
        public static readonly ArcanosEstilo CartaNombre = new ArcanosEstilo("Georgia", 21f, 700, 32);
        /// <summary>El número romano junto al nombre de la carta.</summary>
        public static readonly ArcanosEstilo CartaNumero = new ArcanosEstilo("Georgia", 12f, 600, 20);
        /// <summary>Comandos, claves enmascaradas, rutas. No para cifras de un monitor (usa numero-grande).</summary>
        public static readonly ArcanosEstilo Codigo = new ArcanosEstilo("Cascadia Mono", 10.5f, 400, 20);
    }
}
