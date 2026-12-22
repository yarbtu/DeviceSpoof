package com.devicespoof.module

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import org.json.JSONObject

class ConfigProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val out = Bundle()
        if (method == "config") {
            val ctx = context ?: return out
            val prefs = SpoofSchema.prefs(ctx)
            val pkg = arg.orEmpty()
            var result: String? = null
            if (pkg.isNotEmpty()) {
                val single = SpoofSchema.parseStringList(prefs.getString(SpoofSchema.ROUTE_SINGLE_KEY, "[]"))
                val general = SpoofSchema.parseStringList(prefs.getString(SpoofSchema.ROUTE_GENERAL_KEY, "[]"))
                if (single.contains(pkg)) {
                    val appBlobsRaw = prefs.getString(SpoofSchema.APP_BLOBS_KEY, "{}") ?: "{}"
                    result = try {
                        JSONObject(appBlobsRaw).optString(pkg, "").ifBlank { null }
                    } catch (_: Throwable) {
                        null
                    }
                } else if (general.contains(pkg)) {
                    result = prefs.getString(SpoofSchema.BLOB_KEY, null)
                }
            }
            out.putString("json", result ?: "{}")
        }
        return out
    }

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?
    ): Int = 0
}