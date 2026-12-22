package com.devicespoof.module

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView

class CategoryEditor(
    private val act: MainActivity,
    private val category: String,
    private val initial: Map<String, String>,
    private val onSave: (LinkedHashMap<String, String>) -> Unit
) {
    private val defs = SpoofSchema.fieldsOf(category)
    private val enabled = HashSet<String>()
    private val rowRefs = LinkedHashMap<String, Pair<CheckBox, EditText>>()
    private var dialog: Dialog? = null
    private var lastAutoTz: String? = null
    private var lastAutoLat: String? = null
    private var lastAutoLon: String? = null
    private var lastLocale: String? = null
    private var pendingCarrier: LinkedHashMap<String, String>? = null

    init {
        for (d in defs) {
            val v = initial[d.key].orEmpty()
            if (v.isNotEmpty()) enabled.add(d.key)
        }
        lastAutoTz = initial["timezone"]?.trim()?.ifEmpty { null }
        lastLocale = initial["locale"]?.trim()?.ifEmpty { null }
    }

    fun show() {
        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = act.roundedBg(Ui.CARD, 24)
            clipToOutline = true
        }
        root.addView(act.makePopupHeader(SpoofSchema.catLabel(category)) { dialog?.dismiss() })

        val actions = buildActions()
        if (actions.childCount > 0) {
            root.addView(actions, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(act.dp(18), 0, act.dp(18), act.dp(4)) })
        }

        val scroll = ScrollView(act).apply { isFillViewport = true }
        val list = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(4), act.dp(18), act.dp(8))
        }
        for (def in defs) list.addView(buildFieldRow(def))
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val footer = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(act.dp(18), act.dp(6), act.dp(18), act.dp(16))
        }
        val cancel = act.makeSoftButton(Loc.s("取消", "Cancel"), 15f) { dialog?.dismiss() }
        footer.addView(cancel, LinearLayout.LayoutParams(0, act.dp(46), 1f).apply { rightMargin = act.dp(10) })
        val save = act.makePrimaryButton(Loc.s("保存", "Save"), 15f) { collectAndSave() }
        footer.addView(save, LinearLayout.LayoutParams(0, act.dp(46), 1f))
        root.addView(footer)

        dialog = showPopupDialog(act, root, 0.92f, 0.78f)
    }

    private fun buildActions(): LinearLayout {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun addBtn(t: String, onClick: () -> Unit) {
            val b = act.makeSoftButton(t) { onClick() }
            row.addView(b, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = act.dp(8) })
        }
        when (category) {
            SpoofSchema.CAT_MODEL -> {
                addBtn(Loc.s("选择机型", "Pick model")) { showModelPicker() }
                addBtn(Loc.s("随机机型", "Random model")) { randomModel() }
            }
            SpoofSchema.CAT_ID -> addBtn(Loc.s("随机标识", "Random IDs")) { randomIdentity() }
            SpoofSchema.CAT_NET -> addBtn(Loc.s("随机网络", "Random network")) { randomNetwork() }
            SpoofSchema.CAT_CARRIER -> addBtn(Loc.s("随机", "Random")) { randomCountry() }
            SpoofSchema.CAT_GPS -> addBtn(Loc.s("随机国家", "Random country")) { randomGpsCountry() }
        }
        return row
    }

    private fun buildFieldRow(def: FieldDef): View {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, act.dp(7), 0, 0)
        }
        val cb = CheckBox(act).apply {
            buttonTintList = ColorStateList.valueOf(Ui.PRIMARY)
            isChecked = enabled.contains(def.key)
        }
        val col = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        val label = TextView(act).apply {
            text = def.label
            textSize = 12f
            setTextColor(Ui.MUTED)
        }
        val et = act.makeInput(def.hint, 14f).apply {
            setText(initial[def.key].orEmpty())
        }
        val editRow = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        et.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        editRow.addView(et)

        if (def.key == "locale") {
            val btn = act.makeSoftButton(Loc.s("选择", "Pick")) { showLocaleDialog() }
            editRow.addView(btn, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = act.dp(8) })
            et.setOnFocusChangeListener { _, hasFocus ->
                if (!hasFocus) syncTimeZoneFromLocale(et.text.toString().trim())
            }
        } else if (def.key == "gps_lat") {
            val btn = act.makeSoftButton(Loc.s("地图选点", "Pick on map")) { showGpsDialog() }
            editRow.addView(btn, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = act.dp(8) })
        }

        col.addView(label)
        col.addView(editRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = act.dp(4) })
        row.addView(cb, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { rightMargin = act.dp(6) })
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        rowRefs[def.key] = Pair(cb, et)
        return row
    }

    private fun currentValue(key: String): String {
        val row = rowRefs[key]
        if (row != null) return row.second.text.toString().trim()
        return ""
    }

    private fun setField(key: String, value: String, enable: Boolean = true) {
        val row = rowRefs[key] ?: return
        row.second.setText(value)
        if (enable) row.first.isChecked = true
    }

    private fun syncTimeZoneFromLocale(localeTag: String) {
        if (localeTag.isEmpty()) return
        val c = Presets.byLocale(localeTag) ?: return
        if (localeTag != lastLocale) {
            lastLocale = localeTag
            applyCarrierForCountry(c)
        }
        val tzRow = rowRefs["timezone"] ?: return
        val current = tzRow.second.text.toString().trim()
        if (current.isEmpty() || current == lastAutoTz) {
            tzRow.second.setText(c.timezone)
            tzRow.first.isChecked = true
            lastAutoTz = c.timezone
        }
        syncCapitalFromCountry(c, force = false)
    }

    private fun applyCarrierForCountry(c: CountryProfile) {
        val fields = Presets.carrierFields(c)
        pendingCarrier = fields
        for ((k, v) in fields) if (rowRefs.containsKey(k)) setOptionalField(k, v)
    }

    private fun syncCapitalFromCountry(c: CountryProfile, force: Boolean) {
        if (c.lat == 0.0 && c.lon == 0.0) return
        val latRow = rowRefs["gps_lat"] ?: return
        val lonRow = rowRefs["gps_lon"] ?: return
        val la = String.format(java.util.Locale.US, "%.6f", c.lat)
        val lo = String.format(java.util.Locale.US, "%.6f", c.lon)
        val curLat = latRow.second.text.toString().trim()
        val curLon = lonRow.second.text.toString().trim()
        if (force || curLat.isEmpty() || curLat == lastAutoLat) {
            latRow.second.setText(la)
            latRow.first.isChecked = true
            lastAutoLat = la
        }
        if (force || curLon.isEmpty() || curLon == lastAutoLon) {
            lonRow.second.setText(lo)
            lonRow.first.isChecked = true
            lastAutoLon = lo
        }
    }

    private fun collectAndSave() {
        rowRefs["locale"]?.second?.text?.toString()?.trim()?.let { syncTimeZoneFromLocale(it) }

        val latText = currentValue("gps_lat")
        val lonText = currentValue("gps_lon")
        if (latText.isNotEmpty() || lonText.isNotEmpty()) {
            val la = latText.toDoubleOrNull()
            val lo = lonText.toDoubleOrNull()
            if (la == null || la < -90.0 || la > 90.0 || lo == null || lo < -180.0 || lo > 180.0) {
                act.toastTop(Loc.s("GPS 坐标无效：纬度 -90 ~ 90，经度 -180 ~ 180", "Invalid GPS coordinates: latitude -90 to 90, longitude -180 to 180"))
                return
            }
        }

        val out = LinkedHashMap<String, String>()
        for (def in defs) {
            val row = rowRefs[def.key] ?: continue
            val v = row.second.text.toString().trim()
            if (row.first.isChecked && v.isNotEmpty()) out[def.key] = v
        }
        pendingCarrier?.let { for ((k, v) in it) out[k] = v }
        onSave(out)
        dialog?.dismiss()
        act.toastTop(Loc.s("已保存「${SpoofSchema.catLabel(category)}」设置", "\"${SpoofSchema.catLabel(category)}\" saved"))
    }

    private fun applyModel(m: ModelPreset) {
        val map = m.toMap()
        for (def in defs) {
            val v = map[def.key] ?: continue
            val row = rowRefs[def.key] ?: continue
            if (v.isNotEmpty()) {
                row.second.setText(v)
                row.first.isChecked = true
            } else {
                row.second.setText("")
                row.first.isChecked = false
            }
        }
    }

    private fun randomModel() {
        val all = Presets.allModels(act)
        if (all.isEmpty()) {
            act.toastTop(Loc.s("机型库读取失败", "Failed to load model library"))
            return
        }
        val m = all.random()
        applyModel(m)
        act.toastTop(Loc.s("已随机机型 ${m.name}（${m.model}）", "Random model: ${m.name} (${m.model})"))
    }

    private fun randomIdentity() {
        setField("android_id", Rand.androidId())
        setField("imei", Rand.imei())
        setField("imei2", Rand.imei())
        setField("meid", Rand.meid())
        act.toastTop(Loc.s("已随机设备标识", "Device identifiers randomized"))
    }

    private fun randomNetwork() {
        setField("wifi_mac", Rand.mac())
        setField("wifi_bssid", Rand.mac())
        setField("wifi_ssid", Rand.ssid())
        setField("bt_mac", Rand.mac())
        act.toastTop(Loc.s("已随机网络信息", "Network info randomized"))
    }

    private fun setOptionalField(key: String, value: String) {
        val row = rowRefs[key] ?: return
        row.second.setText(value)
        row.first.isChecked = value.isNotEmpty()
    }

    private fun anchoredCarrierCountry(): CountryProfile? =
        Presets.byIso(currentValue("sim_country")) ?: Presets.byLocale(currentValue("locale"))

    private fun randomCountry() {
        val anchor = anchoredCarrierCountry()
        val c = anchor ?: Presets.countries.random()
        for ((k, v) in Presets.carrierFields(c)) setOptionalField(k, v)
        val op = if (c.operatorName.isNotEmpty()) Loc.s("（${c.operatorName}）", " (${c.operatorName})") else ""
        if (anchor != null) {
            val sim = if (c.simOperator.isNotEmpty()) Loc.s("（${c.simOperator}）", " (${c.simOperator})") else ""
            act.toastTop(Loc.s("已随机 ${c.label} 运营商：${c.operatorName}$sim", "Random ${c.label} carrier: ${c.operatorName}$sim"))
        } else {
            act.toastTop(Loc.s("未选择国家/地区，已随机：${c.label}$op", "No country/region selected; random: ${c.label}$op"))
        }
    }

    private fun applyCountry(c: CountryProfile) {
        val tzRow = rowRefs["timezone"]
        if (tzRow != null) {
            tzRow.second.setText(c.timezone)
            tzRow.first.isChecked = true
            lastAutoTz = c.timezone
        }
        syncCapitalFromCountry(c, force = true)
        applyCarrierForCountry(c)
    }

    private fun applyLocale(tag: String) {
        setField("locale", tag)
        lastLocale = tag
        val c = Presets.byLocale(tag) ?: return
        applyCountry(c)
        val extra = if (c.lat != 0.0 || c.lon != 0.0) {
            val coord = String.format(java.util.Locale.US, "%.4f, %.4f", c.lat, c.lon)
            Loc.s("，GPS 自动设为${c.capital}（$coord）", ", GPS set to ${c.capital} ($coord)")
        } else ""
        val carrierNote = if (c.operatorName.isNotEmpty()) {
            Loc.s("，运营商自动设为 ${c.operatorName}", ", carrier set to ${c.operatorName}")
        } else {
            Loc.s("，运营商信息暂无", ", no carrier info")
        }
        act.toastTop(Loc.s("已选择 ${c.locale}（${c.label}），时区自动设为 ${c.timezone}$extra$carrierNote", "Selected ${c.locale} (${c.label}), timezone set to ${c.timezone}$extra$carrierNote"), true)
    }

    private fun randomGpsCountry() {
        val c = Presets.countries.random()
        setField("locale", c.locale)
        lastLocale = c.locale
        applyCountry(c)
        val extra = if (c.lat != 0.0 || c.lon != 0.0) Loc.s("，GPS 设为${c.capital}", ", GPS set to ${c.capital}") else ""
        val carrierNote = if (c.operatorName.isNotEmpty()) Loc.s("，运营商 ${c.operatorName}", ", carrier ${c.operatorName}") else ""
        act.toastTop(Loc.s("已随机国家：${c.label}（${c.locale}），时区 ${c.timezone}$extra$carrierNote", "Random country: ${c.label} (${c.locale}), timezone ${c.timezone}$extra$carrierNote"), true)
    }

    private fun showLocaleDialog() {
        val items = Presets.countries
            .map { "${it.locale}  ·  ${it.label}" to "${it.locale} ${it.label} ${it.iso}" }
            .sortedBy { it.first.lowercase() }
        showSearchSingleChoice(Loc.s("选择语言地区（自动匹配时区、首都经纬度并生成运营商信息）", "Select locale (auto-fills timezone, capital coordinates and carrier info)"), items) { idx ->
            val display = items[idx].first
            applyLocale(display.substringBefore("  ·").trim())
        }
    }

private fun showModelPicker() {
        val groups = Presets.groups(act)
        val total = groups.sumOf { it.models.size }
        if (groups.isEmpty()) {
            act.toastTop(Loc.s("机型库读取失败", "Failed to load model library"))
            return
        }
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(28), act.dp(18), 0)
        }
        val brandBtn = act.makeSoftButton(Loc.s("选择品牌", "Pick brand"), 18f) {}
        box.addView(brandBtn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, act.dp(58)
        ).apply { topMargin = act.dp(8) })
        val modelLabel = TextView(act).apply {
            textSize = 13f
            setTextColor(Ui.MUTED)
            setPadding(act.dp(2), act.dp(16), 0, act.dp(8))
        }
        box.addView(modelLabel)
        val modelList = ListView(act).apply {
            divider = null
            background = act.roundedBg(Ui.INPUT_BG, 10, Ui.INPUT_BORDER)
        }
        box.addView(modelList, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        var selBrand = 0
        var brandChosen = false
        val shownModels = ArrayList<ModelPreset>()
        lateinit var dlg: Dialog

        val modelAdapter = object : BaseAdapter() {
            override fun getCount(): Int = shownModels.size
            override fun getItem(position: Int): Any = shownModels[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val m = shownModels[position]
                val col = LinearLayout(act).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(act.dp(12), act.dp(8), act.dp(12), act.dp(8))
                }
                col.addView(TextView(act).apply {
                    text = if (m.name == m.model) m.model else "${m.name}（${m.model}）"
                    textSize = 15f
                    setTextColor(Ui.TEXT)
                })
                val sub = buildString {
                    append(m.brand).append(" · ").append(m.device)
                    if (m.release.isNotEmpty()) append(" · Android ").append(m.release)
                }
                col.addView(TextView(act).apply {
                    text = sub
                    textSize = 11f
                    setTextColor(Ui.MUTED)
                })
                col.setOnClickListener {
                    applyModel(m)
                    dlg.dismiss()
                    act.toastTop(Loc.s("已填充 ${m.name}（${m.model}），点「保存」生效", "Filled ${m.name} (${m.model}); tap Save to apply"))
                }
                return col
            }
        }
        modelList.adapter = modelAdapter

        fun rebuild() {
            val g = groups[selBrand]
            if (brandChosen) {
                brandBtn.text = if (g.name == g.en) g.name else "${g.name} ${g.en}"
            }
            modelLabel.text = Loc.s(
                "型号（${g.name} · ${g.models.size} 款 · 点击直接应用）",
                "Models (${g.en} · ${g.models.size} · tap to apply)"
            )
            shownModels.clear()
            shownModels.addAll(g.models)
            modelAdapter.notifyDataSetChanged()
            modelList.setSelection(0)
        }

        fun showBrandPicker() {
            val list = ListView(act).apply {
                divider = null
                background = act.roundedBg(Ui.INPUT_BG, 10, Ui.INPUT_BORDER)
            }
            lateinit var brandDlg: Dialog
            val adapter = object : BaseAdapter() {
                override fun getCount(): Int = groups.size
                override fun getItem(position: Int): Any = groups[position]
                override fun getItemId(position: Int): Long = position.toLong()
                override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                    val g = groups[position]
                    val selected = position == selBrand
                    return TextView(act).apply {
                        text = Loc.s("${g.name}  ${g.en}  ·  ${g.models.size} 款", "${g.name}  ${g.en}  ·  ${g.models.size} models")
                        textSize = 14f
                        setTextColor(Ui.TEXT)
                        if (selected) setTypeface(typeface, Typeface.BOLD)
                        setPadding(act.dp(12), act.dp(10), act.dp(12), act.dp(10))
                        background = if (selected) act.roundedBg(Ui.SOFT_BG, 8) else null
                        setOnClickListener {
                            brandChosen = true
                            selBrand = position
                            rebuild()
                            brandDlg.dismiss()
                        }
                    }
                }
            }
            list.adapter = adapter
            val brandRoot = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                background = act.roundedBg(Ui.CARD, 24)
                clipToOutline = true
            }
            brandRoot.addView(act.makePopupHeader(Loc.s("选择品牌", "Pick brand")) { brandDlg.dismiss() })
            brandRoot.addView(list, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { setMargins(act.dp(18), act.dp(4), act.dp(18), 0) })
            brandRoot.addView(act.makeSoftButton(Loc.s("取消", "Cancel")) { brandDlg.dismiss() }, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, act.dp(46)
            ).apply { setMargins(act.dp(18), act.dp(10), act.dp(18), act.dp(16)) })
            brandDlg = showPopupDialog(act, brandRoot, 0.86f, 0.72f)
        }

        brandBtn.setOnClickListener { showBrandPicker() }

        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = act.roundedBg(Ui.CARD, 24)
            clipToOutline = true
        }
        root.addView(act.makePopupHeader(Loc.s("选择机型（${groups.size} 个品牌 · $total 款）", "Pick model (${groups.size} brands · $total models)")) { dlg.dismiss() })
        root.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(act.makeSoftButton(Loc.s("取消", "Cancel")) { dlg.dismiss() }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, act.dp(46)
        ).apply { setMargins(act.dp(18), act.dp(10), act.dp(18), act.dp(16)) })
        rebuild()
        dlg = showPopupDialog(act, root, 0.94f, 0.86f)
    }

    private inner class GpsBridge(val cb: (Double, Double) -> Unit) {
        @JavascriptInterface
        fun onPick(lat: Double, lon: Double) {
            cb(lat, lon)
        }
    }

    private fun fmtCoord(v: Double): String = String.format(java.util.Locale.US, "%.6f", v)

    private fun currentCountry(): CountryProfile? {
        val tz = currentValue("timezone")
        val iso = currentValue("sim_country").lowercase()
        val loc = currentValue("locale")
        return Presets.byIso(iso)
            ?: Presets.byLocale(loc)
            ?: Presets.countries.firstOrNull { it.timezone == tz }
    }

    private fun showGpsDialog() {
        val places = Presets.places(act)

        var curLat = currentValue("gps_lat").toDoubleOrNull() ?: Double.NaN
        var curLon = currentValue("gps_lon").toDoubleOrNull() ?: Double.NaN
        val hasPoint = curLat in -90.0..90.0 && curLon in -180.0..180.0
        if (!hasPoint) {
            val c = currentCountry()
            if (c != null && (c.lat != 0.0 || c.lon != 0.0)) {
                curLat = c.lat; curLon = c.lon
            } else {
                curLat = 39.9042; curLon = 116.4074
            }
        }

        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(8), act.dp(18), 0)
        }
        val searchRow = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val search = act.makeInput(Loc.s("搜索地名：北京 / 东京 / Tokyo / 巴黎（离线库 ${places.size} 个地点）", "Search place: Beijing / Tokyo / Paris (${places.size} offline places)"), 14f)
        searchRow.addView(search, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val clearBtn = act.makeSoftButton(Loc.s("清空", "Clear")) { search.setText("") }
        searchRow.addView(clearBtn, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { leftMargin = act.dp(6) })
        box.addView(searchRow)

        val resultList = ListView(act).apply {
            divider = null
            background = act.roundedBg(Ui.INPUT_BG, 10, Ui.INPUT_BORDER)
        }
        box.addView(resultList, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(118)).apply {
            topMargin = act.dp(6)
        })

        val web = WebView(act).apply {
            setBackgroundColor(Ui.CARD)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
        }
        box.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(236)).apply {
            topMargin = act.dp(6)
        })

        val numType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        val latIn = act.makeInput(Loc.s("纬度 -90~90", "Latitude -90~90"), 14f).apply { inputType = numType; setText(fmtCoord(curLat)) }
        val lonIn = act.makeInput(Loc.s("经度 -180~180", "Longitude -180~180"), 14f).apply { inputType = numType; setText(fmtCoord(curLon)) }
        val coordRow = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        coordRow.addView(latIn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = act.dp(6) })
        coordRow.addView(lonIn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        box.addView(coordRow, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = act.dp(6) })
        box.addView(TextView(act).apply {
            text = Loc.s("点击地图或拖动标记选点，经纬度会同步到上方输入框，也可直接手动修改；底图瓦片需联网加载，无网时仍可选点。", "Tap the map or drag the marker; coordinates sync to the fields above and can be edited manually. Map tiles need network; picking still works offline.")
            textSize = 11f
            setTextColor(Ui.MUTED)
            setPadding(act.dp(2), act.dp(4), 0, 0)
        })

        val shown = ArrayList<Place>()
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = shown.size
            override fun getItem(position: Int): Any = shown[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val p = shown[position]
                val col = LinearLayout(act).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(act.dp(10), act.dp(6), act.dp(10), act.dp(6))
                }
                col.addView(TextView(act).apply {
                    text = "${p.name}  ${p.en}"
                    textSize = 14f
                    setTextColor(Ui.TEXT)
                })
                col.addView(TextView(act).apply {
                    text = "${p.country} · ${fmtCoord(p.lat)}, ${fmtCoord(p.lon)}"
                    textSize = 11f
                    setTextColor(Ui.MUTED)
                })
                return col
            }
        }
        resultList.adapter = adapter

        fun applyPicked(lat: Double, lon: Double) {
            setField("gps_lat", fmtCoord(lat))
            setField("gps_lon", fmtCoord(lon))
        }

        web.addJavascriptInterface(GpsBridge { lat, lon ->
            act.runOnUiThread {
                curLat = lat; curLon = lon
                latIn.setText(fmtCoord(lat))
                lonIn.setText(fmtCoord(lon))
                applyPicked(lat, lon)
            }
        }, "AndroidBridge")
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val zoom = if (curLat in -80.0..80.0) 11 else 4
                val safeLat = if (curLat in -85.0..85.0) curLat else 35.0
                val safeLon = if (curLon in -180.0..180.0) curLon else 105.0
                view?.evaluateJavascript(
                    "window.setPoint && window.setPoint(${fmtCoord(safeLat)}, ${fmtCoord(safeLon)}, $zoom, true);",
                    null
                )
            }
        }
        web.loadUrl("file:///android_asset/map.html")

        fun moveTo(lat: Double, lon: Double, zoom: Int) {
            curLat = lat; curLon = lon
            latIn.setText(fmtCoord(lat))
            lonIn.setText(fmtCoord(lon))
            applyPicked(lat, lon)
            web.evaluateJavascript(
                "window.setPoint && window.setPoint(${fmtCoord(lat)}, ${fmtCoord(lon)}, $zoom, true);",
                null
            )
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, after: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                shown.clear()
                if (q.isNotEmpty()) {
                    val parts = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
                    for (p in places) {
                        val hay = (p.name + " " + p.en + " " + p.country).lowercase()
                        if (parts.all { hay.contains(it) }) {
                            shown.add(p)
                            if (shown.size >= 40) break
                        }
                    }
                }
                adapter.notifyDataSetChanged()
            }
        })
        resultList.setOnItemClickListener { _, _, position, _ ->
            val p = shown[position]
            moveTo(p.lat, p.lon, 11)
        }

        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = act.roundedBg(Ui.CARD, 24)
            clipToOutline = true
        }
        lateinit var dlg: Dialog
        root.addView(act.makePopupHeader(Loc.s("GPS 地图选点", "Pick location on map")) { dlg.dismiss() })
        root.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val footer = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(act.dp(18), act.dp(10), act.dp(18), act.dp(16))
        }
        footer.addView(act.makeSoftButton(Loc.s("取消", "Cancel"), 15f) { dlg.dismiss() }, LinearLayout.LayoutParams(0, act.dp(46), 1f).apply {
            rightMargin = act.dp(10)
        })
        footer.addView(act.makePrimaryButton(Loc.s("使用此坐标", "Use coordinates"), 15f) {
            val la = latIn.text.toString().trim().toDoubleOrNull()
            val lo = lonIn.text.toString().trim().toDoubleOrNull()
            if (la == null || la < -90.0 || la > 90.0) {
                act.toastTop(Loc.s("纬度需为 -90 ~ 90 的数字", "Latitude must be between -90 and 90"))
                return@makePrimaryButton
            }
            if (lo == null || lo < -180.0 || lo > 180.0) {
                act.toastTop(Loc.s("经度需为 -180 ~ 180 的数字", "Longitude must be between -180 and 180"))
                return@makePrimaryButton
            }
            setField("gps_lat", fmtCoord(la))
            setField("gps_lon", fmtCoord(lo))
            dlg.dismiss()
            act.toastTop(Loc.s("已填入 GPS 坐标（${fmtCoord(la)}, ${fmtCoord(lo)}），点「保存」生效", "GPS coordinates filled (${fmtCoord(la)}, ${fmtCoord(lo)}); tap Save to apply"))
        }, LinearLayout.LayoutParams(0, act.dp(46), 1f))
        root.addView(footer)

        dlg = showPopupDialog(act, root, 0.94f, 0.9f)
        dlg.setOnDismissListener {
            try {
                web.removeJavascriptInterface("AndroidBridge")
                web.destroy()
            } catch (_: Throwable) {
            }
        }
    }

    private fun showSearchSingleChoice(
        title: String,
        items: List<Pair<String, String>>,
        onPick: (Int) -> Unit
    ) {
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(8), act.dp(18), 0)
        }
        val search = act.makeInput(Loc.s("输入关键字模糊搜索", "Search by keyword"), 14f)
        val listView = ListView(act).apply { divider = null }
        box.addView(search)
        box.addView(listView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(360)).apply {
            topMargin = act.dp(8)
        })

        val filtered = ArrayList<Pair<String, String>>(items)
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = filtered.size
            override fun getItem(position: Int): Any = filtered[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val tv = convertView as? TextView ?: TextView(act).apply {
                    textSize = 15f
                    setTextColor(Ui.TEXT)
                    setPadding(act.dp(6), act.dp(14), act.dp(6), act.dp(14))
                }
                tv.text = filtered[position].first
                return tv
            }
        }
        listView.adapter = adapter

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, after: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                filtered.clear()
                if (q.isEmpty()) {
                    filtered.addAll(items)
                } else {
                    val parts = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
                    for (item in items) {
                        val hay = (item.first + " " + item.second).lowercase()
                        if (parts.all { hay.contains(it) }) filtered.add(item)
                    }
                }
                adapter.notifyDataSetChanged()
            }
        })

        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = act.roundedBg(Ui.CARD, 24)
            clipToOutline = true
        }
        lateinit var dlg: Dialog
        root.addView(act.makePopupHeader(title) { dlg.dismiss() })
        root.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(act.makeSoftButton(Loc.s("取消", "Cancel")) { dlg.dismiss() }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, act.dp(46)
        ).apply { setMargins(act.dp(18), act.dp(10), act.dp(18), act.dp(16)) })

        listView.setOnItemClickListener { _, _, position, _ ->
            val picked = filtered[position]
            val originalIndex = items.indexOf(picked)
            if (originalIndex >= 0) onPick(originalIndex)
            dlg.dismiss()
        }
        dlg = showPopupDialog(act, root, 0.92f, 0.72f)
    }
}
