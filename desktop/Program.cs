using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.Json;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace Vinyla
{
    internal static class Program
    {
        [STAThread]
        private static void Main()
        {
            Application.SetHighDpiMode(HighDpiMode.PerMonitorV2);
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            Application.ThreadException += (_, e) => Crash(e.Exception);
            AppDomain.CurrentDomain.UnhandledException += (_, e) => Crash(e.ExceptionObject as Exception);

            // WebView2 (the Edge engine) is part of Windows 10/11. If it is missing, say how to get it.
            try { CoreWebView2Environment.GetAvailableBrowserVersionString(); }
            catch
            {
                var r = MessageBox.Show(
                    "Vinyla braucht die „Microsoft Edge WebView2 Runtime“ (kostenlos, von Microsoft).\n\n" +
                    "Auf den meisten PCs ist sie schon drauf. Soll die Download-Seite jetzt geöffnet werden?\n" +
                    "Danach Vinyla einfach nochmal starten.",
                    "Vinyla", MessageBoxButtons.YesNo, MessageBoxIcon.Information);
                if (r == DialogResult.Yes) Open("https://go.microsoft.com/fwlink/p/?LinkId=2124703");
                return;
            }
            Application.Run(new MainForm());
        }

        internal static void Open(string url)
        {
            try { Process.Start(new ProcessStartInfo(url) { UseShellExecute = true }); } catch { }
        }

        internal static string DataDir
        {
            get
            {
                var d = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Vinyla");
                Directory.CreateDirectory(d);
                return d;
            }
        }

        private static void Crash(Exception e)
        {
            try { File.AppendAllText(Path.Combine(DataDir, "fehler.log"), DateTime.Now + "  " + e + "\r\n\r\n"); } catch { }
        }
    }

    internal sealed class MainForm : Form
    {
        private const string Host = "vinyla.local";
        private readonly WebView2 _web = new WebView2();
        private MediaBridge _media;
        private DeviceLink _link;
        private bool _fullscreen;
        private FormWindowState _restoreState;
        private Rectangle _restoreBounds;
        private bool _ready;

        public MainForm()
        {
            Text = "Vinyla";
            BackColor = Color.FromArgb(18, 16, 20);
            MinimumSize = new Size(560, 380);
            StartPosition = FormStartPosition.Manual;
            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch { }
            RestoreWindow();
            _web.DefaultBackgroundColor = Color.FromArgb(18, 16, 20);
            _web.Dock = DockStyle.Fill;
            Controls.Add(_web);
            Load += async (_, __) => await InitAsync();
            FormClosing += (_, __) => { SaveWindow(); Awake(false); _link?.Dispose(); _media?.Dispose(); };
            KeyPreview = true;
        }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            // dark title bar like the app
            try { int on = 1; DwmSetWindowAttribute(Handle, 20, ref on, 4); } catch { }
        }

        private async Task InitAsync()
        {
            try
            {
                var env = await CoreWebView2Environment.CreateAsync(null, Path.Combine(Program.DataDir, "WebView2"),
                    new CoreWebView2EnvironmentOptions("--autoplay-policy=no-user-gesture-required"));
                await _web.EnsureCoreWebView2Async(env);
            }
            catch (Exception e)
            {
                MessageBox.Show("Die Anzeige konnte nicht gestartet werden:\n" + e.Message, "Vinyla", MessageBoxButtons.OK, MessageBoxIcon.Error);
                Close();
                return;
            }
            var core = _web.CoreWebView2;
            core.Settings.AreDevToolsEnabled = false;
            core.Settings.AreDefaultContextMenusEnabled = false;
            core.Settings.IsStatusBarEnabled = false;
            core.Settings.IsZoomControlEnabled = false;
            core.Settings.AreBrowserAcceleratorKeysEnabled = false;
            core.Settings.IsGeneralAutofillEnabled = false;
            core.Settings.IsPasswordAutosaveEnabled = false;
            core.AddWebResourceRequestedFilter($"https://{Host}/*", CoreWebView2WebResourceContext.All);
            core.WebResourceRequested += Serve;
            core.WebMessageReceived += OnMessage;
            core.NewWindowRequested += (s, e) => { e.Handled = true; Program.Open(e.Uri); };
            core.NavigationStarting += (s, e) =>
            {
                // links out of the app open in the normal browser
                if (!e.Uri.StartsWith($"https://{Host}/", StringComparison.OrdinalIgnoreCase)) { e.Cancel = true; Program.Open(e.Uri); }
            };
            core.DocumentTitleChanged += (s, e) => { };
            core.Navigate($"https://{Host}/index.html");
        }

        // ---- the web UI comes out of the exe ----

        private void Serve(object sender, CoreWebView2WebResourceRequestedEventArgs e)
        {
            var uri = new Uri(e.Request.Uri);
            var path = Uri.UnescapeDataString(uri.AbsolutePath).TrimStart('/');
            if (path.Length == 0) path = "index.html";
            var asm = Assembly.GetExecutingAssembly();
            var stream = asm.GetManifestResourceStream("web/" + path) ?? asm.GetManifestResourceStream("web\\" + path.Replace('/', '\\'));
            if (stream == null)
            {
                e.Response = _web.CoreWebView2.Environment.CreateWebResourceResponse(null, 404, "Not Found", "");
                return;
            }
            var ms = new MemoryStream();
            stream.CopyTo(ms); stream.Dispose(); ms.Position = 0;
            e.Response = _web.CoreWebView2.Environment.CreateWebResourceResponse(ms, 200, "OK",
                "Content-Type: " + Mime(path) + "\r\nCache-Control: no-cache\r\nAccess-Control-Allow-Origin: *");
        }

        private static string Mime(string p)
        {
            switch (Path.GetExtension(p).ToLowerInvariant())
            {
                case ".html": return "text/html; charset=utf-8";
                case ".js": return "text/javascript; charset=utf-8";
                case ".css": return "text/css; charset=utf-8";
                case ".ttf": return "font/ttf";
                case ".png": return "image/png";
                case ".svg": return "image/svg+xml";
                case ".json": return "application/json";
                default: return "application/octet-stream";
            }
        }

        // ---- talking to the page ----

        private void Post(string json)
        {
            if (IsDisposed) return;
            try
            {
                if (InvokeRequired) BeginInvoke((Action)(() => Post(json)));
                else if (_ready) _web.CoreWebView2?.PostWebMessageAsJson(json);
            }
            catch { }
        }

        private async void OnMessage(object sender, CoreWebView2WebMessageReceivedEventArgs e)
        {
            JsonElement m;
            try { m = JsonDocument.Parse(e.WebMessageAsJson).RootElement; } catch { return; }
            var cmd = m.TryGetProperty("cmd", out var c) ? c.GetString() : "";
            switch (cmd)
            {
                case "ready":
                    _ready = true;
                    Post(JsonSerializer.Serialize(new { type = "host", platform = "windows", version = Application.ProductVersion, fullscreen = _fullscreen }));
                    if (_media == null)
                    {
                        _media = new MediaBridge(Post);
                        await _media.StartAsync();
                        // every Vinyla in the Wi-Fi: phone, tablet, TV - they control the PC, the PC controls them
                        _link = new DeviceLink(Post, _media);
                        await _link.StartAsync();
                    }
                    else { _media.Resend(); _link?.SendDevices(); }
                    break;
                case "fullscreen": SetFullscreen(m.TryGetProperty("on", out var on) ? on.GetBoolean() : !_fullscreen); break;
                case "topmost": TopMost = m.TryGetProperty("on", out var t) && t.GetBoolean(); break;
                case "awake": Awake(m.TryGetProperty("on", out var a) && a.GetBoolean()); break;
                case "open": if (m.TryGetProperty("url", out var u)) Program.Open(u.GetString()); break;
                case "saveText": SaveText(m); break;
                case "quit": Close(); break;
                default:
                    if (_link != null && await _link.FromPage(cmd, m)) break;
                    if (_media != null) await _media.Command(m);
                    break;
            }
        }

        private void SaveText(JsonElement m)
        {
            var name = m.TryGetProperty("name", out var n) ? n.GetString() : "Look.vinyla";
            var text = m.TryGetProperty("text", out var t) ? t.GetString() : "";
            using (var d = new SaveFileDialog { FileName = name, Filter = "Vinyla-Look (*.vinyla)|*.vinyla|Alle Dateien (*.*)|*.*" })
            {
                if (d.ShowDialog(this) == DialogResult.OK)
                {
                    try { File.WriteAllText(d.FileName, text, new UTF8Encoding(false)); Post(JsonSerializer.Serialize(new { type = "saved", ok = true })); }
                    catch (Exception ex) { Post(JsonSerializer.Serialize(new { type = "saved", ok = false, message = ex.Message })); }
                }
            }
        }

        private void SetFullscreen(bool on)
        {
            if (on == _fullscreen) return;
            _fullscreen = on;
            if (on)
            {
                _restoreState = WindowState;
                _restoreBounds = WindowState == FormWindowState.Normal ? Bounds : RestoreBounds;
                FormBorderStyle = FormBorderStyle.None;
                WindowState = FormWindowState.Normal;
                Bounds = Screen.FromControl(this).Bounds;
            }
            else
            {
                FormBorderStyle = FormBorderStyle.Sizable;
                Bounds = _restoreBounds;
                WindowState = _restoreState;
            }
            Post(JsonSerializer.Serialize(new { type = "fullscreen", on }));
        }

        // ---- keep the screen on while Vinyla shows something (setting in the app) ----

        [DllImport("kernel32.dll")] private static extern uint SetThreadExecutionState(uint flags);
        [DllImport("dwmapi.dll")] private static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int value, int size);

        private void Awake(bool on)
        {
            const uint Continuous = 0x80000000, Display = 0x00000002, System = 0x00000001;
            try { SetThreadExecutionState(on ? Continuous | Display | System : Continuous); } catch { }
        }

        // ---- window size and place are remembered ----

        private string WindowFile => Path.Combine(Program.DataDir, "fenster.json");

        private void RestoreWindow()
        {
            var wa = Screen.PrimaryScreen.WorkingArea;
            var w = Math.Min(1280, wa.Width - 80); var h = Math.Min(800, wa.Height - 80);
            Bounds = new Rectangle(wa.X + (wa.Width - w) / 2, wa.Y + (wa.Height - h) / 2, w, h);
            try
            {
                if (!File.Exists(WindowFile)) return;
                var o = JsonDocument.Parse(File.ReadAllText(WindowFile)).RootElement;
                var r = new Rectangle(o.GetProperty("x").GetInt32(), o.GetProperty("y").GetInt32(), o.GetProperty("w").GetInt32(), o.GetProperty("h").GetInt32());
                // only if it is still on a screen (monitor may be gone)
                foreach (var s in Screen.AllScreens)
                    if (s.WorkingArea.IntersectsWith(r) && r.Width >= 400 && r.Height >= 300) { Bounds = r; break; }
                if (o.TryGetProperty("max", out var mx) && mx.GetBoolean()) WindowState = FormWindowState.Maximized;
            }
            catch { }
        }

        private void SaveWindow()
        {
            try
            {
                var r = _fullscreen ? _restoreBounds : (WindowState == FormWindowState.Normal ? Bounds : RestoreBounds);
                File.WriteAllText(WindowFile, JsonSerializer.Serialize(new { x = r.X, y = r.Y, w = r.Width, h = r.Height, max = WindowState == FormWindowState.Maximized && !_fullscreen }));
            }
            catch { }
        }
    }
}
