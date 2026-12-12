package app.vynl

import android.app.Application
import app.vynl.data.DesignStore
import app.vynl.data.Prefs
import app.vynl.data.StatsStore
import app.vynl.music.MediaHub

class VynlApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        DesignStore.init(this)
        StatsStore.init(this)
        app.vynl.data.CoverCache.init(this)
        app.vynl.data.PhotoBg.init(this)
        app.vynl.data.VideoBg.init(this)
        app.vynl.data.VinylAssets.init(this)
        app.vynl.data.Looks.reload(this)
        app.vynl.lyrics.LyricsRepo.init(this)
        app.vynl.ui.TvOverlay.initLog(this)
        if (app.vynl.ui.Tv.isTv(this)) app.vynl.ui.TvOverlay.note("Vinyla gestartet")
        MediaHub.init(this)
        app.vynl.data.CloudSync.init(this)
        app.vynl.data.TvLink.init(this)
        app.vynl.music.TvKeepAlive.start(this)
    }
}
