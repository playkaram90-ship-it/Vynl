using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;
using Windows.Media.Control;
using Windows.Storage.Streams;

namespace Vinyla
{
    /// <summary>
    /// Reads "what is playing" from Windows' own media controls (the same box that shows up next to the
    /// volume slider). Spotify, YouTube / YouTube Music in Chrome, Edge, Firefox or Opera, Apple Music,
    /// Deezer, TIDAL, Windows Media Player ... all report there - so nothing needs to be logged in or linked.
    /// Sends JSON to the page: {type:"media", ...} every second and on every change, {type:"art"} for covers.
    /// </summary>
    public sealed class MediaBridge : IDisposable
    {
        private GlobalSystemMediaTransportControlsSessionManager _mgr;
        private readonly Action<string> _send;
        private readonly SemaphoreSlim _lock = new SemaphoreSlim(1, 1);
        private readonly HashSet<GlobalSystemMediaTransportControlsSession> _hooked = new HashSet<GlobalSystemMediaTransportControlsSession>();
        private System.Threading.Timer _timer;
        private bool _artFound;
        private int _artTries;
        private string _pinned;          // source the user picked by hand (null = automatic)
        private string _artKey;          // song whose cover was sent last
        private string _lastSentSession;
        private volatile bool _dirtyProps = true;

        public MediaBridge(Action<string> send) { _send = send; }

        /// <summary>What plays on the PC right now - for the other Vinyla devices in the Wi-Fi.</summary>
        public sealed class Now
        {
            public bool Playing; public string Title, Artist, App, Key, Art; public long Duration, Pos; public long At = Environment.TickCount64;
            public long Position()
            {
                var p = Playing ? Pos + (Environment.TickCount64 - At) : Pos;
                return Duration > 0 ? Math.Max(0, Math.Min(p, Duration)) : Math.Max(0, p);
            }
        }
        public Now Last { get; private set; } = new Now();

        /// <summary>True while the page shows another device's song ("Musik überall"): own songs are not sent then.</summary>
        public volatile bool Muted;
        private void Out(string json) { if (!Muted) _send(json); }

        /// <summary>A command from another device (no page involved).</summary>
        public async Task Run(string cmd, long ms = 0)
        {
            var m = JsonDocument.Parse(JsonSerializer.Serialize(new { cmd, ms })).RootElement;
            await Command(m);
        }

        public async Task StartAsync()
        {
            try
            {
                _mgr = await GlobalSystemMediaTransportControlsSessionManager.RequestAsync();
            }
            catch (Exception e)
            {
                _send(JsonSerializer.Serialize(new { type = "error", message = "Windows-Mediensteuerung nicht verfügbar: " + e.Message }));
                return;
            }
            _mgr.SessionsChanged += (_, __) => { _dirtyProps = true; Kick(); };
            _mgr.CurrentSessionChanged += (_, __) => { _dirtyProps = true; Kick(); };
            _timer = new System.Threading.Timer(_ => Kick(), null, 0, 1000);
        }

        private void Kick() { _ = RefreshAsync(); }

        private void Hook(GlobalSystemMediaTransportControlsSession s)
        {
            if (!_hooked.Add(s)) return;
            s.MediaPropertiesChanged += (_, __) => { _dirtyProps = true; Kick(); };
            s.PlaybackInfoChanged += (_, __) => Kick();
            s.TimelinePropertiesChanged += (_, __) => Kick();
        }

        public static string FriendlyName(string aumid)
        {
            if (string.IsNullOrEmpty(aumid)) return "Unbekannt";
            var a = aumid.ToLowerInvariant();
            if (a.Contains("spotify")) return "Spotify";
            if (a.Contains("msedge") || a.Contains("microsoftedge")) return "Edge";
            if (a.Contains("chrome")) return "Chrome";
            if (a.Contains("firefox") || a.Contains("308046b0af4a39cb")) return "Firefox";
            if (a.Contains("opera")) return "Opera";
            if (a.Contains("brave")) return "Brave";
            if (a.Contains("vivaldi")) return "Vivaldi";
            if (a.Contains("applemusic") || a.Contains("itunes")) return "Apple Music";
            if (a.Contains("deezer")) return "Deezer";
            if (a.Contains("tidal")) return "TIDAL";
            if (a.Contains("amazon")) return "Amazon Music";
            if (a.Contains("zunemusic") || a.Contains("mediaplayer")) return "Media Player";
            if (a.Contains("vlc")) return "VLC";
            var n = aumid;
            var bang = n.LastIndexOf('!');
            if (bang >= 0) n = n.Substring(bang + 1);
            n = Path.GetFileNameWithoutExtension(n);
            return string.IsNullOrWhiteSpace(n) ? aumid : n;
        }

        private static int Priority(string aumid)
        {
            var n = FriendlyName(aumid);
            switch (n)
            {
                case "Spotify": return 0;
                case "Chrome": case "Edge": case "Firefox": case "Opera": case "Brave": case "Vivaldi": return 1;
                default: return 2;
            }
        }

        private GlobalSystemMediaTransportControlsSession Pick(IReadOnlyList<GlobalSystemMediaTransportControlsSession> all)
        {
            if (all.Count == 0) return null;
            if (_pinned != null)
            {
                var p = all.FirstOrDefault(s => s.SourceAppUserModelId == _pinned);
                if (p != null) return p;
            }
            bool Playing(GlobalSystemMediaTransportControlsSession s)
            {
                try { return s.GetPlaybackInfo()?.PlaybackStatus == GlobalSystemMediaTransportControlsSessionPlaybackStatus.Playing; }
                catch { return false; }
            }
            var cur = SafeCurrent();
            if (cur != null && Playing(cur)) return cur;
            // stay with what was shown last while it is still playing (no jumping between two players)
            var last = all.FirstOrDefault(s => s.SourceAppUserModelId == _lastSentSession);
            if (last != null && Playing(last)) return last;
            var playing = all.Where(Playing).OrderBy(s => Priority(s.SourceAppUserModelId)).FirstOrDefault();
            if (playing != null) return playing;
            if (last != null) return last;
            return cur ?? all.OrderBy(s => Priority(s.SourceAppUserModelId)).First();
        }

        private GlobalSystemMediaTransportControlsSession SafeCurrent()
        {
            try { return _mgr.GetCurrentSession(); } catch { return null; }
        }

        private IReadOnlyList<GlobalSystemMediaTransportControlsSession> Sessions()
        {
            try { return _mgr?.GetSessions()?.ToList() ?? new List<GlobalSystemMediaTransportControlsSession>(); }
            catch { return new List<GlobalSystemMediaTransportControlsSession>(); }
        }

        private GlobalSystemMediaTransportControlsSession Current() => _mgr == null ? null : Pick(Sessions());

        private async Task RefreshAsync()
        {
            if (_mgr == null) return;
            if (!await _lock.WaitAsync(0)) return; // one refresh at a time; the next tick catches up
            try
            {
                var all = Sessions();
                foreach (var s in all) Hook(s);
                var s0 = Pick(all);
                var list = new List<object>();
                foreach (var s in all)
                {
                    string t = null; bool pl = false;
                    try { pl = s.GetPlaybackInfo()?.PlaybackStatus == GlobalSystemMediaTransportControlsSessionPlaybackStatus.Playing; } catch { }
                    try { t = (await s.TryGetMediaPropertiesAsync())?.Title; } catch { }
                    list.Add(new { id = s.SourceAppUserModelId, name = FriendlyName(s.SourceAppUserModelId), playing = pl, title = t ?? "" });
                }
                if (s0 == null)
                {
                    Last = new Now();
                    Out(JsonSerializer.Serialize(new { type = "media", sessions = list, pinned = _pinned, track = (object)null }));
                    return;
                }
                GlobalSystemMediaTransportControlsSessionMediaProperties props = null;
                try { props = await s0.TryGetMediaPropertiesAsync(); } catch { }
                var pb = s0.GetPlaybackInfo();
                var tl = s0.GetTimelineProperties();
                bool playing = pb?.PlaybackStatus == GlobalSystemMediaTransportControlsSessionPlaybackStatus.Playing;
                long dur = 0, pos = 0;
                if (tl != null)
                {
                    dur = (long)(tl.EndTime - tl.StartTime).TotalMilliseconds;
                    pos = (long)(tl.Position - tl.StartTime).TotalMilliseconds;
                    // the player tells where it was at LastUpdatedTime; count on from there while it plays
                    var upd = tl.LastUpdatedTime;
                    if (playing && upd.Year > 2000)
                    {
                        var ago = (DateTimeOffset.Now - upd).TotalMilliseconds;
                        if (ago > 0 && ago < 6 * 3600_000) pos += (long)ago;
                    }
                    if (dur > 0) pos = Math.Max(0, Math.Min(pos, dur));
                }
                string title = props?.Title ?? "";
                string artist = props?.Artist ?? "";
                if (string.IsNullOrWhiteSpace(artist)) artist = props?.AlbumArtist ?? "";
                string album = props?.AlbumTitle ?? "";
                string key = s0.SourceAppUserModelId + "|" + title + "|" + artist + "|" + album;
                bool canSeek = false, canNext = false, canPrev = false;
                try
                {
                    var c = pb?.Controls;
                    if (c != null) { canSeek = c.IsPlaybackPositionEnabled; canNext = c.IsNextEnabled; canPrev = c.IsPreviousEnabled; }
                }
                catch { }
                _lastSentSession = s0.SourceAppUserModelId;
                var songKey = (artist + "|" + title).ToLowerInvariant();
                Last = new Now
                {
                    Playing = playing, Title = title, Artist = artist, App = FriendlyName(s0.SourceAppUserModelId), Duration = dur, Pos = pos,
                    Key = songKey, Art = Last.Key == songKey ? Last.Art : null,
                };
                Out(JsonSerializer.Serialize(new
                {
                    type = "media",
                    sessions = list,
                    pinned = _pinned,
                    track = new
                    {
                        source = s0.SourceAppUserModelId,
                        sourceName = FriendlyName(s0.SourceAppUserModelId),
                        title, artist, album,
                        durationMs = dur,
                        positionMs = pos,
                        playing,
                        canSeek = canSeek && dur > 0,
                        canNext, canPrev,
                        artKey = key,
                        hasTimeline = dur > 0,
                    },
                }));
                // read the cover when the song changes; browsers often give the picture a moment after the title, so try again until there is one
                bool newSong = key != _artKey;
                if (newSong) { _artKey = key; _artFound = false; _artTries = 0; }
                if (props != null && (newSong || (!_artFound && (_dirtyProps || _artTries < 8))))
                {
                    _dirtyProps = false;
                    _artTries++;
                    var data = await ReadArt(props);
                    if (data != null || newSong)
                    {
                        _artFound = data != null;
                        Out(JsonSerializer.Serialize(new { type = "art", key, data }));
                        if (data != null) Last.Art = data;
                    }
                }
            }
            catch (Exception e)
            {
                _send(JsonSerializer.Serialize(new { type = "log", message = e.GetType().Name + ": " + e.Message }));
            }
            finally { _lock.Release(); }
        }

        /// <summary>The cover as a square JPEG data URL (black bars of video thumbnails cut away).</summary>
        private static async Task<string> ReadArt(GlobalSystemMediaTransportControlsSessionMediaProperties props)
        {
            if (props?.Thumbnail == null) return null;
            try
            {
                using (var stream = await props.Thumbnail.OpenReadAsync())
                {
                    if (stream == null || stream.Size == 0) return null;
                    var size = (uint)Math.Min(stream.Size, 20_000_000);
                    var buf = new byte[size];
                    using (var reader = new DataReader(stream.GetInputStreamAt(0)))
                    {
                        await reader.LoadAsync(size);
                        reader.ReadBytes(buf);
                    }
                    using (var ms = new MemoryStream(buf))
                    using (var src = new Bitmap(ms))
                    {
                        var r = Trim(src);
                        int side = Math.Min(r.Width, r.Height);
                        var crop = new Rectangle(r.X + (r.Width - side) / 2, r.Y + (r.Height - side) / 2, side, side);
                        int outSide = Math.Min(640, side);
                        using (var dst = new Bitmap(outSide, outSide, PixelFormat.Format24bppRgb))
                        {
                            using (var g = Graphics.FromImage(dst))
                            {
                                g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                                g.PixelOffsetMode = PixelOffsetMode.HighQuality;
                                g.DrawImage(src, new Rectangle(0, 0, outSide, outSide), crop, GraphicsUnit.Pixel);
                            }
                            using (var outMs = new MemoryStream())
                            {
                                var enc = ImageCodecInfo.GetImageEncoders().First(e => e.FormatID == ImageFormat.Jpeg.Guid);
                                var ep = new EncoderParameters(1);
                                ep.Param[0] = new EncoderParameter(System.Drawing.Imaging.Encoder.Quality, 90L);
                                dst.Save(outMs, enc, ep);
                                return "data:image/jpeg;base64," + Convert.ToBase64String(outMs.ToArray());
                            }
                        }
                    }
                }
            }
            catch { return null; }
        }

        /// <summary>Cuts plain black bars at the edges (YouTube thumbnails often have them).</summary>
        private static Rectangle Trim(Bitmap b)
        {
            int w = b.Width, h = b.Height;
            bool Dark(int x0, int y0, int x1, int y1)
            {
                long sum = 0; int n = 0;
                int stepX = Math.Max(1, (x1 - x0) / 24), stepY = Math.Max(1, (y1 - y0) / 24);
                for (int y = y0; y < y1; y += stepY)
                    for (int x = x0; x < x1; x += stepX) { var c = b.GetPixel(x, y); sum += c.R + c.G + c.B; n++; }
                return n > 0 && sum / n < 40;
            }
            int top = 0, bottom = h, left = 0, right = w;
            while (top < h / 3 && Dark(0, top, w, top + 1)) top++;
            while (bottom > h * 2 / 3 && Dark(0, bottom - 1, w, bottom)) bottom--;
            while (left < w / 3 && Dark(left, top, left + 1, bottom)) left++;
            while (right > w * 2 / 3 && Dark(right - 1, top, right, bottom)) right--;
            if (bottom - top < h / 3 || right - left < w / 3) return new Rectangle(0, 0, w, h);
            return new Rectangle(left, top, right - left, bottom - top);
        }

        // ---- commands from the page ----

        public async Task Command(JsonElement m)
        {
            var cmd = m.TryGetProperty("cmd", out var c) ? c.GetString() : null;
            if (cmd == "pick")
            {
                _pinned = m.TryGetProperty("id", out var id) && id.ValueKind == JsonValueKind.String ? id.GetString() : null;
                _artKey = null; _dirtyProps = true;
                Kick();
                return;
            }
            var s = Current();
            if (s == null) return;
            try
            {
                switch (cmd)
                {
                    case "toggle": await s.TryTogglePlayPauseAsync(); break;
                    case "play": await s.TryPlayAsync(); break;
                    case "pause": await s.TryPauseAsync(); break;
                    case "next": await s.TrySkipNextAsync(); break;
                    case "prev": await s.TrySkipPreviousAsync(); break;
                    case "seek":
                        if (m.TryGetProperty("ms", out var ms))
                        {
                            var tl = s.GetTimelineProperties();
                            var target = tl.StartTime + TimeSpan.FromMilliseconds(Math.Max(0, ms.GetDouble()));
                            await s.TryChangePlaybackPositionAsync(target.Ticks);
                        }
                        break;
                }
            }
            catch { }
            await Task.Delay(150);
            Kick();
        }

        /// <summary>Sends everything again (the page was loaded anew).</summary>
        public void Resend() { _artKey = null; _dirtyProps = true; Kick(); }

        public void Dispose() { _timer?.Dispose(); }
    }
}
