package dev.rik.island

import android.app.Application
import dev.rik.island.settings.IslandSettings

class IslandApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        IslandSettings.init(this)
    }
}
