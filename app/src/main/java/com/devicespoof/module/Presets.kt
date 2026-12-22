package com.devicespoof.module

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class ModelPreset(
    val name: String,
    val brand: String,
    val manufacturer: String,
    val model: String,
    val device: String,
    val product: String,
    val buildId: String,
    val fingerprint: String,

    val release: String = ""
) {
    fun toMap(): Map<String, String> = mapOf(
        "brand" to brand,
        "manufacturer" to manufacturer,
        "model" to model,
        "device" to device,
        "product" to product,
        "build_id" to buildId,
        "fingerprint" to fingerprint
    )
}

data class CountryProfile(
    val iso: String,
    val label: String,
    val mcc: String,
    val simOperator: String,
    val operatorName: String,
    val timezone: String,
    val locale: String,
    val phonePrefixes: List<String>,
    val phoneLength: Int,

    val capital: String = "",

    val lat: Double = 0.0,

    val lon: Double = 0.0
)

data class Place(
    val name: String,
    val en: String,
    val country: String,
    val lat: Double,
    val lon: Double
)

object Presets {

    data class ModelGroup(val id: String, val name: String, val en: String, val models: List<ModelPreset>)

    @Volatile
    private var cachedGroups: List<ModelGroup>? = null

    @Volatile
    private var cachedPlaces: List<Place>? = null

    fun places(ctx: Context): List<Place> {
        cachedPlaces?.let { return it }
        synchronized(this) {
            cachedPlaces?.let { return it }
            val out = ArrayList<Place>()
            try {
                val text = ctx.applicationContext.assets.open("places.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                val arr = JSONObject(text).optJSONArray("places") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    out.add(Place(o.optString("n"), o.optString("e"), o.optString("c"), o.optDouble("lat", Double.NaN), o.optDouble("lon", Double.NaN)))
                }
            } catch (e: Exception) {
                android.util.Log.w("DeviceSpoof", "Failed to load places: " + e)
            }
            cachedPlaces = out
            return out
        }
    }

    fun groups(ctx: Context): List<ModelGroup> {
        cachedGroups?.let { return it }
        synchronized(this) {
            cachedGroups?.let { return it }
            val list = loadGroups(ctx.applicationContext)
            cachedGroups = list
            return list
        }
    }

    fun allModels(ctx: Context): List<ModelPreset> = groups(ctx).flatMap { it.models }

    private fun loadGroups(ctx: Context): List<ModelGroup> {
        val out = ArrayList<ModelGroup>()
        try {
            val text = ctx.assets.open("models.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(text)
            val arr = root.optJSONArray("brands") ?: return out
            for (i in 0 until arr.length()) {
                val b = arr.optJSONObject(i) ?: continue
                val marr = b.optJSONArray("models") ?: continue
                val models = ArrayList<ModelPreset>()
                for (j in 0 until marr.length()) {
                    val m = marr.optJSONObject(j) ?: continue
                    models.add(
                        ModelPreset(
                            name = m.optString("name"),
                            brand = m.optString("brand"),
                            manufacturer = m.optString("manufacturer"),
                            model = m.optString("model"),
                            device = m.optString("device"),
                            product = m.optString("product"),
                            buildId = m.optString("buildId"),
                            fingerprint = m.optString("fingerprint"),
                            release = m.optString("release")
                        )
                    )
                }
                if (models.isNotEmpty()) {
                    out.add(ModelGroup(b.optString("id"), b.optString("name"), b.optString("en"), models))
                }
            }
        } catch (e: Exception) {
            android.util.Log.w("DeviceSpoof", "Failed to load models: " + e)
        }
        return out
    }

    val countries: List<CountryProfile> = listOf(

        CountryProfile("cn", "中国", "460", "46000", "China Mobile", "Asia/Shanghai", "zh-CN", listOf("138", "139", "150", "158", "186"), 11, "北京", 39.9057, 116.3913),
        CountryProfile("hk", "中国香港", "454", "45400", "CSL", "Asia/Hong_Kong", "zh-HK", listOf("5123"), 8, "香港", 22.2766, 114.1693),
        CountryProfile("mo", "中国澳门", "455", "45501", "CTM", "Asia/Macau", "zh-MO", listOf("6612"), 8, "澳门", 22.1758, 113.5514),
        CountryProfile("tw", "中国台湾", "466", "46692", "Chunghwa Telecom", "Asia/Taipei", "zh-TW", listOf("91234"), 9, "台北", 25.033, 121.5654),
        CountryProfile("sg", "新加坡", "525", "52501", "SingTel", "Asia/Singapore", "en-SG", listOf("8123"), 8, "新加坡", 1.2899, 103.8519),
        CountryProfile("jp", "日本", "440", "44010", "NTT DOCOMO", "Asia/Tokyo", "ja-JP", listOf("901234"), 10, "东京", 35.6769, 139.7639),
        CountryProfile("kr", "韩国", "450", "45005", "SK Telecom", "Asia/Seoul", "ko-KR", listOf("102000"), 10, "首尔", 37.5667, 126.9783),
        CountryProfile("my", "马来西亚", "502", "50212", "Maxis", "Asia/Kuala_Lumpur", "ms-MY", listOf("12345"), 9, "吉隆坡", 3.1517, 101.6942),
        CountryProfile("th", "泰国", "520", "52001", "AIS", "Asia/Bangkok", "th-TH", listOf("81234"), 9, "曼谷", 13.7525, 100.4935),
        CountryProfile("vn", "越南", "452", "45201", "Mobifone", "Asia/Ho_Chi_Minh", "vi-VN", listOf("91234"), 9, "河内", 21.0283, 105.854),
        CountryProfile("ph", "菲律宾", "515", "51502", "Globe", "Asia/Manila", "en-PH", listOf("905123"), 10, "马尼拉", 14.5904, 120.9804),
        CountryProfile("id", "印度尼西亚", "510", "51001", "Telkomsel", "Asia/Jakarta", "id-ID", listOf("81234"), 9, "雅加达", -6.1754, 106.8272),
        CountryProfile("in", "印度", "404", "40445", "Airtel", "Asia/Kolkata", "en-IN", listOf("812345"), 10, "新德里", 28.6139, 77.209),
        CountryProfile("pk", "巴基斯坦", "410", "41001", "Jazz", "Asia/Karachi", "en-PK", listOf("301234"), 10, "伊斯兰堡", 33.6938, 73.0652),
        CountryProfile("bd", "孟加拉国", "470", "47001", "Grameenphone", "Asia/Dhaka", "bn-BD", listOf("181234"), 10, "达卡", 23.7644, 90.389),
        CountryProfile("lk", "斯里兰卡", "413", "41301", "Dialog", "Asia/Colombo", "si-LK", listOf("71234"), 9, "科伦坡", 6.9389, 79.8542),

        CountryProfile("np", "尼泊尔", "429", "42901", "Nepal Telecom", "Asia/Kathmandu", "ne-NP", listOf("984123"), 10, "加德满都", 27.7083, 85.3206),
        CountryProfile("mm", "缅甸", "414", "41401", "MPT", "Asia/Yangon", "my-MM", listOf("9212"), 8, "内比都", 19.7753, 96.1033),
        CountryProfile("kh", "柬埔寨", "456", "45601", "Cellcard", "Asia/Phnom_Penh", "km-KH", listOf("9123"), 8, "金边", 11.5683, 104.9224),
        CountryProfile("la", "老挝", "457", "45701", "Lao Telecom", "Asia/Vientiane", "lo-LA", listOf("202312"), 10, "万象", 17.9641, 102.6134),
        CountryProfile("mn", "蒙古", "428", "42800", "Mobicom", "Asia/Ulaanbaatar", "mn-MN", listOf("8812"), 8, "乌兰巴托", 47.9185, 106.9177),
        CountryProfile("kz", "哈萨克斯坦", "401", "40101", "Beeline", "Asia/Almaty", "kk-KZ", listOf("771000"), 10, "阿斯塔纳", 51.1283, 71.4305),
        CountryProfile("uz", "乌兹别克斯坦", "434", "43404", "Beeline", "Asia/Tashkent", "uz-UZ", listOf("91234"), 9, "塔什干", 41.3123, 69.2787),
        CountryProfile("af", "阿富汗", "412", "41201", "Roshan", "Asia/Kabul", "fa-AF", listOf("70123"), 9, "喀布尔", 34.527, 69.1851),
        CountryProfile("ge", "格鲁吉亚", "282", "28201", "Magti", "Asia/Tbilisi", "ka-GE", listOf("55512"), 9, "第比利斯", 41.6935, 44.8014),
        CountryProfile("am", "亚美尼亚", "283", "28301", "VivaCell", "Asia/Yerevan", "hy-AM", listOf("7712"), 8, "埃里温", 40.1777, 44.5126),
        CountryProfile("az", "阿塞拜疆", "400", "40001", "Azercell", "Asia/Baku", "az-AZ", listOf("40123"), 9, "巴库", 40.3756, 49.8328),
        CountryProfile("ae", "阿联酋", "424", "42402", "Etisalat", "Asia/Dubai", "ar-AE", listOf("50123"), 9, "阿布扎比", 24.4538, 54.3774),
        CountryProfile("sa", "沙特阿拉伯", "420", "42001", "STC", "Asia/Riyadh", "ar-SA", listOf("51234"), 9, "利雅得", 24.6389, 46.716),
        CountryProfile("qa", "卡塔尔", "427", "42701", "Ooredoo", "Asia/Qatar", "ar-QA", listOf("3312"), 8, "多哈", 25.2856, 51.5264),
        CountryProfile("kw", "科威特", "419", "41902", "Zain", "Asia/Kuwait", "ar-KW", listOf("5001"), 8, "科威特城", 29.3797, 47.9734),
        CountryProfile("bh", "巴林", "426", "42601", "Batelco", "Asia/Bahrain", "ar-BH", listOf("3600"), 8, "麦纳麦", 26.2235, 50.5822),

        CountryProfile("om", "阿曼", "422", "42202", "Omantel", "Asia/Muscat", "ar-OM", listOf("9212"), 8, "马斯喀特", 23.6124, 58.5938),
        CountryProfile("jo", "约旦", "416", "41601", "Zain", "Asia/Amman", "ar-JO", listOf("79012"), 9, "安曼", 31.9516, 35.924),
        CountryProfile("lb", "黎巴嫩", "415", "41501", "Alfa", "Asia/Beirut", "ar-LB", listOf("7112"), 8, "贝鲁特", 33.8959, 35.4784),
        CountryProfile("il", "以色列", "425", "42501", "Partner", "Asia/Jerusalem", "he-IL", listOf("50234"), 9, "耶路撒冷", 31.7788, 35.2258),
        CountryProfile("tr", "土耳其", "286", "28601", "Turkcell", "Europe/Istanbul", "tr-TR", listOf("501234"), 10, "安卡拉", 39.9208, 32.854),
        CountryProfile("ir", "伊朗", "432", "43211", "MCI", "Asia/Tehran", "fa-IR", listOf("912345"), 10, "德黑兰", 35.6893, 51.3896),
        CountryProfile("iq", "伊拉克", "418", "41801", "Zain Iraq", "Asia/Baghdad", "ar-IQ", listOf("791234"), 10, "巴格达", 33.3062, 44.3872),
        CountryProfile("cy", "塞浦路斯", "280", "28001", "Cyta", "Asia/Nicosia", "el-CY", listOf("9612"), 8, "尼科西亚", 35.1747, 33.3639),
        CountryProfile("eg", "埃及", "602", "60201", "Vodafone Egypt", "Africa/Cairo", "ar-EG", listOf("100123"), 10, "开罗", 30.0444, 31.2357),
        CountryProfile("ma", "摩洛哥", "604", "60401", "IAM", "Africa/Casablanca", "ar-MA", listOf("65012"), 9, "拉巴特", 34.0218, -6.8409),
        CountryProfile("dz", "阿尔及利亚", "603", "60301", "Mobilis", "Africa/Algiers", "ar-DZ", listOf("55123"), 9, "阿尔及尔", 36.7729, 3.0588),
        CountryProfile("tn", "突尼斯", "605", "60502", "Ooredoo", "Africa/Tunis", "ar-TN", listOf("2012"), 8, "突尼斯", 36.8002, 10.1858),
        CountryProfile("ng", "尼日利亚", "621", "62130", "MTN", "Africa/Lagos", "en-NG", listOf("802123"), 10, "阿布贾", 9.0643, 7.4893),
        CountryProfile("ke", "肯尼亚", "639", "63902", "Safaricom", "Africa/Nairobi", "en-KE", listOf("71212"), 9, "内罗毕", -1.289, 36.8173),
        CountryProfile("za", "南非", "655", "65501", "Vodacom", "Africa/Johannesburg", "en-ZA", listOf("71123"), 9, "比勒陀利亚", -25.7459, 28.1879),
        CountryProfile("gh", "加纳", "620", "62001", "MTN", "Africa/Accra", "en-GH", listOf("23123"), 9, "阿克拉", 5.5571, -0.2012),

        CountryProfile("tz", "坦桑尼亚", "640", "64002", "Vodacom", "Africa/Dar_es_Salaam", "en-TZ", listOf("62123"), 9, "多多马", -6.1791, 35.7468),
        CountryProfile("ug", "乌干达", "641", "64101", "MTN", "Africa/Kampala", "en-UG", listOf("71234"), 9, "坎帕拉", 0.3177, 32.5814),
        CountryProfile("et", "埃塞俄比亚", "636", "63601", "Ethio Telecom", "Africa/Addis_Ababa", "am-ET", listOf("91123"), 9, "亚的斯亚贝巴", 9.0358, 38.7524),
        CountryProfile("sn", "塞内加尔", "608", "60801", "Orange SN", "Africa/Dakar", "fr-SN", listOf("70123"), 9, "达喀尔", 14.6934, -17.4479),
        CountryProfile("us", "美国", "310", "310260", "T-Mobile", "America/New_York", "en-US", listOf("201555"), 10, "华盛顿", 38.8951, -77.0364),
        CountryProfile("ca", "加拿大", "302", "302220", "Telus", "America/Toronto", "en-CA", listOf("506234"), 10, "渥太华", 45.4209, -75.6901),
        CountryProfile("mx", "墨西哥", "334", "334020", "Telcel", "America/Mexico_City", "es-MX", listOf("222123"), 10, "墨西哥城", 19.4326, -99.1332),
        CountryProfile("br", "巴西", "724", "72402", "TIM", "America/Sao_Paulo", "pt-BR", listOf("1196123"), 11, "巴西利亚", -15.794, -47.8828),
        CountryProfile("ar", "阿根廷", "722", "722310", "Claro", "America/Argentina/Buenos_Aires", "es-AR", listOf("9112345"), 11, "布宜诺斯艾利斯", -34.6096, -58.3888),
        CountryProfile("cl", "智利", "730", "73001", "Entel", "America/Santiago", "es-CL", listOf("22123"), 9, "圣地亚哥", -33.4377, -70.6511),
        CountryProfile("co", "哥伦比亚", "732", "732101", "Claro", "America/Bogota", "es-CO", listOf("321123"), 10, "波哥大", 4.6534, -74.0836),
        CountryProfile("pe", "秘鲁", "716", "71606", "Movistar", "America/Lima", "es-PE", listOf("91234"), 9, "利马", -12.046, -77.0306),
        CountryProfile("ve", "委内瑞拉", "734", "73404", "Movistar", "America/Caracas", "es-VE", listOf("412123"), 10, "加拉加斯", 10.5061, -66.9146),
        CountryProfile("ec", "厄瓜多尔", "740", "74000", "Movistar", "America/Guayaquil", "es-EC", listOf("99123"), 9, "基多", -0.2202, -78.5123),
        CountryProfile("uy", "乌拉圭", "748", "74801", "Antel", "America/Montevideo", "es-UY", listOf("9423"), 8, "蒙得维的亚", -34.9059, -56.1913),
        CountryProfile("py", "巴拉圭", "744", "74401", "Tigo", "America/Asuncion", "es-PY", listOf("96145"), 9, "亚松森", -25.28, -57.6344),

        CountryProfile("bo", "玻利维亚", "736", "73601", "Viva", "America/La_Paz", "es-BO", listOf("7123"), 8, "苏克雷", -19.0477, -65.2594),
        CountryProfile("gb", "英国", "234", "23415", "Vodafone UK", "Europe/London", "en-GB", listOf("740012"), 10, "伦敦", 51.5074, -0.1278),
        CountryProfile("ie", "爱尔兰", "272", "27201", "Vodafone IE", "Europe/Dublin", "en-IE", listOf("85012"), 9, "都柏林", 53.3494, -6.2606),
        CountryProfile("fr", "法国", "208", "20801", "Orange F", "Europe/Paris", "fr-FR", listOf("61234"), 9, "巴黎", 48.8535, 2.3484),
        CountryProfile("de", "德国", "262", "26201", "Telekom", "Europe/Berlin", "de-DE", listOf("1512345"), 11, "柏林", 52.5174, 13.3951),
        CountryProfile("it", "意大利", "222", "22210", "TIM", "Europe/Rome", "it-IT", listOf("312345"), 10, "罗马", 41.8933, 12.4829),
        CountryProfile("es", "西班牙", "214", "21407", "Movistar", "Europe/Madrid", "es-ES", listOf("61234"), 9, "马德里", 40.4168, -3.7035),
        CountryProfile("pt", "葡萄牙", "268", "26801", "MEO", "Europe/Lisbon", "pt-PT", listOf("91234"), 9, "里斯本", 38.7078, -9.1366),
        CountryProfile("nl", "荷兰", "204", "20408", "KPN", "Europe/Amsterdam", "nl-NL", listOf("61234"), 9, "阿姆斯特丹", 52.3731, 4.8925),
        CountryProfile("be", "比利时", "206", "20601", "Proximus", "Europe/Brussels", "fr-BE", listOf("45000"), 9, "布鲁塞尔", 50.8467, 4.3525),
        CountryProfile("ch", "瑞士", "228", "22801", "Swisscom", "Europe/Zurich", "de-CH", listOf("78123"), 9, "伯尔尼", 46.9485, 7.4522),
        CountryProfile("at", "奥地利", "232", "23201", "A1", "Europe/Vienna", "de-AT", listOf("66412"), 9, "维也纳", 48.2084, 16.3725),
        CountryProfile("se", "瑞典", "240", "24001", "Telia", "Europe/Stockholm", "sv-SE", listOf("70123"), 9, "斯德哥尔摩", 59.3251, 18.0711),
        CountryProfile("no", "挪威", "242", "24201", "Telenor", "Europe/Oslo", "nb-NO", listOf("4061"), 8, "奥斯陆", 59.9133, 10.739),
        CountryProfile("dk", "丹麦", "238", "23801", "TDC", "Europe/Copenhagen", "da-DK", listOf("3441"), 8, "哥本哈根", 55.6867, 12.5701),
        CountryProfile("fi", "芬兰", "244", "24491", "Telia", "Europe/Helsinki", "fi-FI", listOf("41234"), 9, "赫尔辛基", 60.1666, 24.9435),

        CountryProfile("pl", "波兰", "260", "26001", "Plus", "Europe/Warsaw", "pl-PL", listOf("51234"), 9, "华沙", 52.232, 21.0067),
        CountryProfile("cz", "捷克", "230", "23001", "T-Mobile CZ", "Europe/Prague", "cs-CZ", listOf("60112"), 9, "布拉格", 50.0875, 14.4213),
        CountryProfile("sk", "斯洛伐克", "231", "23101", "Orange SK", "Europe/Bratislava", "sk-SK", listOf("91212"), 9, "布拉迪斯拉发", 48.1435, 17.1083),
        CountryProfile("hu", "匈牙利", "216", "21601", "Telekom HU", "Europe/Budapest", "hu-HU", listOf("20123"), 9, "布达佩斯", 47.4979, 19.0402),
        CountryProfile("ro", "罗马尼亚", "226", "22601", "Orange RO", "Europe/Bucharest", "ro-RO", listOf("71203"), 9, "布加勒斯特", 44.4361, 26.1027),
        CountryProfile("bg", "保加利亚", "284", "28401", "A1 BG", "Europe/Sofia", "bg-BG", listOf("4301"), 8, "索非亚", 42.6977, 23.3217),
        CountryProfile("gr", "希腊", "202", "20201", "Cosmote", "Europe/Athens", "el-GR", listOf("691234"), 10, "雅典", 37.9756, 23.7348),
        CountryProfile("hr", "克罗地亚", "219", "21901", "T-Mobile HR", "Europe/Zagreb", "hr-HR", listOf("92123"), 9, "萨格勒布", 45.8426, 15.9622),
        CountryProfile("rs", "塞尔维亚", "220", "22001", "MTS", "Europe/Belgrade", "sr-RS", listOf("60123"), 9, "贝尔格莱德", 44.8178, 20.4569),
        CountryProfile("ua", "乌克兰", "255", "25501", "Kyivstar", "Europe/Kiev", "uk-UA", listOf("50123"), 9, "基辅", 50.45, 30.5241),
        CountryProfile("ru", "俄罗斯", "250", "25001", "MTS", "Europe/Moscow", "ru-RU", listOf("912345"), 10, "莫斯科", 55.7505, 37.6175),
        CountryProfile("by", "白俄罗斯", "257", "25701", "A1", "Europe/Minsk", "be-BY", listOf("29491"), 9, "明斯克", 53.9025, 27.5618),
        CountryProfile("lt", "立陶宛", "246", "24601", "Telia", "Europe/Vilnius", "lt-LT", listOf("6123"), 8, "维尔纽斯", 54.687, 25.2829),
        CountryProfile("lv", "拉脱维亚", "247", "24701", "LMT", "Europe/Riga", "lv-LV", listOf("2123"), 8, "里加", 56.9494, 24.1052),
        CountryProfile("ee", "爱沙尼亚", "248", "24801", "Telia EE", "Europe/Tallinn", "et-EE", listOf("5123"), 8, "塔林", 59.4372, 24.7573),
        CountryProfile("si", "斯洛文尼亚", "293", "29340", "A1 SI", "Europe/Ljubljana", "sl-SI", listOf("3123"), 8, "卢布尔雅那", 46.05, 14.5069),

        CountryProfile("is", "冰岛", "274", "27401", "Siminn", "Atlantic/Reykjavik", "is-IS", listOf("611"), 7, "雷克雅未克", 64.146, -21.9422),
        CountryProfile("lu", "卢森堡", "270", "27001", "POST", "Europe/Luxembourg", "fr-LU", listOf("62812"), 9, "卢森堡", 49.6113, 6.1298),
        CountryProfile("mt", "马耳他", "278", "27801", "Vodafone MT", "Europe/Malta", "mt-MT", listOf("9696"), 8, "瓦莱塔", 35.899, 14.5137),
        CountryProfile("ad", "安道尔", "213", "21303", "Andorra Telecom", "Europe/Andorra", "ca-AD", listOf("31"), 6, "安道尔城", 42.5063, 1.5218),
        CountryProfile("al", "阿尔巴尼亚", "276", "27601", "One AL", "Europe/Tirane", "sq-AL", listOf("67212"), 9, "地拉那", 41.3275, 19.8187),
        CountryProfile("ba", "波黑", "218", "21805", "BH Mobile", "Europe/Sarajevo", "bs-BA", listOf("6112"), 8, "萨拉热窝", 43.8563, 18.4131),
        CountryProfile("mk", "北马其顿", "294", "29402", "Makedonski Telekom", "Europe/Skopje", "mk-MK", listOf("7234"), 8, "斯科普里", 41.9973, 21.428),
        CountryProfile("me", "黑山", "297", "29701", "One", "Europe/Podgorica", "sr-ME", listOf("6012"), 8, "波德戈里察", 42.4304, 19.2594),
        CountryProfile("md", "摩尔多瓦", "259", "25901", "Orange MD", "Europe/Chisinau", "ro-MD", listOf("6211"), 8, "基希讷乌", 47.0105, 28.8638),
        CountryProfile("mc", "摩纳哥", "212", "21210", "Office des Telephones", "Europe/Monaco", "fr-MC", listOf("61234"), 9, "摩纳哥", 43.7384, 7.4246),
        CountryProfile("li", "列支敦士登", "295", "29505", "Telecom LI", "Europe/Vaduz", "de-LI", listOf("66023"), 9, "瓦杜兹", 47.141, 9.5209),
        CountryProfile("sm", "圣马力诺", "292", "29201", "PRIMA", "Europe/San_Marino", "it-SM", listOf("6666"), 8, "圣马力诺", 43.9424, 12.4578),
        CountryProfile("gi", "直布罗陀", "266", "26601", "Gibtelecom", "Europe/Gibraltar", "en-GI", listOf("5712"), 8, "直布罗陀", 36.1408, -5.3536),
        CountryProfile("fo", "法罗群岛", "288", "28801", "Faroese Telecom", "Atlantic/Faroe", "fo-FO", listOf("21"), 6, "托尔斯港", 62.0079, -6.79),
        CountryProfile("im", "马恩岛", "234", "23436", "Sure Mobile", "Europe/Isle_of_Man", "en-IM", listOf("792412"), 10, "道格拉斯", 54.15, -4.48),
        CountryProfile("gg", "根西岛", "234", "23403", "Airtel-Vodafone", "Europe/Guernsey", "en-GG", listOf("778112"), 10, "圣彼得港", 49.4554, -2.5368),

        CountryProfile("je", "泽西岛", "234", "23403", "Airtel-Vodafone", "Europe/Jersey", "en-JE", listOf("779771"), 10, "圣赫利尔", 49.1858, -2.11),
        CountryProfile("xk", "科索沃", "221", "22101", "Vala", "Europe/Belgrade", "sq-XK", listOf("4320"), 8, "普里什蒂纳", 42.6629, 21.1655),
        CountryProfile("bn", "文莱", "528", "52801", "DST", "Asia/Brunei", "ms-BN", listOf("712"), 7, "斯里巴加湾", 4.9031, 114.9398),
        CountryProfile("bt", "不丹", "402", "40202", "B-Mobile", "Asia/Thimphu", "dz-BT", listOf("1712"), 8, "廷布", 27.4728, 89.639),
        CountryProfile("mv", "马尔代夫", "472", "47202", "Ooredoo MV", "Indian/Maldives", "dv-MV", listOf("771"), 7, "马累", 4.1755, 73.5093),
        CountryProfile("tl", "东帝汶", "514", "51401", "Telkomcel", "Asia/Dili", "pt-TL", listOf("7721"), 8, "帝力", -8.5569, 125.5603),
        CountryProfile("sy", "叙利亚", "417", "41701", "Syriatel", "Asia/Damascus", "ar-SY", listOf("94456"), 9, "大马士革", 33.5138, 36.2765),
        CountryProfile("ye", "也门", "421", "42101", "Yemen Mobile", "Asia/Aden", "ar-YE", listOf("71234"), 9, "萨那", 15.3694, 44.191),
        CountryProfile("ps", "巴勒斯坦", "425", "42505", "Jawwal", "Asia/Hebron", "ar-PS", listOf("59912"), 9, "拉姆安拉", 31.9038, 35.2034),
        CountryProfile("kg", "吉尔吉斯斯坦", "437", "43705", "MegaCom", "Asia/Bishkek", "ky-KG", listOf("70012"), 9, "比什凯克", 42.8746, 74.5698),
        CountryProfile("tj", "塔吉克斯坦", "436", "43604", "Tcell", "Asia/Dushanbe", "tg-TJ", listOf("91712"), 9, "杜尚别", 38.5598, 68.787),
        CountryProfile("tm", "土库曼斯坦", "438", "43801", "TM Cell", "Asia/Ashgabat", "tk-TM", listOf("6612"), 8, "阿什哈巴德", 37.9601, 58.3261),
        CountryProfile("kp", "朝鲜", "467", "46705", "Koryolink", "Asia/Pyongyang", "ko-KP", listOf("192123"), 10, "平壤", 39.0392, 125.7625),
        CountryProfile("ly", "利比亚", "606", "60600", "Libyana", "Africa/Tripoli", "ar-LY", listOf("91234"), 9, "的黎波里", 32.8872, 13.1913),
        CountryProfile("sd", "苏丹", "634", "63402", "Zain SD", "Africa/Khartoum", "ar-SD", listOf("91123"), 9, "喀土穆", 15.5007, 32.5599),
        CountryProfile("ss", "南苏丹", "659", "65902", "MTN SS", "Africa/Juba", "en-SS", listOf("97712"), 9, "朱巴", 4.8594, 31.5713),

        CountryProfile("cd", "刚果（金）", "630", "63001", "Vodacom Congo", "Africa/Kinshasa", "fr-CD", listOf("99123"), 9, "金沙萨", -4.4419, 15.2663),
        CountryProfile("cg", "刚果（布）", "629", "62901", "Airtel Congo", "Africa/Brazzaville", "fr-CG", listOf("06123"), 9, "布拉柴维尔", -4.2634, 15.2429),
        CountryProfile("cm", "喀麦隆", "624", "62401", "MTN Cameroon", "Africa/Douala", "fr-CM", listOf("67123"), 9, "雅温得", 3.848, 11.5021),
        CountryProfile("ci", "科特迪瓦", "612", "61203", "Orange CI", "Africa/Abidjan", "fr-CI", listOf("012345"), 10, "雅穆苏克罗", 6.8276, -5.2893),
        CountryProfile("ne", "尼日尔", "614", "61401", "Airtel NE", "Africa/Niamey", "fr-NE", listOf("9312"), 8, "尼亚美", 13.5116, 2.1254),
        CountryProfile("ml", "马里", "610", "61001", "Orange ML", "Africa/Bamako", "fr-ML", listOf("6501"), 8, "巴马科", 12.6392, -8.0029),
        CountryProfile("bf", "布基纳法索", "613", "61302", "Orange BF", "Africa/Ouagadougou", "fr-BF", listOf("7012"), 8, "瓦加杜古", 12.3714, -1.5197),
        CountryProfile("tg", "多哥", "615", "61501", "Togocom", "Africa/Lome", "fr-TG", listOf("9011"), 8, "洛美", 6.1725, 1.2314),
        CountryProfile("bj", "贝宁", "616", "61601", "MTN Benin", "Africa/Porto-Novo", "fr-BJ", listOf("019512"), 10, "波多诺伏", 6.4969, 2.6289),
        CountryProfile("gm", "冈比亚", "607", "60701", "Africell GM", "Africa/Banjul", "en-GM", listOf("301"), 7, "班珠尔", 13.4549, -16.579),
        CountryProfile("gn", "几内亚", "611", "61101", "Orange GN", "Africa/Conakry", "fr-GN", listOf("60112"), 9, "科纳克里", 9.6412, -13.5784),
        CountryProfile("gw", "几内亚比绍", "632", "63201", "MTN GW", "Africa/Bissau", "pt-GW", listOf("95501"), 9, "比绍", 11.8636, -15.5977),
        CountryProfile("lr", "利比里亚", "618", "61801", "Lonestar", "Africa/Monrovia", "en-LR", listOf("77012"), 9, "蒙罗维亚", 6.3156, -10.8074),
        CountryProfile("sl", "塞拉利昂", "619", "61901", "Orange SL", "Africa/Freetown", "en-SL", listOf("2512"), 8, "弗里敦", 8.4844, -13.2344),
        CountryProfile("cv", "佛得角", "625", "62501", "Unitel T+", "Atlantic/Cape_Verde", "pt-CV", listOf("991"), 7, "普拉亚", 14.9315, -23.5125),
        CountryProfile("mr", "毛里塔尼亚", "609", "60901", "Mauritel", "Africa/Nouakchott", "ar-MR", listOf("2212"), 8, "努瓦克肖特", 18.0735, -15.9582),

        CountryProfile("td", "乍得", "622", "62201", "Airtel TD", "Africa/Ndjamena", "fr-TD", listOf("6301"), 8, "恩贾梅纳", 12.1348, 15.0557),
        CountryProfile("cf", "中非", "623", "62301", "Orange CAR", "Africa/Bangui", "fr-CF", listOf("7001"), 8, "班吉", 4.3947, 18.5582),
        CountryProfile("ga", "加蓬", "628", "62801", "Airtel GA", "Africa/Libreville", "fr-GA", listOf("0603"), 8, "利伯维尔", 0.4162, 9.4673),
        CountryProfile("gq", "赤道几内亚", "627", "62701", "Orange GQ", "Africa/Malabo", "es-GQ", listOf("22212"), 9, "马拉博", 3.7504, 8.7371),
        CountryProfile("st", "圣多美和普林西比", "626", "62601", "CSTmovel", "Africa/Sao_Tome", "pt-ST", listOf("981"), 7, "圣多美", 0.3365, 6.7273),
        CountryProfile("ao", "安哥拉", "631", "63102", "Unitel", "Africa/Luanda", "pt-AO", listOf("92312"), 9, "罗安达", -8.839, 13.2894),
        CountryProfile("zm", "赞比亚", "645", "64501", "MTN Zambia", "Africa/Lusaka", "en-ZM", listOf("95512"), 9, "卢萨卡", -15.3875, 28.3228),
        CountryProfile("zw", "津巴布韦", "648", "64804", "Econet", "Africa/Harare", "en-ZW", listOf("71234"), 9, "哈拉雷", -17.8252, 31.0335),
        CountryProfile("mw", "马拉维", "650", "65001", "TNM", "Africa/Blantyre", "en-MW", listOf("99123"), 9, "利隆圭", -13.9626, 33.7741),
        CountryProfile("mz", "莫桑比克", "643", "64301", "Vodacom MZ", "Africa/Maputo", "pt-MZ", listOf("82123"), 9, "马普托", -25.9692, 32.5732),
        CountryProfile("bw", "博茨瓦纳", "652", "65201", "Mascom", "Africa/Gaborone", "en-BW", listOf("7112"), 8, "哈博罗内", -24.6282, 25.9231),
        CountryProfile("na", "纳米比亚", "649", "64901", "MTC", "Africa/Windhoek", "en-NA", listOf("81123"), 9, "温得和克", -22.5609, 17.0658),
        CountryProfile("ls", "莱索托", "651", "65101", "Vodacom LS", "Africa/Maseru", "en-LS", listOf("5012"), 8, "马塞卢", -29.3151, 27.4869),
        CountryProfile("sz", "埃斯瓦蒂尼", "653", "65301", "MTN Eswatini", "Africa/Mbabane", "en-SZ", listOf("7612"), 8, "姆巴巴内", -26.3054, 31.1367),
        CountryProfile("mg", "马达加斯加", "646", "64601", "Telma", "Indian/Antananarivo", "mg-MG", listOf("32123"), 9, "塔那那利佛", -18.8792, 47.5079),
        CountryProfile("mu", "毛里求斯", "617", "61701", "Orange MU", "Indian/Mauritius", "en-MU", listOf("5251"), 8, "路易港", -20.1609, 57.5012),

        CountryProfile("sc", "塞舌尔", "633", "63301", "Airtel SC", "Indian/Mahe", "en-SC", listOf("251"), 7, "维多利亚", -4.6191, 55.4513),
        CountryProfile("km", "科摩罗", "654", "65401", "Comores Telecom", "Indian/Comoro", "fr-KM", listOf("321"), 7, "莫罗尼", -11.7172, 43.2473),
        CountryProfile("dj", "吉布提", "638", "63801", "Djibouti Telecom", "Africa/Djibouti", "fr-DJ", listOf("7783"), 8, "吉布提", 11.5721, 43.1456),
        CountryProfile("er", "厄立特里亚", "657", "65701", "Eritel", "Africa/Asmara", "ti-ER", listOf("712"), 7, "阿斯马拉", 15.3229, 38.9251),
        CountryProfile("so", "索马里", "637", "63701", "Hormuud", "Africa/Mogadishu", "so-SO", listOf("7112"), 8, "摩加迪沙", 2.0469, 45.3182),
        CountryProfile("rw", "卢旺达", "635", "63501", "MTN Rwanda", "Africa/Kigali", "rw-RW", listOf("72012"), 9, "基加利", -1.9441, 30.0619),
        CountryProfile("bi", "布隆迪", "642", "64201", "Lumitel", "Africa/Bujumbura", "fr-BI", listOf("7956"), 8, "基特加", -3.4271, 29.9246),
        CountryProfile("gt", "危地马拉", "704", "70401", "Tigo GT", "America/Guatemala", "es-GT", listOf("5123"), 8, "危地马拉城", 14.6349, -90.5069),
        CountryProfile("bz", "伯利兹", "702", "70201", "Digi", "America/Belize", "en-BZ", listOf("622"), 7, "贝尔莫潘", 17.251, -88.759),
        CountryProfile("hn", "洪都拉斯", "708", "70801", "Tigo HN", "America/Tegucigalpa", "es-HN", listOf("9123"), 8, "特古西加尔巴", 14.0723, -87.1921),
        CountryProfile("sv", "萨尔瓦多", "706", "70601", "Tigo SV", "America/El_Salvador", "es-SV", listOf("7012"), 8, "圣萨尔瓦多", 13.6929, -89.2182),
        CountryProfile("ni", "尼加拉瓜", "710", "71001", "Claro NI", "America/Managua", "es-NI", listOf("8123"), 8, "马那瓜", 12.115, -86.2362),
        CountryProfile("cr", "哥斯达黎加", "712", "71201", "Kölbi", "America/Costa_Rica", "es-CR", listOf("8312"), 8, "圣何塞", 9.9281, -84.0907),
        CountryProfile("pa", "巴拿马", "714", "71401", "Cable & Wireless", "America/Panama", "es-PA", listOf("6123"), 8, "巴拿马城", 8.9824, -79.5199),
        CountryProfile("cu", "古巴", "368", "36801", "ETECSA", "America/Havana", "es-CU", listOf("5123"), 8, "哈瓦那", 23.1136, -82.3666),
        CountryProfile("jm", "牙买加", "338", "33805", "Digicel JM", "America/Jamaica", "en-JM", listOf("876210"), 10, "金斯敦", 17.9712, -76.7936),

        CountryProfile("ht", "海地", "372", "37202", "Digicel HT", "America/Port-au-Prince", "fr-HT", listOf("3410"), 8, "太子港", 18.5944, -72.3074),
        CountryProfile("do", "多米尼加", "370", "37001", "Claro DO", "America/Santo_Domingo", "es-DO", listOf("809234"), 10, "圣多明各", 18.4861, -69.9312),
        CountryProfile("pr", "波多黎各", "310", "310260", "T-Mobile", "America/Puerto_Rico", "es-PR", listOf("787234"), 10, "圣胡安", 18.4655, -66.1057),
        CountryProfile("bs", "巴哈马", "364", "36401", "BTC", "America/Nassau", "en-BS", listOf("242359"), 10, "拿骚", 25.0443, -77.3504),
        CountryProfile("bb", "巴巴多斯", "342", "34205", "Digicel BB", "America/Barbados", "en-BB", listOf("246250"), 10, "布里奇敦", 13.1132, -59.5988),
        CountryProfile("tt", "特立尼达和多巴哥", "374", "37412", "Digicel TT", "America/Port_of_Spain", "en-TT", listOf("868291"), 10, "西班牙港", 10.6596, -61.5019),
        CountryProfile("gd", "格林纳达", "352", "35201", "Digicel GD", "America/Grenada", "en-GD", listOf("473403"), 10, "圣乔治", 12.0561, -61.7488),
        CountryProfile("dm", "多米尼克", "366", "36601", "Digicel DM", "America/Dominica", "en-DM", listOf("767225"), 10, "罗索", 15.301, -61.387),
        CountryProfile("lc", "圣卢西亚", "358", "35801", "Digicel LC", "America/St_Lucia", "en-LC", listOf("758284"), 10, "卡斯特里", 14.0101, -60.9875),
        CountryProfile("vc", "圣文森特和格林纳丁斯", "360", "36001", "Digicel VC", "America/St_Vincent", "en-VC", listOf("784430"), 10, "金斯敦", 13.16, -61.2248),
        CountryProfile("ag", "安提瓜和巴布达", "344", "34402", "Digicel AG", "America/Antigua", "en-AG", listOf("268464"), 10, "圣约翰", 17.1274, -61.8468),
        CountryProfile("kn", "圣基茨和尼维斯", "356", "35601", "Digicel KN", "America/St_Kitts", "en-KN", listOf("869765"), 10, "巴斯特尔", 17.3026, -62.7177),
        CountryProfile("sr", "苏里南", "746", "74601", "Telesur", "America/Paramaribo", "nl-SR", listOf("741"), 7, "帕拉马里博", 5.852, -55.2038),
        CountryProfile("gy", "圭亚那", "750", "75001", "Digicel GY", "America/Guyana", "en-GY", listOf("609"), 7, "乔治敦", 6.8013, -58.1551),
        CountryProfile("gf", "法属圭亚那", "340", "34001", "Orange", "America/Cayenne", "fr-GF", listOf("69420"), 9, "卡宴", 4.9224, -52.3135),
        CountryProfile("aw", "阿鲁巴", "363", "36301", "Digicel AW", "America/Aruba", "nl-AW", listOf("560"), 7, "奥拉涅斯塔德", 12.5092, -70.0086),

        CountryProfile("cw", "库拉索", "362", "36201", "Digicel CW", "America/Curacao", "nl-CW", listOf("9518"), 8, "威廉斯塔德", 12.1084, -68.9335),
        CountryProfile("bm", "百慕大", "350", "35001", "Digicel BM", "Atlantic/Bermuda", "en-BM", listOf("441370"), 10, "汉密尔顿", 32.2949, -64.783),
        CountryProfile("ky", "开曼群岛", "346", "34601", "Flow KY", "America/Cayman", "en-KY", listOf("345323"), 10, "乔治敦", 19.2869, -81.3674),
        CountryProfile("vg", "英属维尔京群岛", "348", "34801", "CCT", "America/Tortola", "en-VG", listOf("284300"), 10, "罗德城", 18.4207, -64.6399),
        CountryProfile("tc", "特克斯和凯科斯群岛", "376", "37601", "Digicel TC", "America/Grand_Turk", "en-TC", listOf("649231"), 10, "科伯恩城", 21.4675, -71.1389),
        CountryProfile("ai", "安圭拉", "365", "36501", "Digicel AI", "America/Anguilla", "en-AI", listOf("264235"), 10, "瓦利", 18.2206, -63.0686),
        CountryProfile("ms", "蒙特塞拉特", "354", "35401", "Digicel MS", "America/Montserrat", "en-MS", listOf("664492"), 10, "普利茅斯", 16.7064, -62.215),
        CountryProfile("gl", "格陵兰", "290", "29001", "Tele Greenland", "America/Nuuk", "kl-GL", listOf("22"), 6, "努克", 64.1814, -51.6941),
        CountryProfile("fk", "福克兰群岛", "750", "750001", "Sure", "Atlantic/Stanley", "en-FK", emptyList(), 0, "斯坦利", -51.6977, -57.8517),
        CountryProfile("au", "澳大利亚", "505", "50501", "Telstra", "Australia/Sydney", "en-AU", listOf("41234"), 9, "堪培拉", -35.2976, 149.1013),
        CountryProfile("nz", "新西兰", "530", "53001", "Vodafone NZ", "Pacific/Auckland", "en-NZ", listOf("21123"), 9, "惠灵顿", -41.2888, 174.7772),
        CountryProfile("fj", "斐济", "542", "54201", "Vodafone Fiji", "Pacific/Fiji", "en-FJ", listOf("701"), 7, "苏瓦", -18.1416, 178.4422),
        CountryProfile("pg", "巴布亚新几内亚", "537", "53701", "Digicel", "Pacific/Port_Moresby", "en-PG", listOf("7012"), 8, "莫尔兹比港", -9.4743, 147.16),
        CountryProfile("sb", "所罗门群岛", "540", "54001", "Our Telekom", "Pacific/Guadalcanal", "en-SB", listOf("742"), 7, "霍尼亚拉", -9.4456, 159.9729),
        CountryProfile("vu", "瓦努阿图", "541", "54101", "Digicel VU", "Pacific/Efate", "bi-VU", listOf("591"), 7, "维拉港", -17.7333, 168.3273),
        CountryProfile("ws", "萨摩亚", "549", "54901", "Digicel WS", "Pacific/Apia", "sm-WS", listOf("721"), 7, "阿皮亚", -13.8507, -171.7514),

        CountryProfile("to", "汤加", "539", "53901", "Digicel TO", "Pacific/Tongatapu", "to-TO", listOf("771"), 7, "努库阿洛法", -21.1393, -175.2049),
        CountryProfile("ki", "基里巴斯", "545", "54501", "Kiribati - ATH", "Pacific/Tarawa", "en-KI", listOf("7200"), 8, "南塔拉瓦", 1.3291, 172.9791),
        CountryProfile("tv", "图瓦卢", "553", "55301", "TTC", "Pacific/Funafuti", "en-TV", listOf("90"), 6, "富纳富提", -8.5211, 179.1962),
        CountryProfile("nr", "瑙鲁", "536", "53602", "Digicel", "Pacific/Nauru", "en-NR", listOf("555"), 7, "亚伦", -0.5477, 166.9209),
        CountryProfile("pw", "帕劳", "552", "55201", "PNCC", "Pacific/Palau", "en-PW", listOf("620"), 7, "恩吉鲁穆德", 7.5006, 134.6242),
        CountryProfile("fm", "密克罗尼西亚", "550", "55001", "FSMTC", "Pacific/Pohnpei", "en-FM", listOf("350"), 7, "帕利基尔", 6.9248, 158.1611),
        CountryProfile("mh", "马绍尔群岛", "551", "55101", "Marshall Islands National Telecommunications Authority (MINTA)", "Pacific/Majuro", "en-MH", listOf("235"), 7, "马朱罗", 7.1164, 171.1858),
        CountryProfile("nc", "新喀里多尼亚", "546", "54601", "OPT", "Pacific/Noumea", "fr-NC", listOf("75"), 6, "努美阿", -22.2758, 166.458),
        CountryProfile("pf", "法属波利尼西亚", "547", "54701", "Vini", "Pacific/Tahiti", "fr-PF", listOf("8712"), 8, "帕皮提", -17.5373, -149.5665),
        CountryProfile("gu", "关岛", "310", "310032", "IT&E Wireless", "Pacific/Guam", "en-GU", listOf("671300"), 10, "阿加尼亚", 13.4745, 144.7504),
        CountryProfile("as", "美属萨摩亚", "311", "311780", "ASTCA", "Pacific/Pago_Pago", "en-AS", listOf("684733"), 10, "帕果帕果", -14.2756, -170.702),
        CountryProfile("ck", "库克群岛", "548", "54801", "Vodafone", "Pacific/Rarotonga", "en-CK", emptyList(), 0, "阿瓦鲁阿", -21.2129, -159.774),
    )

    fun byLocale(tag: String): CountryProfile? =
        countries.firstOrNull { it.locale.equals(tag.trim(), ignoreCase = true) }

    fun byIso(iso: String): CountryProfile? =
        countries.firstOrNull { it.iso.equals(iso.trim(), ignoreCase = true) }

    fun carrierFields(c: CountryProfile): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        out["sim_operator"] = c.simOperator
        out["sim_operator_name"] = c.operatorName
        out["sim_country"] = c.iso
        out["subscriber_id"] = Rand.imsi(c.simOperator.ifEmpty { c.mcc })
        out["sim_serial"] = if (c.mcc.isNotEmpty()) Rand.iccid() else ""
        out["phone_number"] = Rand.phone(c)
        return out
    }
}

object Rand {
    private val rnd = SecureRandom()
    private const val HEX = "0123456789abcdef"
    private val SSID_PREFIX = listOf("CMCC-", "ChinaNet-", "TP-LINK_", "Xiaomi_", "Redmi_", "HUAWEI-", "vivo_", "OPPO_", "HONOR-")

    fun digits(n: Int): String = buildString { repeat(n) { append(rnd.nextInt(10)) } }

    fun hex(n: Int): String = buildString { repeat(n) { append(HEX[rnd.nextInt(HEX.length)]) } }

    fun pick(list: List<String>): String = list[rnd.nextInt(list.size)]

    fun luhnComplete(body: String): String {
        var sum = 0
        var double = true
        for (i in body.length - 1 downTo 0) {
            var d = body[i] - '0'
            if (double) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            double = !double
        }
        val check = (10 - sum % 10) % 10
        return body + check
    }

    fun imei(): String = luhnComplete("86" + digits(6) + digits(6))

    fun iccid(): String = luhnComplete("89" + digits(17))

    fun imsi(prefix: String): String {
        val p = prefix.filter { it.isDigit() }
        if (p.isEmpty()) return ""
        return (p + digits(15)).take(15)
    }

    fun meid(): String = "A00000" + hex(8).uppercase()

    fun mac(): String = "02" + (1..5).joinToString("") { ":" + hex(2) }

    fun ssid(): String = pick(SSID_PREFIX) + hex(4).uppercase()

    fun androidId(): String = hex(16)

    fun phone(c: CountryProfile): String {
        if (c.phonePrefixes.isEmpty() || c.phoneLength <= 0) return ""
        val prefix = pick(c.phonePrefixes).filter { it.isDigit() }.take(c.phoneLength)
        if (prefix.length >= c.phoneLength) return prefix
        return prefix + digits(c.phoneLength - prefix.length)
    }
}
