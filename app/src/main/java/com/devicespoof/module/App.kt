package com.devicespoof.module

import android.app.Application
import android.util.Log
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        SpoofStore.migrate(this)
        try {
            XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
                override fun onServiceBind(service: XposedService) {
                    RemotePrefs.service = service
                    val ok = RemotePrefs.publishFromLocal(this@App)
                    Log.i("DeviceSpoof", "XposedService bound, publish cached config=$ok")
                    RemotePrefs.serviceListeners.forEach { runCatching { it() } }
                }

                override fun onServiceDied(service: XposedService) {
                    if (RemotePrefs.service === service) RemotePrefs.service = null
                    Log.i("DeviceSpoof", "XposedService died")
                    RemotePrefs.serviceListeners.forEach { runCatching { it() } }
                }
            })
        } catch (t: Throwable) {
            Log.w("DeviceSpoof", "register XposedService listener failed", t)
        }
    }
}