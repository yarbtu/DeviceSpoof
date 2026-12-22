package com.devicespoof.module

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class FieldDef(
    val key: String,
    val label: String,
    val group: String,
    val hint: String = ""
)

object SpoofSchema {
    const val MODULE_PKG = "io.github.yarbtu.devicespoof"
    const val PREFS = "devicespoof"
    const val AUTHORITY = "io.github.yarbtu.devicespoof.config"
    const val BLOB_KEY = "json_blob"

    const val TARGETS_KEY = "targets"

    const val APP_BLOBS_KEY = "app_blobs"

    const val ROUTE_GENERAL_KEY = "route_general"
    const val ROUTE_SINGLE_KEY = "route_single"

    const val CAT_MODEL = "设备型号"
    const val CAT_ID = "设备标识"
    const val CAT_NET = "网络信息"
    const val CAT_CARRIER = "运营商"
    const val CAT_GPS = "GPS定位"

    val groups = listOf(CAT_MODEL, CAT_ID, CAT_NET, CAT_CARRIER, CAT_GPS)

    val fields: List<FieldDef> = listOf(

        FieldDef("brand", "品牌 BRAND", CAT_MODEL, "Xiaomi"),
        FieldDef("manufacturer", "制造商 MANUFACTURER", CAT_MODEL, "Xiaomi"),
        FieldDef("model", "型号 MODEL", CAT_MODEL, "23127PN0CC"),
        FieldDef("device", "设备代号 DEVICE", CAT_MODEL, "houji"),
        FieldDef("product", "产品名 PRODUCT", CAT_MODEL, "houji"),
        FieldDef("board", "主板 BOARD", CAT_MODEL, "kalama"),
        FieldDef("hardware", "硬件 HARDWARE", CAT_MODEL, "qcom"),
        FieldDef("display", "显示版本 DISPLAY", CAT_MODEL, "UKQ1.230804.001"),
        FieldDef("build_id", "构建编号 ID", CAT_MODEL, "UKQ1.230804.001"),
        FieldDef("bootloader", "引导程序 BOOTLOADER", CAT_MODEL, "unknown"),
        FieldDef("fingerprint", "系统指纹 FINGERPRINT", CAT_MODEL, "品牌/产品/设备:版本/ID/增量:类型/标签"),
        FieldDef("serial", "序列号 SERIAL", CAT_MODEL, "随机字母数字"),

        FieldDef("android_id", "Android ID", CAT_ID, "16 位十六进制"),
        FieldDef("imei", "IMEI（卡槽 1）", CAT_ID, "15 位数字"),
        FieldDef("imei2", "IMEI（卡槽 2）", CAT_ID, "15 位数字"),
        FieldDef("meid", "MEID", CAT_ID, "14 位十六进制"),

        FieldDef("wifi_mac", "Wi-Fi MAC", CAT_NET, "02:xx:xx:xx:xx:xx"),
        FieldDef("wifi_bssid", "Wi-Fi BSSID（路由器）", CAT_NET, "02:xx:xx:xx:xx:xx"),
        FieldDef("wifi_ssid", "Wi-Fi 名称 SSID", CAT_NET, "不含引号"),
        FieldDef("bt_mac", "蓝牙 MAC", CAT_NET, "02:xx:xx:xx:xx:xx"),

        FieldDef("sim_operator", "运营商代码 SIM Operator", CAT_CARRIER, "46000（MCC+MNC）"),
        FieldDef("sim_operator_name", "运营商名称", CAT_CARRIER, "China Mobile"),
        FieldDef("sim_country", "国家代码", CAT_CARRIER, "cn（小写两位）"),
        FieldDef("subscriber_id", "IMSI（用户 ID）", CAT_CARRIER, "15 位数字"),
        FieldDef("sim_serial", "ICCID（SIM 序列号）", CAT_CARRIER, "20 位数字"),
        FieldDef("phone_number", "本机号码", CAT_CARRIER, "138xxxxxxxx"),

        FieldDef("gps_lat", "GPS 纬度 Latitude", CAT_GPS, "39.9042（-90 ~ 90）"),
        FieldDef("gps_lon", "GPS 经度 Longitude", CAT_GPS, "116.4074（-180 ~ 180）"),
        FieldDef("timezone", "时区", CAT_GPS, "Asia/Shanghai"),
        FieldDef("locale", "语言地区", CAT_GPS, "zh-CN")
    )

    fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun catLabel(category: String): String = when (category) {
        CAT_MODEL -> Loc.s(category, "Device Model")
        CAT_ID -> Loc.s(category, "Device ID")
        CAT_NET -> Loc.s(category, "Network")
        CAT_CARRIER -> Loc.s(category, "Carrier")
        CAT_GPS -> Loc.s(category, "GPS")
        else -> category
    }

    fun fieldsOf(category: String): List<FieldDef> = fields.filter { it.group == category }

    fun makeBlob(fields: Map<String, String>): String {
        val f = JSONObject()
        for ((k, v) in fields) {
            if (v.isNotEmpty()) f.put(k, v)
        }
        val root = JSONObject()
        root.put("fields", f)
        return root.toString()
    }

    fun parseFields(blob: String?): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        if (blob.isNullOrBlank()) return out
        try {
            val f = JSONObject(blob).optJSONObject("fields") ?: return out
            val it = f.keys()
            while (it.hasNext()) {
                val k = it.next()
                val v = f.optString(k, "")
                if (v.isNotEmpty()) out[k] = v
            }
        } catch (_: Throwable) {
        }
        return out
    }

    fun parseStringList(json: String?): LinkedHashSet<String> {
        val out = LinkedHashSet<String>()
        if (json.isNullOrBlank()) return out
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val s = arr.optString(i, "")
                if (s.isNotBlank()) out.add(s)
            }
        } catch (_: Throwable) {
        }
        return out
    }

    fun toJsonArray(list: Collection<String>): String {
        val arr = JSONArray()
        for (s in list) arr.put(s)
        return arr.toString()
    }
}