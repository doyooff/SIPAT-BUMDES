package com.sipat.sipat.ui.screens.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sipat.sipat.ui.components.BottomNavItem
import com.sipat.sipat.ui.components.DashboardWrapper
import com.sipat.sipat.ui.screens.admin.ManajemenPenggunaScreen
import com.sipat.sipat.ui.screens.admin.VerifikasiDataScreen
import com.sipat.sipat.ui.screens.profile.ProfileScreen
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun AdminDashboard(
    userId: String,
    name: String, 
    profileImageUrl: String? = null, 
    onLogout: () -> Unit,
    onNavigateToEditProfile: () -> Unit = {},
    onNavigateToTambahPengguna: () -> Unit = {},
    onNavigateToEditPengguna: (String) -> Unit = {},
    onNavigateToLaporanPerforma: () -> Unit = {},
    selectedTab: String = "dashboard",
    onTabSelected: (String) -> Unit,
) {
    val db = FirebaseFirestore.getInstance()
    val context = androidx.compose.ui.platform.LocalContext.current
    
    val tabs = listOf("dashboard", "verifikasi", "pengguna", "profile")
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(selectedTab).coerceAtLeast(0)) { tabs.size }
    
    // Sinkronisasi pager dengan selectedTab
    LaunchedEffect(selectedTab) {
        val targetPage = tabs.indexOf(selectedTab)
        if (targetPage != -1 && targetPage != pagerState.currentPage) {
            val distance = Math.abs(targetPage - pagerState.currentPage)
            if (distance > 1) pagerState.scrollToPage(targetPage)
            else pagerState.animateScrollToPage(targetPage)
        }
    }

    // Sinkronisasi selectedTab saat swipe pager selesai
    LaunchedEffect(pagerState.settledPage) {
        onTabSelected(tabs[pagerState.settledPage])
    }

    val currentDisplayTab = tabs[pagerState.currentPage]
    val dashboardTitle = remember(currentDisplayTab) {
        when(currentDisplayTab) {
            "pengguna" -> "Manajemen Pengguna"
            "profile" -> "Profil Pengguna"
            "verifikasi" -> "Verifikasi Data"
            else -> "Dashboard Admin"
        }
    }

    var productionDataList by remember { mutableStateOf<List<ProductionChartData>>(emptyList()) }
    var chartPeriod by remember { mutableStateOf("7 Hari") } 
    var incomeTrendData by remember { mutableStateOf<List<Float>>(emptyList()) }
    var expenseTrendData by remember { mutableStateOf<List<Float>>(emptyList()) }
    var cashFlowLabels by remember { mutableStateOf<List<String>>(emptyList()) }
    
    var allSalesDocs by remember { mutableStateOf<List<com.google.firebase.firestore.DocumentSnapshot>>(emptyList()) }
    var allExpDocs by remember { mutableStateOf<List<com.google.firebase.firestore.DocumentSnapshot>>(emptyList()) }

    var hasInputTelurToday by remember { mutableStateOf(false) }
    var hasInputPakanToday by remember { mutableStateOf(false) }
    var hasInputPopulasiToday by remember { mutableStateOf(false) }
    var unpaidPakanCount by remember { mutableIntStateOf(0) }
    var unpaidPakanList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var showUnpaidPakanDialog by remember { mutableStateOf(false) }

    var performanceStatus by remember { mutableStateOf("Menganalisis...") }
    var performancePercentage by remember { mutableFloatStateOf(0f) }
    var performanceIcon by remember { mutableStateOf(Icons.AutoMirrored.Filled.TrendingUp) }
    var performanceColor by remember { mutableStateOf(Color(0xFF388E3C)) }

    var showExitDialog by remember { mutableStateOf(false) }
    
    // State Gembok Global
    var isHistoryUnlocked by remember { mutableStateOf(false) }

    // Penanganan Tombol Kembali
    BackHandler {
        if (selectedTab != "dashboard") onTabSelected("dashboard")
        else showExitDialog = true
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

    var profileImageUrlState by remember { mutableStateOf(profileImageUrl) }
    
    // Listener Real-time
    DisposableEffect(userId, chartPeriod) {
        val startOfToday = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.time
        val tsToday = com.google.firebase.Timestamp(startOfToday)
        val limitDate = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -35); set(Calendar.HOUR_OF_DAY, 0) }.time

        val regProfile = if (userId.isNotEmpty()) {
            db.collection("users").document(userId).addSnapshotListener { s, _ ->
                if (s != null && s.exists()) profileImageUrlState = s.getString("profileImageUrl")
            }
        } else null

        val regTelur = db.collection("produksi_telur").whereGreaterThanOrEqualTo("timestamp", tsToday).addSnapshotListener { s, _ -> hasInputTelurToday = s != null && !s.isEmpty }
        val regPakan = db.collection("data_pakan").whereGreaterThanOrEqualTo("timestamp", tsToday).addSnapshotListener { s, _ -> hasInputPakanToday = s != null && !s.isEmpty }
        val regPop = db.collection("data_populasi").whereGreaterThanOrEqualTo("timestamp", tsToday).addSnapshotListener { s, _ -> hasInputPopulasiToday = s != null && !s.isEmpty }
        val regUnpaid = db.collection("data_pakan").whereIn("status_pembayaran", listOf("Belum Bayar", "Cicilan")).addSnapshotListener { s, _ ->
            unpaidPakanCount = s?.size() ?: 0
            unpaidPakanList = s?.documents
                ?.sortedByDescending { it.getTimestamp("timestamp") }
                ?.map { it.data?.toMutableMap()?.apply { put("id", it.id) } ?: mutableMapOf() } ?: emptyList()
        }

        val regProd = db.collection("produksi_telur").whereGreaterThanOrEqualTo("timestamp", com.google.firebase.Timestamp(limitDate)).addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                val allDocs = snapshot.documents
                val sevenDaysAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7); set(Calendar.HOUR_OF_DAY, 0) }.time
                val lastWeekLimit = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -14); set(Calendar.HOUR_OF_DAY, 0) }.time

                var curSum = 0.0; var lastSum = 0.0
                allDocs.forEach { d ->
                    val dt = d.getTimestamp("timestamp")?.toDate() ?: Date()
                    val total = (d.get("total_telur") as? Number)?.toDouble() ?: 0.0
                    if (dt.after(sevenDaysAgo)) curSum += total else if (dt.after(lastWeekLimit)) lastSum += total
                }

                if (lastSum > 0.0) {
                    val diff = ((curSum - lastSum) / lastSum) * 100.0
                    performancePercentage = diff.toFloat()
                    performanceStatus = if (diff > 2.0) "Produksi Meningkat" else if (diff < -2.0) "Produksi Menurun" else "Produksi Stabil"
                    performanceColor = if (diff > 2.0) Color(0xFF2E7D32) else if (diff < -2.0) Color(0xFFC62828) else Color(0xFF1976D2)
                    performanceIcon = if (diff > 2.0) Icons.AutoMirrored.Filled.TrendingUp else if (diff < -2.0) Icons.AutoMirrored.Filled.TrendingDown else Icons.Default.CheckCircle
                } else {
                    performanceStatus = if (curSum > 0) "Awal yang Baik" else "Menunggu Data"
                    performancePercentage = if (curSum > 0) 100f else 0f
                    performanceColor = if (curSum > 0) Color(0xFF2E7D32) else Color.Gray
                    performanceIcon = if (curSum > 0) Icons.Default.Star else Icons.Default.Info
                }

                if (chartPeriod == "7 Hari") {
                    val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val dayLabelFormat = SimpleDateFormat("EEE\n(d)", Locale("id", "ID"))
                    val nMap = mutableMapOf<String, Double>(); val bMap = mutableMapOf<String, Double>(); val lMap = mutableMapOf<String, String>()
                    val keys = mutableListOf<String>(); val cal = Calendar.getInstance()
                    
                    // Mulai dari Senin minggu ini
                    while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) cal.add(Calendar.DAY_OF_YEAR, -1)
                    
                    repeat(7) {
                        val k = dateFormat.format(cal.time)
                        keys.add(k)
                        lMap[k] = dayLabelFormat.format(cal.time)
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                    }

                    allDocs.forEach { d ->
                        val k = dateFormat.format(d.getTimestamp("timestamp")?.toDate() ?: Date())
                        if (keys.contains(k)) {
                            nMap[k] = (nMap[k] ?: 0.0) + ((d.get("telur_normal") as? Number)?.toDouble() ?: 0.0)
                            bMap[k] = (bMap[k] ?: 0.0) + ((d.get("telur_rusak") as? Number)?.toDouble() ?: 0.0)
                        }
                    }
                    productionDataList = keys.map { ProductionChartData(lMap[it] ?: "", (nMap[it] ?: 0.0).toInt(), (bMap[it] ?: 0.0).toInt()) }
                } else {
                    val mData = mutableListOf<ProductionChartData>()
                    val dNumF = SimpleDateFormat("d", Locale("id", "ID"))
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.DAY_OF_MONTH, 1); cal.set(Calendar.HOUR_OF_DAY, 0)
                    val monthStart = cal.time
                    val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    cal.set(Calendar.DAY_OF_MONTH, lastDay); cal.set(Calendar.HOUR_OF_DAY, 23)
                    val monthEnd = cal.time

                    var ptr = monthStart
                    while (ptr.before(monthEnd)) {
                        val bS = ptr
                        val c = Calendar.getInstance().apply { time = ptr }
                        while (c.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY && c.get(Calendar.DAY_OF_MONTH) < lastDay) {
                            c.add(Calendar.DAY_OF_YEAR, 1)
                        }
                        val bE = Calendar.getInstance().apply { time = c.time; set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59) }.time
                        var n = 0.0; var b = 0.0
                        allDocs.forEach { d ->
                            val dt = d.getTimestamp("timestamp")?.toDate() ?: Date()
                            if (!dt.before(bS) && !dt.after(bE)) {
                                n += (d.get("telur_normal") as? Number)?.toDouble() ?: 0.0
                                b += (d.get("telur_rusak") as? Number)?.toDouble() ?: 0.0
                            }
                        }
                        mData.add(ProductionChartData("${dNumF.format(bS)}-${dNumF.format(bE)}", n.toInt(), b.toInt()))
                        if (c.get(Calendar.DAY_OF_MONTH) >= lastDay) break
                        c.add(Calendar.DAY_OF_YEAR, 1); ptr = c.time
                    }
                    productionDataList = mData
                }
            }
        }

        val regSales = db.collection("penjualan").whereGreaterThanOrEqualTo("timestamp", com.google.firebase.Timestamp(limitDate)).addSnapshotListener { snapshot, _ ->
            if (snapshot != null) allSalesDocs = snapshot.documents
        }

        val regExps = db.collection("pengeluaran").whereGreaterThanOrEqualTo("timestamp", com.google.firebase.Timestamp(limitDate)).addSnapshotListener { snapshot, _ ->
            if (snapshot != null) allExpDocs = snapshot.documents.filter { it.getString("statusVerifikasi") == "terverifikasi" }
        }
        
        val regSettings = db.collection("settings").document("app_config").addSnapshotListener { snapshot, _ ->
            isHistoryUnlocked = snapshot?.getBoolean("isHistoryUnlocked") ?: false
        }

        onDispose { 
            regProfile?.remove(); regTelur.remove(); regPakan.remove(); regPop.remove(); regUnpaid.remove(); regProd.remove(); regSales.remove(); regExps.remove(); regSettings.remove()
        }
    }

    LaunchedEffect(allSalesDocs, allExpDocs, chartPeriod) {
        if (chartPeriod == "7 Hari") {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dLF = SimpleDateFormat("EEE\n(d)", Locale("id", "ID"))
            val iM = mutableMapOf<String, Long>()
            val eM = mutableMapOf<String, Long>()
            val lM = mutableMapOf<String, String>()
            val ks = mutableListOf<String>()
            val c = Calendar.getInstance()
            
            while (c.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) c.add(Calendar.DAY_OF_YEAR, -1)
            
            repeat(7) {
                val k = dateFormat.format(c.time)
                ks.add(k)
                lM[k] = dLF.format(c.time)
                c.add(Calendar.DAY_OF_YEAR, 1)
            }
            
            allSalesDocs.forEach { d -> 
                val k = dateFormat.format(d.getTimestamp("timestamp")?.toDate() ?: Date())
                if (ks.contains(k)) iM[k] = (iM[k] ?: 0L) + (d.getLong("totalPendapatan") ?: 0L) 
            }
            
            allExpDocs.forEach { d -> 
                val k = dateFormat.format(d.getTimestamp("timestamp")?.toDate() ?: Date())
                if (ks.contains(k)) eM[k] = (eM[k] ?: 0L) + (d.getLong("jumlah") ?: 0L) 
            }
            
            incomeTrendData = ks.map { (iM[it] ?: 0L).toFloat() }
            expenseTrendData = ks.map { (eM[it] ?: 0L).toFloat() }
            cashFlowLabels = ks.map { lM[it] ?: "" }
        } else {
            val iL = mutableListOf<Float>()
            val eL = mutableListOf<Float>()
            val lL = mutableListOf<String>()
            val dNF = SimpleDateFormat("d", Locale("id", "ID"))
            val cal = Calendar.getInstance()
            
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            val monthStart = cal.time
            val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            
            val monthCalendar = Calendar.getInstance().apply { time = monthStart }
            
            while (monthCalendar.get(Calendar.DAY_OF_MONTH) <= lastDay) {
                val bS = monthCalendar.time
                val c = Calendar.getInstance().apply { time = bS }
                
                while (c.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY && c.get(Calendar.DAY_OF_MONTH) < lastDay) { 
                    c.add(Calendar.DAY_OF_YEAR, 1) 
                }
                val rangeEndCal = Calendar.getInstance().apply {
                    time = c.time
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                val bE = rangeEndCal.time
                
                val wI = allSalesDocs.filter { 
                    val dt = it.getTimestamp("timestamp")?.toDate() ?: Date()
                    !dt.before(bS) && !dt.after(bE) 
                }.sumOf { it.getLong("totalPendapatan") ?: 0L }
                
                val wE = allExpDocs.filter { 
                    val dt = it.getTimestamp("timestamp")?.toDate() ?: Date()
                    !dt.before(bS) && !dt.after(bE) 
                }.sumOf { it.getLong("jumlah") ?: 0L }
                
                iL.add(wI.toFloat())
                eL.add(wE.toFloat())
                lL.add("${dNF.format(bS)}-${dNF.format(bE)}")
                
                if (c.get(Calendar.DAY_OF_MONTH) >= lastDay) break
                c.add(Calendar.DAY_OF_YEAR, 1)
                monthCalendar.time = c.time
            }
            incomeTrendData = iL
            expenseTrendData = eL
            cashFlowLabels = lL
        }
    }

    val adminBottomItems = listOf(
        BottomNavItem("Dashboard", Icons.Default.GridView, "dashboard"),
        BottomNavItem("Verifikasi", Icons.Default.Verified, "verifikasi"),
        BottomNavItem("Pengguna", Icons.Default.People, "pengguna"),
        BottomNavItem("Profil", Icons.Default.Person, "profile"),
    )

    DashboardWrapper(
        title = dashboardTitle,
        showCustomTopBar = true,
        showTopBar = currentDisplayTab != "dashboard",
        selectedTab = currentDisplayTab,
        onTabSelected = onTabSelected,
        profileImageUrl = profileImageUrlState,
        onLogout = onLogout,
        onProfileClick = { onTabSelected("profile") },
        onBackClick = if (currentDisplayTab != "dashboard") { { onTabSelected("dashboard") } } else null,
        showMenuIcon = currentDisplayTab == "pengguna",
        showNotificationIcon = false,
        bottomItems = adminBottomItems
    ) { paddingValues ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            beyondViewportPageCount = tabs.size
        ) { page ->
            when (tabs[page]) {
                "profile" -> ProfileScreen(userId, name, "Admin", onLogout, onEditProfile = onNavigateToEditProfile)
                "verifikasi" -> VerifikasiDataScreen()
                "pengguna" -> ManajemenPenggunaScreen(
                    onNavigateToTambahPengguna = onNavigateToTambahPengguna,
                    onNavigateToEditPengguna = onNavigateToEditPengguna
                )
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
                                .padding(horizontal = 20.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Spacer(modifier = Modifier.height(24.dp))
                            
                            // Header: Profil & Salam
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Halo, $name", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1B5E20))
                                    Text("Direktur BUMDes", fontSize = 14.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                                }

                                // Foto Profil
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
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            // Kartu Performa
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .clickable { onNavigateToLaporanPerforma() },
                                shape = RoundedCornerShape(24.dp), 
                                color = performanceColor
                            ) {
                                Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                    Text("Performa produksi minggu ini", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(performanceStatus, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                                    Surface(color = Color.White.copy(alpha = 0.2f), shape = RoundedCornerShape(16.dp)) {
                                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(performanceIcon, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("${if (performancePercentage >= 0) "+" else ""}${String.format(Locale.getDefault(), "%.1f", performancePercentage)}% dari minggu lalu", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))
                            ChartCard("Produksi Telur", chartPeriod, { chartPeriod = it }) {
                                val totalProd = productionDataList.sumOf { it.total }
                                val avgQuality = if (totalProd > 0) (productionDataList.sumOf { it.normal }.toDouble() / totalProd * 100).toInt() else 0
                                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    SummarySmallCard("Total Produksi", "$totalProd Kg", Color.Black, Modifier.weight(1f))
                                    SummarySmallCard("Rerata Kualitas", "$avgQuality%", if(avgQuality > 90) Color(0xFF2E7D32) else Color(0xFFC62828), Modifier.weight(1f))
                                }
                                BarChart(productionDataList)
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                            ChartCard("Arus Kas", chartPeriod, { chartPeriod = it }) {
                                val totalIn = incomeTrendData.sum(); val totalOut = expenseTrendData.sum()
                                val net = totalIn - totalOut
                                val formatter = java.text.NumberFormat.getNumberInstance(Locale("id", "ID"))
                                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        SummarySmallCard("Masuk", "Rp ${formatCompact(totalIn)}", Color(0xFF2E7D32), Modifier.weight(1f))
                                        SummarySmallCard("Keluar", "Rp ${formatCompact(totalOut)}", Color(0xFFC62828), Modifier.weight(1f))
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(modifier = Modifier.fillMaxWidth(), color = if(net >= 0) Color(0xFFE8F5E9) else Color(0xFFFFEBEE), shape = RoundedCornerShape(8.dp)) {
                                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Selisih Bersih:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                            Text("Rp ${formatter.format(net.toLong())}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = if(net >= 0) Color(0xFF1B5E20) else Color(0xFFC62828))
                                        }
                                    }
                                }
                                if (incomeTrendData.isNotEmpty()) LineChart(incomeTrendData, expenseTrendData, cashFlowLabels)
                                else Box(Modifier.fillMaxWidth().height(150.dp), Alignment.Center) { Text("Data tidak tersedia", color = Color.Gray, fontSize = 12.sp) }
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(Modifier.fillMaxWidth(), Arrangement.Center) {
                                    LegendItem(Color(0xFF2E7D32), "Pendapatan"); Spacer(Modifier.width(20.dp)); LegendItem(Color(0xFFC62828), "Pengeluaran")
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                            // Bagian Banner Status
                            val missingData = mutableListOf<String>()
                            if (!hasInputTelurToday) missingData.add("telur")
                            if (!hasInputPakanToday) missingData.add("pakan")
                            
                            // Banner 1: Peringatan Data Input
                            val inputComplete = missingData.isEmpty()
                            Surface(
                                modifier = Modifier.fillMaxWidth(), 
                                color = if (inputComplete) Color(0xFFE8F5E9) else Color(0xFFFDE9C1), 
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (inputComplete) Icons.Default.CheckCircle else Icons.Default.Warning, 
                                        null, 
                                        tint = if (inputComplete) Color(0xFF2E7D32) else Color(0xFF855D10), 
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = if (inputComplete) "Semua data harian sudah lengkap" else "Data ${missingData.joinToString(", ")} hari ini belum diinput", 
                                        color = if (inputComplete) Color(0xFF2E7D32) else Color(0xFF855D10), 
                                        fontSize = 14.sp, 
                                        fontWeight = FontWeight.Bold, 
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // Banner 2: Transaksi Belum Bayar
                            if (unpaidPakanCount > 0) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    modifier = Modifier.fillMaxWidth().clickable { showUnpaidPakanDialog = true },
                                    color = Color(0xFFFFEBEE),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Payments, null, tint = Color(0xFFC62828), modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = "$unpaidPakanCount transaksi pakan belum dibayar", 
                                            color = Color(0xFFC62828), 
                                            fontSize = 13.sp, 
                                            fontWeight = FontWeight.Bold, 
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.ChevronRight, null, tint = Color(0xFFC62828), modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Kontrol Admin: Toggle Kunci untuk Staf/Petugas
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = if (isHistoryUnlocked) Color(0xFFFFF9C4) else Color(0xFFF1F4ED),
                                shape = RoundedCornerShape(12.dp),
                                border = if (isHistoryUnlocked) BorderStroke(1.dp, Color(0xFFFBC02D)) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            if (isHistoryUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = if (isHistoryUnlocked) Color(0xFF855D10) else Color.Gray,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                "Mode Edit Staf & Petugas",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.Black
                                            )
                                            Text(
                                                if (isHistoryUnlocked) "Gembok data lama TERBUKA" else "Data lama TERKUNCI",
                                                fontSize = 10.sp,
                                                color = if (isHistoryUnlocked) Color(0xFF855D10) else Color.Gray
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = isHistoryUnlocked,
                                        onCheckedChange = { newVal ->
                                            db.collection("settings").document("app_config")
                                                .set(mapOf("isHistoryUnlocked" to newVal), com.google.firebase.firestore.SetOptions.merge())
                                        },
                                        modifier = Modifier.scale(0.8f),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Color(0xFFFBC02D)
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showUnpaidPakanDialog) {
        val cf = java.text.NumberFormat.getNumberInstance(Locale("id", "ID"))
        AlertDialog(onDismissRequest = { showUnpaidPakanDialog = false }, title = { Text("Pilih Transaksi Pakan", fontWeight = FontWeight.ExtraBold) }, text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (unpaidPakanList.isEmpty()) Text("Semua pakan sudah lunas.")
                else unpaidPakanList.forEach { p ->
                    val status = p["status_pembayaran"].toString()
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))) {
                        val total = (p["harga_total"] as? Number)?.toLong() ?: 0L
                        val terbayar = (p["terbayar"] as? Number)?.toLong() ?: 0L
                        val sisa = total - terbayar
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(p["tanggal"].toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                if (status == "Menunggu Verifikasi") {
                                    Surface(color = Color(0xFFFFF7E6), shape = RoundedCornerShape(4.dp)) {
                                        Text("Butuh Verif", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45F06), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Text("Jumlah: ${p["jumlah"]} kg", fontSize = 13.sp)
                            Text("Sisa Tagihan: Rp ${cf.format(sisa)}", fontSize = 13.sp, color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { showUnpaidPakanDialog = false }) { Text("Tutup") } }, shape = RoundedCornerShape(16.dp), containerColor = Color.White)
    }
}

@Composable
fun ChartCard(title: String, selectedPeriod: String, onPeriodChange: (String) -> Unit, content: @Composable () -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = Color.White, border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.4f))) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                Row(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF1F4F9)).padding(2.dp)) {
                    listOf("7 Hari", "Bulan Ini").forEach { p ->
                        val isS = selectedPeriod == p
                        Surface(modifier = Modifier.clickable { onPeriodChange(p) }.clip(RoundedCornerShape(6.dp)), color = if (isS) Color.White else Color.Transparent) {
                            Text(text = p, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = if (isS) Color(0xFF1B5E20) else Color.Gray)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            content()
        }
    }
}

@Composable
fun SummarySmallCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Color(0xFFF8F9FA), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = color)
        }
    }
}

@Composable
fun BarChart(productionData: List<ProductionChartData>) {
    val maxTotal = productionData.maxOfOrNull { it.total }?.toFloat() ?: 100f
    val displayMax = if (maxTotal == 0f) 100f else maxTotal * 1.3f 
    val avgVal = if (productionData.isNotEmpty()) productionData.map { it.total.toDouble() }.average() else 0.0
    Column {
        Box(modifier = Modifier.fillMaxWidth().height(170.dp).background(Color(0xFFF9FBF7), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 12.dp)) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp)) {
                if (avgVal > 0) {
                    val y = size.height - (avgVal.toFloat() / displayMax * size.height)
                    drawLine(color = Color.Gray.copy(alpha = 0.3f), start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
                }
            }
            Row(modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                productionData.forEach { data ->
                    val h = (data.total.toFloat() / displayMax).coerceIn(0.01f, 1f)
                    val nF = if(data.total > 0) data.normal.toFloat() / data.total else 1f
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom, modifier = Modifier.fillMaxHeight().weight(1f)) {
                        if (data.total > 0) {
                            val q = (data.normal.toDouble() / data.total * 100).toInt()
                            Text(text = "$q%", fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = if(q > 90) Color(0xFF2E7D32) else Color(0xFFC62828))
                        }
                        Text(text = data.total.toString(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(modifier = Modifier.width(20.dp).fillMaxHeight(h).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(Color.Black)) {
                            Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(nF).align(Alignment.BottomCenter).background(Color(0xFF2E7D32)))
                        }
                    }
                }
            }
            Column(modifier = Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(text = String.format(Locale("id", "ID"), "%.0f Kg", maxTotal), fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                if (avgVal > 0) Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { Text("Rata-rata", fontSize = 9.sp, color = Color.Gray.copy(alpha = 0.5f), modifier = Modifier.offset(y = (-10).dp)) }
                Text(text = "0", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            productionData.forEach { data -> 
                Text(
                    text = data.day, 
                    fontSize = 10.sp, 
                    color = Color.Black, 
                    modifier = Modifier.weight(1f), 
                    textAlign = TextAlign.Center, 
                    fontWeight = FontWeight.Bold,
                    lineHeight = 12.sp
                ) 
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            LegendItem(Color(0xFF2E7D32), "Normal"); Spacer(modifier = Modifier.width(20.dp)); LegendItem(Color.Black, "Rusak")
        }
    }
}

@Composable
fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
    }
}

data class ProductionChartData(val day: String, val normal: Int, val broken: Int) { val total: Int get() = normal + broken }

@Composable
fun LineChart(incomeData: List<Float>, expenseData: List<Float>, labels: List<String>) {
    val maxVal = maxOf(incomeData.maxOfOrNull { it } ?: 1f, expenseData.maxOfOrNull { it } ?: 1f)
    val displayMax = if (maxVal == 0f) 100f else maxVal * 1.3f
    val currencyFormatter = java.text.NumberFormat.getNumberInstance(Locale("id", "ID"))
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    Box(modifier = Modifier.fillMaxWidth().height(180.dp).background(Color(0xFFF9FBF7), RoundedCornerShape(12.dp)).padding(end = 12.dp, top = 12.dp, bottom = 12.dp)) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxHeight().width(50.dp).padding(vertical = 24.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
                Text(text = formatCompact(maxVal), fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Text(text = formatCompact(maxVal / 2), fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold); Text(text = "0", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            }
            Box(modifier = Modifier.weight(1f)) {
                Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 24.dp, horizontal = 12.dp).pointerInput(incomeData) {
                    detectTapGestures { offset ->
                        val hP = 0.dp.toPx(); val uW = size.width; val sp = uW / (incomeData.size - 1)
                        val index = ((offset.x - hP) / sp).let { kotlin.math.round(it).toInt() }.coerceIn(0, incomeData.size - 1)
                        selectedIndex = if (selectedIndex == index) null else index
                    }
                }) {
                    if (incomeData.size < 2) return@Canvas
                    val w = size.width; val h = size.height; val sp = w / (incomeData.size - 1)
                    fun nY(v: Float): Float = h - (v / displayMax * h)
                    for (i in 0..2) { val y = h * i / 2; drawLine(Color.LightGray.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx()) }
                    selectedIndex?.let { idx ->
                        val x = idx * sp
                        drawLine(color = Color(0xFF1B5E20).copy(alpha = 0.4f), start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
                    }
                    fun dTr(d: List<Float>, c: Color) {
                        val pts = d.indices.map { i -> Offset(i * sp, nY(d[i])) }
                        val p = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            for (i in 1 until pts.size) { val pr = pts[i - 1]; val cr = pts[i]; cubicTo(pr.x + (cr.x - pr.x) / 2f, pr.y, pr.x + (cr.x - pr.x) / 2f, cr.y, cr.x, cr.y) }
                        }
                        drawPath(p, c, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                        pts.forEachIndexed { idx, o -> val isS = selectedIndex == idx; drawCircle(c, (if (isS) 10.dp else 7.dp).toPx(), o); if (isS) drawCircle(Color.White, 4.dp.toPx(), o) }
                    }
                    dTr(incomeData, Color(0xFF2E7D32)); dTr(expenseData, Color(0xFFC62828))
                }
                selectedIndex?.let { idx ->
                    Column(modifier = Modifier.align(Alignment.TopCenter).offset(y = (-10).dp).background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(8.dp)).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Detail ${labels[idx]}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("Masuk: Rp ${currencyFormatter.format(incomeData[idx])}", color = Color(0xFF81C784), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Keluar: Rp ${currencyFormatter.format(expenseData[idx])}", color = Color(0xFFE57373), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(modifier = Modifier.fillMaxWidth().padding(start = 62.dp, end = 24.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        labels.forEach { label -> 
            Text(
                text = label, 
                fontSize = 10.sp, 
                fontWeight = FontWeight.Bold, 
                color = Color.Black, 
                modifier = Modifier.weight(1f), 
                textAlign = TextAlign.Center,
                lineHeight = 12.sp
            ) 
        }
    }
}

fun formatCompact(value: Float): String = when { 
    value >= 1_000_000 -> {
        val millions = value / 1_000_000
        if (millions % 1.0 == 0.0) String.format(Locale("id", "ID"), "%.0f Jt", millions)
        else String.format(Locale("id", "ID"), "%.2f Jt", millions).replace(",00", "")
    }
    value >= 1_000 -> {
        val thousands = value / 1_000
        if (thousands % 1.0 == 0.0) String.format(Locale("id", "ID"), "%.0f Rb", thousands)
        else String.format(Locale("id", "ID"), "%.1f Rb", thousands).replace(",0", "")
    }
    else -> value.toInt().toString() 
}
