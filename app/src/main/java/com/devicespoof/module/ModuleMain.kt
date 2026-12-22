package com.devicespoof.module

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

class ModuleMain : XposedModule() {

    companion object {
        private const val TAG = "DeviceSpoof"
        private val fallbackInstalled = AtomicBoolean(false)
    }

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        log(
            Log.INFO, TAG,
            "module loaded: process=${param.processName}, api=${getApiVersion()}, " +
                "framework=${getFrameworkName()} ${getFrameworkVersion()}"
        )
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        val pkg = param.packageName
        try {

            if (pkg == "android" || pkg == SpoofSchema.MODULE_PKG) return

            val resolved = resolveFromRemote(pkg)
            when (resolved.state) {
                State.NOT_ROUTED -> {
                    log(Log.INFO, TAG, "skip $pkg (not routed)")
                    return
                }
                State.EMPTY_CONFIG -> {
                    log(Log.INFO, TAG, "skip $pkg (single config empty)")
                    return
                }
                State.NO_CONFIG -> {
                    log(Log.WARN, TAG, "config not available for $pkg, trying provider fallback")
                    installProviderFallback(pkg, param.classLoader)
                    return
                }
                State.OK -> {
                    val fields = parseFields(resolved.blob!!)
                    if (fields == null) {
                        log(Log.INFO, TAG, "skip $pkg (no enabled fields)")
                        return
                    }
                    HookEngine(this, fields, param.classLoader).install()
                    log(Log.INFO, TAG, "hooked $pkg (${resolved.source}) with ${fields.size} fields: ${fields.keys}")
                }
            }
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "onPackageReady error for $pkg", t)
        }
    }

    private enum class State { OK, NOT_ROUTED, EMPTY_CONFIG, NO_CONFIG }

    private class Resolved(val state: State, val blob: String? = null, val source: String = "")

    private fun resolveFromRemote(pkg: String): Resolved {
        val sp = try {
            getRemotePreferences(SpoofSchema.PREFS)
        } catch (t: Throwable) {
            log(Log.WARN, TAG, "getRemotePreferences failed for $pkg: $t")
            return Resolved(State.NO_CONFIG)
        }
        return try {
            val single = SpoofSchema.parseStringList(sp.getString(SpoofSchema.ROUTE_SINGLE_KEY, "[]"))
            val general = SpoofSchema.parseStringList(sp.getString(SpoofSchema.ROUTE_GENERAL_KEY, "[]"))
            when {
                single.contains(pkg) -> {
                    val blob = readAppBlob(sp.getString(SpoofSchema.APP_BLOBS_KEY, null), pkg)
                    if (blob.isNullOrBlank()) Resolved(State.EMPTY_CONFIG, null, "single")
                    else Resolved(State.OK, blob, "single")
                }
                general.contains(pkg) -> {
                    val blob = sp.getString(SpoofSchema.BLOB_KEY, null)
                    if (blob.isNullOrBlank()) Resolved(State.NO_CONFIG)
                    else Resolved(State.OK, blob, "general")
                }
                else -> Resolved(State.NOT_ROUTED)
            }
        } catch (t: Throwable) {
            log(Log.WARN, TAG, "resolve config failed for $pkg: $t")
            Resolved(State.NO_CONFIG)
        }
    }

    private fun readAppBlob(appBlobsJson: String?, pkg: String): String? {
        if (appBlobsJson.isNullOrBlank()) return null
        return try {
            val own = JSONObject(appBlobsJson).optString(pkg, "")
            if (own.isNotBlank()) own else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun installProviderFallback(pkg: String, classLoader: ClassLoader) {
        if (!fallbackInstalled.compareAndSet(false, true)) return
        val done = AtomicBoolean(false)
        try {

            val method = ContextWrapper::class.java.getDeclaredMethod(
                "attachBaseContext", Context::class.java
            )
            method.isAccessible = true
            hook(method).intercept(object : XposedInterface.Hooker {
                override fun intercept(chain: XposedInterface.Chain): Any? {
                    val result = chain.proceed()
                    if (done.get()) return result
                    try {
                        val ctx = chain.getArg(0) as? Context ?: return result
                        val blob = readFromProvider(ctx, pkg)
                        val fields = blob?.let { parseFields(it) }
                        if (fields != null) {
                            done.set(true)
                            HookEngine(this@ModuleMain, fields, classLoader).install()
                            log(Log.INFO, TAG, "fallback hooked $pkg with ${fields.size} fields")
                        }
                    } catch (t: Throwable) {
                        log(Log.ERROR, TAG, "fallback error for $pkg", t)
                    }
                    return result
                }
            })
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "install attachBaseContext fallback failed", t)
        }
    }

    private fun readFromProvider(ctx: Context, pkg: String): String? {
        try {
            val uri = Uri.parse("content://${SpoofSchema.AUTHORITY}")
            val bundle = ctx.contentResolver.call(uri, "config", pkg, null) ?: return null
            val blob = bundle.getString("json")
            if (!blob.isNullOrBlank()) return blob
        } catch (t: Throwable) {
            log(Log.WARN, TAG, "provider read failed: $t")
        }
        return null
    }

    private fun parseFields(blob: String): Map<String, String>? {
        val root = JSONObject(blob)
        val fieldsObj = root.optJSONObject("fields") ?: return null
        if (fieldsObj.length() == 0) return null
        val fields = HashMap<String, String>()
        val it = fieldsObj.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = fieldsObj.optString(k, "")
            if (v.isNotEmpty()) fields[k] = v
        }
        return if (fields.isEmpty()) null else fields
    }
}