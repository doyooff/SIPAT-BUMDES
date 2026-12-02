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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sipat.sipat.model.UserActivity
import com.sipat.sipat.ui.components.ActivityItem
import com.sipat.sipat.ui.components.DashboardWrapper
import com.sipat.sipat.ui.components.InfoCard
import com.sipat.sipat.ui.screens.profile.ProfileScreen
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun PetugasDashboard(
    userId: String,
    name: String, 
    onLogout: () -> Unit, 
    onNavigateToInput: () -> Unit,
    onNavigateToRiwayat: () -> Unit,
    onNavigateToPakan: () -> Unit,
    onNavigateToRiwayatPakan: () -> Unit,
    onNavigateToPopulasi: () -> Unit,
    onNavigateToRiwayatPopulasi: () -> Unit,
    onNavigateToEditProfile: () -> Unit,
    selectedTab: String = "dashboard",
    onTabSelected: (String) -> Unit
) {
    // State untuk data real-time
    var currentStock by remember { mutableLongStateOf(0L) }
    var currentEggStock by remember { mutableDoubleStateOf(0.0) }
    var normalEggStock by remember { mutableDoubleStateOf(0.0) }
    var brokenEggStock by remember { mutableDoubleStateOf(0.0) }
    var currentPopulation by remember { mutableLongStateOf(0L) }
    var recentActivities by remember { mutableStateOf(listOf<UserActivity>()) }
    var profileImageUrl by remember { mutableStateOf<String?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    var selectedActivityDetail by remember { mutableStateOf<UserActivity?>(null) }

    // State untuk status input hari ini
    var hasInputTelurToday by remember { mutableStateOf(false) }
    var hasInputPakanToday by remember { mutableStateOf(false) }
    
    val db = FirebaseFirestore.getInstance()
    val context = androidx.compose.ui.platform.LocalContext.current

    val tabs = listOf("dashboard", "profile")
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(selectedTab).coerceAtLeast(0)) { tabs.size }
    
    // Sinkronisasi pager dengan selectedTab dari parent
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

    // Sinkronisasi selectedTab kembali ke parent hanya saat swipe SELESAI
    LaunchedEffect(pagerState.settledPage) {
        onTabSelected(tabs[pagerState.settledPage])
    }

    val currentDisplayTab = tabs[pagerState.currentPage]
    val dashboardTitle = remember(currentDisplayTab) {
        if (currentDisplayTab == "profile") "Profil Pengguna" else "Dashboard Petugas Kandang"
    }

    // Penanganan Tombol Kembali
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

    // Listener Real-time dengan pembersihan yang tepat
    DisposableEffect(Unit) {
        val regPakan = db.collection("stok_global").document("pakan")
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null && snapshot.exists()) {
                    val data = snapshot.get("total")
                    currentStock = if (data is Number) data.toLong() else 0L
                }
            }

        val regTelur = db.collection("stok_global").document("telur")
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null && snapshot.exists()) {
                    currentEggStock = (snapshot.get("total") as? Number)?.toDouble() ?: 0.0
                    normalEggStock = (snapshot.get("normal") as? Number)?.toDouble() ?: 0.0
                    brokenEggStock = (snapshot.get("broken") as? Number)?.toDouble() ?: 0.0
                }
            }

        val regPopulasi = db.collection("stok_global").document("populasi")
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null && snapshot.exists()) {
                    val data = snapshot.get("total")
                    currentPopulation = if (data is Number) data.toLong() else 0L
                }
            }

        val regAktivitas = db.collection("aktivitas_terakhir")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(30) // Batas ditingkatkan untuk memastikan data cukup setelah difilter
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                if (snapshot != null) {
                    val allActivities = snapshot.toObjects(UserActivity::class.java)
                    // Filter aktivitas: hanya miliki petugas ini dan sembunyikan aktivitas admin/staf
                    recentActivities = allActivities.filter { 
                        it.petugas_id == userId &&
                        !it.judul.contains("Verifikasi", ignoreCase = true) && 
                        !it.judul.contains("Bayar Cicilan", ignoreCase = true) &&
                        !it.judul.contains("Penjualan Telur", ignoreCase = true)
                    }.take(5)
                    
                    if (snapshot.size() > 100) {
                        val batch = db.batch()
                        snapshot.documents.drop(100).forEach { doc ->
                            batch.delete(doc.reference)
                        }
                        batch.commit()
                    }
                }
            }

        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.time
        val tsToday = com.google.firebase.Timestamp(startOfToday)

        val regCheckTelur = db.collection("produksi_telur")
            .whereGreaterThanOrEqualTo("timestamp", tsToday)
            .addSnapshotListener { snapshot, _ ->
                hasInputTelurToday = snapshot != null && !snapshot.isEmpty
            }

        val regCheckPakan = db.collection("data_pakan")
            .whereGreaterThanOrEqualTo("timestamp", tsToday)
            .addSnapshotListener { snapshot, _ ->
                hasInputPakanToday = snapshot != null && !snapshot.isEmpty
            }

        onDispose {
            regPakan.remove()
            regTelur.remove()
            regPopulasi.remove()
            regAktivitas.remove()
            regCheckTelur.remove()
            regCheckPakan.remove()
        }
    }

    // Listener Real-time untuk data user (foto profil)
    DisposableEffect(userId) {
        val regProfile = if (userId.isNotEmpty()) {
            db.collection("users").document(userId)
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null && snapshot.exists()) {
                        profileImageUrl = snapshot.getString("profileImageUrl")
                    }
                }
        } else null

        onDispose {
            regProfile?.remove()
        }
    }

    DashboardWrapper(
        title = dashboardTitle,
        showCustomTopBar = true,
        showTopBar = currentDisplayTab != "dashboard",
        selectedTab = currentDisplayTab,
        onTabSelected = onTabSelected,
        profileImageUrl = profileImageUrl,
        onLogout = onLogout,
        onProfileClick = { onTabSelected("profile") },
        onBackClick = if (currentDisplayTab != "dashboard") { { onTabSelected("dashboard") } } else null,
        showNotificationIcon = false
    ) { paddingValues ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            beyondViewportPageCount = tabs.size
        ) { page ->
            if (tabs[page] == "profile") {
                ProfileScreen(
                    userId = userId,
                    name = name, 
                    role = "Petugas Kandang", 
                    onLogout = onLogout,
                    onEditProfile = onNavigateToEditProfile
                )
            } else {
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
                        // Header: Profil & Salam
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Halo, $name", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Badge, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    // Ganti ke bahasa Indonesia
                                    Text("Petugas Kandang", color = Color(0xFF1B5E20), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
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
                                if (!profileImageUrl.isNullOrEmpty()) {
                                    coil.compose.AsyncImage(
                                        model = profileImageUrl,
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

                        // Kartu Utama: Total Stok Telur
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Total stok telur saat ini",
                                        color = Color(0xFF1B5E20),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { onNavigateToRiwayat() }
                                    ) {
                                        Text(
                                            "Lihat riwayat",
                                            color = Color.Gray,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = Color.Gray,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(12.dp))
                                
                                Row(verticalAlignment = Alignment.Bottom) {
                                    val formattedEggStock = if (currentEggStock % 1.0 == 0.0) 
                                        String.format(Locale("id", "ID"), "%.0f", currentEggStock) 
                                    else 
                                        String.format(Locale("id", "ID"), "%.1f", currentEggStock)
                                    
                                    Text(
                                        formattedEggStock,
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.Black
                                    )
                                    Text(
                                        " Kg",
                                        fontSize = 16.sp,
                                        color = Color.Black,
                                        modifier = Modifier.padding(bottom = 6.dp),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
                                Spacer(modifier = Modifier.height(12.dp))
                                
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Telur normal", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                                        val formattedNormal = if (normalEggStock % 1.0 == 0.0) 
                                            String.format(Locale("id", "ID"), "%.0f Kg", normalEggStock) 
                                        else 
                                            String.format(Locale("id", "ID"), "%.1f Kg", normalEggStock)
                                        
                                        Text(
                                            formattedNormal,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.Black
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Telur rusak", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                                        val formattedBroken = if (brokenEggStock % 1.0 == 0.0) 
                                            String.format(Locale("id", "ID"), "%.0f Kg", brokenEggStock) 
                                        else 
                                            String.format(Locale("id", "ID"), "%.1f Kg", brokenEggStock)
                                        
                                        Text(
                                            formattedBroken,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.Black
                                        )
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(16.dp))
                                LinearProgressIndicator(
                                    progress = { if(currentEggStock > 0) (normalEggStock / currentEggStock).toFloat() else 0f },
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                    color = Color(0xFF1B5E20),
                                    trackColor = Color.Black
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Rasio telur normal vs rusak",
                                    color = Color.Black,
                                    fontSize = 11.sp,
                                    modifier = Modifier.align(Alignment.End),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Kartu Sub: Stok Pakan & Populasi
                        val feedStockColor = when {
                            currentStock > 500 -> Color(0xFF1B5E20) // Hijau Tua
                            currentStock >= 200 -> Color(0xFFFBC02D) // Kuning
                            else -> Color(0xFFD32F2F) // Merah
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            InfoCard(
                                modifier = Modifier.weight(1f).clickable { onNavigateToRiwayatPakan() },
                                label = "Stok pakan",
                                value = currentStock.toString(),
                                unit = "kg",
                                icon = Icons.Default.Inventory,
                                iconColor = Color.White,
                                containerColor = feedStockColor,
                                contentColor = Color.White,
                                showArrow = true
                            )
                            InfoCard(
                                modifier = Modifier.weight(1f).clickable { onNavigateToRiwayatPopulasi() },
                                label = "Populasi ayam",
                                value = currentPopulation.toString(),
                                unit = "Ekor",
                                icon = Icons.Default.Warehouse,
                                iconColor = Color(0xFFD81B60),
                                containerColor = Color(0xFFF9F9F9),
                                showArrow = true
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Aksi Cepat
                        Text("Aksi cepat", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(modifier = Modifier.height(6.dp))

                        Button(
                            onClick = onNavigateToInput,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1B5E20),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Catat Produksi Telur", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onNavigateToPakan,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1B5E20)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1B5E20).copy(alpha = 0.5f))
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Stok Pakan", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onNavigateToPopulasi,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1B5E20)),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1B5E20).copy(alpha = 0.5f))
                            ) {
                                Icon(Icons.Default.PersonAddAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Populasi", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Bagian Banner Status
                        val missingData = mutableListOf<String>()
                        if (!hasInputTelurToday) missingData.add("telur")
                        if (!hasInputPakanToday) missingData.add("pakan")

                        val bannerColor = if (missingData.isEmpty()) Color(0xFFE8F5E9) else Color(0xFFFDE9C1)
                        val bannerContentColor = if (missingData.isEmpty()) Color(0xFF1B5E20) else Color(0xFF855D10)
                        val bannerIcon = if (missingData.isEmpty()) Icons.Default.CheckCircle else Icons.Default.Warning

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { 
                                    if (missingData.isNotEmpty()) {
                                        if (!hasInputTelurToday) onNavigateToInput()
                                        else if (!hasInputPakanToday) onNavigateToPakan()
                                    }
                                },
                            color = bannerColor,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    bannerIcon,
                                    contentDescription = null,
                                    tint = bannerContentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = when {
                                        missingData.isEmpty() -> "Semua data hari ini sudah lengkap"
                                        missingData.size == 1 -> "Data ${missingData[0]} hari ini belum diinput"
                                        else -> "${missingData.size} data hari ini belum diinput: ${missingData.joinToString(", ")}"
                                    },
                                    color = bannerContentColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = bannerContentColor.copy(alpha = 0.5f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Aktivitas Terakhir
                        Text("Aktivitas terakhir", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(modifier = Modifier.height(6.dp))

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, Color.LightGray.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Column {
                                if (recentActivities.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                        Text("Belum ada aktivitas", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    }
                                } else {
                                    recentActivities.forEachIndexed { index, activity ->
                                        val activityDate = activity.timestamp?.toDate() ?: Date()
                                        val sdfDay = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
                                        val todayStr = sdfDay.format(Date())
                                        val yesterdayStr = sdfDay.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time)
                                        val entryDayStr = sdfDay.format(activityDate)

                                        val diffMillis = Date().time - activityDate.time
                                        val diffMinutes = diffMillis / (60 * 1000)
                                        val diffHours = diffMillis / (60 * 60 * 1000)

                                        val timeLabel = when {
                                            diffMinutes < 1 -> "Baru saja"
                                            diffMinutes < 60 -> "$diffMinutes menit yang lalu"
                                            diffHours < 24 && entryDayStr == todayStr -> "$diffHours jam yang lalu"
                                            entryDayStr == todayStr -> "Hari ini, ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(activityDate)}"
                                            entryDayStr == yesterdayStr -> "Kemarin, ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(activityDate)}"
                                            else -> SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID")).format(activityDate)
                                        }
                                        
                                        Box(modifier = Modifier.clickable { selectedActivityDetail = activity }) {
                                            ActivityItem(
                                                title = activity.judul,
                                                description = activity.deskripsi,
                                                time = timeLabel,
                                                icon = when(activity.tipe) {
                                                    "telur" -> Icons.Default.Egg
                                                    "pakan" -> Icons.Default.Inventory
                                                    "populasi" -> Icons.Default.Warehouse
                                                    else -> Icons.Default.History
                                                }
                                            )
                                        }
                                        if (index < recentActivities.size - 1) {
                                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = Color.LightGray)
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }

    // Dialog Detail Aktivitas
    if (selectedActivityDetail != null) {
        val activity = selectedActivityDetail!!
        AlertDialog(
            onDismissRequest = { selectedActivityDetail = null },
            title = { Text("Detail Aktivitas", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DetailItem("Jenis Aktivitas", activity.judul)
                    DetailItem("Rincian Data", activity.deskripsi)
                    DetailItem("Petugas", activity.petugas_nama ?: "Sistem")
                    DetailItem("Waktu", activity.timestamp?.toDate()?.let { 
                        SimpleDateFormat("EEEE, dd MMMM yyyy, HH:mm:ss", Locale("id", "ID")).format(it) 
                    } ?: "-")
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedActivityDetail = null }) {
                    Text("Tutup", fontWeight = FontWeight.Bold)
                }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = Color.White
        )
    }
}

@Composable
fun DetailItem(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
        Text(value, fontSize = 14.sp, color = Color.Black, fontWeight = FontWeight.SemiBold)
    }
}
