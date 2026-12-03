package com.bondanglangit.mikhmon

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.bottomnavigation.BottomNavigationView
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private enum class Screen { LOGIN, EXPIRED, ROUTERS, WORKSPACE }

    private data class RowItem(
        val id: String,
        val title: String,
        val subtitle: String,
        val badge: String,
        val status: Int, // -1 neutral, 0 offline/disabled, 1 online/enabled
        val raw: JSONObject
    )

    private lateinit var loginContainer: ScrollView
    private lateinit var expiredContainer: LinearLayout
    private lateinit var routersContainer: LinearLayout
    private lateinit var workspaceContainer: LinearLayout

    private lateinit var etUser: EditText
    private lateinit var etPass: EditText
    private lateinit var btnLogin: Button
    private lateinit var loginProgress: ProgressBar

    private lateinit var tvExpiredDesc: TextView
    private lateinit var btnExpiredLogout: Button

    private lateinit var tvRoutersHeader: TextView
    private lateinit var btnLogoutRouters: Button
    private lateinit var swipeRouters: SwipeRefreshLayout
    private lateinit var rvRouters: RecyclerView

    private lateinit var tvWsRouter: TextView
    private lateinit var tvWsHost: TextView
    private lateinit var btnSwitchRouter: Button
    private lateinit var btnWsRefresh: Button
    private lateinit var wsProgress: ProgressBar
    private lateinit var bottomNav: BottomNavigationView

    private lateinit var swipeDash: SwipeRefreshLayout
    private lateinit var tvDashActive: TextView
    private lateinit var tvDashUsers: TextView
    private lateinit var tvDashSales: TextView
    private lateinit var tvDashResource: TextView

    private lateinit var tabUsers: LinearLayout
    private lateinit var etSearchUser: EditText
    private lateinit var btnAddSingleUser: Button
    private lateinit var spFilterProfile: Spinner
    private lateinit var swipeUsers: SwipeRefreshLayout
    private lateinit var rvUsers: RecyclerView

    private lateinit var swipeActive: SwipeRefreshLayout
    private lateinit var rvActive: RecyclerView

    private lateinit var tabGenerate: ScrollView
    private lateinit var spGenProfile: Spinner
    private lateinit var etGenQty: EditText
    private lateinit var etGenLen: EditText
    private lateinit var spGenMode: Spinner
    private lateinit var etGenPrefix: EditText
    private lateinit var etGenTimeLimit: EditText
    private lateinit var etGenComment: EditText
    private lateinit var btnDoGenerate: Button
    private lateinit var genResultCard: LinearLayout
    private lateinit var tvGenResultTitle: TextView
    private lateinit var tvGenResultBody: TextView
    private lateinit var btnCopyVouchers: Button
    private lateinit var btnShareVouchers: Button
    private lateinit var btnPrintVouchers: Button

    private lateinit var tabMenu: LinearLayout
    private lateinit var rvMenu: RecyclerView

    private lateinit var subModuleContainer: LinearLayout
    private lateinit var btnSubBack: Button
    private lateinit var tvSubTitle: TextView
    private lateinit var btnSubAction: Button
    private lateinit var tvSubSummary: TextView
    private lateinit var swipeSub: SwipeRefreshLayout
    private lateinit var rvSub: RecyclerView

    private var currentScreen = Screen.LOGIN
    private var currentUser = ""
    private var currentRole = "user"
    private var currentSession = ""
    private var currentRouterName = ""
    private var currentRouterHost = ""
    private var currentRouterDns = ""
    private var currentTabId = R.id.nav_dashboard
    private var currentSubModule = ""
    private var lastBackPressed = 0L

    private val routerRows = mutableListOf<RowItem>()
    private val allUsers = mutableListOf<RowItem>()
    private val filteredUsers = mutableListOf<RowItem>()
    private val activeRows = mutableListOf<RowItem>()
    private val menuRows = mutableListOf<RowItem>()
    private val subRows = mutableListOf<RowItem>()
    private val profileNames = mutableListOf<String>()
    private val lastGeneratedVouchers = mutableListOf<Pair<String, String>>()
    private var lastGeneratedProfile = ""
    private var lastGeneratedText = ""
    private var printWebView: WebView? = null

    private lateinit var routerAdapter: SimpleRowAdapter
    private lateinit var usersAdapter: SimpleRowAdapter
    private lateinit var activeAdapter: SimpleRowAdapter
    private lateinit var menuAdapter: SimpleRowAdapter
    private lateinit var subAdapter: SimpleRowAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        setupLists()
        setupListeners()
        checkExistingSession()
    }

    private fun bindViews() {
        loginContainer = findViewById(R.id.loginContainer)
        expiredContainer = findViewById(R.id.expiredContainer)
        routersContainer = findViewById(R.id.routersContainer)
        workspaceContainer = findViewById(R.id.workspaceContainer)

        etUser = findViewById(R.id.etUser)
        etPass = findViewById(R.id.etPass)
        btnLogin = findViewById(R.id.btnLogin)
        loginProgress = findViewById(R.id.loginProgress)

        tvExpiredDesc = findViewById(R.id.tvExpiredDesc)
        btnExpiredLogout = findViewById(R.id.btnExpiredLogout)

        tvRoutersHeader = findViewById(R.id.tvRoutersHeader)
        btnLogoutRouters = findViewById(R.id.btnLogoutRouters)
        swipeRouters = findViewById(R.id.swipeRouters)
        rvRouters = findViewById(R.id.rvRouters)

        tvWsRouter = findViewById(R.id.tvWsRouter)
        tvWsHost = findViewById(R.id.tvWsHost)
        btnSwitchRouter = findViewById(R.id.btnSwitchRouter)
        btnWsRefresh = findViewById(R.id.btnWsRefresh)
        wsProgress = findViewById(R.id.wsProgress)
        bottomNav = findViewById(R.id.bottomNav)

        swipeDash = findViewById(R.id.swipeDash)
        tvDashActive = findViewById(R.id.tvDashActive)
        tvDashUsers = findViewById(R.id.tvDashUsers)
        tvDashSales = findViewById(R.id.tvDashSales)
        tvDashResource = findViewById(R.id.tvDashResource)

        tabUsers = findViewById(R.id.tabUsers)
        etSearchUser = findViewById(R.id.etSearchUser)
        btnAddSingleUser = findViewById(R.id.btnAddSingleUser)
        spFilterProfile = findViewById(R.id.spFilterProfile)
        swipeUsers = findViewById(R.id.swipeUsers)
        rvUsers = findViewById(R.id.rvUsers)

        swipeActive = findViewById(R.id.swipeActive)
        rvActive = findViewById(R.id.rvActive)

        tabGenerate = findViewById(R.id.tabGenerate)
        spGenProfile = findViewById(R.id.spGenProfile)
        etGenQty = findViewById(R.id.etGenQty)
        etGenLen = findViewById(R.id.etGenLen)
        spGenMode = findViewById(R.id.spGenMode)
        etGenPrefix = findViewById(R.id.etGenPrefix)
        etGenTimeLimit = findViewById(R.id.etGenTimeLimit)
        etGenComment = findViewById(R.id.etGenComment)
        btnDoGenerate = findViewById(R.id.btnDoGenerate)
        genResultCard = findViewById(R.id.genResultCard)
        tvGenResultTitle = findViewById(R.id.tvGenResultTitle)
        tvGenResultBody = findViewById(R.id.tvGenResultBody)
        btnCopyVouchers = findViewById(R.id.btnCopyVouchers)
        btnShareVouchers = findViewById(R.id.btnShareVouchers)
        btnPrintVouchers = findViewById(R.id.btnPrintVouchers)

        tabMenu = findViewById(R.id.tabMenu)
        rvMenu = findViewById(R.id.rvMenu)

        subModuleContainer = findViewById(R.id.subModuleContainer)
        btnSubBack = findViewById(R.id.btnSubBack)
        tvSubTitle = findViewById(R.id.tvSubTitle)
        btnSubAction = findViewById(R.id.btnSubAction)
        tvSubSummary = findViewById(R.id.tvSubSummary)
        swipeSub = findViewById(R.id.swipeSub)
        rvSub = findViewById(R.id.rvSub)

        etUser.setText(ApiClient.getLastUser(this))
        spGenMode.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf("Voucher (Username = Password)", "Username & Password Berbeda")
        )
    }

    private fun setupLists() {
        routerAdapter = SimpleRowAdapter(routerRows) { openRouter(it) }
        rvRouters.layoutManager = LinearLayoutManager(this)
        rvRouters.adapter = routerAdapter

        usersAdapter = SimpleRowAdapter(filteredUsers) { showUserActions(it) }
        rvUsers.layoutManager = LinearLayoutManager(this)
        rvUsers.adapter = usersAdapter

        activeAdapter = SimpleRowAdapter(activeRows) { confirmKickActive(it) }
        rvActive.layoutManager = LinearLayoutManager(this)
        rvActive.adapter = activeAdapter

        menuAdapter = SimpleRowAdapter(menuRows) { openSubModule(it.id, it.title) }
        rvMenu.layoutManager = LinearLayoutManager(this)
        rvMenu.adapter = menuAdapter

        subAdapter = SimpleRowAdapter(subRows) { onSubItemClick(it) }
        rvSub.layoutManager = LinearLayoutManager(this)
        rvSub.adapter = subAdapter
    }

    private fun setupListeners() {
        btnLogin.setOnClickListener { doLogin() }
        btnExpiredLogout.setOnClickListener { doLogout() }
        btnLogoutRouters.setOnClickListener { doLogout() }

        swipeRouters.setOnRefreshListener { loadRouters() }
        btnSwitchRouter.setOnClickListener { showScreen(Screen.ROUTERS) }
        btnWsRefresh.setOnClickListener { refreshCurrentTab() }

        swipeDash.setOnRefreshListener { loadDashboard() }
        swipeUsers.setOnRefreshListener { loadUsers() }
        swipeActive.setOnRefreshListener { loadActive() }
        swipeSub.setOnRefreshListener { loadSubModuleData() }

        btnAddSingleUser.setOnClickListener { showAddUserDialog() }
        btnDoGenerate.setOnClickListener { doGenerateVouchers() }
        btnCopyVouchers.setOnClickListener { copyToClipboard("Voucher", lastGeneratedText) }
        btnShareVouchers.setOnClickListener { shareText(lastGeneratedText) }
        btnPrintVouchers.setOnClickListener { printVoucherCards(lastGeneratedVouchers, lastGeneratedProfile) }
        btnSubBack.setOnClickListener { closeSubModule() }

        etSearchUser.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { applyUserFilter() }
            override fun afterTextChanged(s: Editable?) {}
        })

        spFilterProfile.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { applyUserFilter() }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        bottomNav.setOnItemSelectedListener { item ->
            switchTab(item.itemId)
            true
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (currentScreen == Screen.WORKSPACE && subModuleContainer.visibility == View.VISIBLE) {
                    closeSubModule()
                } else if (currentScreen == Screen.WORKSPACE) {
                    showScreen(Screen.ROUTERS)
                } else {
                    val now = System.currentTimeMillis()
                    if (now - lastBackPressed < 2000) {
                        finish()
                    } else {
                        lastBackPressed = now
                        toast("Tekan sekali lagi untuk keluar")
                    }
                }
            }
        })
    }

    private fun showScreen(screen: Screen) {
        currentScreen = screen
        loginContainer.visibility = if (screen == Screen.LOGIN) View.VISIBLE else View.GONE
        expiredContainer.visibility = if (screen == Screen.EXPIRED) View.VISIBLE else View.GONE
        routersContainer.visibility = if (screen == Screen.ROUTERS) View.VISIBLE else View.GONE
        workspaceContainer.visibility = if (screen == Screen.WORKSPACE) View.VISIBLE else View.GONE
    }

    private fun checkExistingSession() {
        loginProgress.visibility = View.VISIBLE
        btnLogin.isEnabled = false
        ApiClient.get(this, "me") { res ->
            loginProgress.visibility = View.GONE
            btnLogin.isEnabled = true
            if (res.optBoolean("ok", false)) {
                handleAuthSuccess(res)
            } else {
                showScreen(Screen.LOGIN)
            }
        }
    }

    private fun doLogin() {
        val u = etUser.text.toString().trim()
        val p = etPass.text.toString()
        if (u.isEmpty() || p.isEmpty()) {
            toast("Username dan password wajib diisi")
            return
        }
        loginProgress.visibility = View.VISIBLE
        btnLogin.isEnabled = false
        ApiClient.post(this, "login", mapOf("user" to u, "pass" to p)) { res ->
            loginProgress.visibility = View.GONE
            btnLogin.isEnabled = true
            if (res.optBoolean("ok", false)) {
                ApiClient.saveLastUser(this, u)
                etPass.setText("")
                handleAuthSuccess(res)
            } else {
                toast(res.optString("error", "Login gagal"))
            }
        }
    }

    private fun handleAuthSuccess(res: JSONObject) {
        currentUser = res.optString("user", "")
        currentRole = res.optString("role", "user")
        if (res.optBoolean("expired", false)) {
            val exp = res.optString("expires_at", "-")
            tvExpiredDesc.text = "Halo $currentUser, masa berlaku akun Anda telah habis pada tanggal $exp.\n\nSilakan hubungi Admin untuk memperpanjang masa berlaku akun Anda."
            showScreen(Screen.EXPIRED)
            return
        }
        tvRoutersHeader.text = "BL Mikhmon · $currentUser"
        buildWinboxMenu()
        populateRouters(res.optJSONArray("routers") ?: JSONArray())
        showScreen(Screen.ROUTERS)
    }

    private fun buildWinboxMenu() {
        menuRows.clear()
        val items = mutableListOf(
            RowItem("profiles", "User Profiles", "Lihat, tambah & hapus profile hotspot", "Buka", -1, JSONObject()),
            RowItem("report_today", "Laporan Penjualan Hari Ini", "Daftar voucher terjual & omzet hari ini", "Buka", -1, JSONObject()),
            RowItem("report_month", "Laporan Penjualan Bulan Ini", "Rekap transaksi & omzet bulan berjalan", "Buka", -1, JSONObject()),
            RowItem("hosts", "Hotspot Hosts", "Daftar perangkat terhubung di hotspot", "Buka", -1, JSONObject()),
            RowItem("cookies", "Hotspot Cookies", "Daftar cookie sesi login hotspot", "Buka", -1, JSONObject()),
            RowItem("bindings", "IP Bindings", "Bypass / block MAC & IP address", "Buka", -1, JSONObject()),
            RowItem("logs", "Hotspot Log", "Log aktivitas login & hotspot MikroTik", "Buka", -1, JSONObject()),
            RowItem("dhcp", "DHCP Leases", "Daftar IP DHCP server MikroTik", "Buka", -1, JSONObject()),
            RowItem("traffic", "Traffic Interface", "Pantau kecepatan TX/RX interface router", "Buka", -1, JSONObject()),
            RowItem("scheduler", "System Scheduler", "Lihat, aktifkan/nonaktifkan & hapus scheduler", "Buka", -1, JSONObject()),
            RowItem("ppp_secrets", "PPP Secrets", "Kelola akun PPPoE / PPTP / L2TP", "Buka", -1, JSONObject()),
            RowItem("ppp_profiles", "PPP Profiles", "Lihat, tambah & hapus profile PPP", "Buka", -1, JSONObject()),
            RowItem("ppp_active", "PPP Active", "Daftar koneksi PPP yang sedang aktif", "Buka", -1, JSONObject()),
            RowItem("bulk_delete_comment", "Hapus Voucher by Comment", "Hapus banyak voucher berdasarkan komentar", "Aksi", 0, JSONObject()),
            RowItem("bulk_delete_expired", "Hapus Voucher Expired", "Bersihkan voucher yang masa aktifnya habis", "Aksi", 0, JSONObject())
        )
        if (currentRole == "admin") {
            items.add(RowItem("admin_users", "Kelola User Web (Admin)", "Tambah, edit masa berlaku & hapus user", "Admin", 1, JSONObject()))
            items.add(RowItem("weblog", "Log Web (Admin)", "Riwayat login dan perubahan data", "Admin", 1, JSONObject()))
        }
        items.add(RowItem("changepass", "Ganti Password Akun", "Ubah password login BL Mikhmon Anda", "Buka", -1, JSONObject()))
        items.add(RowItem("reboot", "Reboot Router", "Restart router MikroTik yang aktif", "System", 0, JSONObject()))
        menuRows.addAll(items)
        menuAdapter.notifyDataSetChanged()
    }

    private fun doLogout() {
        ApiClient.get(this, "logout") {
            ApiClient.clearSession(this)
            showScreen(Screen.LOGIN)
        }
    }

    private fun loadRouters() {
        swipeRouters.isRefreshing = true
        ApiClient.get(this, "routers") { res ->
            swipeRouters.isRefreshing = false
            if (res.optBoolean("ok", false)) {
                populateRouters(res.optJSONArray("routers") ?: JSONArray())
            } else {
                toast(res.optString("error", "Gagal memuat router"))
            }
        }
    }

    private fun populateRouters(arr: JSONArray) {
        routerRows.clear()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val sess = obj.optString("session")
            val name = obj.optString("name", sess)
            val host = obj.optString("host", "")
            routerRows.add(RowItem(sess, name, "$sess · $host", "Cek...", -1, obj))
        }
        routerAdapter.notifyDataSetChanged()

        for (idx in routerRows.indices) {
            val sess = routerRows[idx].id
            ApiClient.get(this, "router_status", mapOf("session" to sess)) { st ->
                if (idx < routerRows.size && routerRows[idx].id == sess) {
                    val online = st.optBoolean("online", false)
                    val old = routerRows[idx]
                    routerRows[idx] = old.copy(
                        badge = if (online) "Online" else "Offline",
                        status = if (online) 1 else 0
                    )
                    routerAdapter.notifyItemChanged(idx)
                }
            }
        }
    }

    private fun openRouter(item: RowItem) {
        currentSession = item.id
        currentRouterName = item.title
        currentRouterHost = item.raw.optString("host", "")
        currentRouterDns = item.raw.optString("dns", "")
        tvWsRouter.text = currentRouterName
        tvWsHost.text = "$currentSession · $currentRouterHost"
        allUsers.clear()
        filteredUsers.clear()
        activeRows.clear()
        subRows.clear()
        genResultCard.visibility = View.GONE
        subModuleContainer.visibility = View.GONE
        showScreen(Screen.WORKSPACE)
        bottomNav.selectedItemId = R.id.nav_dashboard
        switchTab(R.id.nav_dashboard)
        loadProfiles()
    }

    private fun switchTab(tabId: Int) {
        currentTabId = tabId
        subModuleContainer.visibility = View.GONE
        swipeDash.visibility = if (tabId == R.id.nav_dashboard) View.VISIBLE else View.GONE
        tabUsers.visibility = if (tabId == R.id.nav_users) View.VISIBLE else View.GONE
        swipeActive.visibility = if (tabId == R.id.nav_active) View.VISIBLE else View.GONE
        tabGenerate.visibility = if (tabId == R.id.nav_generate) View.VISIBLE else View.GONE
        tabMenu.visibility = if (tabId == R.id.nav_menu) View.VISIBLE else View.GONE
        refreshCurrentTab()
    }

    private fun refreshCurrentTab() {
        if (subModuleContainer.visibility == View.VISIBLE) {
            loadSubModuleData()
            return
        }
        when (currentTabId) {
            R.id.nav_dashboard -> loadDashboard()
            R.id.nav_users -> loadUsers()
            R.id.nav_active -> loadActive()
            R.id.nav_generate -> if (profileNames.isEmpty()) loadProfiles()
        }
    }

    private fun openSubModule(id: String, title: String) {
        if (id == "changepass") {
            showChangePasswordDialog()
            return
        }
        if (id == "bulk_delete_comment") {
            val et = EditText(this).apply { hint = "Komentar voucher (mis: vc-123-12.03.26)" }
            AlertDialog.Builder(this)
                .setTitle("Hapus Voucher by Comment")
                .setView(LinearLayout(this).apply { setPadding(48, 20, 48, 10); addView(et) })
                .setPositiveButton("Hapus") { _, _ ->
                    val c = et.text.toString().trim()
                    if (c.isEmpty()) { toast("Komentar wajib diisi"); return@setPositiveButton }
                    wsProgress.visibility = View.VISIBLE
                    ApiClient.post(this, "remove_users_by_comment", mapOf("session" to currentSession, "comment" to c)) { res ->
                        wsProgress.visibility = View.GONE
                        toast(if (res.optBoolean("ok", false)) "${res.optInt("removed", 0)} voucher dihapus" else res.optString("error", "Gagal"))
                    }
                }
                .setNegativeButton("Batal", null).show()
            return
        }
        if (id == "bulk_delete_expired") {
            AlertDialog.Builder(this)
                .setTitle("Hapus Semua Voucher Expired?")
                .setMessage("Voucher dengan limit-uptime 1s (expired) akan dihapus dari MikroTik.")
                .setPositiveButton("Hapus") { _, _ ->
                    wsProgress.visibility = View.VISIBLE
                    ApiClient.post(this, "remove_expired_users", mapOf("session" to currentSession)) { res ->
                        wsProgress.visibility = View.GONE
                        toast(if (res.optBoolean("ok", false)) "${res.optInt("removed", 0)} voucher expired dihapus" else res.optString("error", "Gagal"))
                    }
                }
                .setNegativeButton("Batal", null).show()
            return
        }
        if (id == "reboot") {
            AlertDialog.Builder(this)
                .setTitle("Reboot $currentRouterName?")
                .setMessage("Router MikroTik akan di-restart.")
                .setPositiveButton("Reboot") { _, _ ->
                    ApiClient.post(this, "system_power", mapOf("session" to currentSession, "op" to "reboot")) { res ->
                        toast(if (res.optBoolean("ok", false)) "Perintah reboot dikirim" else res.optString("error", "Gagal"))
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
            return
        }
        currentSubModule = id
        tvSubTitle.text = title
        tabMenu.visibility = View.GONE
        subModuleContainer.visibility = View.VISIBLE
        tvSubSummary.visibility = View.GONE
        btnSubAction.visibility = when (id) {
            "profiles", "bindings", "admin_users", "ppp_secrets", "ppp_profiles" -> View.VISIBLE
            else -> View.GONE
        }
        btnSubAction.setOnClickListener {
            when (currentSubModule) {
                "profiles" -> showAddProfileDialog()
                "bindings" -> showAddBindingDialog()
                "admin_users" -> showAdminUserDialog(null)
                "ppp_secrets" -> showAddPppSecretDialog()
                "ppp_profiles" -> showAddPppProfileDialog()
            }
        }
        loadSubModuleData()
    }

    private fun closeSubModule() {
        subModuleContainer.visibility = View.GONE
        if (currentTabId == R.id.nav_menu) {
            tabMenu.visibility = View.VISIBLE
        }
    }

    private fun loadSubModuleData() {
        wsProgress.visibility = View.VISIBLE
        swipeSub.isRefreshing = true
        subRows.clear()
        subAdapter.notifyDataSetChanged()
        tvSubSummary.visibility = View.GONE

        when (currentSubModule) {
            "profiles" -> {
                ApiClient.get(this, "profiles_full", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("profiles") ?: return@get
                    for (i in 0 until arr.length()) {
                        val p = arr.getJSONObject(i)
                        val price = p.optString("price")
                        val valStr = p.optString("validity")
                        val sub = "Rate: ${p.optString("rate_limit").ifEmpty { "-" }} · Shared: ${p.optString("shared_users")}" +
                            if (valStr.isNotEmpty()) " · Masa: $valStr" else ""
                        subRows.add(RowItem(p.optString("id"), p.optString("name"), sub, if (price.isNotEmpty()) "Rp $price" else "Profile", 1, p))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "report_today", "report_month" -> {
                val period = if (currentSubModule == "report_today") "today" else "month"
                ApiClient.get(this, "selling_report", mapOf("session" to currentSession, "period" to period)) { res ->
                    finishSubLoad(res)
                    if (!res.optBoolean("ok", false)) return@get
                    val curr = res.optString("currency", "Rp")
                    val nf = NumberFormat.getNumberInstance(Locale("id", "ID"))
                    val totalStr = nf.format(res.optDouble("total", 0.0).toLong())
                    tvSubSummary.text = "Total: ${res.optInt("count", 0)} voucher · $curr $totalStr"
                    tvSubSummary.visibility = View.VISIBLE
                    val arr = res.optJSONArray("items") ?: return@get
                    for (i in 0 until arr.length()) {
                        val it = arr.getJSONObject(i)
                        val pStr = nf.format(it.optDouble("price", 0.0).toLong())
                        subRows.add(RowItem("$i", it.optString("user"), "${it.optString("date")} ${it.optString("time")} · ${it.optString("profile")}", "$curr $pStr", 1, it))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "hosts" -> {
                ApiClient.get(this, "hosts", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("hosts") ?: return@get
                    for (i in 0 until arr.length()) {
                        val h = arr.getJSONObject(i)
                        val st = if (h.optBoolean("authorized")) "Auth" else if (h.optBoolean("bypassed")) "Bypass" else "Host"
                        subRows.add(RowItem(h.optString("id"), h.optString("address"), "${h.optString("mac")} · ${h.optString("server")}", st, if (h.optBoolean("authorized")) 1 else -1, h))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "cookies" -> {
                ApiClient.get(this, "cookies", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("cookies") ?: return@get
                    for (i in 0 until arr.length()) {
                        val c = arr.getJSONObject(i)
                        subRows.add(RowItem(c.optString("id"), c.optString("user"), "${c.optString("mac")} · Sisa: ${c.optString("expires_in")}", "Hapus", 1, c))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "bindings" -> {
                ApiClient.get(this, "bindings", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("bindings") ?: return@get
                    for (i in 0 until arr.length()) {
                        val b = arr.getJSONObject(i)
                        val dis = b.optBoolean("disabled", false)
                        val t = b.optString("mac").ifEmpty { b.optString("address") }.ifEmpty { "Binding" }
                        subRows.add(RowItem(b.optString("id"), t, "Type: ${b.optString("type")} · IP: ${b.optString("address")} · ${b.optString("comment")}", if (dis) "Off" else b.optString("type"), if (dis) 0 else 1, b))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "logs" -> {
                ApiClient.get(this, "logs", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("logs") ?: return@get
                    for (i in 0 until arr.length()) {
                        val l = arr.getJSONObject(i)
                        subRows.add(RowItem("$i", l.optString("message"), "${l.optString("time")} · ${l.optString("topics")}", "", -1, l))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "dhcp" -> {
                ApiClient.get(this, "dhcp_leases", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("leases") ?: return@get
                    for (i in 0 until arr.length()) {
                        val d = arr.getJSONObject(i)
                        val bound = d.optString("status") == "bound"
                        subRows.add(RowItem("$i", "${d.optString("address")} (${d.optString("host_name").ifEmpty { "-" }})", "${d.optString("mac")} · ${d.optString("server")}", d.optString("status"), if (bound) 1 else -1, d))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "traffic" -> loadTrafficSub("")
            "scheduler" -> {
                ApiClient.get(this, "scheduler", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("scheduler") ?: return@get
                    for (i in 0 until arr.length()) {
                        val s = arr.getJSONObject(i)
                        val dis = s.optBoolean("disabled", false)
                        subRows.add(RowItem(s.optString("id"), s.optString("name"), "Interval: ${s.optString("interval")} · Next: ${s.optString("next_run")}", if (dis) "Off" else "Aktif", if (dis) 0 else 1, s))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "ppp_secrets" -> {
                ApiClient.get(this, "ppp_secrets", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("secrets") ?: return@get
                    for (i in 0 until arr.length()) {
                        val s = arr.getJSONObject(i)
                        val dis = s.optBoolean("disabled", false)
                        subRows.add(RowItem(s.optString("id"), s.optString("name"), "Service: ${s.optString("service")} · Profile: ${s.optString("profile")} · IP: ${s.optString("remote_address").ifEmpty { "-" }}", if (dis) "Off" else "Aktif", if (dis) 0 else 1, s))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "ppp_profiles" -> {
                ApiClient.get(this, "ppp_profiles", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("profiles") ?: return@get
                    for (i in 0 until arr.length()) {
                        val p = arr.getJSONObject(i)
                        subRows.add(RowItem(p.optString("id"), p.optString("name"), "Rate: ${p.optString("rate_limit").ifEmpty { "-" }} · Local: ${p.optString("local_address").ifEmpty { "-" }}", "Profile", 1, p))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "ppp_active" -> {
                ApiClient.get(this, "ppp_active", mapOf("session" to currentSession)) { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("active") ?: return@get
                    for (i in 0 until arr.length()) {
                        val a = arr.getJSONObject(i)
                        subRows.add(RowItem(a.optString("id"), a.optString("name"), "${a.optString("address")} · ${a.optString("service")} · Up: ${a.optString("uptime")}", "Kick", 1, a))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "weblog" -> {
                ApiClient.get(this, "weblog") { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("logs") ?: return@get
                    for (i in 0 until arr.length()) {
                        val l = arr.getJSONObject(i)
                        subRows.add(RowItem("$i", "${l.optString("user")} · ${l.optString("aksi")}", "${l.optString("t")} · ${l.optString("detail")}\nIP: ${l.optString("ip")}", "", -1, l))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
            "admin_users" -> {
                ApiClient.get(this, "admin_users") { res ->
                    finishSubLoad(res)
                    val arr = res.optJSONArray("users") ?: return@get
                    val avail = res.optJSONArray("available_routers") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val u = arr.getJSONObject(i)
                        u.put("_avail", avail)
                        val exp = u.optString("expires_at")
                        val expired = u.optBoolean("expired", false)
                        val badge = if (u.optString("role") == "admin" || exp.isEmpty()) "Selamanya" else if (expired) "Habis ($exp)" else "s/d $exp"
                        val rArr = u.optJSONArray("routers") ?: JSONArray()
                        val rList = (0 until rArr.length()).joinToString(", ") { rArr.getString(it) }
                        subRows.add(RowItem(u.optString("username"), "${u.optString("username")} (${u.optString("role")})", "Router: ${rList.ifEmpty { "Semua" }}", badge, if (expired) 0 else 1, u))
                    }
                    subAdapter.notifyDataSetChanged()
                }
            }
        }
    }

    private fun loadTrafficSub(iface: String) {
        val params = mutableMapOf("session" to currentSession)
        if (iface.isNotEmpty()) params["iface"] = iface
        ApiClient.get(this, "traffic", params) { res ->
            finishSubLoad(res)
            if (!res.optBoolean("ok", false)) return@get
            val cur = res.optString("iface", "")
            tvSubSummary.text = "Interface: $cur   |   TX: ${res.optString("tx")}   |   RX: ${res.optString("rx")}"
            tvSubSummary.visibility = View.VISIBLE
            subRows.clear()
            val arr = res.optJSONArray("interfaces") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val n = arr.getString(i)
                subRows.add(RowItem(n, n, "Tap untuk pantau TX/RX interface ini", if (n == cur) "Aktif" else "Pilih", if (n == cur) 1 else -1, JSONObject().put("iface", n)))
            }
            subAdapter.notifyDataSetChanged()
        }
    }

    private fun finishSubLoad(res: JSONObject) {
        wsProgress.visibility = View.GONE
        swipeSub.isRefreshing = false
        if (!res.optBoolean("ok", false)) {
            toast(res.optString("error", "Gagal memuat data"))
        }
    }

    private fun onSubItemClick(item: RowItem) {
        when (currentSubModule) {
            "profiles" -> {
                AlertDialog.Builder(this)
                    .setTitle("Hapus profile ${item.title}?")
                    .setPositiveButton("Hapus") { _, _ -> performUserAction("remove_profile", item.id) { loadSubModuleData(); loadProfiles() } }
                    .setNegativeButton("Batal", null).show()
            }
            "hosts" -> {
                AlertDialog.Builder(this)
                    .setTitle("Hapus host ${item.title}?")
                    .setPositiveButton("Hapus") { _, _ -> performUserAction("remove_host", item.id) { loadSubModuleData() } }
                    .setNegativeButton("Batal", null).show()
            }
            "cookies" -> {
                AlertDialog.Builder(this)
                    .setTitle("Hapus cookie ${item.title}?")
                    .setPositiveButton("Hapus") { _, _ -> performUserAction("remove_cookie", item.id) { loadSubModuleData() } }
                    .setNegativeButton("Batal", null).show()
            }
            "bindings" -> {
                val dis = item.raw.optBoolean("disabled", false)
                val toggleOp = if (dis) "enable_binding" else "disable_binding"
                val toggleLbl = if (dis) "Aktifkan" else "Nonaktifkan"
                AlertDialog.Builder(this)
                    .setTitle(item.title)
                    .setItems(arrayOf(toggleLbl, "Hapus Binding")) { _, w ->
                        if (w == 0) performUserAction(toggleOp, item.id) { loadSubModuleData() }
                        else performUserAction("remove_binding", item.id) { loadSubModuleData() }
                    }.show()
            }
            "traffic" -> loadTrafficSub(item.id)
            "scheduler" -> {
                val dis = item.raw.optBoolean("disabled", false)
                val toggleOp = if (dis) "enable_scheduler" else "disable_scheduler"
                val toggleLbl = if (dis) "Aktifkan" else "Nonaktifkan"
                AlertDialog.Builder(this)
                    .setTitle(item.title)
                    .setItems(arrayOf(toggleLbl, "Hapus Scheduler")) { _, w ->
                        if (w == 0) performUserAction(toggleOp, item.id) { loadSubModuleData() }
                        else performUserAction("remove_scheduler", item.id) { loadSubModuleData() }
                    }.show()
            }
            "ppp_secrets" -> {
                val dis = item.raw.optBoolean("disabled", false)
                val toggleOp = if (dis) "enable_pppsecret" else "disable_pppsecret"
                val toggleLbl = if (dis) "Aktifkan" else "Nonaktifkan"
                AlertDialog.Builder(this)
                    .setTitle(item.title)
                    .setItems(arrayOf(toggleLbl, "Hapus PPP Secret")) { _, w ->
                        if (w == 0) performUserAction(toggleOp, item.id) { loadSubModuleData() }
                        else performUserAction("remove_pppsecret", item.id) { loadSubModuleData() }
                    }.show()
            }
            "ppp_profiles" -> {
                AlertDialog.Builder(this)
                    .setTitle("Hapus PPP Profile ${item.title}?")
                    .setPositiveButton("Hapus") { _, _ -> performUserAction("remove_pprofile", item.id) { loadSubModuleData() } }
                    .setNegativeButton("Batal", null).show()
            }
            "ppp_active" -> {
                AlertDialog.Builder(this)
                    .setTitle("Putuskan PPP ${item.title}?")
                    .setPositiveButton("Putuskan") { _, _ -> performUserAction("kick_pactive", item.id) { loadSubModuleData() } }
                    .setNegativeButton("Batal", null).show()
            }
            "admin_users" -> showAdminUserDialog(item.raw)
        }
    }

    private fun loadDashboard() {
        wsProgress.visibility = View.VISIBLE
        ApiClient.get(this, "dashboard", mapOf("session" to currentSession)) { res ->
            wsProgress.visibility = View.GONE
            swipeDash.isRefreshing = false
            if (!res.optBoolean("ok", false)) {
                toast(res.optString("error", "Gagal memuat dashboard"))
                return@get
            }
            tvDashActive.text = res.optInt("active_count", 0).toString()
            tvDashUsers.text = res.optInt("users_count", 0).toString()
            val curr = res.optString("currency", "Rp")
            val nf = NumberFormat.getNumberInstance(Locale("id", "ID"))
            val todayInc = nf.format(res.optDouble("today_income", 0.0).toLong())
            val monthInc = nf.format(res.optDouble("month_income", 0.0).toLong())
            tvDashSales.text =
                "Hari ini: ${res.optInt("today_vcr", 0)} vcr · $curr $todayInc\n" +
                "Bulan ini: ${res.optInt("month_vcr", 0)} vcr · $curr $monthInc"

            tvDashResource.text =
                "Identity: ${res.optString("identity")}\n" +
                "Board / Model: ${res.optString("board")} (${res.optString("model")})\n" +
                "RouterOS: ${res.optString("version")}\n" +
                "CPU Load: ${res.optInt("cpu_load")}% · Free RAM: ${res.optString("free_memory")}\n" +
                "Uptime: ${res.optString("uptime")}"
        }
    }

    private fun loadProfiles() {
        ApiClient.get(this, "profiles", mapOf("session" to currentSession)) { res ->
            if (!res.optBoolean("ok", false)) return@get
            val arr = res.optJSONArray("profiles") ?: return@get
            profileNames.clear()
            for (i in 0 until arr.length()) {
                val n = arr.getJSONObject(i).optString("name")
                if (n.isNotEmpty()) profileNames.add(n)
            }
            val filterList = listOf("Semua Profile") + profileNames
            spFilterProfile.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, filterList)
            spGenProfile.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, profileNames)
        }
    }

    private fun loadUsers() {
        wsProgress.visibility = View.VISIBLE
        ApiClient.get(this, "users", mapOf("session" to currentSession)) { res ->
            wsProgress.visibility = View.GONE
            swipeUsers.isRefreshing = false
            if (!res.optBoolean("ok", false)) {
                toast(res.optString("error", "Gagal memuat user"))
                return@get
            }
            val arr = res.optJSONArray("users") ?: JSONArray()
            allUsers.clear()
            for (i in 0 until arr.length()) {
                val u = arr.getJSONObject(i)
                val name = u.optString("name")
                val prof = u.optString("profile")
                val uptime = u.optString("uptime")
                val disabled = u.optBoolean("disabled", false)
                val bytes = "${u.optString("bytes_in")} / ${u.optString("bytes_out")}"
                allUsers.add(RowItem(u.optString("id"), name, "Profile: $prof · Up: $uptime · $bytes", if (disabled) "Off" else "Aktif", if (disabled) 0 else 1, u))
            }
            applyUserFilter()
        }
    }

    private fun applyUserFilter() {
        val q = etSearchUser.text.toString().trim().lowercase()
        val selectedProf = spFilterProfile.selectedItem?.toString() ?: "Semua Profile"
        filteredUsers.clear()
        for (item in allUsers) {
            val matchQ = q.isEmpty() || item.title.lowercase().contains(q) || item.subtitle.lowercase().contains(q)
            val matchP = selectedProf == "Semua Profile" || item.raw.optString("profile") == selectedProf
            if (matchQ && matchP) filteredUsers.add(item)
        }
        usersAdapter.notifyDataSetChanged()
    }

    private fun loadActive() {
        wsProgress.visibility = View.VISIBLE
        ApiClient.get(this, "active", mapOf("session" to currentSession)) { res ->
            wsProgress.visibility = View.GONE
            swipeActive.isRefreshing = false
            if (!res.optBoolean("ok", false)) {
                toast(res.optString("error", "Gagal memuat hotspot aktif"))
                return@get
            }
            val arr = res.optJSONArray("active") ?: JSONArray()
            activeRows.clear()
            for (i in 0 until arr.length()) {
                val a = arr.getJSONObject(i)
                activeRows.add(RowItem(a.optString("id"), a.optString("user"), "${a.optString("address")} · ${a.optString("mac")}\nUp: ${a.optString("uptime")} · ${a.optString("bytes_in")} / ${a.optString("bytes_out")}", "Kick", 1, a))
            }
            activeAdapter.notifyDataSetChanged()
        }
    }

    private fun showUserActions(item: RowItem) {
        val u = item.raw
        val name = u.optString("name")
        val pass = u.optString("password")
        val prof = u.optString("profile")
        val disabled = u.optBoolean("disabled", false)
        val toggleLabel = if (disabled) "Aktifkan User" else "Nonaktifkan User"
        val toggleOp = if (disabled) "enable" else "disable"
        val voucherText = if (name == pass || pass.isEmpty()) "Voucher: $name\nProfile: $prof" else "User: $name\nPass: $pass\nProfile: $prof"

        val options = arrayOf("Salin Kode Voucher", "Bagikan (WhatsApp/Lainnya)", "Cetak / PDF Voucher", "Edit User", "Reset Counter", toggleLabel, "Hapus User")
        AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> copyToClipboard("Voucher", voucherText)
                    1 -> shareText(voucherText)
                    2 -> printVoucherCards(listOf(name to pass), prof)
                    3 -> showEditUserDialog(u)
                    4 -> performUserAction("reset_user", item.id) { loadUsers() }
                    5 -> performUserAction(toggleOp, item.id) { loadUsers() }
                    6 -> {
                        AlertDialog.Builder(this)
                            .setTitle("Hapus $name?")
                            .setMessage("Voucher ini akan dihapus dari MikroTik.")
                            .setPositiveButton("Hapus") { _, _ -> performUserAction("remove", item.id) { loadUsers() } }
                            .setNegativeButton("Batal", null)
                            .show()
                    }
                }
            }
            .show()
    }

    private fun confirmKickActive(item: RowItem) {
        AlertDialog.Builder(this)
            .setTitle("Putuskan ${item.title}?")
            .setMessage("Sesi aktif user ini akan di-kick dari hotspot.")
            .setPositiveButton("Putuskan") { _, _ -> performUserAction("kick_active", item.id) { loadActive() } }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun performUserAction(op: String, id: String, onDone: () -> Unit) {
        wsProgress.visibility = View.VISIBLE
        ApiClient.post(this, "user_action", mapOf("session" to currentSession, "op" to op, "id" to id)) { res ->
            wsProgress.visibility = View.GONE
            if (res.optBoolean("ok", false)) {
                toast("Berhasil")
                onDone()
            } else {
                toast(res.optString("error", "Gagal memproses"))
            }
        }
    }

    private fun showEditUserDialog(u: JSONObject) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 10) }
        val etName = EditText(this).apply { hint = "Username"; setText(u.optString("name")) }
        val etPwd = EditText(this).apply { hint = "Password"; setText(u.optString("password")) }
        val spProf = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, profileNames)
            val idx = profileNames.indexOf(u.optString("profile"))
            if (idx >= 0) setSelection(idx)
        }
        val etLimit = EditText(this).apply { hint = "Time limit (mis. 1h)"; setText(u.optString("limit_uptime")) }
        val etComm = EditText(this).apply { hint = "Komentar"; setText(u.optString("comment")) }
        box.addView(etName); box.addView(etPwd); box.addView(spProf); box.addView(etLimit); box.addView(etComm)

        AlertDialog.Builder(this)
            .setTitle("Edit User: ${u.optString("name")}")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                val n = etName.text.toString().trim()
                if (n.isEmpty()) { toast("Username wajib diisi"); return@setPositiveButton }
                wsProgress.visibility = View.VISIBLE
                ApiClient.post(
                    this,
                    "edit_user",
                    mapOf(
                        "session" to currentSession,
                        "id" to u.optString("id"),
                        "name" to n,
                        "password" to etPwd.text.toString(),
                        "profile" to (spProf.selectedItem?.toString() ?: ""),
                        "timelimit" to etLimit.text.toString().trim(),
                        "comment" to etComm.text.toString().trim()
                    )
                ) { res ->
                    wsProgress.visibility = View.GONE
                    if (res.optBoolean("ok", false)) { toast("User diperbarui"); loadUsers() }
                    else toast(res.optString("error", "Gagal memperbarui user"))
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showAddUserDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 10) }
        val etName = EditText(this).apply { hint = "Username" }
        val etPwd = EditText(this).apply { hint = "Password (samakan untuk voucher)" }
        val spProf = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, profileNames) }
        val etLimit = EditText(this).apply { hint = "Time limit (opsional, mis. 1h)" }
        box.addView(etName); box.addView(etPwd); box.addView(spProf); box.addView(etLimit)

        AlertDialog.Builder(this)
            .setTitle("Tambah User Hotspot")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                val n = etName.text.toString().trim()
                if (n.isEmpty()) { toast("Username wajib diisi"); return@setPositiveButton }
                wsProgress.visibility = View.VISIBLE
                ApiClient.post(
                    this,
                    "add_user",
                    mapOf("session" to currentSession, "name" to n, "password" to etPwd.text.toString(), "profile" to (spProf.selectedItem?.toString() ?: "default"), "timelimit" to etLimit.text.toString().trim())
                ) { res ->
                    wsProgress.visibility = View.GONE
                    if (res.optBoolean("ok", false)) { toast("User $n ditambahkan"); loadUsers() }
                    else toast(res.optString("error", "Gagal menambah user"))
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showAddPppSecretDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 10) }
        val etN = EditText(this).apply { hint = "Username" }
        val etP = EditText(this).apply { hint = "Password" }
        val spSvc = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("pppoe", "any", "pptp", "l2tp", "sstp", "ovpn")) }
        val etProf = EditText(this).apply { hint = "Profile"; setText("default") }
        box.addView(etN); box.addView(etP); box.addView(spSvc); box.addView(etProf)
        AlertDialog.Builder(this)
            .setTitle("Tambah PPP Secret")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                ApiClient.post(this, "add_pppsecret", mapOf("session" to currentSession, "name" to etN.text.toString().trim(), "password" to etP.text.toString(), "service" to (spSvc.selectedItem?.toString() ?: "pppoe"), "profile" to etProf.text.toString().trim())) { res ->
                    if (res.optBoolean("ok", false)) { toast("PPP Secret ditambahkan"); loadSubModuleData() }
                    else toast(res.optString("error", "Gagal"))
                }
            }
            .setNegativeButton("Batal", null).show()
    }

    private fun showAddPppProfileDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 10) }
        val etN = EditText(this).apply { hint = "Nama Profile" }
        val etL = EditText(this).apply { hint = "Local Address (opsional)" }
        val etR = EditText(this).apply { hint = "Remote Address / Pool (opsional)" }
        val etRL = EditText(this).apply { hint = "Rate Limit (mis. 10M/10M)" }
        box.addView(etN); box.addView(etL); box.addView(etR); box.addView(etRL)
        AlertDialog.Builder(this)
            .setTitle("Tambah PPP Profile")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                ApiClient.post(this, "add_pppprofile", mapOf("session" to currentSession, "name" to etN.text.toString().trim(), "local_address" to etL.text.toString().trim(), "remote_address" to etR.text.toString().trim(), "rate_limit" to etRL.text.toString().trim())) { res ->
                    if (res.optBoolean("ok", false)) { toast("PPP Profile ditambahkan"); loadSubModuleData() }
                    else toast(res.optString("error", "Gagal"))
                }
            }
            .setNegativeButton("Batal", null).show()
    }

    private fun showAddProfileDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 10) }
        val etN = EditText(this).apply { hint = "Nama Profile" }
        val etS = EditText(this).apply { hint = "Shared Users (mis. 1)"; setText("1"); inputType = InputType.TYPE_CLASS_NUMBER }
        val etR = EditText(this).apply { hint = "Rate Limit (mis. 2M/2M)" }
        box.addView(etN); box.addView(etS); box.addView(etR)
        AlertDialog.Builder(this)
            .setTitle("Tambah User Profile")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                ApiClient.post(this, "add_profile", mapOf("session" to currentSession, "name" to etN.text.toString().trim(), "shared_users" to etS.text.toString().trim(), "rate_limit" to etR.text.toString().trim())) { res ->
                    if (res.optBoolean("ok", false)) { toast("Profile ditambahkan"); loadSubModuleData(); loadProfiles() }
                    else toast(res.optString("error", "Gagal"))
                }
            }
            .setNegativeButton("Batal", null).show()
    }

    private fun showAddBindingDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 10) }
        val etMac = EditText(this).apply { hint = "MAC Address (mis. AA:BB:CC:DD:EE:FF)" }
        val etAddr = EditText(this).apply { hint = "IP Address (opsional)" }
        val spType = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("bypassed", "regular", "blocked")) }
        val etComm = EditText(this).apply { hint = "Komentar (opsional)" }
        box.addView(etMac); box.addView(etAddr); box.addView(spType); box.addView(etComm)
        AlertDialog.Builder(this)
            .setTitle("Tambah IP Binding")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                ApiClient.post(this, "add_binding", mapOf("session" to currentSession, "mac" to etMac.text.toString().trim(), "address" to etAddr.text.toString().trim(), "type" to (spType.selectedItem?.toString() ?: "bypassed"), "comment" to etComm.text.toString().trim())) { res ->
                    if (res.optBoolean("ok", false)) { toast("IP Binding ditambahkan"); loadSubModuleData() }
                    else toast(res.optString("error", "Gagal"))
                }
            }
            .setNegativeButton("Batal", null).show()
    }

    private fun showAdminUserDialog(existing: JSONObject?) {
        val isEdit = existing != null
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 10) }
        val etU = EditText(this).apply {
            hint = "Username"
            if (isEdit) { setText(existing!!.optString("username")); isEnabled = false }
        }
        val etP = EditText(this).apply { hint = if (isEdit) "Password baru (kosongkan jika tetap)" else "Password" }
        val etExp = EditText(this).apply {
            hint = "Masa berlaku (YYYY-MM-DD, kosong = selamanya)"
            if (isEdit) setText(existing!!.optString("expires_at"))
        }
        val etRouters = EditText(this).apply {
            hint = "Router (pisah koma, mis: luwe-hilir,bumban)"
            if (isEdit) {
                val arr = existing!!.optJSONArray("routers") ?: JSONArray()
                setText((0 until arr.length()).joinToString(",") { arr.getString(it) })
            }
        }
        box.addView(etU); box.addView(etP); box.addView(etExp); box.addView(etRouters)

        val builder = AlertDialog.Builder(this)
            .setTitle(if (isEdit) "Edit User: ${existing!!.optString("username")}" else "Tambah User Web")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                val params = mutableMapOf(
                    "op" to if (isEdit) "edit" else "add",
                    "username" to etU.text.toString().trim(),
                    "password" to etP.text.toString(),
                    "role" to if (isEdit) existing!!.optString("role", "user") else "user",
                    "expires_at" to etExp.text.toString().trim(),
                    "routers" to etRouters.text.toString().trim()
                )
                ApiClient.post(this, "admin_user_save", params) { res ->
                    if (res.optBoolean("ok", false)) { toast("Tersimpan"); loadSubModuleData() }
                    else toast(res.optString("error", "Gagal"))
                }
            }
            .setNegativeButton("Batal", null)

        if (isEdit && existing!!.optString("username") != "admin" && existing.optString("username") != currentUser) {
            builder.setNeutralButton("Hapus") { _, _ ->
                ApiClient.post(this, "admin_user_save", mapOf("op" to "delete", "username" to existing.optString("username"))) { res ->
                    if (res.optBoolean("ok", false)) { toast("User dihapus"); loadSubModuleData() }
                    else toast(res.optString("error", "Gagal"))
                }
            }
        }
        builder.show()
    }

    private fun showChangePasswordDialog() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 10) }
        val etOld = EditText(this).apply { hint = "Password Lama"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val etNew = EditText(this).apply { hint = "Password Baru"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        box.addView(etOld); box.addView(etNew)
        AlertDialog.Builder(this)
            .setTitle("Ganti Password Akun")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                ApiClient.post(this, "change_password", mapOf("old_pass" to etOld.text.toString(), "new_pass" to etNew.text.toString())) { res ->
                    if (res.optBoolean("ok", false)) toast("Password berhasil diubah")
                    else toast(res.optString("error", "Gagal mengubah password"))
                }
            }
            .setNegativeButton("Batal", null).show()
    }

    private fun doGenerateVouchers() {
        val prof = spGenProfile.selectedItem?.toString() ?: "default"
        val qty = etGenQty.text.toString().trim().ifEmpty { "5" }
        val len = etGenLen.text.toString().trim().ifEmpty { "6" }
        val mode = if (spGenMode.selectedItemPosition == 1) "up" else "vc"
        val prefix = etGenPrefix.text.toString().trim()
        val limit = etGenTimeLimit.text.toString().trim()
        val comment = etGenComment.text.toString().trim()

        wsProgress.visibility = View.VISIBLE
        btnDoGenerate.isEnabled = false
        ApiClient.post(
            this,
            "generate_vouchers",
            mapOf("session" to currentSession, "qty" to qty, "mode" to mode, "userl" to len, "prefix" to prefix, "char" to "mix", "profile" to prof, "timelimit" to limit, "comment" to comment)
        ) { res ->
            wsProgress.visibility = View.GONE
            btnDoGenerate.isEnabled = true
            if (!res.optBoolean("ok", false)) {
                toast(res.optString("error", "Gagal generate voucher"))
                return@post
            }
            val arr = res.optJSONArray("vouchers") ?: JSONArray()
            lastGeneratedVouchers.clear()
            lastGeneratedProfile = prof
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                val v = arr.getJSONObject(i)
                val u = v.optString("user")
                val p = v.optString("password")
                lastGeneratedVouchers.add(u to p)
                if (u == p) sb.append("${i + 1}. $u\n") else sb.append("${i + 1}. $u / $p\n")
            }
            lastGeneratedText = "Voucher $currentRouterName ($prof)\n" + sb.toString().trim()
            tvGenResultTitle.text = "Berhasil Generate ${res.optInt("count", arr.length())} Voucher ($prof)"
            tvGenResultBody.text = sb.toString().trim()
            genResultCard.visibility = View.VISIBLE
            toast("${arr.length()} voucher dibuat")
        }
    }

    private fun printVoucherCards(vouchers: List<Pair<String, String>>, profile: String) {
        if (vouchers.isEmpty()) { toast("Tidak ada voucher untuk dicetak"); return }
        val cards = StringBuilder()
        val scripts = StringBuilder()
        for ((idx, vp) in vouchers.withIndex()) {
            val (u, p) = vp
            val cred = if (u == p || p.isEmpty()) "<b>Kode: $u</b>" else "<b>User: $u</b><br/>Pass: $p"
            val qrVal = if (currentRouterDns.isNotEmpty()) "http://$currentRouterDns/login?username=$u&password=$p" else u
            val safeQr = qrVal.replace("'", "")
            cards.append(
                "<div class='card'><div class='hdr'>$currentRouterName · #${idx + 1}</div>" +
                "<div class='row'><canvas id='qr_$idx' width='58' height='58'></canvas>" +
                "<div class='info'><div class='prof'>$profile</div><div class='cred'>$cred</div></div></div></div>"
            )
            scripts.append("if(window.QRious){new QRious({element:document.getElementById('qr_$idx'),value:'$safeQr',size:58});}")
        }
        val html = "<html><head><script src='https://mikhmon.bondanglangit.com/js/qrious.min.js'></script><style>" +
            "body{font-family:sans-serif;margin:10px;}" +
            ".grid{display:flex;flex-wrap:wrap;gap:8px;}" +
            ".card{border:1px solid #222;border-radius:6px;padding:8px;width:210px;page-break-inside:avoid;}" +
            ".hdr{font-size:10px;color:#555;border-bottom:1px solid #ddd;padding-bottom:3px;margin-bottom:5px;}" +
            ".row{display:flex;align-items:center;gap:8px;}" +
            ".prof{font-size:11px;font-weight:bold;margin-bottom:2px;}" +
            ".cred{font-size:13px;font-family:monospace;}" +
            "</style></head><body><div class='grid'>$cards</div><script>$scripts</script></body></html>"

        val wv = WebView(this).apply { settings.javaScriptEnabled = true }
        wv.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
                val job = "BL Mikhmon Voucher ($profile)"
                pm.print(job, wv.createPrintDocumentAdapter(job), PrintAttributes.Builder().build())
                printWebView = null
            }
        }
        printWebView = wv
        wv.loadDataWithBaseURL("https://mikhmon.bondanglangit.com/", html, "text/html", "UTF-8", null)
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        toast("Disalin ke clipboard")
    }

    private fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Bagikan Voucher"))
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private class SimpleRowAdapter(
        private val items: List<RowItem>,
        private val onClick: (RowItem) -> Unit
    ) : RecyclerView.Adapter<SimpleRowAdapter.VH>() {

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val dot: View = v.findViewById(R.id.rowDot)
            val title: TextView = v.findViewById(R.id.rowTitle)
            val subtitle: TextView = v.findViewById(R.id.rowSubtitle)
            val badge: TextView = v.findViewById(R.id.rowBadge)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_list_row, parent, false)
            return VH(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.title.text = item.title
            holder.subtitle.text = item.subtitle
            holder.badge.text = item.badge
            when (item.status) {
                1 -> {
                    holder.dot.setBackgroundResource(android.R.drawable.presence_online)
                    holder.badge.setTextColor(0xFF86EFAC.toInt())
                }
                0 -> {
                    holder.dot.setBackgroundResource(android.R.drawable.presence_busy)
                    holder.badge.setTextColor(0xFFFCA5A5.toInt())
                }
                else -> {
                    holder.dot.setBackgroundResource(android.R.drawable.presence_invisible)
                    holder.badge.setTextColor(0xFF22D3EE.toInt())
                }
            }
            holder.itemView.setOnClickListener { onClick(item) }
        }
    }
}
