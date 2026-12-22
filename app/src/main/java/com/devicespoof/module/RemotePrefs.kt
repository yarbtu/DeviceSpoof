package com.devicespoof.module

import android.content.Context
import android.util.Log
import io.github.libxposed.service.XposedService
import java.util.concurrent.CopyOnWriteArrayList

object RemotePrefs {
    private const val TAG = "DeviceSpoof"

    @Volatile
    var service: XposedService? = null

    val serviceListeners = CopyOnWriteArrayList<() -> Unit>()

    fun publish(
        generalBlob: String,
        appBlobsJson: String = "{}",
        routeGeneralJson: String = "[]",
        routeSingleJson: String = "[]"
    ): Boolean {
        val svc = service ?: return false
        return try {
            val sp = svc.getRemotePreferences(SpoofSchema.PREFS) ?: return false
            val ok = sp.edit()
                .putString(SpoofSchema.BLOB_KEY, generalBlob)
                .putString(SpoofSchema.APP_BLOBS_KEY, appBlobsJson)
                .putString(SpoofSchema.ROUTE_GENERAL_KEY, routeGeneralJson)
                .putString(SpoofSchema.ROUTE_SINGLE_KEY, routeSingleJson)
                .commit()
            Log.i(
                TAG,
                "publish remote prefs: ok=$ok, generalBytes=${generalBlob.length}, " +
                    "appBlobs=${appBlobsJson.length}, generalApps=${routeGeneralJson.length}, singleApps=${routeSingleJson.length}"
            )
            ok
        } catch (t: Throwable) {
            Log.w(TAG, "publish remote prefs failed", t)
            false
        }
    }

    fun publishFromLocal(ctx: Context): Boolean {
        return try {
            val sp = ctx.getSharedPreferences(SpoofSchema.PREFS, Context.MODE_PRIVATE)

            val blob = sp.getString(SpoofSchema.BLOB_KEY, null) ?: "{}"
            val appBlobs = sp.getString(SpoofSchema.APP_BLOBS_KEY, "{}") ?: "{}"
            val routeG = sp.getString(SpoofSchema.ROUTE_GENERAL_KEY, "[]") ?: "[]"
            val routeS = sp.getString(SpoofSchema.ROUTE_SINGLE_KEY, "[]") ?: "[]"
            publish(blob, appBlobs, routeG, routeS)
        } catch (t: Throwable) {
            Log.w(TAG, "publishFromLocal failed", t)
            false
        }
    }

    fun scopePackages(): List<String>? {
        val svc = service ?: return null
        return try {
            svc.scope?.toList()
        } catch (t: Throwable) {
            Log.w(TAG, "getScope failed", t)
            null
        }
    }
}