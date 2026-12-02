package com.sipat.sipat.ui.screens.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sipat.sipat.ui.components.BottomNavItem
import com.sipat.sipat.ui.components.DashboardWrapper
import com.sipat.sipat.ui.screens.keuangan.KelolaPengeluaran
import com.sipat.sipat.ui.screens.keuangan.LaporanKeuangan
import com.sipat.sipat.ui.screens.profile.ProfileScreen
import com.sipat.sipat.ui.screens.telur.KelolaPenjualan
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*

@Composable
fun StafAdminDashboard(
    userId: String,
    name: String, 
    profileImageUrl: String? = null, 
    onLogout: () -> Unit,
    onNavigateToProfile: () -> Unit = {},
    onNavigateToCatatPenjualan: (String?) -> Unit = {},
    onNavigateToCatatPengeluaran: (String?) -> Unit = {},
    onNavigateToEditPakan: (String) -> Unit = {},
    selectedTab: String = "dashboard",
    onTabSelected: (String) -> Unit = {}
) {
    val db = FirebaseFirestore.getInstance()
    val context = androidx.compose.ui.platform.LocalContext.current
    
    val tabs = listOf("dashboard", "penjualan", "pengeluaran", "laporan", "profile")
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(selectedTab).coerceAtLeast(0)) { tabs.size }
    
    // Sync pager with selectedTab from parent
    LaunchedEffect(selectedTab) {
        val targetPage = tabs.indexOf(selectedTab)
        if (targetPage != -1 && targetPage != pagerState.currentPage) {
            val distance = Math.abs(targetPage - pagerState.currentPage)
            if (distance > 1) {
                pagerState.scrollToPage(targetPage)
            } else {
                pagerState.animateScrollToPage(targetPage)
            }
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        onTabSelected(tabs[pagerState.settledPage])
    }

    val currentDisplayTab = tabs[pagerState.currentPage]
    val dashboardTitle = remember(currentDisplayTab) {
        when (currentDisplayTab) {
            "profile" -> "Profil Pengguna"
            "penjualan" -> "Kelola Penjualan"
            "pengeluaran" -> "Kelola Pengeluaran"
            "laporan" -> "Laporan Laba Rugi"
            else -> "Dashboard Staff Administrasi"
        }
    }

    var saldoKas by remember { mutableStateOf(0L) }
    var penjualanBulanIni by remember { mutableStateOf(0L) }
    var pengeluaranBulanIni by remember { mutableStateOf(0L) }
    var trendPenjualan by remember { mutableDoubleStateOf(0.0) }
    var trendPengeluaran by remember { mutableDoubleStateOf(0.0) }
    var recentTransactions by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var showExitDialog by remember { mutableStateOf(false) }
    var selectedTransactionForDetail by remember { mutableStateOf<Map<String, Any>?>(null) }

    // Monitoring States
    var hasInputTelurToday by remember { mutableStateOf(false) }
    var hasInputPakanToday by remember { mutableStateOf(false) }
    
    var unpaidPakanCount by remember { mutableIntStateOf(0) }
    var totalUnpaidPakanAmount by remember { mutableLongStateOf(0L) }
    var unpaidPakanList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    
    var pendingVerificationCount by remember { mutableIntStateOf(0) }
    var totalPendingVerificationAmount by remember { mutableLongStateOf(0L) }
    
    var showUnpaidPakanDialog by remember { mutableStateOf(false) }

    // Handle Back Button
    BackHandler {
        if (selectedTab != "dashboard") {
            onTabSelected("dashboard")
        } else {
            showExitDialog = true
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Keluar Aplikasi") },
            text = { Text("Apakah Anda yakin ingin keluar dari sistem SIPAT?") },
            confirmButton = {
                TextButton(onClick = { (context as? android.app.Activity)?.finish() }) {
                    Text("Keluar", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    var totalAllPenjualan by remember { mutableStateOf(0L) }
    var totalAllPengeluaran by remember { mutableStateOf(0L) }

    DisposableEffect(Unit) {
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
        val tsToday = com.google.firebase.Timestamp(startOfToday)

        // Monitor Telur
        val regTelur = db.collection("produksi_telur").whereGreaterThanOrEqualTo("timestamp", tsToday)
            .addSnapshotListener { snapshot, _ -> hasInputTelurToday = snapshot != null && !snapshot.isEmpty }

        // Monitor Pakan
        val regPakan = db.collection("data_pakan").whereGreaterThanOrEqualTo("timestamp", tsToday)
            .addSnapshotListener { snapshot, _ -> hasInputPakanToday = snapshot != null && !snapshot.isEmpty }

        // Monitor Unpaid Pakan & Pending Verifications
        val regUnpaid = db.collection("data_pakan")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val unpaidDocs = snapshot.documents.filter { doc ->
                        val status = doc.getString("status_pembayaran") ?: ""
                        // Filter: Only show debts that are NOT currently waiting for verification
                        status == "Belum Bayar" || status == "Cicilan"
                    }.sortedByDescending { it.getTimestamp("timestamp") }
                    
                    unpaidPakanCount = unpaidDocs.size
                    var totalRemaining = 0L
                    unpaidPakanList = unpaidDocs.map { doc ->
                        val data = doc.data?.toMutableMap()?.apply { put("id", doc.id) } ?: mutableMapOf()
                        val totalHarga = (data["harga_total"] as? Number)?.toLong() ?: 0L
                        val sudahBayar = (data["terbayar"] as? Number)?.toLong() ?: 0L
                        val sisa = totalHarga - sudahBayar
                        totalRemaining += sisa
                        data["sisa_tagihan"] = sisa
                        data
                    }
                    totalUnpaidPakanAmount = totalRemaining
                }
            }

        // Separate Monitor for Pending Verifications (using expenses collection)
        val regPendingVerif = db.collection("pengeluaran")
            .whereEqualTo("statusVerifikasi", "pending")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    pendingVerificationCount = snapshot.size()
                    totalPendingVerificationAmount = snapshot.documents.sumOf { (it.get("jumlah") as? Number)?.toLong() ?: 0L }
                }
            }

        // Financial Calculations
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1); cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
        val startOfThisMonth = cal.time
        cal.add(Calendar.MONTH, -1); val startOfLastMonth = cal.time
        val tsThisMonth = com.google.firebase.Timestamp(startOfThisMonth); val tsLastMonth = com.google.firebase.Timestamp(startOfLastMonth)

        val regPenjualan = db.collection("penjualan").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                var totalAll = 0L; var totalThisMonth = 0L; var totalLastMonth = 0L
                for (doc in snapshot.documents) {
                    val amount = doc.getLong("totalPendapatan") ?: 0L
                    val ts = doc.getTimestamp("timestamp")
                    totalAll += amount
                    if (ts != null) {
                        if (ts >= tsThisMonth) totalThisMonth += amount
                        else if (ts >= tsLastMonth) totalLastMonth += amount
                    }
                }
                totalAllPenjualan = totalAll; penjualanBulanIni = totalThisMonth
                trendPenjualan = if (totalLastMonth > 0) ((totalThisMonth - totalLastMonth).toDouble() / totalLastMonth) * 100.0 else 0.0
                saldoKas = totalAllPenjualan - totalAllPengeluaran
            }
        }

        val regPengeluaran = db.collection("pengeluaran").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                var totalAll = 0L; var totalThisMonth = 0L; var totalLastMonth = 0L
                for (doc in snapshot.documents) {
                    val amount = doc.getLong("jumlah") ?: 0L
                    val statusVerif = doc.getString("statusVerifikasi") ?: "pending"
                    val ts = doc.getTimestamp("timestamp")
                    if (statusVerif == "terverifikasi") {
                        totalAll += amount
                        if (ts != null) {
                            if (ts >= tsThisMonth) totalThisMonth += amount
                            else if (ts >= tsLastMonth) totalLastMonth += amount
                        }
                    }
                }
                totalAllPengeluaran = totalAll; pengeluaranBulanIni = totalThisMonth
                trendPengeluaran = if (totalLastMonth > 0) ((totalThisMonth - totalLastMonth).toDouble() / totalLastMonth) * 100.0 else 0.0
                saldoKas = totalAllPenjualan - totalAllPengeluaran
            }
        }

        val regRecentTransactions = db.collection("penjualan").orderBy("timestamp", Query.Direction.DESCENDING).limit(5)
            .addSnapshotListener { salesSnap, _ ->
                val sales = salesSnap?.documents?.map { it.data?.toMutableMap()?.apply { put("type", "income") } ?: mutableMapOf() } ?: emptyList()
                db.collection("pengeluaran").orderBy("timestamp", Query.Direction.DESCENDING).limit(5)
                    .addSnapshotListener { expSnap, _ ->
                        val expenses = expSnap?.documents?.map { it.data?.toMutableMap()?.apply { put("type", "expense") } ?: mutableMapOf() } ?: emptyList()
                        recentTransactions = (sales + expenses).sortedByDescending { (it["timestamp"] as? com.google.firebase.Timestamp)?.seconds ?: 0L }.take(5)
                    }
            }

        onDispose {
            regTelur.remove(); regPakan.remove(); regUnpaid.remove(); regPendingVerif.remove(); regPenjualan.remove(); regPengeluaran.remove(); regRecentTransactions.remove()
        }
    }

    val currencyFormatter = NumberFormat.getNumberInstance(Locale("id", "ID"))

    var profileImageUrlState by remember { mutableStateOf(profileImageUrl) }
    DisposableEffect(userId) {
        val regProfile = if (userId.isNotEmpty()) {
            db.collection("users").document(userId)
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null && snapshot.exists()) {
                        profileImageUrlState = snapshot.getString("profileImageUrl")
                    }
                }
        } else null
        onDispose { regProfile?.remove() }
    }

    val stafBottomItems = listOf(
        BottomNavItem("Dashboard", Icons.Default.GridView, "dashboard"),
        BottomNavItem("Penjualan", Icons.AutoMirrored.Filled.Assignment, "penjualan"),
        BottomNavItem("Pengeluaran", Icons.Default.Description, "pengeluaran"),
        BottomNavItem("Laporan", Icons.Default.BarChart, "laporan"),
        BottomNavItem("Profil", Icons.Default.Person, "profile")
    )

    DashboardWrapper(
        title = dashboardTitle,
        showCustomTopBar = true,
        showTopBar = currentDisplayTab != "dashboard",
        selectedTab = currentDisplayTab,
        profileImageUrl = profileImageUrlState,
        onLogout = onLogout,
        onTabSelected = onTabSelected,
        onProfileClick = { onTabSelected("profile") },
        onBackClick = if (currentDisplayTab != "dashboard") { { onTabSelected("dashboard") } } else null,
        showNotificationIcon = false,
        bottomItems = stafBottomItems
    ) { paddingValues ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            beyondViewportPageCount = tabs.size
        ) { page ->
            when (tabs[page]) {
                "profile" -> {
                    ProfileScreen(
                        userId = userId,
                        name = name, 
                        role = "Staf Administrasi", 
                        onLogout = onLogout,
                        onEditProfile = onNavigateToProfile
                    )
                }
                "penjualan" -> {
                    KelolaPenjualan(
                        onNavigateToCatatPenjualan = onNavigateToCatatPenjualan
                    )
                }
                "pengeluaran" -> {
                    KelolaPengeluaran(
                        isAdmin = false,
                        onNavigateToCatatPengeluaran = onNavigateToCatatPengeluaran
                    )
                }
                "laporan" -> {
                    LaporanKeuangan()
                }
                else -> {
                    var isRefreshing by remember { mutableStateOf(false) }
                    val scope = rememberCoroutineScope()

                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = {
                            scope.launch {
                                isRefreshing = true
                                delay(1500)
                                isRefreshing = false
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFFF8F9FA))
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                        ) {
                            // Header: Profile & Greeting
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Halo, $name",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.Black
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Badge, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Staf Administrasi",
                                            fontSize = 14.sp,
                                            color = Color(0xFF1B5E20),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Profile Image
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFF1F4ED))
                                        .clickable { onTabSelected("profile") },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!profileImageUrlState.isNullOrEmpty()) {
                                        coil.compose.AsyncImage(
                                            model = profileImageUrlState,
                                            contentDescription = "Profil",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                        )
                                    } else {
                                        Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(28.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))

                            // Saldo Kas Card
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clickable { onTabSelected("laporan") },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B5E20))
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(90.dp)
                                            .align(Alignment.CenterEnd)
                                            .offset(x = 15.dp)
                                            .graphicsLayer(alpha = 0.15f),
                                        tint = Color.White
                                    )
                                    
                                    Column(
                                        modifier = Modifier
                                            .padding(16.dp)
                                            .align(Alignment.TopStart)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Outlined.AccountBalanceWallet,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.8f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Saldo kas saat ini", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            "Rp ${currencyFormatter.format(saldoKas)}",
                                            color = Color.White,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Stats Row
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                AdminStatCard(
                                    modifier = Modifier.weight(1f).clickable { onTabSelected("penjualan") },
                                    label = "Penjualan bulan ini",
                                    value = "Rp ${currencyFormatter.format(penjualanBulanIni)}",
                                    trend = trendPenjualan,
                                    icon = Icons.AutoMirrored.Outlined.TrendingUp,
                                    iconColor = Color(0xFF2E7D32)
                                )
                                AdminStatCard(
                                    modifier = Modifier.weight(1f).clickable { onTabSelected("pengeluaran") },
                                    label = "Pengeluaran bulan ini",
                                    value = "Rp ${currencyFormatter.format(pengeluaranBulanIni)}",
                                    trend = trendPengeluaran,
                                    icon = Icons.AutoMirrored.Outlined.TrendingDown,
                                    iconColor = Color(0xFFC62828)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Quick Actions
                            Text("Aksi cepat", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(modifier = Modifier.height(6.dp))

                            // Action Buttons
                            Button(
                                onClick = { onNavigateToCatatPenjualan(null) },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Catat Penjualan Baru", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = { onNavigateToCatatPengeluaran(null) },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1B5E20).copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1B5E20)),
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Catat Pengeluaran", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // 1. Alert Banner: Waiting for Admin Verification
                            if (pendingVerificationCount > 0) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Color(0xFFE3F2FD), // Blue theme for info/pending
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = Color(0xFF1976D2), modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "$pendingVerificationCount pembayaran menunggu verifikasi admin (Rp ${currencyFormatter.format(totalPendingVerificationAmount)})",
                                            color = Color(0xFF1976D2),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // 2. Alert Banner: Payment Required (Unpaid)
                            if (unpaidPakanCount > 0) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showUnpaidPakanDialog = true },
                                    color = Color(0xFFFFEBEE), // Red theme for urgent/unpaid
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Payments, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "$unpaidPakanCount transaksi pakan belum dibayar (Sisa hutang: Rp ${currencyFormatter.format(totalUnpaidPakanAmount)})",
                                            color = Color(0xFFC62828),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(16.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // 3. Status Banner: Daily Operational Input
                            val missingData = mutableListOf<String>()
                            if (!hasInputTelurToday) missingData.add("telur")
                            if (!hasInputPakanToday) missingData.add("pakan")

                            val inputComplete = missingData.isEmpty()
                            val inputBannerColor = if (inputComplete) Color(0xFFE8F5E9) else Color(0xFFFDE9C1)
                            val inputContentColor = if (inputComplete) Color(0xFF2E7D32) else Color(0xFF855D10)
                            val inputIcon = if (inputComplete) Icons.Default.CheckCircle else Icons.Default.Warning

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = inputBannerColor,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(inputIcon, contentDescription = null, tint = inputContentColor, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = when {
                                            inputComplete -> "Data produksi harian sudah lengkap"
                                            missingData.size == 1 -> "Data ${missingData[0]} hari ini belum diinput"
                                            else -> "Data ${missingData.joinToString(", ")} belum diinput"
                                        },
                                        color = inputContentColor,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Recent Transactions Header
                            Text(
                                "Transaksi terakhir",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.Black
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            if (recentTransactions.isEmpty()) {
                                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text("Belum ada transaksi bulan ini", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            } else {
                                recentTransactions.forEach { tx ->
                                    val isIncome = tx["type"] == "income"
                                    val title = if (isIncome) {
                                        tx["namaPelanggan"] as? String ?: "Penjualan Telur"
                                    } else {
                                        tx["kategori"] as? String ?: "Pengeluaran"
                                    }
                                    val amount = if (isIncome) {
                                        tx["totalPendapatan"] as? Long ?: 0L
                                    } else {
                                        tx["jumlah"] as? Long ?: 0L
                                    }
                                    val status = tx["statusPembayaran"] as? String
                                    val warning = if (!isIncome && status == "Belum Bayar") "Belum Bayar" else null
                                    
                                    val timestamp = tx["timestamp"] as? com.google.firebase.Timestamp
                                    val txDate = timestamp?.toDate() ?: Date()
                                    val sdfDay = java.text.SimpleDateFormat("yyyyMMdd", Locale.getDefault())
                                    val todayStr = sdfDay.format(Date())
                                    val yesterdayStr = sdfDay.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time)
                                    val txDayStr = sdfDay.format(txDate)

                                    val dateLabel = when (txDayStr) {
                                        todayStr -> "Hari ini"
                                        yesterdayStr -> "Kemarin"
                                        else -> java.text.SimpleDateFormat("dd MMMM", Locale("id", "ID")).format(txDate)
                                    }
                                    
                                    val timeStr = java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(txDate)
                                    val dateStr = "$dateLabel, $timeStr"
                                    
                                    TransactionItem(
                                        title = title,
                                        subtitle = dateStr,
                                        amount = (if (isIncome) "+ " else "- ") + "Rp ${currencyFormatter.format(amount)}",
                                        isIncome = isIncome,
                                        warning = warning,
                                        onClick = { selectedTransactionForDetail = tx }
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }
        }
    }

    // Transaction Detail Dialog
    if (selectedTransactionForDetail != null) {
        val tx = selectedTransactionForDetail!!
        val isIncome = tx["type"] == "income"
        AlertDialog(
            onDismissRequest = { selectedTransactionForDetail = null },
            title = { 
                Text(
                    if (isIncome) "Detail Pendapatan" else "Detail Pengeluaran",
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isIncome) Color(0xFF2E7D32) else Color(0xFFC62828)
                ) 
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow("Nama/Kategori", if (isIncome) tx["namaPelanggan"].toString() else tx["kategori"].toString())
                    DetailRow("Jumlah", "Rp ${currencyFormatter.format(if (isIncome) tx["totalPendapatan"] else tx["jumlah"])}")
                    
                    if (isIncome) {
                        DetailRow("Volume", "${tx["jumlahTelur"]} ${tx["unit"] ?: "Kg"}")
                        DetailRow("Harga/Unit", "Rp ${currencyFormatter.format(tx["hargaPerUnit"] ?: 0L)}")
                    } else {
                        DetailRow("Keterangan", tx["keterangan"]?.toString() ?: "-")
                    }
                    
                    DetailRow("Status", tx["statusPembayaran"]?.toString() ?: "Lunas")
                    DetailRow("Waktu", (tx["timestamp"] as? com.google.firebase.Timestamp)?.toDate()?.let { 
                        java.text.SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("id", "ID")).format(it)
                    } ?: "-")
                    DetailRow("Petugas", tx["petugas"]?.toString() ?: "-")
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTransactionForDetail = null }) {
                    Text("Tutup", fontWeight = FontWeight.Bold)
                }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = Color.White
        )
    }

    // Unpaid Pakan Selection Dialog
    if (showUnpaidPakanDialog) {
        AlertDialog(
            onDismissRequest = { showUnpaidPakanDialog = false },
            title = { Text("Pilih Transaksi Pakan", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    if (unpaidPakanList.isEmpty()) {
                        Text("Semua pakan sudah lunas.")
                    } else {
                        unpaidPakanList.forEach { pakan ->
                            val status = pakan["status_pembayaran"].toString()
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { 
                                        if (status != "Menunggu Verifikasi") {
                                            showUnpaidPakanDialog = false
                                            onNavigateToEditPakan(pakan["id"].toString()) 
                                        }
                                    },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (status == "Menunggu Verifikasi") Color(0xFFF1F4F9) else Color(0xFFF5F5F5)
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(pakan["tanggal"].toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        if (status == "Menunggu Verifikasi") {
                                            Surface(color = Color(0xFFE3F2FD), shape = RoundedCornerShape(4.dp)) {
                                                Text("Pending Verif", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1976D2), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                    Text("Jumlah pakan: ${pakan["jumlah"]} kg", fontSize = 13.sp)
                                    val sisa = (pakan["sisa_tagihan"] as? Long) ?: 0L
                                    Text("Sisa Tagihan: Rp ${currencyFormatter.format(sisa)}", fontSize = 13.sp, color = if (status == "Menunggu Verifikasi") Color.Gray else Color(0xFFC62828), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showUnpaidPakanDialog = false }) {
                    Text("Tutup")
                }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = Color.White
        )
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 14.sp, color = Color.Black, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AdminStatCard(
    modifier: Modifier,
    label: String,
    value: String,
    trend: Double,
    icon: ImageVector,
    iconColor: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = iconColor.copy(alpha = 0.1f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(18.dp))
                    }
                }
                if (trend != 0.0) {
                    Text(
                        text = String.format(Locale.getDefault(), "%+.1f%%", trend),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (trend > 0) Color(0xFF2E7D32) else Color(0xFFC62828)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(label, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun TransactionItem(
    title: String,
    subtitle: String,
    amount: String,
    isIncome: Boolean,
    warning: String? = null,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = if (warning != null) 
            androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFC62828).copy(alpha = 0.2f))
            else androidx.compose.foundation.BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isIncome) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                        contentDescription = null,
                        tint = if (isIncome) Color(0xFF2E7D32) else Color(0xFFC62828),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                if (warning != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(10.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(warning, fontSize = 11.sp, color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text(subtitle, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                }
            }
            
            Text(
                amount,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isIncome) Color(0xFF2E7D32) else Color.Black
            )
        }
    }
}
