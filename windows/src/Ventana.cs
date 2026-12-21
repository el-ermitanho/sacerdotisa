// Ventana de resultados de La Sacerdotisa, con los colores y letras de Arcanos UI
// (claro u oscuro según el tema de Windows).

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Linq;
using System.Windows.Forms;
using Arcanos.UI;
using Microsoft.Win32;

namespace Sacerdotisa
{
    public class VentanaRevision : Form
    {
        const int Ancho = 520;

        readonly FlowLayoutPanel raiz, lista;
        readonly Label estado;
        readonly Button btnReemplazar, btnCopiar;
        readonly Dictionary<int, string> elegidos = new Dictionary<int, string>();
        string texto = "";
        List<Explicacion> items = new List<Explicacion>();

        /// <summary>El usuario pidió reemplazar el texto seleccionado por el corregido.</summary>
        public event Action<string> Reemplazar;

        public VentanaRevision()
        {
            Text = "La Sacerdotisa";
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            MinimizeBox = false;
            StartPosition = FormStartPosition.Manual;
            TopMost = true;
            KeyPreview = true;
            BackColor = Paleta.Fondo;
            ForeColor = Paleta.Tinta;
            Font = Paleta.Fuente(ArcanosTipos.Cuerpo);
            AutoScaleMode = AutoScaleMode.Dpi;
            ClientSize = new Size(Ancho + 40, 200);

            raiz = new FlowLayoutPanel
            {
                FlowDirection = FlowDirection.TopDown, WrapContents = false, Dock = DockStyle.Fill,
                Padding = new Padding(ArcanosEspacios.Esp6, ArcanosEspacios.Esp4, ArcanosEspacios.Esp6, ArcanosEspacios.Esp4),
                BackColor = Paleta.Fondo, AutoScroll = false,
            };
            raiz.Controls.Add(Etiqueta("II · La Sacerdotisa", Paleta.Fuente(ArcanosTipos.CartaNumero), Paleta.AcentoTexto, new Padding(0, 0, 0, ArcanosEspacios.Esp2)));
            estado = Etiqueta("Revisando…", Font, Paleta.Tinta, new Padding(0, 0, 0, ArcanosEspacios.Esp2));
            raiz.Controls.Add(estado);

            lista = new FlowLayoutPanel
            {
                FlowDirection = FlowDirection.TopDown, WrapContents = false, AutoScroll = true,
                Width = Ancho + 4, Height = 10, BackColor = Paleta.Fondo, Margin = new Padding(0),
            };
            raiz.Controls.Add(lista);

            var fila = new FlowLayoutPanel { FlowDirection = FlowDirection.LeftToRight, AutoSize = true, Margin = new Padding(0, ArcanosEspacios.Esp3, 0, 0), BackColor = Paleta.Fondo };
            btnReemplazar = Boton("Reemplazar en el texto", true);
            btnCopiar = Boton("Copiar corregido", false);
            var btnCerrar = Boton("Cerrar  (Esc)", false);
            btnReemplazar.Click += delegate { var h = Reemplazar; var t = Corregido(); Close(); if (h != null) h(t); };
            btnCopiar.Click += delegate { Clipboard.SetText(Corregido()); btnCopiar.Text = "Copiado ✓"; };
            btnCerrar.Click += delegate { Close(); };
            fila.Controls.Add(btnReemplazar);
            fila.Controls.Add(btnCopiar);
            fila.Controls.Add(btnCerrar);
            raiz.Controls.Add(fila);

            var pie = new LinkLabel
            {
                Text = "Revisado con LanguageTool", AutoSize = true, LinkColor = Paleta.AcentoTexto, ActiveLinkColor = Paleta.AcentoTexto,
                ForeColor = Paleta.TintaTenue, Font = Paleta.Fuente(ArcanosTipos.Nota), Margin = new Padding(0, ArcanosEspacios.Esp2, 0, 0), BackColor = Paleta.Fondo,
            };
            pie.LinkArea = new LinkArea(13, 12);
            pie.LinkClicked += delegate { try { Process.Start("https://languagetool.org"); } catch (Exception) { } };
            raiz.Controls.Add(pie);
            Controls.Add(raiz);

            KeyDown += (s, e) => { if (e.KeyCode == Keys.Escape) Close(); };
            ActualizarBotones();
            btnReemplazar.Visible = btnCopiar.Visible = false;
        }

        public void Estado(string mensaje)
        {
            estado.Text = mensaje;
            Ajustar();
        }

        public void Mostrar(string textoRevisado, List<Explicacion> explicaciones, string idioma, bool puedeReemplazar)
        {
            texto = textoRevisado;
            items = explicaciones;
            lista.SuspendLayout();
            lista.Controls.Clear();
            if (items.Count == 0)
            {
                estado.Text = "✓  No encontré errores en el texto." + (idioma != null ? "  ·  " + idioma : "");
                estado.ForeColor = Paleta.Exito;
            }
            else
            {
                estado.ForeColor = Paleta.Tinta;
                estado.Text = items.Count + (items.Count == 1 ? " cosa para revisar" : " cosas para revisar") + (idioma != null ? "  ·  " + idioma : "");
                for (int i = 0; i < items.Count; i++) lista.Controls.Add(Tarjeta(i));
            }
            lista.ResumeLayout();
            btnReemplazar.Visible = puedeReemplazar && items.Count > 0;
            btnCopiar.Visible = items.Count > 0;
            ActualizarBotones();
            Ajustar();
        }

        string Corregido()
        {
            return Explicador.Aplicar(texto, elegidos.Select(kv => new Cambio { Offset = items[kv.Key].Offset, Length = items[kv.Key].Length, Valor = kv.Value }));
        }

        void ActualizarBotones()
        {
            btnReemplazar.Enabled = btnCopiar.Enabled = elegidos.Count > 0;
        }

        Control Tarjeta(int indice)
        {
            var e = items[indice];
            var t = new FlowLayoutPanel
            {
                FlowDirection = FlowDirection.TopDown, WrapContents = false, AutoSize = true, BackColor = Paleta.Superficie,
                Padding = new Padding(ArcanosEspacios.Esp3, ArcanosEspacios.Esp3, ArcanosEspacios.Esp3, ArcanosEspacios.Esp3),
                Margin = new Padding(0, 0, 0, ArcanosEspacios.Esp2), Width = Ancho - 20,
            };
            var chip = Etiqueta(" " + e.Titulo + " ", Paleta.Fuente(ArcanosTipos.Etiqueta), Paleta.SobreContenedorAcento, new Padding(0, 0, 0, ArcanosEspacios.Esp2));
            chip.BackColor = Paleta.ContenedorAcento;
            t.Controls.Add(chip);

            // fragmento con el error resaltado
            int ini = Math.Max(0, e.Offset - 30), fin = Math.Min(texto.Length, e.Offset + e.Length + 30);
            var antes = (ini > 0 ? "…" : "") + texto.Substring(ini, e.Offset - ini);
            var error = e.Length > 0 ? texto.Substring(e.Offset, e.Length) : "␣";
            var despues = texto.Substring(e.Offset + e.Length, fin - e.Offset - e.Length) + (fin < texto.Length ? "…" : "");
            var frag = new Fragmento(Limpio(antes), Limpio(error), Limpio(despues), Font, Ancho - 50)
            {
                BackColor = Paleta.Superficie, ForeColor = Paleta.Tinta, Margin = new Padding(0, 0, 0, ArcanosEspacios.Esp1),
            };
            t.Controls.Add(frag);

            t.Controls.Add(Etiqueta("Por qué: " + e.Porque, Font, Paleta.Tinta, new Padding(0, 0, 0, ArcanosEspacios.Esp1), Ancho - 50));
            if (e.Mensaje.Length > 0)
                t.Controls.Add(Etiqueta("LanguageTool: " + e.Mensaje, Paleta.Fuente(ArcanosTipos.Secundario), Paleta.TintaTenue, new Padding(0, 0, 0, ArcanosEspacios.Esp2), Ancho - 50));

            if (e.Sugerencias.Count > 0)
            {
                var fila = new FlowLayoutPanel { FlowDirection = FlowDirection.LeftToRight, AutoSize = true, MaximumSize = new Size(Ancho - 50, 0), BackColor = Paleta.Superficie, Margin = new Padding(0) };
                Button activo = null;
                foreach (var s in e.Sugerencias.Take(5))
                {
                    var valor = s;
                    var b = Boton(valor.Length == 0 ? "(quitar)" : valor, false);
                    Pintar(b, false);
                    b.Click += delegate
                    {
                        if (activo == b) { Pintar(b, false); activo = null; elegidos.Remove(indice); }
                        else
                        {
                            if (activo != null) Pintar(activo, false);
                            Pintar(b, true); activo = b; elegidos[indice] = valor;
                        }
                        ActualizarBotones();
                    };
                    fila.Controls.Add(b);
                }
                t.Controls.Add(fila);
            }
            return t;
        }

        static string Limpio(string s) { return s.Replace("\r", " ").Replace("\n", " "); }

        static void Pintar(Button b, bool elegido)
        {
            b.BackColor = elegido ? Paleta.Primario : Paleta.SuperficieAlta;
            b.ForeColor = elegido ? Paleta.SobrePrimario : Paleta.Tinta;
            b.FlatAppearance.BorderColor = elegido ? Paleta.Primario : Paleta.BordeControl;
        }

        /// <summary>Alto según el contenido (hasta el 70 % de la pantalla) y centrado donde está el mouse.</summary>
        void Ajustar()
        {
            var area = Screen.FromPoint(Cursor.Position).WorkingArea;
            int altoLista = 0;
            foreach (Control c in lista.Controls) altoLista += c.PreferredSize.Height + c.Margin.Vertical;
            // alto del resto (título, estado, botones, pie): medido, porque depende de la letra y del ppp
            int resto = raiz.Padding.Vertical + lista.Margin.Vertical;
            foreach (Control c in raiz.Controls) if (c != lista) resto += c.PreferredSize.Height + c.Margin.Vertical;
            int maxLista = (int)(area.Height * 0.7) - resto;
            lista.Height = Math.Max(0, Math.Min(altoLista + 2, maxLista));
            ClientSize = new Size(Ancho + 2 * ArcanosEspacios.Esp6 + 4, lista.Height + resto);
            Location = new Point(area.Left + (area.Width - Width) / 2, area.Top + Math.Max(10, (area.Height - Height) / 3));
        }

        Label Etiqueta(string t, Font f, Color c, Padding m, int ancho = Ancho)
        {
            return new Label { Text = t, Font = f, ForeColor = c, BackColor = Color.Transparent, AutoSize = true, MaximumSize = new Size(ancho, 0), Margin = m, UseMnemonic = false };
        }

        Button Boton(string t, bool principal)
        {
            var b = new Button
            {
                Text = t, AutoSize = true, FlatStyle = FlatStyle.Flat, Cursor = Cursors.Hand, UseMnemonic = false,
                Font = Paleta.Fuente(ArcanosTipos.Etiqueta),
                BackColor = principal ? Paleta.Primario : Paleta.Fondo, ForeColor = principal ? Paleta.SobrePrimario : Paleta.AcentoTexto,
                Padding = new Padding(ArcanosEspacios.Esp2, 2, ArcanosEspacios.Esp2, 2), Margin = new Padding(0, 0, ArcanosEspacios.Esp2, ArcanosEspacios.Esp2),
            };
            b.FlatAppearance.BorderColor = principal ? Paleta.Primario : Paleta.BordeControl;
            b.Paint += PintarDesactivado;
            return b;
        }

        /// <summary>Desactivado, Windows pinta el texto en gris y casi no se lee (peor en oscuro): se dibuja con la paleta.</summary>
        static void PintarDesactivado(object sender, PaintEventArgs e)
        {
            var b = (Button)sender;
            if (b.Enabled) return;
            using (var fondo = new SolidBrush(Paleta.SuperficieAlta))
            using (var borde = new Pen(Paleta.Borde))
            {
                e.Graphics.FillRectangle(fondo, b.ClientRectangle);
                e.Graphics.DrawRectangle(borde, 0, 0, b.Width - 1, b.Height - 1);
            }
            TextRenderer.DrawText(e.Graphics, b.Text, b.Font, b.ClientRectangle, Paleta.TintaTenue,
                TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
        }
    }

    /// <summary>Texto que se acomoda en varias líneas con el error resaltado (dibujado a mano, igual en todos los sistemas).</summary>
    public class Fragmento : Control
    {
        readonly List<KeyValuePair<string, bool>> trozos = new List<KeyValuePair<string, bool>>();
        readonly int ancho;

        public Fragmento(string antes, string error, string despues, Font fuente, int ancho)
        {
            this.ancho = ancho;
            Font = fuente;
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.UserPaint, true);
            Agregar(antes, false);
            Agregar(error, true);
            Agregar(despues, false);
            Size = new Size(ancho, Acomodar(null));
        }

        void Agregar(string s, bool esError)
        {
            // separa en palabras conservando los espacios, para poder cortar línea entre ellas
            int i = 0;
            while (i < s.Length)
            {
                int j = i;
                while (j < s.Length && s[j] != ' ') j++;
                while (j < s.Length && s[j] == ' ') j++;
                trozos.Add(new KeyValuePair<string, bool>(s.Substring(i, j - i), esError));
                i = j;
            }
        }

        /// <summary>Calcula (y si hay Graphics, dibuja) el texto; devuelve el alto usado.</summary>
        int Acomodar(Graphics g)
        {
            const TextFormatFlags f = TextFormatFlags.NoPadding | TextFormatFlags.NoPrefix;
            int x = 0, y = 0, alto = TextRenderer.MeasureText("Ag", Font, Size.Empty, f).Height;
            using (var resaltado = new SolidBrush(Paleta.ContenedorError))
            using (var negrita = new Font(Font, FontStyle.Bold))
            {
                // MeasureText ignora los espacios del final: el ancho del espacio se mide aparte.
                int espacio = TextRenderer.MeasureText("a a", Font, Size.Empty, f).Width - TextRenderer.MeasureText("aa", Font, Size.Empty, f).Width;
                foreach (var t in trozos)
                {
                    var fuente = t.Value ? negrita : Font;
                    var palabra = t.Key.TrimEnd(' ');
                    int espacios = t.Key.Length - palabra.Length;
                    int wPalabra = palabra.Length > 0 ? TextRenderer.MeasureText(palabra, fuente, Size.Empty, f).Width : 0;
                    if (x > 0 && x + wPalabra > ancho) { x = 0; y += alto + 2; }
                    if (g != null && palabra.Length > 0)
                    {
                        if (t.Value) g.FillRectangle(resaltado, x - 1, y, wPalabra + 2, alto);
                        TextRenderer.DrawText(g, palabra, fuente, new Point(x, y), t.Value ? Paleta.SobreContenedorError : ForeColor, f);
                    }
                    x += wPalabra + espacios * espacio;
                }
            }
            return y + alto + 2;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            e.Graphics.Clear(BackColor);
            Acomodar(e.Graphics);
        }
    }

    /// <summary>Colores de Arcanos UI según el tema de Windows (claro u oscuro) y letras con respaldo.</summary>
    static class Paleta
    {
        public static readonly bool Oscuro = WindowsOscuro();
        public static readonly Color Fondo = Oscuro ? ArcanosColores.Oscuro.Fondo : ArcanosColores.Claro.Fondo;
        public static readonly Color Superficie = Oscuro ? ArcanosColores.Oscuro.Superficie : ArcanosColores.Claro.Superficie;
        public static readonly Color SuperficieAlta = Oscuro ? ArcanosColores.Oscuro.SuperficieAlta : ArcanosColores.Claro.SuperficieAlta;
        public static readonly Color Borde = Oscuro ? ArcanosColores.Oscuro.Borde : ArcanosColores.Claro.Borde;
        public static readonly Color BordeControl = Oscuro ? ArcanosColores.Oscuro.BordeControl : ArcanosColores.Claro.BordeControl;
        public static readonly Color Tinta = Oscuro ? ArcanosColores.Oscuro.Tinta : ArcanosColores.Claro.Tinta;
        public static readonly Color TintaTenue = Oscuro ? ArcanosColores.Oscuro.TintaTenue : ArcanosColores.Claro.TintaTenue;
        public static readonly Color Primario = Oscuro ? ArcanosColores.Oscuro.Primario : ArcanosColores.Claro.Primario;
        public static readonly Color SobrePrimario = Oscuro ? ArcanosColores.Oscuro.SobrePrimario : ArcanosColores.Claro.SobrePrimario;
        public static readonly Color AcentoTexto = Oscuro ? ArcanosColores.Oscuro.AcentoTexto : ArcanosColores.Claro.AcentoTexto;
        public static readonly Color ContenedorAcento = Oscuro ? ArcanosColores.Oscuro.ContenedorAcento : ArcanosColores.Claro.ContenedorAcento;
        public static readonly Color SobreContenedorAcento = Oscuro ? ArcanosColores.Oscuro.SobreContenedorAcento : ArcanosColores.Claro.SobreContenedorAcento;
        public static readonly Color ContenedorError = Oscuro ? ArcanosColores.Oscuro.ContenedorError : ArcanosColores.Claro.ContenedorError;
        public static readonly Color SobreContenedorError = Oscuro ? ArcanosColores.Oscuro.SobreContenedorError : ArcanosColores.Claro.SobreContenedorError;
        public static readonly Color Exito = Oscuro ? ArcanosColores.Oscuro.Exito : ArcanosColores.Claro.Exito;

        /// <summary>La letra del estilo; si su familia no está instalada (Windows 10 sin Segoe UI Variable), Segoe UI.</summary>
        public static Font Fuente(ArcanosEstilo estilo)
        {
            var familia = Instalada(estilo.Familia) ? estilo.Familia : "Segoe UI";
            return new Font(familia, estilo.TamanoPt, estilo.Negrita ? FontStyle.Bold : FontStyle.Regular);
        }

        static bool Instalada(string familia)
        {
            try { using (new FontFamily(familia)) return true; }
            catch (ArgumentException) { return false; }
        }

        static bool WindowsOscuro()
        {
            try
            {
                using (var k = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize"))
                {
                    var v = k == null ? null : k.GetValue("AppsUseLightTheme");
                    return v is int && (int)v == 0;
                }
            }
            catch (Exception) { return false; }
        }
    }
}
