using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Threading;
using System.Threading.Tasks;
using Windows.Devices.Enumeration;
using Windows.Networking.ServiceDiscovery.Dnssd;
using Windows.Networking.Sockets;

namespace Vinyla
{
    /// <summary>
    /// "Geräte verbinden" on the PC: the same little door in the home network as the Android app
    /// (DNS-SD "_vinyla._tcp", one line of JSON in, one line out). Phones, tablets and TVs see the PC as
    /// "Vinyla – &lt;PC name&gt;" and can pause / skip / seek what Spotify or YouTube plays here, and send their style.
    /// The PC finds them too, and can do the same to them - and show their song as its own ("Musik überall").
    /// </summary>
    public sealed class DeviceLink : IDisposable
    {
        private const string Type = "_vinyla._tcp";
        private readonly Action<string> _post;
        private readonly MediaBridge _media;
        private StreamSocketListener _listener;
        private DnssdServiceInstance _service;
        private DeviceWatcher _watcher;
        private readonly object _gate = new object();
        private readonly Dictionary<string, Dev> _devs = new Dictionary<string, Dev>(); // by watcher id
        private System.Threading.Timer _poll;
        private string _chosen;           // service name of the device the PC talks to
        private bool _follow;             // "Musik überall": show the chosen device's song here
        private bool _open;               // the devices window is open (ask for news more often)
        private JsonObject _state;        // the chosen device's last answer
        private string _stateArt;         // its cover (data URL)
        private string _sentArtKey;

        private sealed class Dev { public string Name, Host, Kind, Id; public int Port; }

        public string Id { get; }
        public string Name { get; } = Environment.MachineName;
        public bool Following => _follow && _state != null;

        public DeviceLink(Action<string> post, MediaBridge media)
        {
            _post = post; _media = media;
            Id = LoadId();
            var saved = LoadPrefs();
            _chosen = saved.chosen; _follow = saved.follow;
            _media.Muted = _follow;
        }

        // ---------------------------------------------------------------- start: the door + looking for the others

        public async Task StartAsync()
        {
            try
            {
                _listener = new StreamSocketListener();
                _listener.ConnectionReceived += (s, e) => _ = ServeAsync(e.Socket);
                await _listener.BindServiceNameAsync("");
                var port = ushort.Parse(_listener.Information.LocalPort);
                _service = new DnssdServiceInstance($"Vinyla – {Name}.{Type}.local", null, port);
                _service.TextAttributes["kind"] = "pc";
                _service.TextAttributes["id"] = Id;
                _service.TextAttributes["v"] = "2";
                await _service.RegisterStreamSocketListenerAsync(_listener);
            }
            catch (Exception e) { Log("Geräte: Anmelden im WLAN ging nicht – " + e.Message); }
            try
            {
                var aqs = "System.Devices.AepService.ProtocolId:={4526e8c1-8aac-4153-9b16-55e86ada0e54} AND " +
                          $"System.Devices.Dnssd.Domain:=\"local\" AND System.Devices.Dnssd.ServiceName:=\"{Type}\"";
                var props = new[] { "System.Devices.Dnssd.HostName", "System.Devices.Dnssd.InstanceName", "System.Devices.IpAddress",
                                    "System.Devices.Dnssd.PortNumber", "System.Devices.Dnssd.TextAttributes" };
                _watcher = DeviceInformation.CreateWatcher(aqs, props, DeviceInformationKind.AssociationEndpointService);
                _watcher.Added += (s, d) => Found(d.Id, d.Properties);
                _watcher.Updated += (s, d) => Found(d.Id, d.Properties);
                _watcher.Removed += (s, d) => { lock (_gate) _devs.Remove(d.Id); SendDevices(); };
                _watcher.EnumerationCompleted += (s, o) => SendDevices();
                _watcher.Stopped += (s, o) => { };
                _watcher.Start();
            }
            catch (Exception e) { Log("Geräte: Suche im WLAN ging nicht – " + e.Message); }
            _poll = new System.Threading.Timer(_ => { if (_open || _follow) _ = PollAsync(); }, null, 1500, 1500);
        }

        private void Found(string wid, IReadOnlyDictionary<string, object> p)
        {
            lock (_gate)
            {
                _devs.TryGetValue(wid, out var d);
                d = d ?? new Dev();
                if (p.TryGetValue("System.Devices.Dnssd.InstanceName", out var n) && n is string name) d.Name = name;
                if (p.TryGetValue("System.Devices.IpAddress", out var ip) && ip is string[] ips && ips.Length > 0)
                    d.Host = ips.FirstOrDefault(a => a.Contains('.')) ?? ips[0];
                if (p.TryGetValue("System.Devices.Dnssd.PortNumber", out var po) && po != null) d.Port = Convert.ToInt32(po);
                if (p.TryGetValue("System.Devices.Dnssd.TextAttributes", out var ta) && ta is string[] attrs)
                    foreach (var a in attrs)
                    {
                        var i = a.IndexOf('=');
                        if (i <= 0) continue;
                        var k = a.Substring(0, i); var v = a.Substring(i + 1);
                        if (k == "kind") d.Kind = v; else if (k == "id") d.Id = v;
                    }
                if (d.Id == Id || string.IsNullOrEmpty(d.Name)) { _devs.Remove(wid); return; }
                d.Kind = d.Kind ?? "tv"; // older Vinyla: only TVs opened a door
                _devs[wid] = d;
                if (_chosen == null && d.Kind == "tv") _chosen = d.Name;
            }
            SendDevices();
        }

        private List<Dev> Devices()
        {
            lock (_gate) return _devs.Values.Where(d => d.Host != null && d.Port > 0)
                .GroupBy(d => d.Name).Select(g => g.First())
                .OrderBy(d => Array.IndexOf(new[] { "phone", "tablet", "tv", "pc" }, d.Kind)).ThenBy(d => d.Name).ToList();
        }

        private Dev Target()
        {
            var all = Devices();
            return all.FirstOrDefault(d => d.Name == _chosen) ?? all.FirstOrDefault(d => d.Kind == "tv");
        }

        private static string Label(string n) => n == null ? "" : n.Replace("Vinyla – ", "").Replace("Vinyla - ", "");

        /// <summary>The list for the page.</summary>
        public void SendDevices()
        {
            var t = Target();
            _post(JsonSerializer.Serialize(new
            {
                type = "link.devices",
                me = new { name = Name, kind = "pc" },
                chosen = t?.Name,
                follow = _follow,
                list = Devices().Select(d => new { name = d.Name, label = Label(d.Name), kind = d.Kind, id = d.Id }),
            }));
        }

        // ---------------------------------------------------------------- the other devices talk to the PC

        private async Task ServeAsync(StreamSocket s)
        {
            try
            {
                using (s)
                using (var r = new StreamReader(s.InputStream.AsStreamForRead(), Encoding.UTF8))
                using (var w = s.OutputStream.AsStreamForWrite())
                {
                    var line = await r.ReadLineAsync();
                    if (string.IsNullOrEmpty(line)) return;
                    var answer = await HandleAsync(JsonNode.Parse(line) as JsonObject ?? new JsonObject());
                    var bytes = Encoding.UTF8.GetBytes(answer.ToJsonString() + "\n");
                    await w.WriteAsync(bytes, 0, bytes.Length);
                    await w.FlushAsync();
                }
            }
            catch { }
        }

        private static string Str(JsonObject m, string k) => m.TryGetPropertyValue(k, out var v) && v is JsonValue jv && jv.TryGetValue<string>(out var s) ? s : null;
        private static bool Bool(JsonObject m, string k) => m.TryGetPropertyValue(k, out var v) && v is JsonValue jv && jv.TryGetValue<bool>(out var b) && b;
        private static long Num(JsonObject m, string k)
        {
            if (!m.TryGetPropertyValue(k, out var v) || !(v is JsonValue jv)) return 0;
            if (jv.TryGetValue<long>(out var l)) return l;
            if (jv.TryGetValue<double>(out var d)) return (long)d;
            return 0;
        }

        /// <summary>What the PC does with a message - the same language as the Android app.</summary>
        public async Task<JsonObject> HandleAsync(JsonObject m)
        {
            var from = Str(m, "from");
            switch (Str(m, "type"))
            {
                case "look":
                    // the page turns the look code into its settings (same code as "Looks" in the studio)
                    _post(JsonSerializer.Serialize(new { type = "link.look", code = Str(m, "code"), toast = Bool(m, "toast"), from }));
                    break;
                case "cmd":
                    var st = _media.Last;
                    switch (Str(m, "c"))
                    {
                        case "playPause": await _media.Run("toggle"); break;
                        case "play": await _media.Run("play"); break;
                        case "pause": await _media.Run("pause"); break;
                        case "next": await _media.Run("next"); break;
                        case "previous": await _media.Run("prev"); break;
                        case "seek": await _media.Run("seek", Math.Max(0, st.Position() + Num(m, "by"))); break;
                        case "seekTo": await _media.Run("seek", Math.Max(0, Num(m, "ms"))); break;
                        case "lyrics": _post(JsonSerializer.Serialize(new { type = "link.cmd", c = "lyrics" })); break;
                    }
                    break;
                case "hello":
                    if (Bool(m, "glow") && from != null) _post(JsonSerializer.Serialize(new { type = "link.greet", name = from, kind = Str(m, "kind") }));
                    break;
            }
            return Answer(m);
        }

        private JsonObject Answer(JsonObject m)
        {
            var st = _media.Last;
            var a = new JsonObject
            {
                ["ok"] = true, ["playing"] = st.Playing, ["title"] = st.Title, ["artist"] = st.Artist, ["app"] = st.App,
                ["pos"] = st.Position(), ["dur"] = st.Duration, ["artKey"] = st.Key, ["kind"] = "pc", ["name"] = Name, ["id"] = Id,
            };
            if (Bool(m, "art") && st.Key != null && st.Key != Str(m, "artKey") && st.Art != null)
            {
                var i = st.Art.IndexOf(',');
                a["art"] = i > 0 ? st.Art.Substring(i + 1) : st.Art;
            }
            return a;
        }

        // ---------------------------------------------------------------- the PC talks to the others

        /// <summary>Sends one message to the chosen device. Null if it could not be reached.</summary>
        public async Task<JsonObject> SendAsync(JsonObject m)
        {
            var t = Target();
            if (t == null) return null;
            m["from"] = Name; m["kind"] = "pc"; m["fromId"] = Id;
            if (Bool(m, "art") && _state != null && _stateArt != null) m["artKey"] = Str(_state, "artKey");
            try
            {
                using (var c = new TcpClient())
                {
                    var connect = c.ConnectAsync(t.Host, t.Port);
                    if (await Task.WhenAny(connect, Task.Delay(4000)) != connect || !c.Connected) return null;
                    c.ReceiveTimeout = 8000;
                    var ns = c.GetStream();
                    var bytes = Encoding.UTF8.GetBytes(m.ToJsonString() + "\n");
                    await ns.WriteAsync(bytes, 0, bytes.Length);
                    using (var r = new StreamReader(ns, Encoding.UTF8))
                    {
                        var read = r.ReadLineAsync();
                        if (await Task.WhenAny(read, Task.Delay(8000)) != read) return null;
                        var a = JsonNode.Parse(read.Result ?? "{}") as JsonObject;
                        if (a != null) Take(a);
                        return a;
                    }
                }
            }
            catch { return null; }
        }

        private void Take(JsonObject a)
        {
            var key = Str(a, "artKey");
            var art = Str(a, "art");
            if (art != null) _stateArt = "data:image/jpeg;base64," + art;
            else if (_state == null || Str(_state, "artKey") != key) _stateArt = null;
            a.Remove("art");
            _state = a;
            _post(JsonSerializer.Serialize(new { type = "link.state", state = a, art = _stateArt, at = Environment.TickCount64 }));
            if (_follow) PushFollowed();
        }

        private async Task PollAsync()
        {
            if (Target() == null) return;
            await SendAsync(new JsonObject { ["type"] = "hello", ["art"] = true });
        }

        /// <summary>"Musik überall": the chosen device's song goes to the page as if it played here.</summary>
        private void PushFollowed()
        {
            var s = _state;
            if (s == null || string.IsNullOrEmpty(Str(s, "title"))) return;
            var key = "device|" + Str(s, "artKey");
            var dur = Num(s, "dur");
            _post(JsonSerializer.Serialize(new
            {
                type = "media", sessions = new object[0], pinned = (string)null,
                track = new
                {
                    source = "device", sourceName = Label(Str(s, "name") ?? Target()?.Name) + (Str(s, "app") is string ap ? " · " + ap : ""),
                    title = Str(s, "title"), artist = Str(s, "artist") ?? "", album = "",
                    durationMs = dur, positionMs = Num(s, "pos"), playing = Bool(s, "playing"),
                    canSeek = dur > 0, canNext = true, canPrev = true, artKey = key, hasTimeline = dur > 0,
                },
            }));
            if (key != _sentArtKey && _stateArt != null) { _sentArtKey = key; _post(JsonSerializer.Serialize(new { type = "art", key, data = _stateArt })); }
        }

        /// <summary>Messages from the page: "link.*", and - while following - the play buttons.</summary>
        public async Task<bool> FromPage(string cmd, JsonElement m)
        {
            switch (cmd)
            {
                case "link.open": _open = true; SendDevices(); _ = PollAsync(); return true;
                case "link.close": _open = false; return true;
                case "link.choose":
                    _chosen = m.TryGetProperty("name", out var n) ? n.GetString() : null;
                    _state = null; _stateArt = null; SavePrefs(); SendDevices();
                    await SendAsync(new JsonObject { ["type"] = "hello", ["glow"] = true, ["art"] = true });
                    return true;
                case "link.follow":
                    _follow = m.TryGetProperty("on", out var on) && on.GetBoolean();
                    _media.Muted = _follow; _sentArtKey = null; SavePrefs(); SendDevices();
                    if (!_follow) _media.Resend(); else { await PollAsync(); }
                    return true;
                case "link.send":
                    if (!m.TryGetProperty("msg", out var msg)) return true;
                    var o = JsonNode.Parse(msg.GetRawText()) as JsonObject ?? new JsonObject();
                    o["art"] = true;
                    var a = await SendAsync(o);
                    _post(JsonSerializer.Serialize(new { type = "link.sent", ok = a != null, what = Str(o, "type") }));
                    return true;
            }
            // play buttons while following: they go to the other device
            if (!_follow) return false;
            switch (cmd)
            {
                case "toggle": await Cmd("playPause"); return true;
                case "play": await Cmd("play"); return true;
                case "pause": await Cmd("pause"); return true;
                case "next": await Cmd("next"); return true;
                case "prev": await Cmd("previous"); return true;
                case "seek":
                    var ms = m.TryGetProperty("ms", out var x) ? (long)x.GetDouble() : 0;
                    await SendAsync(new JsonObject { ["type"] = "cmd", ["c"] = "seekTo", ["ms"] = ms, ["art"] = true });
                    return true;
                case "pick": return false;
            }
            return false;
        }

        private Task Cmd(string c) => SendAsync(new JsonObject { ["type"] = "cmd", ["c"] = c, ["art"] = true });

        // ---------------------------------------------------------------- remembered: id, chosen device, follow

        private static string IdFile => Path.Combine(Program.DataDir, "geraet.json");

        private static string LoadId()
        {
            try { if (File.Exists(IdFile)) { var o = JsonDocument.Parse(File.ReadAllText(IdFile)).RootElement; if (o.TryGetProperty("id", out var i)) return i.GetString(); } } catch { }
            var id = Guid.NewGuid().ToString("N").Substring(0, 12);
            try { File.WriteAllText(IdFile, JsonSerializer.Serialize(new { id })); } catch { }
            return id;
        }

        private static (string chosen, bool follow) LoadPrefs()
        {
            try
            {
                var o = JsonDocument.Parse(File.ReadAllText(IdFile)).RootElement;
                return (o.TryGetProperty("chosen", out var c) ? c.GetString() : null, o.TryGetProperty("follow", out var f) && f.GetBoolean());
            }
            catch { return (null, false); }
        }

        private void SavePrefs()
        {
            try { File.WriteAllText(IdFile, JsonSerializer.Serialize(new { id = Id, chosen = _chosen, follow = _follow })); } catch { }
        }

        private void Log(string s) => _post(JsonSerializer.Serialize(new { type = "log", message = s }));

        public void Dispose()
        {
            try { _poll?.Dispose(); } catch { }
            try { if (_watcher != null && _watcher.Status == DeviceWatcherStatus.Started) _watcher.Stop(); } catch { }
            try { _listener?.Dispose(); } catch { }
        }
    }
}
