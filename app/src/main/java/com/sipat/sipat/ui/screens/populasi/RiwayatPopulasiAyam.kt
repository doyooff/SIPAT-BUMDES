package com.sipat.sipat.ui.screens.populasi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sipat.sipat.model.PopulasiEntry
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiwayatPopulasiAyam(
    isAdmin: Boolean = false,
    onBack: () -> Unit,
    onEditEntry: (PopulasiEntry) -> Unit,
    onDeleteEntry: (PopulasiEntry) -> Unit
) {
    BackHandler(onBack = onBack)
    
    val db = FirebaseFirestore.getInstance()
    var historyList by remember { mutableStateOf(listOf<PopulasiEntry>()) }
    var isLoading by remember { mutableStateOf(true) }
    var showDeleteDialog by remember { mutableStateOf<PopulasiEntry?>(null) }

    // Filter states
    var selectedFilter by remember { mutableStateOf("Semua") }
    val quickFilters = listOf("Semua")
    
    var showRangePicker by remember { mutableStateOf(false) }
    var pickingType by remember { mutableStateOf("start") } // "start" or "end"
    val datePickerState = rememberDatePickerState()
    
    var customStartDate by remember { mutableStateOf<Long?>(null) }
    var customEndDate by remember { mutableStateOf<Long?>(null) }

    // Pagination states
    var currentPage by remember { mutableStateOf(1) }
    val itemsPerPage = 10

    // Stats states
    var displayTotalMati by remember { mutableLongStateOf(0L) }
    var displayTotalTambah by remember { mutableLongStateOf(0L) }
    var currentPopulation by remember { mutableLongStateOf(0L) }
    var statsLabel by remember { mutableStateOf("7 hari terakhir") }
    
    // Remote Lock State
    var isHistoryUnlockedByAdmin by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        // Fetch Current Population
        val regStock = db.collection("stok_global").document("populasi")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    currentPopulation = (snapshot.get("total") as? Number)?.toLong() ?: 0L
                }
            }

        // Fetch History
        val regHistory = db.collection("data_populasi")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    historyList = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(PopulasiEntry::class.java)?.copy(id = doc.id)
                    }
                    isLoading = false
                }
            }
            
        val regSettings = db.collection("settings").document("app_config").addSnapshotListener { snapshot, _ ->
            isHistoryUnlockedByAdmin = snapshot?.getBoolean("isHistoryUnlocked") ?: false
        }

        onDispose {
            regStock.remove()
            regHistory.remove()
            regSettings.remove()
        }
    }

    // Dynamic Stats Calculation
    LaunchedEffect(historyList, selectedFilter, customStartDate, customEndDate) {
        val startA: Date
        val endA: Date
        
        when (selectedFilter) {
            "Custom" -> {
                if (customStartDate != null && customEndDate != null) {
                    val cal = Calendar.getInstance()
                    cal.timeInMillis = customStartDate!!
                    cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                    startA = cal.time
                    
                    cal.timeInMillis = customEndDate!!
                    cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
                    endA = cal.time
                    
                    val sdf = SimpleDateFormat("d MMMM", Locale("id", "ID"))
                    statsLabel = "${sdf.format(startA)} - ${sdf.format(endA)}"
                } else return@LaunchedEffect
            }
            else -> { 
                val cal = Calendar.getInstance()
                cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59)
                endA = cal.time
                
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
                startA = cal.time
                statsLabel = "7 hari terakhir"
            }
        }

        val currentPeriodItems = historyList.filter { 
            val d = it.timestamp?.toDate() ?: Date(0)
            !d.before(startA) && !d.after(endA)
        }
        
        displayTotalMati = currentPeriodItems.filter { it.tipe == "Kematian" }.sumOf { it.jumlah }
        displayTotalTambah = currentPeriodItems.filter { it.tipe == "Tambah Bibit" }.sumOf { it.jumlah }
    }

    val filteredHistory = remember(historyList, selectedFilter, customStartDate, customEndDate) {
        historyList.filter { entry ->
            val timestamp = entry.timestamp?.toDate() ?: Date()
            
            when (selectedFilter) {
                "Custom" -> {
                    if (customStartDate != null && customEndDate != null) {
                        val cal = Calendar.getInstance()
                        cal.timeInMillis = customStartDate!!
                        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                        val start = cal.time
                        
                        cal.timeInMillis = customEndDate!!
                        cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
                        val end = cal.time
                        
                        !timestamp.before(start) && !timestamp.after(end)
                    } else true
                }
                else -> true
            }
        }
    }

    val totalPages = maxOf(1, (filteredHistory.size + itemsPerPage - 1) / itemsPerPage)
    val paginatedHistory = remember(filteredHistory, currentPage) {
        filteredHistory.drop((currentPage - 1) * itemsPerPage).take(itemsPerPage)
    }

    LaunchedEffect(selectedFilter, customStartDate, customEndDate) {
        currentPage = 1
    }

    if (showRangePicker) {
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selected = datePickerState.selectedDateMillis
                    if (selected != null) {
                        if (pickingType == "start") {
                            customStartDate = selected
                        } else {
                            customEndDate = selected
                        }
                        selectedFilter = "Custom"
                    }
                    showRangePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showRangePicker = false }) { Text("Batal") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Riwayat Populasi Ayam", color = Color(0xFF1B5E20), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.Black)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8F9FA))
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(Color(0xFFF8F9FA)).padding(paddingValues).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                // Summary Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1B5E20)),
                    elevation = CardDefaults.cardElevation(1.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(statsLabel, color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Total kematian", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "$displayTotalMati ekor",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tambah bibit", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "$displayTotalTambah ekor",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Populasi saat ini", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "$currentPopulation ekor",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            // Slot kosong untuk menyeimbangkan layout
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(quickFilters) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { 
                                    selectedFilter = filter
                                    if (filter != "Custom") {
                                        customStartDate = null
                                        customEndDate = null
                                    }
                                },
                                label = { Text(filter, fontSize = 12.sp) },
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedFilter == "Custom",
                                onClick = { selectedFilter = "Custom" },
                                label = { Text("Rentang Tanggal", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Default.DateRange, null, modifier = Modifier.size(16.dp)) },
                                shape = RoundedCornerShape(16.dp)
                            )
                        }
                    }

                    if (selectedFilter == "Custom") {
                        val sdf = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { 
                                    pickingType = "start"
                                    showRangePicker = true 
                                },
                                modifier = Modifier.weight(1f).height(36.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = androidx.compose.foundation.BorderStroke(0.5.dp, if (customStartDate == null) Color.LightGray else Color(0xFF1B5E20))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = customStartDate?.let { sdf.format(Date(it)) } ?: "Mulai",
                                        fontSize = 11.sp,
                                        color = if (customStartDate == null) Color.Gray else Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(12.dp), tint = Color.Gray)
                                }
                            }

                            Text("s/d", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)

                            Surface(
                                onClick = { 
                                    pickingType = "end"
                                    showRangePicker = true 
                                },
                                modifier = Modifier.weight(1f).height(36.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = androidx.compose.foundation.BorderStroke(0.5.dp, if (customEndDate == null) Color.LightGray else Color(0xFF1B5E20))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = customEndDate?.let { sdf.format(Date(it)) } ?: "Sampai",
                                        fontSize = 11.sp,
                                        color = if (customEndDate == null) Color.Gray else Color.Black,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(12.dp), tint = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                item { Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFF1B5E20)) } }
            } else if (historyList.isEmpty()) {
                item { Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text("Belum ada data", color = Color.Gray) } }
            } else {
                items(paginatedHistory) { entry ->
                    val isEntryToday = isSameDay(entry.timestamp?.toDate() ?: Date(), Date())
                    val canEdit = isEntryToday || isAdmin || isHistoryUnlockedByAdmin
                    
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(1.dp),
                        border = BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.3f))
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.timestamp?.toDate()?.let { 
                                        SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(it) 
                                    } ?: entry.tanggal,
                                    fontWeight = FontWeight.Bold, 
                                    fontSize = 14.sp, 
                                    color = Color.Black
                                )
                                Text(if (isEntryToday) "Diinput ${entry.waktu}" else if(isAdmin || isHistoryUnlockedByAdmin) "Akses Terbuka" else "Terkunci", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${entry.jumlah} Ekor", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color.Black)
                                Text(entry.tipe, color = if(entry.tipe == "Kematian") Color(0xFFC62828) else Color(0xFF1B5E20), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                
                                if (canEdit) {
                                    Row {
                                        IconButton(onClick = { onEditEntry(entry) }, modifier = Modifier.size(24.dp)) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFF1B5E20), modifier = Modifier.size(18.dp)) }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        IconButton(onClick = { showDeleteDialog = entry }, modifier = Modifier.size(24.dp)) { Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFC62828), modifier = Modifier.size(18.dp)) }
                                    }
                                } else {
                                    Icon(Icons.Default.Lock, contentDescription = "Terkunci", tint = Color.LightGray, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                if (totalPages > 1) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { if (currentPage > 1) currentPage-- },
                                enabled = currentPage > 1
                            ) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Sebelumnya")
                            }
                            
                            Text(
                                text = "Halaman $currentPage dari $totalPages",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            
                            IconButton(
                                onClick = { if (currentPage < totalPages) currentPage++ },
                                enabled = currentPage < totalPages
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Selanjutnya")
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }

        if (showDeleteDialog != null) {
            val entry = showDeleteDialog!!
            AlertDialog(
                onDismissRequest = { showDeleteDialog = null },
                title = { Text("Hapus Data Populasi", fontWeight = FontWeight.Bold) },
                text = { 
                    Text("Apakah Anda yakin ingin menghapus data populasi tanggal ${entry.tanggal} sebesar ${entry.jumlah} ekor? Tindakan ini akan menyesuaikan total populasi ayam secara otomatis.") 
                },
                confirmButton = {
                    TextButton(onClick = {
                        showDeleteDialog = null
                        onDeleteEntry(entry)
                    }) { Text("Hapus", color = Color.Red, fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { showDeleteDialog = null }) { Text("Batal") } },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }
    }
}

private fun isSameDay(date1: Date, date2: Date): Boolean {
    val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    return sdf.format(date1) == sdf.format(date2)
}
