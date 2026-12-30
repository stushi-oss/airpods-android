package app.airpodsandroid.probe

import android.app.Application
import app.airpodsandroid.probe.system.ProbeSession

class ProbeApplication : Application() {
    lateinit var probeSession: ProbeSession
        private set

    override fun onCreate() {
        super.onCreate()
        probeSession = ProbeSession(this)
    }
}
