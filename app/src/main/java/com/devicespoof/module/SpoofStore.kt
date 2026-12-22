package com.devicespoof.module

import android.content.Context
import org.json.JSONObject

object SpoofStore {

    enum class Route { GENERAL, SINGLE }

    fun prefs(ctx: Context) = SpoofSchema.prefs(ctx)

    private val REMOVED_FIELDS = setOf("board", "hardware", "display", "bootloader", "serial")

    private fun cleanupRemovedFields(ctx: Context) {
        val sp = prefs(ctx)
        val edit = sp.edit()
        var changed = false
        val general = SpoofSchema.parseFields(sp.getString(SpoofSchema.BLOB_KEY, null))
        if (general.keys.removeAll(REMOVED_FIELDS)) {
            edit.putString(SpoofSchema.BLOB_KEY, SpoofSchema.makeBlob(general))
            changed = true
        }
        val map = appBlobs(ctx)
        var mapChanged = false
        for (pkg in map.keys.toList()) {
            val fields = SpoofSchema.parseFields(map[pkg])
            if (fields.keys.removeAll(REMOVED_FIELDS)) {
                mapChanged = true
                if (fields.isEmpty()) map.remove(pkg) else map[pkg] = SpoofSchema.makeBlob(fields)
            }
        }
        if (mapChanged) {
            edit.putString(SpoofSchema.APP_BLOBS_KEY, mapToJson(map))
            changed = true
        }
        if (changed) {
            edit.commit()
            publish(ctx)
        }
    }

    fun migrate(ctx: Context) {
        val sp = prefs(ctx)
        cleanupRemovedFields(ctx)
        if (sp.contains(SpoofSchema.ROUTE_GENERAL_KEY) || sp.contains(SpoofSchema.ROUTE_SINGLE_KEY)) return
        val targets = sp.getStringSet(SpoofSchema.TARGETS_KEY, emptySet()) ?: emptySet()
        val appBlobs = appBlobs(ctx)
        val single = LinkedHashSet<String>()
        val general = LinkedHashSet<String>()
        for (pkg in appBlobs.keys) single.add(pkg)
        for (pkg in targets) if (!single.contains(pkg)) general.add(pkg)
        sp.edit()
            .putString(SpoofSchema.ROUTE_GENERAL_KEY, SpoofSchema.toJsonArray(general))
            .putString(SpoofSchema.ROUTE_SINGLE_KEY, SpoofSchema.toJsonArray(single))
            .commit()
        publish(ctx)
    }

    fun generalSet(ctx: Context): LinkedHashSet<String> =
        SpoofSchema.parseStringList(prefs(ctx).getString(SpoofSchema.ROUTE_GENERAL_KEY, "[]"))

    fun singleSet(ctx: Context): LinkedHashSet<String> =
        SpoofSchema.parseStringList(prefs(ctx).getString(SpoofSchema.ROUTE_SINGLE_KEY, "[]"))

    fun appBlobs(ctx: Context): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        try {
            val obj = JSONObject(prefs(ctx).getString(SpoofSchema.APP_BLOBS_KEY, "{}") ?: "{}")
            val it = obj.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = obj.optString(k, "")
                if (v.isNotBlank() && SpoofSchema.parseFields(v).isNotEmpty()) out[k] = v
            }
        } catch (_: Throwable) {
        }
        return out
    }

    fun generalFields(ctx: Context): LinkedHashMap<String, String> =
        SpoofSchema.parseFields(prefs(ctx).getString(SpoofSchema.BLOB_KEY, null))

    fun singleFields(ctx: Context, pkg: String): LinkedHashMap<String, String> =
        SpoofSchema.parseFields(appBlobs(ctx)[pkg])

    fun isSingleConfigured(ctx: Context, pkg: String): Boolean = singleFields(ctx, pkg).isNotEmpty()

    private fun mapToJson(map: Map<String, String>): String {
        val obj = JSONObject()
        for ((k, v) in map) obj.put(k, v)
        return obj.toString()
    }

    private fun writeRouting(ctx: Context, general: Collection<String>, single: Collection<String>) {
        prefs(ctx).edit()
            .putString(SpoofSchema.ROUTE_GENERAL_KEY, SpoofSchema.toJsonArray(general))
            .putString(SpoofSchema.ROUTE_SINGLE_KEY, SpoofSchema.toJsonArray(single))
            .commit()
    }

    fun saveGeneralCategory(ctx: Context, category: String, fields: Map<String, String>) {
        val all = generalFields(ctx)
        for (def in SpoofSchema.fieldsOf(category)) all.remove(def.key)
        for ((k, v) in fields) if (v.isNotEmpty()) all[k] = v else all.remove(k)
        val blob = SpoofSchema.makeBlob(all)
        prefs(ctx).edit().putString(SpoofSchema.BLOB_KEY, blob).commit()
        publish(ctx)
    }

    fun saveSingleCategory(ctx: Context, pkg: String, category: String, fields: Map<String, String>) {
        val map = appBlobs(ctx)
        val all = SpoofSchema.parseFields(map[pkg])
        for (def in SpoofSchema.fieldsOf(category)) all.remove(def.key)
        for ((k, v) in fields) if (v.isNotEmpty()) all[k] = v else all.remove(k)
        if (all.isEmpty()) map.remove(pkg) else map[pkg] = SpoofSchema.makeBlob(all)
        prefs(ctx).edit().putString(SpoofSchema.APP_BLOBS_KEY, mapToJson(map)).commit()
        publish(ctx)
    }

    fun routeTo(ctx: Context, pkg: String, route: Route) {
        val general = generalSet(ctx)
        val single = singleSet(ctx)
        general.remove(pkg)
        single.remove(pkg)
        if (route == Route.GENERAL) general.add(pkg) else single.add(pkg)
        writeRouting(ctx, general, single)
        publish(ctx)
    }

    fun unroute(ctx: Context, pkg: String) {
        val general = generalSet(ctx)
        val single = singleSet(ctx)
        general.remove(pkg)
        single.remove(pkg)
        writeRouting(ctx, general, single)
        val map = appBlobs(ctx)
        if (map.remove(pkg) != null) {
            prefs(ctx).edit().putString(SpoofSchema.APP_BLOBS_KEY, mapToJson(map)).commit()
        }
        publish(ctx)
    }

    fun publish(ctx: Context): Boolean {
        val sp = prefs(ctx)
        val blob = sp.getString(SpoofSchema.BLOB_KEY, "{}") ?: "{}"
        val appBlobs = sp.getString(SpoofSchema.APP_BLOBS_KEY, "{}") ?: "{}"
        val routeG = sp.getString(SpoofSchema.ROUTE_GENERAL_KEY, "[]") ?: "[]"
        val routeS = sp.getString(SpoofSchema.ROUTE_SINGLE_KEY, "[]") ?: "[]"
        return RemotePrefs.publish(blob, appBlobs, routeG, routeS)
    }
}