package com.sipat.sipat.ui.screens.telur

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.webkit.WebView
import android.webkit.WebViewClient
import com.sipat.sipat.model.ProduksiEntry
import com.sipat.sipat.ui.components.ActionButton
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiwayatProduksiTelur(
    isAdmin: Boolean = false,
    onBack: () -> Unit,
    onEditEntry: (ProduksiEntry) -> Unit,
    onDeleteEntry: (ProduksiEntry) -> Unit
) {
    BackHandler(onBack = onBack)
    
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current
    var historyList by remember { mutableStateOf(listOf<ProduksiEntry>()) }
    var isLoading by remember { mutableStateOf(true) }
    var showDeleteDialog by remember { mutableStateOf<ProduksiEntry?>(null) }

    // Filter states
    var selectedFilter by remember { mutableStateOf("Semua") }
    val quickFilters = listOf("Semua")
    
    var showRangePicker by remember { mutableStateOf(false) }
    var pickingType by remember { mutableStateOf("start") } // "start" or "end"
    val datePickerState = rememberDatePickerState()
    
    var customStartDate by remember { mutableStateOf<Long?>(null) }
    var customEndDate by remember { mutableStateOf<Long?>(null) }
    var showExportOptions by remember { mutableStateOf(false) }

    val filteredHistory = remember(historyList, selectedFilter, customStartDate, customEndDate) {
        historyList.filter { entry ->
            val timestamp = entry.timestamp?.toDate() ?: Date()
            
            when (selectedFilter) {
                "Custom" -> {
                    if (customStartDate != null && customEndDate != null) {
                        val calS = Calendar.getInstance().apply { 
                            timeInMillis = customStartDate!!
                            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                        }
                        val calE = Calendar.getInstance().apply { 
                            timeInMillis = customEndDate!!
                            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
                        }
                        !timestamp.before(calS.time) && !timestamp.after(calE.time)
                    } else true
                }
                else -> true
            }
        }
    }

    // Helper for PDF Generation
    fun generatePdfReport(data: List<ProduksiEntry>) {
        val periodLabel = if (selectedFilter == "Custom" && customStartDate != null) {
            val sdf = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
            "${sdf.format(Date(customStartDate!!))} - ${sdf.format(Date(customEndDate ?: customStartDate!!))}"
        } else selectedFilter

        var sumNormal = 0.0
        var sumRusak = 0.0
        var sumTotal = 0.0
        
        val tableRows = data.mapIndexed { index, entry ->
            sumNormal += entry.telur_normal
            sumRusak += entry.telur_rusak
            sumTotal += entry.total_telur
            "<tr><td>${index + 1}</td><td>${entry.tanggal}</td><td>${String.format(Locale("id", "ID"), "%.1f", entry.telur_normal)}</td><td>${String.format(Locale("id", "ID"), "%.1f", entry.telur_rusak)}</td><td>${String.format(Locale("id", "ID"), "%.1f", entry.total_telur)}</td><td>${entry.petugas}</td><td>${entry.catatan}</td></tr>"
        }.joinToString("")

        val htmlContent = """
            <html><head><meta charset='utf-8'><style>
            body { font-family: Arial, sans-serif; padding: 20px; font-size: 12pt; }
            h2 { color: #1B5E20; text-align: center; font-size: 18pt; }
            p { font-size: 12pt; margin-bottom: 20px; }
            table { border-collapse: collapse; width: 100%; font-size: 12pt; }
            th, td { border: 1px solid black; padding: 8px; text-align: left; }
            th { background-color: #1B5E20; color: white; }
            tr:nth-child(even) { background-color: #fafafa; }
            .footer { font-weight: bold; background-color: #eee; }
            </style></head><body>
            <h2>LAPORAN PRODUKSI TELUR</h2>
            <p>Periode: $periodLabel</p>
            <table>
            <thead><tr><th>No</th><th>Tanggal</th><th>Normal (Kg)</th><th>Rusak (Kg)</th><th>Total (Kg)</th><th>Petugas</th><th>Catatan</th></tr></thead>
            <tbody>
            $tableRows
            <tr class='footer'><td colspan='2' style='text-align:center'>TOTAL</td><td>${String.format(Locale("id", "ID"), "%.1f", sumNormal)}</td><td>${String.format(Locale("id", "ID"), "%.1f", sumRusak)}</td><td>${String.format(Locale("id", "ID"), "%.1f", sumTotal)}</td><td colspan='2'></td></tr>
            </tbody>
            </table></body></html>
        """.trimIndent()

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
                val printAdapter = webView.createPrintDocumentAdapter("Laporan_Produksi")
                printManager.print("Laporan Produksi PDF", printAdapter, android.print.PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
    }

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.ms-excel")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val writer = outputStream.bufferedWriter()
                    val periodLabel = if (selectedFilter == "Custom" && customStartDate != null) {
                        val sdf = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
                        "${sdf.format(Date(customStartDate!!))} - ${sdf.format(Date(customEndDate ?: customStartDate!!))}"
                    } else selectedFilter
                    
                    writer.write("<html><head><meta charset='utf-8'><style>body { font-family: Arial, sans-serif; font-size: 12pt; } table { border-collapse: collapse; width: 100%; } th, td { border: 1px solid black; padding: 8px; text-align: left; font-family: Arial; font-size: 12pt; } th { background-color: #f2f2f2; }</style></head><body>")
                    writer.write("<h3>LAPORAN PRODUKSI TELUR</h3>")
                    writer.write("<p>Periode: $periodLabel</p>")
                    writer.write("<table>")
                    writer.write("<thead><tr><th>No</th><th>Tanggal</th><th>Telur Normal (Kg)</th><th>Telur Rusak (Kg)</th><th>Total Produksi (Kg)</th><th>Petugas</th><th>Catatan</th></tr></thead>")
                    writer.write("<tbody>")
                    
                    var sumNormal = 0.0
                    var sumRusak = 0.0
                    var sumTotal = 0.0

                    filteredHistory.forEachIndexed { index, entry ->
                        sumNormal += entry.telur_normal
                        sumRusak += entry.telur_rusak
                        sumTotal += entry.total_telur
                        
                        writer.write("<tr>")
                        writer.write("<td>${index + 1}</td>")
                        writer.write("<td>${entry.tanggal}</td>")
                        writer.write("<td>${String.format(Locale("id", "ID"), "%.1f", entry.telur_normal)}</td>")
                        writer.write("<td>${String.format(Locale("id", "ID"), "%.1f", entry.telur_rusak)}</td>")
                        writer.write("<td>${String.format(Locale("id", "ID"), "%.1f", entry.total_telur)}</td>")
                        writer.write("<td>${entry.petugas}</td>")
                        writer.write("<td>${entry.catatan}</td>")
                        writer.write("</tr>")
                    }

                    writer.write("</tbody>")
                    writer.write("<tfoot><tr style='background-color: #f2f2f2; font-weight: bold;'>")
                    writer.write("<td colspan='2' style='text-align: center;'>TOTAL</td>")
                    writer.write("<td>${String.format(Locale("id", "ID"), "%.1f", sumNormal)}</td>")
                    writer.write("<td>${String.format(Locale("id", "ID"), "%.1f", sumRusak)}</td>")
                    writer.write("<td>${String.format(Locale("id", "ID"), "%.1f", sumTotal)}</td>")
                    writer.write("<td colspan='2'></td>")
                    writer.write("</tr></tfoot>")
                    writer.write("</table></body></html>")
                    writer.flush()
                }
                Toast.makeText(context, "Berhasil mengekspor data ke Excel", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal mengekspor: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Pagination states
    var currentPage by remember { mutableIntStateOf(1) }
    val itemsPerPage = 10

    // Stats states
    var displayTotalNormal by remember { mutableDoubleStateOf(0.0) }
    var displayTotalRusak by remember { mutableDoubleStateOf(0.0) }
    var displayAvgDaily by remember { mutableDoubleStateOf(0.0) }
    var displayTrendPercentage by remember { mutableDoubleStateOf(0.0) }
    var statsLabel by remember { mutableStateOf("7 hari terakhir") }
    
    // Remote Lock State
    var isHistoryUnlockedByAdmin by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val regHistory = db.collection("produksi_telur")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    historyList = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(ProduksiEntry::class.java)?.copy(id = doc.id)
                    }
                    isLoading = false
                }
            }
        
        val regSettings = db.collection("settings").document("app_config").addSnapshotListener { snapshot, _ ->
            isHistoryUnlockedByAdmin = snapshot?.getBoolean("isHistoryUnlocked") ?: false
        }

        onDispose { 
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
            else -> { // Default / Semua -> Show last 7 days for summary
                val cal = Calendar.getInstance()
                cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59)
                endA = cal.time
                
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
                startA = cal.time
                statsLabel = "7 hari terakhir"
            }
        }

        // Period A calculation
        val currentPeriodItems = historyList.filter { 
            val d = it.timestamp?.toDate() ?: Date(0)
            !d.before(startA) && !d.after(endA)
        }
        
        displayTotalNormal = currentPeriodItems.sumOf { it.telur_normal }
        displayTotalRusak = currentPeriodItems.sumOf { it.telur_rusak }
        
        // Accurate Daily Average: Total / Number of unique days that have entries
        val uniqueDaysWithData = currentPeriodItems.map { 
            val d = it.timestamp?.toDate() ?: Date()
            SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(d)
        }.distinct().size.coerceAtLeast(1)
        
        displayAvgDaily = (displayTotalNormal + displayTotalRusak) / uniqueDaysWithData

        // Period B calculation (Previous period with same duration)
        val durationMs = endA.time - startA.time
        val startB = Date(startA.time - (durationMs + 1000))
        val endB = Date(startA.time - 1000)
        
        val prevPeriodTotal = historyList.filter { 
            val d = it.timestamp?.toDate() ?: Date(0)
            !d.before(startB) && !d.after(endB)
        }.sumOf { it.total_telur }

        val currentTotal = displayTotalNormal + displayTotalRusak
        displayTrendPercentage = if (prevPeriodTotal > 0.0) {
            ((currentTotal - prevPeriodTotal) / prevPeriodTotal) * 100.0
        } else if (currentTotal > 0) 100.0 else 0.0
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
                title = { 
                    Text(
                        "Riwayat Produksi Telur", 
                        color = Color(0xFF1B5E20),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    ) 
                },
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
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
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
                                Text("Total normal", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    String.format(Locale("id", "ID"), "%,.0f kg", displayTotalNormal).replace(',', '.'),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Total rusak", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    String.format(Locale("id", "ID"), "%.1f kg", displayTotalRusak),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFFCDD2) // Light red for visibility on green
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(20.dp))
                        
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Rata-rata harian", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    String.format(Locale("id", "ID"), "%.1f kg", displayAvgDaily),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tren", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val isPositive = displayTrendPercentage >= 0
                                    Icon(
                                        if (isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown, 
                                        contentDescription = null, 
                                        tint = if (isPositive) Color(0xFF1B5E20) else Color(0xFFFFCDD2),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        String.format(Locale.getDefault(), "%+.1f%%", displayTrendPercentage),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isPositive) Color(0xFF1B5E20) else Color(0xFFFFCDD2)
                                    )
                                }
                            }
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

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Daftar Riwayat", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                    ActionButton(
                        icon = Icons.Outlined.FileDownload,
                        label = "Ekspor Data",
                        onClick = { showExportOptions = true }
                    )
                }
            }

            if (isLoading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF1B5E20))
                    }
                }
            } else if (historyList.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("Belum ada data riwayat", color = Color.Gray)
                    }
                }
            } else {
                items(paginatedHistory) { entry ->
                    RiwayatItem(
                        entry = entry,
                        isAdmin = isAdmin || isHistoryUnlockedByAdmin,
                        onEdit = { onEditEntry(entry) },
                        onDelete = { showDeleteDialog = entry }
                    )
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

        // Export Options Dialog
        if (showExportOptions) {
            AlertDialog(
                onDismissRequest = { showExportOptions = false },
                title = { Text("Pilih Format Ekspor", fontWeight = FontWeight.Bold) },
                text = { Text("Pilih format dokumen untuk mengunduh laporan produksi telur.") },
                confirmButton = {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                showExportOptions = false
                                val fileName = "Laporan_Produksi_Telur_${selectedFilter.replace(" ", "_")}_${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.xls"
                                excelExportLauncher.launch(fileName)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                        ) {
                            Icon(Icons.Default.TableChart, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Excel")
                        }
                        Button(
                            onClick = {
                                showExportOptions = false
                                generatePdfReport(filteredHistory)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                        ) {
                            Icon(Icons.Default.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExportOptions = false }) { Text("Batal") }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }

        // Delete Confirmation Dialog
        if (showDeleteDialog != null) {
            val entry = showDeleteDialog!!
            AlertDialog(
                onDismissRequest = { showDeleteDialog = null },
                title = { Text("Hapus Data Produksi", fontWeight = FontWeight.Bold) },
                text = { 
                    Text("Apakah Anda yakin ingin menghapus data produksi tanggal ${entry.tanggal} sebesar ${entry.total_telur} kg? Tindakan ini akan mengurangi total stok telur secara permanen.") 
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteDialog = null
                            onDeleteEntry(entry)
                        }
                    ) {
                        Text("Hapus", color = Color.Red, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteDialog = null }) {
                        Text("Batal")
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }
    }
}

@Composable
fun RiwayatItem(
    entry: ProduksiEntry,
    isAdmin: Boolean = false,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val entryDate = entry.timestamp?.toDate() ?: Date()
    val calendar = Calendar.getInstance()
    val today = calendar.time
    
    calendar.add(Calendar.DAY_OF_YEAR, -1)
    val yesterday = calendar.time
    
    val sdfDay = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    val isToday = sdfDay.format(entryDate) == sdfDay.format(today)
    val isYesterday = sdfDay.format(entryDate) == sdfDay.format(yesterday)
    
    val dateDisplay = when {
        isToday -> "Hari ini, " + SimpleDateFormat("d MMMM", Locale("id", "ID")).format(entryDate)
        isYesterday -> "Kemarin, " + SimpleDateFormat("d MMMM", Locale("id", "ID")).format(entryDate)
        else -> SimpleDateFormat("EEEE, d MMMM", Locale("id", "ID")).format(entryDate)
    }

    val timeDisplay = if (isToday) "Diinput ${entry.waktu}" else if (isAdmin) "Akses Admin" else "Terkunci"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(dateDisplay, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black)
                Text(timeDisplay, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
            }
            
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        String.format(Locale("id", "ID"), "%.1f kg", entry.total_telur),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        String.format(Locale("id", "ID"), "+%.1f rusak", entry.telur_rusak),
                        fontSize = 11.sp,
                        color = Color(0xFFC62828),
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                if (isToday || isAdmin) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFF1B5E20), modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFC62828), modifier = Modifier.size(18.dp))
                        }
                    }
                } else {
                    Icon(Icons.Default.Lock, contentDescription = "Terkunci", tint = Color.LightGray, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
