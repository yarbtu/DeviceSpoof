package com.devicespoof.module

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var contentHost: SwipePagerLayout
    private lateinit var generalPage: View
    private lateinit var routePage: View
    private lateinit var singlePage: View

    private val tabIcons = ArrayList<ImageView>()
    private val tabLabels = ArrayList<TextView>()

    private lateinit var generalCountTv: TextView
    private val generalSummary = HashMap<String, TextView>()

    private lateinit var routeConnTv: TextView
    private lateinit var routeSearch: EditText
    private lateinit var routeList: ListView
    private lateinit var routeEmpty: TextView
    private var routeApps: List<AppEntry> = emptyList()
    private var routeShown: List<AppEntry> = emptyList()
    private var routeQuery = ""
    private var routeScopeCount = 0
    private lateinit var routeAdapter: BaseAdapter

    private lateinit var singleSearch: EditText
    private lateinit var singleList: ListView
    private lateinit var singleEmpty: TextView
    private var singleApps: List<SingleItem> = emptyList()
    private var singleShown: List<SingleItem> = emptyList()
    private var singleQuery = ""
    private lateinit var singleAdapter: BaseAdapter

    private val iconCache = HashMap<String, Drawable?>()
    private val labelCache = HashMap<String, String>()

    private val serviceListener: () -> Unit = { runOnUiThread { refreshForPage(contentHost.currentIndex()) } }

    private data class AppEntry(val pkg: String, val label: String)
    private data class SingleItem(val pkg: String, val label: String, val configured: Boolean)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyMaxRefreshRate()
        SpoofStore.migrate(this)
        setContentView(buildRoot())
        RemotePrefs.serviceListeners.add(serviceListener)
        showTab(0)
    }

    override fun onResume() {
        super.onResume()
        refreshAll()
    }

    override fun onDestroy() {
        RemotePrefs.serviceListeners.remove(serviceListener)
        super.onDestroy()
    }

    private fun l(zh: String, en: String): String = Loc.s(zh, en)

    private fun toast(msg: String) = toastTop(msg)

    private fun publishNote(): String =
        if (RemotePrefs.service != null) "" else l("（未连接 LSPosed，重新打开本应用后会自动补同步）", " (LSPosed not connected; will sync after reopening the app)")

    private fun labelOf(pkg: String): String = labelCache.getOrPut(pkg) {
        try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (t: Throwable) {
            pkg
        }
    }

    private fun iconOf(pkg: String): Drawable? = iconCache.getOrPut(pkg) {
        try {
            packageManager.getApplicationIcon(pkg)
        } catch (t: Throwable) {
            null
        }
    }

    private fun buildRoot(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
        }
        root.addView(buildHeader())

        contentHost = SwipePagerLayout(this).apply {
            onPageChanged = { index -> updateTabUi(index) }
            onSettled = { contentHost.postDelayed({ refreshForPage(contentHost.currentIndex()) }, 48) }
        }
        root.addView(contentHost, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        generalPage = buildGeneralPage()
        routePage = buildRoutePage()
        singlePage = buildSinglePage()
        contentHost.addPage(generalPage)
        contentHost.addPage(routePage)
        contentHost.addPage(singlePage)

        root.addView(buildBottomBar())
        return root
    }

    private fun buildHeader(): View {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(42), dp(14), dp(6))
        }
        val statusBtn = ImageView(this).apply {
            setImageResource(R.drawable.ic_exit)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            setOnClickListener { showStatusDialog() }
        }
        header.addView(statusBtn, LinearLayout.LayoutParams(dp(42), dp(42)))
        return header
    }

    private fun buildBottomBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundedBg(Ui.CARD, 26)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            elevation = dp(3).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16), dp(2), dp(16), dp(14)) }
        }
        val tabs = listOf(
            l("通配", "General") to R.drawable.ic_tab_general,
            l("分流", "Route") to R.drawable.ic_tab_route,
            l("定制", "Custom") to R.drawable.ic_tab_single
        )
        for ((i, tab) in tabs.withIndex()) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(4), 0, dp(4))
                isClickable = true
                setOnClickListener { showTab(i) }
            }
            val icon = ImageView(this).apply {
                setImageResource(tab.second)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val label = TextView(this).apply {
                text = tab.first
                textSize = 13f
                gravity = Gravity.CENTER
                includeFontPadding = false
                setPadding(0, dp(5), 0, 0)
            }
            item.addView(icon, LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            })
            item.addView(label, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER_HORIZONTAL })
            bar.addView(item, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                gravity = Gravity.CENTER_VERTICAL
            })
            tabIcons.add(icon)
            tabLabels.add(label)
        }
        return bar
    }

    private fun showTab(index: Int) {
        contentHost.setPage(index)
    }

    private fun updateTabUi(index: Int) {
        for (i in tabIcons.indices) {
            val color = if (i == index) Ui.TEXT else Ui.GRAY
            tabIcons[i].setColorFilter(color)
            tabLabels[i].setTextColor(color)
            tabLabels[i].setTypeface(if (i == index) Typeface.DEFAULT_BOLD else Typeface.DEFAULT)
        }
    }
    private fun refreshAll() {
        refreshGeneralPage()
        loadRouteApps()
        loadSingleApps()
    }

    private fun refreshForPage(index: Int) {
        when (index) {
            0 -> refreshGeneralPage()
            1 -> loadRouteApps()
            2 -> loadSingleApps()
        }
    }

    private fun buildGeneralPage(): View {
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(16))
        }
        scroll.addView(box)

        val entry = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(Ui.CARD, 22)
            setPadding(dp(18), dp(14), dp(14), dp(14))
            isClickable = true
            setOnClickListener { showGeneralAppsDialog() }
        }
        val entryCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        entryCol.addView(TextView(this).apply {
            text = l("通配列表", "General List")
            textSize = 15f
            setTextColor(Ui.TEXT)
            setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
        })
        entry.addView(entryCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        generalCountTv = TextView(this).apply {
            text = l("0 个", "0 apps")
            textSize = 14f
            setTextColor(Ui.TEXT_SOFT)
            includeFontPadding = false
        }
        entry.addView(generalCountTv)
        entry.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron)
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { leftMargin = dp(4) }
        })
        box.addView(entry, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(14)
            bottomMargin = dp(16)
        })

        box.addView(TextView(this).apply {
            text = l("通配设置", "General Settings")
            textSize = 19f
            setTextColor(Ui.TEXT)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(6), dp(2), 0, dp(10))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(Ui.CARD, 24)
            setPadding(0, dp(4), 0, dp(4))
        }
        val cats = SpoofSchema.groups
        for ((i, cat) in cats.withIndex()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(20), dp(15), dp(14), dp(15))
                isClickable = true
                setOnClickListener { openGeneralCategory(cat) }
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(TextView(this).apply {
                text = SpoofSchema.catLabel(cat)
                textSize = 16f
                setTextColor(Ui.TEXT)
            })
            val summary = TextView(this).apply {
                text = l("未配置", "Not configured")
                textSize = 12f
                setTextColor(Ui.MUTED)
                setPadding(0, dp(3), 0, 0)
            }
            col.addView(summary)
            generalSummary[cat] = summary
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron)
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
            })
            card.addView(row)
            if (i < cats.size - 1) {
                card.addView(View(this).apply {
                    setBackgroundColor(Ui.LINE)
                }, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
                ).apply { setMargins(dp(20), 0, dp(14), 0) })
            }
        }
        box.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        return scroll
    }

    private fun refreshGeneralPage() {
        val count = SpoofStore.generalSet(this).size
        generalCountTv.text = l("$count 个", "$count apps")
        val fields = SpoofStore.generalFields(this)
        for (cat in SpoofSchema.groups) {
            val defs = SpoofSchema.fieldsOf(cat)
            val n = defs.count { fields[it.key].orEmpty().isNotEmpty() }
            val tv = generalSummary[cat] ?: continue
            tv.text = if (n == 0) l("未配置", "Not configured") else {
                val extra = when (cat) {
                    SpoofSchema.CAT_MODEL -> {
                        val b = fields["brand"].orEmpty()
                        val m = fields["model"].orEmpty()
                        if (m.isNotEmpty()) " · $b $m" else ""
                    }
                    SpoofSchema.CAT_CARRIER -> fields["sim_operator_name"]?.let { " · $it" } ?: ""
                    SpoofSchema.CAT_GPS -> {
                        val la = fields["gps_lat"].orEmpty()
                        val lo = fields["gps_lon"].orEmpty()
                        if (la.isNotEmpty() && lo.isNotEmpty()) " · $la, $lo" else ""
                    }
                    else -> ""
                }
                "已配置 $n 项$extra".let { l(it, "Configured ($n)$extra") }
            }
        }
    }

    private fun openGeneralCategory(category: String) {
        CategoryEditor(this, category, SpoofStore.generalFields(this)) { fields ->
            SpoofStore.saveGeneralCategory(this, category, fields)
            refreshGeneralPage()
            toast(l("通配库「$category」已保存", "General library \"$category\" saved") + publishNote())
        }.show()
    }

    private fun showGeneralAppsDialog() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(Ui.CARD, 24)
            clipToOutline = true
        }
        lateinit var dialog: android.app.Dialog
        root.addView(makePopupHeader(l("通配列表", "General List")) { dialog.dismiss() })

        val hint = TextView(this).apply {
            textSize = 12f
            setTextColor(Ui.MUTED)
            setPadding(dp(18), 0, dp(18), dp(8))
        }
        root.addView(hint)

        val list = ListView(this).apply { divider = null }
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val empty = TextView(this).apply {
            text = l("暂无应用使用通配库\n\n请到「分流」中把 App 分流到通配库", "No apps use the general library yet\n\nGo to \"Route\" to route apps to the general library")
            textSize = 13f
            setTextColor(Ui.MUTED)
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        root.addView(empty, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val items = ArrayList<AppEntry>()
        lateinit var adapter: BaseAdapter

        fun reload() {
            items.clear()
            for (pkg in SpoofStore.generalSet(this).sortedBy { labelOf(it).lowercase() }) {
                items.add(AppEntry(pkg, labelOf(pkg)))
            }
            hint.text = l("共 ${items.size} 个应用 · 向右滑动应用行可删除（删除后回到分流列表，并清空配置）",
                "${items.size} apps · swipe a row right to delete (returns to Route list and clears config)")
            empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            list.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
            adapter.notifyDataSetChanged()
        }

        adapter = object : BaseAdapter() {
            override fun getCount(): Int = items.size
            override fun getItem(position: Int): Any = items[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val e = items[position]
                val wrap = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                wrap.addView(buildSwipeDeleteRow(
                    icon = iconOf(e.pkg),
                    label = e.label,
                    pkg = e.pkg,
                    statusText = null,
                    statusColor = 0,
                    onClick = { dialog.dismiss() },
                    onDelete = {
                        SpoofStore.unroute(this@MainActivity, e.pkg)
                        toast(l("已移回分流列表，并清空「${e.label}」的配置", "Moved back to Route list and cleared config of \"${e.label}\"") + publishNote())
                        reload()
                        refreshAll()
                    }
                ), LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))

                if (position < items.size - 1) {
                    wrap.addView(View(this@MainActivity).apply {
                        setBackgroundColor(Ui.DIVIDER)
                    }, LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
                    ).apply { setMargins(dp(58), dp(2), dp(12), dp(2)) })
                }
                return wrap
            }
        }
        list.adapter = adapter
        reload()

        dialog = showPopupDialog(this, root, 0.92f, 0.68f)
    }

    private fun buildRoutePage(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
        }
        routeSearch = EditText(this).apply {
            hint = l("模糊匹配：应用名 / 包名", "Search: app name / package")
            textSize = 15f
            setTextColor(Ui.TEXT)
            setHintTextColor(Ui.MUTED)
            isSingleLine = true
            background = roundedBg(Ui.CARD, 22)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            includeFontPadding = false
        }
        root.addView(routeSearch, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        routeConnTv = TextView(this).apply {
            textSize = 12f
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(6), 0)
        }
        root.addView(routeConnTv, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(6)
            bottomMargin = dp(4)
        })

        val host = FrameLayout(this)
        routeList = ListView(this).apply {
            divider = null
            clipToPadding = false
            setPadding(0, 0, 0, dp(8))
        }
        host.addView(routeList, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        routeEmpty = TextView(this).apply {
            textSize = 13f
            setTextColor(Ui.MUTED)
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            visibility = View.GONE
        }
        host.addView(routeEmpty, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER
        ))
        root.addView(host, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        routeAdapter = object : BaseAdapter() {
            override fun getCount(): Int = routeShown.size
            override fun getItem(position: Int): Any = routeShown[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val e = routeShown[position]
                val wrap = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, 0, 0, dp(8))
                }
                val row = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg(Ui.CARD, 18)
                    setPadding(dp(14), dp(12), dp(12), dp(12))
                    isClickable = true
                    setOnClickListener { chooseRoute(e) }
                }
                row.addView(buildIconView(e.pkg), LinearLayout.LayoutParams(dp(38), dp(38)))
                val col = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                col.addView(TextView(this@MainActivity).apply {
                    text = e.label
                    textSize = 15f
                    setTextColor(Ui.TEXT)
                })
                col.addView(TextView(this@MainActivity).apply {
                    text = e.pkg
                    textSize = 11f
                    setTextColor(Ui.MUTED)
                    setPadding(0, dp(2), 0, 0)
                })
                row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = dp(12)
                })
                row.addView(ImageView(this@MainActivity).apply {
                    setImageResource(R.drawable.ic_chevron)
                }, LinearLayout.LayoutParams(dp(18), dp(18)))
                wrap.addView(row, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
                return wrap
            }
        }
        routeList.adapter = routeAdapter

        routeSearch.addTextChangedListener(simpleWatcher { q ->
            routeQuery = q
            applyRouteFilter()
        })
        return root
    }

    private fun loadRouteApps() {
        val scope = RemotePrefs.scopePackages()
        val connected = scope != null
        routeConnTv.text = if (connected) l("LSPosed 已连接", "LSPosed connected") else l("LSPosed 未连接", "LSPosed not connected")
        routeConnTv.setTextColor(if (connected) Ui.GREEN else Ui.RED)

        val base = (scope ?: emptyList())
            .filter { it != packageName && it != "android" && it != "com.android.systemui" }
            .distinct()
        routeScopeCount = base.size
        val routed = HashSet<String>()
        routed.addAll(SpoofStore.generalSet(this))
        routed.addAll(SpoofStore.singleSet(this))
        routeApps = base
            .filter { !routed.contains(it) }
            .map { AppEntry(it, labelOf(it)) }
            .sortedBy { it.label.lowercase() }
        applyRouteFilter()
    }

    private fun applyRouteFilter() {
        val parts = routeQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        routeShown = if (parts.isEmpty()) routeApps else routeApps.filter { e ->
            val hay = (e.label + " " + e.pkg).lowercase()
            parts.all { hay.contains(it) }
        }
        routeAdapter.notifyDataSetChanged()
        if (routeShown.isEmpty()) {
            routeEmpty.visibility = View.VISIBLE
            routeEmpty.text = when {
                routeScopeCount == 0 -> l("请在LSPosed勾选需要配置的应用", "Please enable the target apps in LSPosed scope")
                routeApps.isEmpty() -> l("已在 LSPosed 勾选的应用都已分流", "All apps in LSPosed scope are already routed")
                else -> l("没有匹配「${routeQuery.trim()}」的未分流应用", "No unrouted app matches \"${routeQuery.trim()}\"")
            }
        } else {
            routeEmpty.visibility = View.GONE
        }
    }

    private fun chooseRoute(e: AppEntry) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(Ui.CARD, 24)
            clipToOutline = true
            setPadding(0, 0, 0, dp(16))
        }
        lateinit var dialog: android.app.Dialog
        root.addView(makePopupHeader(l("将「${e.label}」分流到", "Route \"${e.label}\" to")) { dialog.dismiss() })

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
        }
        fun option(title: String, desc: String, onClick: () -> Unit): View =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg(Ui.INPUT_BG, 16, Ui.INPUT_BORDER)
                setPadding(dp(16), dp(14), dp(12), dp(14))
                isClickable = true
                setOnClickListener { onClick() }
                val col = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
                col.addView(TextView(this@MainActivity).apply {
                    text = title
                    textSize = 16f
                    setTextColor(Ui.TEXT)
                    setTypeface(typeface, Typeface.BOLD)
                })
                col.addView(TextView(this@MainActivity).apply {
                    text = desc
                    textSize = 12f
                    setTextColor(Ui.MUTED)
                    setPadding(0, dp(3), 0, 0)
                })
                addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(ImageView(this@MainActivity).apply {
                    setImageResource(R.drawable.ic_chevron)
                }, LinearLayout.LayoutParams(dp(18), dp(18)))
            }

        box.addView(option(l("通配库", "General library"), l("通用模板 · 多个应用共用一份配置", "Shared template · one config for many apps")) {
            dialog.dismiss()
            SpoofStore.routeTo(this, e.pkg, SpoofStore.Route.GENERAL)
            toast(l("「${e.label}」已分流到通配库", "\"${e.label}\" routed to General library") + publishNote())
            refreshAll()
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        box.addView(option(l("定制库", "Custom library"), l("每个应用各自一份专属配置", "Dedicated config per app")) {
            dialog.dismiss()
            SpoofStore.routeTo(this, e.pkg, SpoofStore.Route.SINGLE)
            toast(l("「${e.label}」已分流到定制库，可在「定制」页进行配置", "\"${e.label}\" routed to Custom library, configure it on the Custom tab") + publishNote())
            refreshAll()
        }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        box.addView(makeSoftButton(l("取消", "Cancel")) { dialog.dismiss() }, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })
        root.addView(box)

        dialog = showPopupDialog(this, root, 0.88f, -1f)
    }

    private fun buildSinglePage(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
        }
        singleSearch = EditText(this).apply {
            hint = l("模糊匹配：应用名 / 包名", "Search: app name / package")
            textSize = 15f
            setTextColor(Ui.TEXT)
            setHintTextColor(Ui.MUTED)
            isSingleLine = true
            background = roundedBg(Ui.CARD, 22)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            includeFontPadding = false
        }
        root.addView(singleSearch, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })

        val host = FrameLayout(this)
        singleList = ListView(this).apply {
            divider = null
            clipToPadding = false
            setPadding(0, 0, 0, dp(8))
        }
        host.addView(singleList, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        singleEmpty = TextView(this).apply {
            textSize = 13f
            setTextColor(Ui.MUTED)
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            visibility = View.GONE
        }
        host.addView(singleEmpty, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER
        ))
        root.addView(host, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ).apply { topMargin = dp(10) })

        singleAdapter = object : BaseAdapter() {
            override fun getCount(): Int = singleShown.size
            override fun getItem(position: Int): Any = singleShown[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val e = singleShown[position]
                val wrap = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, 0, 0, dp(8))
                }
                val swipe = buildSwipeDeleteRow(
                    icon = iconOf(e.pkg),
                    label = e.label,
                    pkg = e.pkg,
                    statusText = if (e.configured) l("已配置", "Configured") else l("未配置", "Not configured"),
                    statusColor = if (e.configured) Ui.GREEN else Ui.GRAY,
                    onClick = { showSingleAppDialog(e.pkg, e.label) },
                    onDelete = {
                        SpoofStore.unroute(this@MainActivity, e.pkg)
                        toast(l("已移回分流列表，并清空「${e.label}」的配置", "Moved back to Route list and cleared config of \"${e.label}\"") + publishNote())
                        refreshAll()
                    }
                )
                wrap.addView(swipe, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
                return wrap
            }
        }
        singleList.adapter = singleAdapter

        singleSearch.addTextChangedListener(simpleWatcher { q ->
            singleQuery = q
            applySingleFilter()
        })
        return root
    }

    private fun loadSingleApps() {
        singleApps = SpoofStore.singleSet(this)
            .map { SingleItem(it, labelOf(it), SpoofStore.isSingleConfigured(this, it)) }
            .sortedBy { it.label.lowercase() }
        applySingleFilter()
    }

    private fun applySingleFilter() {
        val parts = singleQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        singleShown = if (parts.isEmpty()) singleApps else singleApps.filter { e ->
            val hay = (e.label + " " + e.pkg).lowercase()
            parts.all { hay.contains(it) }
        }
        singleAdapter.notifyDataSetChanged()
        if (singleShown.isEmpty()) {
            singleEmpty.visibility = View.VISIBLE
            singleEmpty.text = if (singleApps.isEmpty()) {
                "暂无应用分流到定制库\n\n请到「分流」中把 App 分流到定制库".let { l(it, "No apps routed to the custom library\n\nGo to \"Route\" to route apps to the custom library") }
            } else l("没有匹配「${singleQuery.trim()}」的应用", "No app matches \"${singleQuery.trim()}\"")
        } else {
            singleEmpty.visibility = View.GONE
        }
    }

    private fun showSingleAppDialog(pkg: String, label: String) {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(Ui.CARD, 24)
            clipToOutline = true
        }
        lateinit var dialog: android.app.Dialog
        root.addView(makePopupHeader(label) { dialog.dismiss() })
        root.addView(TextView(this).apply {
            text = l("定制库 · $pkg", "Custom library · $pkg")
            textSize = 12f
            setTextColor(Ui.MUTED)
            setPadding(dp(18), 0, dp(18), dp(8))
        })

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), 0, dp(18), dp(14))
        }
        val summaryRefs = HashMap<String, TextView>()

        fun refreshRows() {
            val fields = SpoofStore.singleFields(this@MainActivity, pkg)
            for (cat in SpoofSchema.groups) {
                val defs = SpoofSchema.fieldsOf(cat)
                val n = defs.count { fields[it.key].orEmpty().isNotEmpty() }
                summaryRefs[cat]?.text = if (n == 0) l("未配置", "Not configured") else l("已配置 $n 项", "$n configured")
            }
        }

        for ((i, cat) in SpoofSchema.groups.withIndex()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), dp(14), dp(2), dp(14))
                isClickable = true
                setOnClickListener {
                    CategoryEditor(
                        this@MainActivity, cat, SpoofStore.singleFields(this@MainActivity, pkg)
                    ) { fields ->
                        SpoofStore.saveSingleCategory(this@MainActivity, pkg, cat, fields)
                        refreshRows()
                        loadSingleApps()
                        toast(l("「$label」的「${SpoofSchema.catLabel(cat)}」已保存", "\"${SpoofSchema.catLabel(cat)}\" of \"$label\" saved") + publishNote())
                    }.show()
                }
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(TextView(this).apply {
                text = SpoofSchema.catLabel(cat)
                textSize = 16f
                setTextColor(Ui.TEXT)
            })
            val summary = TextView(this).apply {
                text = l("未配置", "Not configured")
                textSize = 12f
                setTextColor(Ui.MUTED)
                setPadding(0, dp(3), 0, 0)
            }
            summaryRefs[cat] = summary
            col.addView(summary)
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_chevron)
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
            })
            list.addView(row)
            if (i < SpoofSchema.groups.size - 1) {
                list.addView(View(this).apply { setBackgroundColor(Ui.LINE) }, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
                ))
            }
        }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        refreshRows()
        dialog = showPopupDialog(this, root, 0.92f, 0.68f)
        dialog.setOnDismissListener { loadSingleApps() }
    }

    private fun buildIconView(pkg: String): View {
        val d = iconOf(pkg)
        return if (d != null) ImageView(this).apply { setImageDrawable(d) }
        else TextView(this).apply {
            text = labelOf(pkg).take(1)
            textSize = 16f
            setTextColor(Ui.TEXT)
            gravity = Gravity.CENTER
            background = roundedBg(Ui.SOFT_BG, 10)
        }
    }

    private fun buildSwipeDeleteRow(
        icon: Drawable?,
        label: String,
        pkg: String,
        statusText: String?,
        statusColor: Int,
        onClick: () -> Unit,
        onDelete: () -> Unit
    ): SwipeRevealLayout {
        val swipe = SwipeRevealLayout(this)
        val del = TextView(this).apply {
            text = l("删除", "Delete")
            textSize = 14f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
            background = roundedBg(Ui.RED, 18)
            setOnClickListener { onDelete() }
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(Ui.CARD, 18)
            setPadding(dp(14), dp(11), dp(14), dp(11))
            isClickable = true
            setOnClickListener {
                if (!swipe.isOpened()) onClick()
            }
        }
        if (icon != null) {
            content.addView(ImageView(this).apply { setImageDrawable(icon) }, LinearLayout.LayoutParams(dp(38), dp(38)))
        } else {
            content.addView(TextView(this).apply {
                text = label.take(1)
                textSize = 16f
                setTextColor(Ui.TEXT)
                gravity = Gravity.CENTER
                background = roundedBg(Ui.SOFT_BG, 10)
            }, LinearLayout.LayoutParams(dp(38), dp(38)))
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = label
            textSize = 15f
            setTextColor(Ui.TEXT)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        col.addView(TextView(this).apply {
            text = pkg
            textSize = 11f
            setTextColor(Ui.MUTED)
            setPadding(0, dp(2), 0, 0)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        content.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            leftMargin = dp(12)
        })
        if (statusText != null) {
            content.addView(TextView(this).apply {
                text = statusText
                textSize = 13f
                setTextColor(statusColor)
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(8), 0, dp(2), 0)
            })
        }
        swipe.addView(del, ViewGroup.LayoutParams(dp(84), ViewGroup.LayoutParams.MATCH_PARENT))
        swipe.addView(content, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        return swipe
    }

    private fun showStatusDialog() {
        val scope = RemotePrefs.scopePackages()
        val connected = RemotePrefs.service != null
        val general = SpoofStore.generalSet(this)
        val single = SpoofStore.singleSet(this)
        val gFields = SpoofStore.generalFields(this)
        val configuredSingle = single.count { SpoofStore.isSingleConfigured(this, it) }
        val msg = if (Loc.english) buildString {
            append("LSPosed service: ").append(if (connected) "connected" else "not connected").append('\n')
            append("Scoped apps: ").append(if (scope == null) "unknown" else "${scope.size}").append('\n')
            append("General library: ").append("${general.size} apps, ${gFields.size} fields configured").append('\n')
            append("Custom library: ").append("${single.size} apps, $configuredSingle configured").append("\n\n")
            append("How to use:\n")
            append("1. Enable this module in LSPosed manager and tick the apps to spoof (scope).\n")
            append("2. On the \"Route\" tab, assign scoped apps to the \"General library\" or \"Custom library\".\n")
            append("3. Set shared fields for the general library on the \"General\" tab (5 categories: Device Model / Device ID / Network / Carrier / GPS); set per-app config for custom apps on the \"Custom\" tab.\n")
            append("4. Force-stop the target app and reopen it to take effect.\n\n")
            append("Repository:\n")
        } else buildString {
            append("LSPosed 服务：").append(if (connected) "已连接" else "未连接").append('\n')
            append("作用域应用：").append(if (scope == null) "未知" else "${scope.size} 个").append('\n')
            append("通配库：").append("${general.size} 个应用，已配置 ${gFields.size} 项").append('\n')
            append("定制库：").append("${single.size} 个应用，已配置 $configuredSingle 个").append("\n\n")
            append("使用步骤：\n")
            append("1. 在 LSPosed 管理器中启用本模块并勾选需要伪装的应用（作用域）。\n")
            append("2. 到「分流」把作用域内的 App 分配到「通配库」或「定制库」。\n")
            append("3. 在「通配」中设置通用模板（5 个分类：设备型号 / 设备标识 / 网络信息 / 运营商 / GPS定位）；在「定制」中为单个 App 设置独立配置。\n")
            append("4. 强力停止目标应用并重新打开即可生效。\n\n")
            append("项目仓库地址：\n")
        }
        val repoUrl = "https://github.com/yarbtu/DeviceSpoof"

        val linkColor = android.graphics.Color.parseColor("#1E63D0")
        val bodySpanned = android.text.SpannableStringBuilder(msg).apply {
            val start = length
            append(repoUrl)
            setSpan(android.text.style.ForegroundColorSpan(linkColor), start, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(android.text.style.UnderlineSpan(), start, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(android.text.style.URLSpan(repoUrl), start, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(Ui.CARD, 24)
            clipToOutline = true
        }
        lateinit var dialog: android.app.Dialog
        root.addView(makePopupHeader(l("设备伪装 · 运行状态", "Device Spoof · Status")) { dialog.dismiss() })

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        val body = TextView(this).apply {
            text = bodySpanned
            textSize = 13f
            setTextColor(Ui.TEXT_SOFT)
            setLineSpacing(dp(3).toFloat(), 1.15f)
            setPadding(dp(18), dp(4), dp(18), dp(10))
            movementMethod = android.text.method.LinkMovementMethod.getInstance()
            highlightColor = android.graphics.Color.parseColor("#331E63D0")
        }
        scroll.addView(body, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val btns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(16))
        }
        btns.addView(makeSoftButton(l("关闭", "Close"), 14f) { dialog.dismiss() }, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { rightMargin = dp(5) })
        btns.addView(makePrimaryButton(l("重新同步配置", "Re-sync config"), 14f) {
            val ok = SpoofStore.publish(this)
            toast(if (ok) l("已同步到 LSPosed", "Synced to LSPosed") else l("未连接到 LSPosed，重新打开本应用后会自动补同步", "LSPosed not connected; config will sync after reopening the app"))
        }, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { leftMargin = dp(5) })
        root.addView(btns)

        dialog = showPopupDialog(this, root, 0.92f, 0.74f)
    }

    private fun simpleWatcher(onChange: (String) -> Unit): TextWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            onChange(s?.toString().orEmpty())
        }
    }
}