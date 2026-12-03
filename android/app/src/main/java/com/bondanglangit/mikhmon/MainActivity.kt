package com.bondanglangit.mikhmon

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
        val status: Int, // -1 unknown, 0 offline/disabled, 1 online/enabled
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

    private var currentScreen = Screen.LOGIN
    private var currentSession = ""
    private var currentRouterName = ""
    private var currentRouterHost = ""
    private var currentTabId = R.id.nav_dashboard
    private var lastBackPressed = 0L

    private val routerRows = mutableListOf<RowItem>()
    private val allUsers = mutableListOf<RowItem>()
    private val filteredUsers = mutableListOf<RowItem>()
    private val activeRows = mutableListOf<RowItem>()
    private val profileNames = mutableListOf<String>()
    private var lastGeneratedText = ""

    private lateinit var routerAdapter: SimpleRowAdapter
    private lateinit var usersAdapter: SimpleRowAdapter
    private lateinit var activeAdapter: SimpleRowAdapter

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

        etUser.setText(ApiClient.getLastUser(this))
        spGenMode.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            listOf("Voucher (Username = Password)", "Username & Password Berbeda")
        )
    }

    private fun setupLists() {
        routerAdapter = SimpleRowAdapter(routerRows) { item ->
            openRouter(item)
        }
        rvRouters.layoutManager = LinearLayoutManager(this)
        rvRouters.adapter = routerAdapter

        usersAdapter = SimpleRowAdapter(filteredUsers) { item ->
            showUserActions(item)
        }
        rvUsers.layoutManager = LinearLayoutManager(this)
        rvUsers.adapter = usersAdapter

        activeAdapter = SimpleRowAdapter(activeRows) { item ->
            confirmKickActive(item)
        }
        rvActive.layoutManager = LinearLayoutManager(this)
        rvActive.adapter = activeAdapter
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

        btnAddSingleUser.setOnClickListener { showAddUserDialog() }
        btnDoGenerate.setOnClickListener { doGenerateVouchers() }
        btnCopyVouchers.setOnClickListener { copyToClipboard("Voucher", lastGeneratedText) }
        btnShareVouchers.setOnClickListener { shareText(lastGeneratedText) }

        etSearchUser.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyUserFilter()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        spFilterProfile.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                applyUserFilter()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        bottomNav.setOnItemSelectedListener { item ->
            switchTab(item.itemId)
            true
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (currentScreen == Screen.WORKSPACE) {
                    showScreen(Screen.ROUTERS)
                } else {
                    val now = System.currentTimeMillis()
                    if (now - lastBackPressed < 2000) {
                        finish()
                    } else {
                        lastBackPressed = now
                        Toast.makeText(this@MainActivity, "Tekan sekali lagi untuk keluar", Toast.LENGTH_SHORT).show()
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
        val user = res.optString("user", "")
        if (res.optBoolean("expired", false)) {
            val exp = res.optString("expires_at", "-")
            tvExpiredDesc.text = "Halo $user, masa berlaku akun Anda telah habis pada tanggal $exp.\n\nSilakan hubungi Admin untuk memperpanjang masa berlaku akun Anda."
            showScreen(Screen.EXPIRED)
            return
        }
        tvRoutersHeader.text = "BL Mikhmon · $user"
        populateRouters(res.optJSONArray("routers") ?: JSONArray())
        showScreen(Screen.ROUTERS)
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

        // Cek status online tiap router secara paralel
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
        tvWsRouter.text = currentRouterName
        tvWsHost.text = "$currentSession · $currentRouterHost"
        allUsers.clear()
        filteredUsers.clear()
        activeRows.clear()
        genResultCard.visibility = View.GONE
        showScreen(Screen.WORKSPACE)
        bottomNav.selectedItemId = R.id.nav_dashboard
        switchTab(R.id.nav_dashboard)
        loadProfiles()
    }

    private fun switchTab(tabId: Int) {
        currentTabId = tabId
        swipeDash.visibility = if (tabId == R.id.nav_dashboard) View.VISIBLE else View.GONE
        tabUsers.visibility = if (tabId == R.id.nav_users) View.VISIBLE else View.GONE
        swipeActive.visibility = if (tabId == R.id.nav_active) View.VISIBLE else View.GONE
        tabGenerate.visibility = if (tabId == R.id.nav_generate) View.VISIBLE else View.GONE
        refreshCurrentTab()
    }

    private fun refreshCurrentTab() {
        when (currentTabId) {
            R.id.nav_dashboard -> loadDashboard()
            R.id.nav_users -> if (allUsers.isEmpty()) loadUsers() else loadUsers()
            R.id.nav_active -> loadActive()
            R.id.nav_generate -> if (profileNames.isEmpty()) loadProfiles()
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
                allUsers.add(
                    RowItem(
                        u.optString("id"),
                        name,
                        "Profile: $prof · Up: $uptime · $bytes",
                        if (disabled) "Off" else "Aktif",
                        if (disabled) 0 else 1,
                        u
                    )
                )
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
            if (matchQ && matchP) {
                filteredUsers.add(item)
            }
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
                activeRows.add(
                    RowItem(
                        a.optString("id"),
                        a.optString("user"),
                        "${a.optString("address")} · ${a.optString("mac")}\nUp: ${a.optString("uptime")} · ${a.optString("bytes_in")} / ${a.optString("bytes_out")}",
                        "Kick",
                        1,
                        a
                    )
                )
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

        val voucherText = if (name == pass || pass.isEmpty()) {
            "Voucher: $name\nProfile: $prof"
        } else {
            "User: $name\nPass: $pass\nProfile: $prof"
        }

        val options = arrayOf("Salin Kode Voucher", "Bagikan (WhatsApp/Lainnya)", toggleLabel, "Hapus User")
        AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> copyToClipboard("Voucher", voucherText)
                    1 -> shareText(voucherText)
                    2 -> performUserAction(toggleOp, item.id) { loadUsers() }
                    3 -> {
                        AlertDialog.Builder(this)
                            .setTitle("Hapus $name?")
                            .setMessage("Voucher ini akan dihapus dari MikroTik.")
                            .setPositiveButton("Hapus") { _, _ ->
                                performUserAction("remove", item.id) { loadUsers() }
                            }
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
            .setPositiveButton("Putuskan") { _, _ ->
                performUserAction("kick_active", item.id) { loadActive() }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun performUserAction(op: String, id: String, onDone: () -> Unit) {
        wsProgress.visibility = View.VISIBLE
        ApiClient.post(
            this,
            "user_action",
            mapOf("session" to currentSession, "op" to op, "id" to id)
        ) { res ->
            wsProgress.visibility = View.GONE
            if (res.optBoolean("ok", false)) {
                toast("Berhasil")
                onDone()
            } else {
                toast(res.optString("error", "Gagal memproses"))
            }
        }
    }

    private fun showAddUserDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 10)
        }
        val etName = EditText(this).apply { hint = "Username" }
        val etPwd = EditText(this).apply { hint = "Password (samakan untuk voucher)" }
        val spProf = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, profileNames)
        }
        val etLimit = EditText(this).apply { hint = "Time limit (opsional, mis. 1h)" }
        box.addView(etName)
        box.addView(etPwd)
        box.addView(spProf)
        box.addView(etLimit)

        AlertDialog.Builder(this)
            .setTitle("Tambah User Hotspot")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                val n = etName.text.toString().trim()
                val pw = etPwd.text.toString()
                val pr = spProf.selectedItem?.toString() ?: "default"
                val tl = etLimit.text.toString().trim()
                if (n.isEmpty()) {
                    toast("Username wajib diisi")
                    return@setPositiveButton
                }
                wsProgress.visibility = View.VISIBLE
                ApiClient.post(
                    this,
                    "add_user",
                    mapOf("session" to currentSession, "name" to n, "password" to pw, "profile" to pr, "timelimit" to tl)
                ) { res ->
                    wsProgress.visibility = View.GONE
                    if (res.optBoolean("ok", false)) {
                        toast("User $n ditambahkan")
                        loadUsers()
                    } else {
                        toast(res.optString("error", "Gagal menambah user"))
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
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
            mapOf(
                "session" to currentSession,
                "qty" to qty,
                "mode" to mode,
                "userl" to len,
                "prefix" to prefix,
                "char" to "mix",
                "profile" to prof,
                "timelimit" to limit,
                "comment" to comment
            )
        ) { res ->
            wsProgress.visibility = View.GONE
            btnDoGenerate.isEnabled = true
            if (!res.optBoolean("ok", false)) {
                toast(res.optString("error", "Gagal generate voucher"))
                return@post
            }
            val arr = res.optJSONArray("vouchers") ?: JSONArray()
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                val v = arr.getJSONObject(i)
                val u = v.optString("user")
                val p = v.optString("password")
                if (u == p) sb.append("${i + 1}. $u\n") else sb.append("${i + 1}. $u / $p\n")
            }
            lastGeneratedText = "Voucher $currentRouterName ($prof)\n" + sb.toString().trim()
            tvGenResultTitle.text = "Berhasil Generate ${res.optInt("count", arr.length())} Voucher ($prof)"
            tvGenResultBody.text = sb.toString().trim()
            genResultCard.visibility = View.VISIBLE
            toast("${arr.length()} voucher dibuat")
        }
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
