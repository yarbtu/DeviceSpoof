package com.devicespoof.module

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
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
import android.widget.Toast

class CategoryEditor(
    private val act: MainActivity,
    private val category: String,
    initial: Map<String, String>,
    private val onSave: (LinkedHashMap<String, String>) -> Unit
) {
    private val defs = SpoofSchema.fieldsOf(category)
    private val enabled = HashSet<String>()
    private val rowRefs = LinkedHashMap<String, Pair<CheckBox, EditText>>()
    private var dialog: Dialog? = null
    private var lastAutoTz: String? = null

    init {
        for (d in defs) {
            val v = initial[d.key].orEmpty()
            if (v.isNotEmpty()) enabled.add(d.key)
        }
        lastAutoTz = initial["timezone"]?.trim()?.ifEmpty { null }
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
            SpoofSchema.CAT_CARRIER -> addBtn(Loc.s("随机国家/地区", "Random country")) { randomCountry() }
            SpoofSchema.CAT_GPS -> addBtn(Loc.s("地图选点", "Pick on map")) { showGpsDialog() }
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
            setText(currentValue(def.key))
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
        val tzRow = rowRefs["timezone"] ?: return
        val current = tzRow.second.text.toString().trim()
        if (current.isEmpty() || current == lastAutoTz) {
            tzRow.second.setText(c.timezone)
            tzRow.first.isChecked = true
            lastAutoTz = c.timezone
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
                Toast.makeText(act, "GPS 坐标无效：纬度 -90 ~ 90，经度 -180 ~ 180", Toast.LENGTH_SHORT).show()
                return
            }
        }

        val out = LinkedHashMap<String, String>()
        for (def in defs) {
            val row = rowRefs[def.key] ?: continue
            val v = row.second.text.toString().trim()
            if (row.first.isChecked && v.isNotEmpty()) out[def.key] = v
        }
        onSave(out)
        dialog?.dismiss()
        Toast.makeText(act, Loc.s("已保存「${SpoofSchema.catLabel(category)}」设置", "\"${SpoofSchema.catLabel(category)}\" saved"), Toast.LENGTH_SHORT).show()
    }

    private fun applyModel(m: ModelPreset) {
        val map = m.toMap()
        for (def in defs) {
            if (def.key == "serial") continue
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
            Toast.makeText(act, "机型库读取失败", Toast.LENGTH_SHORT).show()
            return
        }
        val m = all.random()
        applyModel(m)
        Toast.makeText(act, "已随机机型 ${m.name}（${m.model}）", Toast.LENGTH_SHORT).show()
    }

    private fun randomIdentity() {
        setField("android_id", Rand.androidId())
        setField("imei", Rand.imei())
        setField("imei2", Rand.imei())
        setField("meid", Rand.meid())
        Toast.makeText(act, "已随机设备标识", Toast.LENGTH_SHORT).show()
    }

    private fun randomNetwork() {
        setField("wifi_mac", Rand.mac())
        setField("wifi_bssid", Rand.mac())
        setField("wifi_ssid", Rand.ssid())
        setField("bt_mac", Rand.mac())
        Toast.makeText(act, "已随机网络信息", Toast.LENGTH_SHORT).show()
    }

    private fun randomCountry() {
        val c = Presets.countries.random()
        setField("sim_operator", c.simOperator)
        setField("sim_operator_name", c.operatorName)
        setField("sim_country", c.iso)
        setField("subscriber_id", Rand.imsi(c.mcc))
        setField("sim_serial", Rand.iccid())
        setField("phone_number", Rand.phone(c))
        Toast.makeText(act, "已随机运营商：${c.label}（${c.operatorName}）", Toast.LENGTH_SHORT).show()
    }

    private fun applyLocale(tag: String) {
        setField("locale", tag)
        val c = Presets.byLocale(tag)
        val tzRow = rowRefs["timezone"]
        if (c != null && tzRow != null) {
            tzRow.second.setText(c.timezone)
            tzRow.first.isChecked = true
            lastAutoTz = c.timezone
            Toast.makeText(act, "已选择 ${c.locale}（${c.label}），时区自动设为 ${c.timezone}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showLocaleDialog() {
        val items = Presets.countries
            .map { "${it.locale}  ·  ${it.label}" to "${it.locale} ${it.label} ${it.iso}" }
            .sortedBy { it.first.lowercase() }
        showSearchSingleChoice("选择语言地区（自动匹配当地时区）", items) { idx ->
            val display = items[idx].first
            applyLocale(display.substringBefore("  ·").trim())
        }
    }

    private fun showModelPicker() {
        val groups = Presets.groups(act)
        val total = groups.sumOf { it.models.size }
        if (groups.isEmpty()) {
            Toast.makeText(act, "机型库读取失败", Toast.LENGTH_SHORT).show()
            return
        }
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(8), act.dp(18), 0)
        }
        val search = act.makeInput("模糊搜索：品牌 / 机型名 / 型号代码 / 设备代号")
        box.addView(search)

        fun sectionLabel(t: String) = TextView(act).apply {
            text = t
            textSize = 12f
            setTextColor(Ui.MUTED)
            setPadding(act.dp(2), act.dp(8), 0, act.dp(4))
        }
        box.addView(sectionLabel("品牌"))
        val brandList = ListView(act).apply {
            divider = null
            background = act.roundedBg(Ui.INPUT_BG, 10, Ui.INPUT_BORDER)
        }
        box.addView(brandList, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(140)))
        box.addView(sectionLabel("型号（点击直接应用）"))
        val modelList = ListView(act).apply {
            divider = null
            background = act.roundedBg(Ui.INPUT_BG, 10, Ui.INPUT_BORDER)
        }
        box.addView(modelList, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(250)).apply {
            bottomMargin = act.dp(4)
        })

        var query = ""
        var selBrand = 0
        val shownBrands = ArrayList<Int>()
        val shownModels = ArrayList<ModelPreset>()

        fun hayModel(m: ModelPreset): String =
            listOf(m.name, m.model, m.device, m.product, m.brand, m.manufacturer, "android" + m.release).joinToString(" ").lowercase()

        fun hayBrand(g: Presets.ModelGroup): String = (g.name + " " + g.en + " " + g.id).lowercase()

        val brandAdapter = object : BaseAdapter() {
            override fun getCount(): Int = shownBrands.size
            override fun getItem(position: Int): Any = shownBrands[position]
            override fun getItemId(position: Int): Long = shownBrands[position].toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val idx = shownBrands[position]
                val g = groups[idx]
                val selected = idx == selBrand
                return TextView(act).apply {
                    text = "${g.name}  ${g.en}  ·  ${g.models.size} 款"
                    textSize = 14f
                    setTextColor(Ui.TEXT)
                    if (selected) setTypeface(typeface, Typeface.BOLD)
                    setPadding(act.dp(12), act.dp(9), act.dp(12), act.dp(9))
                    background = if (selected) act.roundedBg(Ui.SOFT_BG, 8) else null
                }
            }
        }
        brandList.adapter = brandAdapter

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
                return col
            }
        }
        modelList.adapter = modelAdapter

        fun rebuild() {
            val q = query.trim().lowercase()
            val parts = if (q.isEmpty()) emptyList() else q.split(Regex("\\s+")).filter { it.isNotEmpty() }
            shownBrands.clear()
            if (parts.isEmpty()) {
                for (i in groups.indices) shownBrands.add(i)
            } else {
                for (i in groups.indices) {
                    val g = groups[i]
                    val hitBrand = parts.all { hayBrand(g).contains(it) }
                    val hitModel = g.models.any { m -> val h = hayModel(m); parts.all { h.contains(it) } }
                    if (hitBrand || hitModel) shownBrands.add(i)
                }
            }
            if (shownBrands.isEmpty()) {
                selBrand = -1
            } else if (!shownBrands.contains(selBrand)) {
                selBrand = shownBrands[0]
            }
            shownModels.clear()
            if (selBrand >= 0) {
                for (m in groups[selBrand].models) {
                    if (parts.isEmpty()) {
                        shownModels.add(m)
                    } else {
                        val h = hayModel(m)
                        if (parts.all { h.contains(it) } || parts.all { hayBrand(groups[selBrand]).contains(it) }) shownModels.add(m)
                    }
                }
            }
            brandAdapter.notifyDataSetChanged()
            modelAdapter.notifyDataSetChanged()
        }

        val root = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = act.roundedBg(Ui.CARD, 24)
            clipToOutline = true
        }
        lateinit var dlg: Dialog
        root.addView(act.makePopupHeader(Loc.s("选择机型（${groups.size} 个品牌 · $total 款）", "Pick model (${groups.size} brands · $total models)")) { dlg.dismiss() })
        root.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(act.makeSoftButton(Loc.s("取消", "Cancel")) { dlg.dismiss() }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, act.dp(46)
        ).apply { setMargins(act.dp(18), act.dp(10), act.dp(18), act.dp(16)) })

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, after: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString().orEmpty()
                rebuild()
            }
        })
        brandList.setOnItemClickListener { _, _, position, _ ->
            selBrand = shownBrands[position]
            rebuild()
        }
        modelList.setOnItemClickListener { _, _, position, _ ->
            val m = shownModels[position]
            applyModel(m)
            dlg.dismiss()
            Toast.makeText(act, "已填充 ${m.name}（${m.model}），点「保存」生效", Toast.LENGTH_SHORT).show()
        }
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
        return Presets.countries.firstOrNull { it.timezone == tz }
            ?: Presets.byIso(iso)
            ?: Presets.byLocale(loc)
    }

    private fun showGpsDialog() {
        val places = Presets.places(act)

        var curLat = currentValue("gps_lat").toDoubleOrNull() ?: Double.NaN
        var curLon = currentValue("gps_lon").toDoubleOrNull() ?: Double.NaN
        var hasPoint = curLat in -90.0..90.0 && curLon in -180.0..180.0
        if (!hasPoint) {
            val c = currentCountry()
            if (c != null && (c.lat != 0.0 || c.lon != 0.0)) {
                curLat = c.lat; curLon = c.lon
            } else {
                curLat = 39.9042; curLon = 116.4074
            }
            hasPoint = true
        }

        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(18), act.dp(8), act.dp(18), 0)
        }
        val searchRow = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val search = act.makeInput("搜索地名：北京 / 东京 / Tokyo / 巴黎（离线库 ${places.size} 个地点）", 14f)
        searchRow.addView(search, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val clearBtn = act.makeSoftButton("清空") { search.setText("") }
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
        val latIn = act.makeInput("纬度 -90~90", 14f).apply { inputType = numType; setText(fmtCoord(curLat)) }
        val lonIn = act.makeInput("经度 -180~180", 14f).apply { inputType = numType; setText(fmtCoord(curLon)) }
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
            text = "点击地图或拖动标记选点，经纬度会同步到上方输入框，也可直接手动修改；底图瓦片需联网加载，无网时仍可选点。"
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

        web.addJavascriptInterface(GpsBridge { lat, lon ->
            act.runOnUiThread {
                curLat = lat; curLon = lon
                latIn.setText(fmtCoord(lat))
                lonIn.setText(fmtCoord(lon))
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
                Toast.makeText(act, "纬度需为 -90 ~ 90 的数字", Toast.LENGTH_SHORT).show()
                return@makePrimaryButton
            }
            if (lo == null || lo < -180.0 || lo > 180.0) {
                Toast.makeText(act, "经度需为 -180 ~ 180 的数字", Toast.LENGTH_SHORT).show()
                return@makePrimaryButton
            }
            setField("gps_lat", fmtCoord(la))
            setField("gps_lon", fmtCoord(lo))
            dlg.dismiss()
            Toast.makeText(act, "已填入 GPS 坐标（${fmtCoord(la)}, ${fmtCoord(lo)}），点「保存」生效", Toast.LENGTH_SHORT).show()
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
        val search = act.makeInput("输入关键字模糊搜索", 14f)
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