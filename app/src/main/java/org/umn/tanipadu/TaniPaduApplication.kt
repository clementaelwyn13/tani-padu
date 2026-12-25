package org.umn.tanipadu

import android.app.Application
import org.umn.tanipadu.data.AppGraph

class TaniPaduApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.initialize(this)
    }
}
