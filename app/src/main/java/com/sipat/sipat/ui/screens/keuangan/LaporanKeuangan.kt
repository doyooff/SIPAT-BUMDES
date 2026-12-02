package com.sipat.sipat.ui.screens.keuangan

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.webkit.WebView
import android.webkit.WebViewClient
import com.sipat.sipat.ui.components.ActionButton
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaporanKeuangan() {
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current
    val currencyFormatter = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    
    var selectedFilter by remember { mutableStateOf("Hari ini") }
    val quickFilters = listOf("Hari ini", "Minggu ini", "Bulan ini", "Semua")
    
    var showRangePicker by remember { mutableStateOf(false) }
    var pickingType by remember { mutableStateOf("start") }
    val datePickerState = rememberDatePickerState()
    
    var customStartDate by remember { mutableStateOf<Long?>(null) }
    var customEndDate by remember { mutableStateOf<Long?>(null) }

    var rawSalesList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var rawExpensesList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    
    val combinedList = remember(rawSalesList, rawExpensesList) {
        (rawSalesList + rawExpensesList).sortedByDescending { (it["timestamp"] as? com.google.firebase.Timestamp)?.seconds ?: 0L }
    }

    val summaryData = remember(combinedList) {
        val income = combinedList.filter { it["type"] == "income" }.sumOf { (it["totalPendapatan"] as? Number)?.toLong() ?: 0L }
        val expense = combinedList.filter { it["type"] == "expense" }.sumOf { (it["jumlah"] as? Number)?.toLong() ?: 0L }
        Pair(income, expense)
    }
    
    val summaryPendapatan = summaryData.first
    val summaryPengeluaran = summaryData.second
    
    var isLoading by remember { mutableStateOf(true) }
    var currentPage by remember { mutableIntStateOf(1) }
    val itemsPerPage = 5
    var dropdownExpanded by remember { mutableStateOf(false) }
    var showExportOptions by remember { mutableStateOf(false) }

    // Helper for PDF Generation
    fun generatePdfReport(data: List<Map<String, Any>>) {
        val periodLabel = if (selectedFilter == "Custom" && customStartDate != null) {
            val sdf = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
            "${sdf.format(Date(customStartDate!!))} - ${sdf.format(Date(customEndDate ?: customStartDate!!))}"
        } else selectedFilter

        // Ledger reports usually flow ascending (oldest first) to show running balance correctly
        val sortedAsc = data.sortedBy { (it["timestamp"] as? com.google.firebase.Timestamp)?.seconds ?: 0L }
        var runningSaldo = 0L

        val tableRows = sortedAsc.mapIndexed { index, item ->
            val isIncome = item["type"] == "income"
            val timestamp = (item["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date()
            val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(timestamp)
            val desc = if (isIncome) item["namaPelanggan"] else item["kategori"]
            val amount = if (isIncome) (item["totalPendapatan"] as? Number)?.toLong() ?: 0L 
                         else (item["jumlah"] as? Number)?.toLong() ?: 0L
            
            if (isIncome) runningSaldo += amount else runningSaldo -= amount
            
            val keluarStr = if (!isIncome) currencyFormatter.format(amount) else "-"
            val masukStr = if (isIncome) currencyFormatter.format(amount) else "-"
            val saldoStr = currencyFormatter.format(runningSaldo)
            
            "<tr><td>${index + 1}</td><td>$dateStr</td><td>$desc</td><td>$keluarStr</td><td>$masukStr</td><td>$saldoStr</td></tr>"
        }.joinToString("")

        val htmlContent = """
            <html><head><meta charset='utf-8'><style>
            body { font-family: Arial, sans-serif; padding: 20px; font-size: 12pt; }
            h2 { color: #1B5E20; text-align: center; font-size: 18pt; }
            p { font-size: 12pt; margin-bottom: 20px; }
            table { border-collapse: collapse; width: 100%; font-size: 9pt; }
            th, td { border: 1px solid black; padding: 8px; text-align: left; }
            th { background-color: #f2f2f2; }
            tr:nth-child(even) { background-color: #fafafa; }
            .footer { font-weight: bold; background-color: #eee; }
            </style></head><body>
            <h2>LAPORAN LABA RUGI</h2>
            <p>Periode: $periodLabel</p>
            <table>
            <thead><tr><th>No</th><th>Tanggal</th><th>Keterangan</th><th>Keluar (Rp)</th><th>Masuk (Rp)</th><th>Saldo (Rp)</th></tr></thead>
            <tbody>
            $tableRows
            <tr class='footer'><td colspan='3' style='text-align:right'>TOTAL</td><td>${currencyFormatter.format(summaryPengeluaran)}</td><td>${currencyFormatter.format(summaryPendapatan)}</td><td>${currencyFormatter.format(summaryPendapatan - summaryPengeluaran)}</td></tr>
            </tbody>
            </table></body></html>
        """.trimIndent()

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
                val printAdapter = webView.createPrintDocumentAdapter("Laporan_Keuangan")
                printManager.print("Laporan Laba Rugi PDF", printAdapter, android.print.PrintAttributes.Builder().build())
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
                    writer.write("<h3>LAPORAN LABA RUGI</h3>")
                    writer.write("<p>Periode: $periodLabel</p>")
                    writer.write("<table>")
                    writer.write("<thead><tr><th>No</th><th>Tanggal</th><th>Keterangan</th><th>Keluar (Rp)</th><th>Masuk (Rp)</th><th>Saldo (Rp)</th></tr></thead>")
                    writer.write("<tbody>")
                    
                    val sortedAsc = combinedList.sortedBy { (it["timestamp"] as? com.google.firebase.Timestamp)?.seconds ?: 0L }
                    var runningSaldo = 0L

                    sortedAsc.forEachIndexed { index, item ->
                        val isIncome = item["type"] == "income"
                        val timestamp = (item["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date()
                        val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(timestamp)
                        val desc = if (isIncome) item["namaPelanggan"] else item["kategori"]
                        val amount = if (isIncome) (item["totalPendapatan"] as? Number)?.toLong() ?: 0L 
                                     else (item["jumlah"] as? Number)?.toLong() ?: 0L
                        
                        if (isIncome) runningSaldo += amount else runningSaldo -= amount
                        
                        val keluarStr = if (!isIncome) currencyFormatter.format(amount) else "-"
                        val masukStr = if (isIncome) currencyFormatter.format(amount) else "-"
                        val saldoStr = currencyFormatter.format(runningSaldo)
                        
                        writer.write("<tr>")
                        writer.write("<td>${index + 1}</td>")
                        writer.write("<td>$dateStr</td>")
                        writer.write("<td>$desc</td>")
                        writer.write("<td>$keluarStr</td>")
                        writer.write("<td>$masukStr</td>")
                        writer.write("<td>$saldoStr</td>")
                        writer.write("</tr>")
                    }

                    writer.write("</tbody>")
                    writer.write("<tfoot>")
                    writer.write("<tr style='background-color: #f2f2f2; font-weight: bold;'><td colspan='3' style='text-align: right;'>TOTAL</td><td>${currencyFormatter.format(summaryPengeluaran)}</td><td>${currencyFormatter.format(summaryPendapatan)}</td><td>${currencyFormatter.format(summaryPendapatan - summaryPengeluaran)}</td></tr>")
                    writer.write("</tfoot></table></body></html>")
                    writer.flush()
                }
                Toast.makeText(context, "Berhasil mengekspor data ke Excel", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal mengekspor: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    DisposableEffect(selectedFilter, customStartDate, customEndDate) {
        currentPage = 1
        isLoading = true
        
        val startCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
        }

        var filterActive = true

        when (selectedFilter) {
            "Hari ini" -> { }
            "Minggu ini" -> {
                val today = Calendar.getInstance()
                val dayOfWeek = (today.get(Calendar.DAY_OF_WEEK) + 5) % 7
                startCal.add(Calendar.DAY_OF_YEAR, -dayOfWeek)
                endCal.time = startCal.time
                endCal.add(Calendar.DAY_OF_YEAR, 7)
            }
            "Bulan ini" -> startCal.set(Calendar.DAY_OF_MONTH, 1)
            "Custom" -> {
                if (customStartDate != null && customEndDate != null) {
                    startCal.timeInMillis = customStartDate!!
                    endCal.timeInMillis = customEndDate!!
                    endCal.set(Calendar.HOUR_OF_DAY, 23); endCal.set(Calendar.MINUTE, 59)
                }
            }
            else -> { filterActive = false }
        }
        
        val startTs = com.google.firebase.Timestamp(startCal.time)
        val endTs = com.google.firebase.Timestamp(endCal.time)

        val salesQuery = if (filterActive) {
            db.collection("penjualan").whereGreaterThanOrEqualTo("timestamp", startTs).whereLessThanOrEqualTo("timestamp", endTs)
        } else {
            db.collection("penjualan")
        }

        val expensesQuery = if (filterActive) {
            db.collection("pengeluaran").whereGreaterThanOrEqualTo("timestamp", startTs).whereLessThanOrEqualTo("timestamp", endTs)
        } else {
            db.collection("pengeluaran")
        }

        val regSales = salesQuery.addSnapshotListener { salesSnap, _ ->
            rawSalesList = salesSnap?.documents?.map { 
                val d = it.data?.toMutableMap() ?: mutableMapOf()
                d["type"] = "income"
                d
            } ?: emptyList()
            isLoading = false
        }

        val regExp = expensesQuery.addSnapshotListener { expSnap, _ ->
            rawExpensesList = expSnap?.documents?.mapNotNull { 
                val d = it.data?.toMutableMap() ?: mutableMapOf()
                if (d["statusVerifikasi"] == "terverifikasi") {
                    d["type"] = "expense"
                    d
                } else null
            } ?: emptyList()
            isLoading = false
        }
        
        onDispose {
            regSales.remove()
            regExp.remove()
        }
    }

    val totalPages = maxOf(1, (combinedList.size + itemsPerPage - 1) / itemsPerPage)
    val paginatedList = combinedList.drop((currentPage - 1) * itemsPerPage).take(itemsPerPage)

    if (showRangePicker) {
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selected = datePickerState.selectedDateMillis
                    if (selected != null) {
                        if (pickingType == "start") customStartDate = selected
                        else customEndDate = selected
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

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF8F9FA))) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 80.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1B5E20))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (selectedFilter == "Semua") "Laba bersih keseluruhan" else "Laba bersih ($selectedFilter)",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Text(
                            "Rp ${currencyFormatter.format(summaryPendapatan - summaryPengeluaran)}",
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Total pendapatan", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("Rp ${currencyFormatter.format(summaryPendapatan)}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total pengeluaran (Lunas)", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("Rp ${currencyFormatter.format(summaryPengeluaran)}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Button Semua
                        FilterChip(
                            selected = selectedFilter == "Semua",
                            onClick = { 
                                selectedFilter = "Semua"
                                customStartDate = null
                                customEndDate = null
                            },
                            label = { Text("Semua", fontSize = 12.sp) },
                            shape = RoundedCornerShape(16.dp)
                        )

                        // Dropdown Pilihan Periode
                        Box {
                            val isPeriodSelected = selectedFilter in listOf("Hari ini", "Minggu ini", "Bulan ini")
                            FilterChip(
                                selected = isPeriodSelected,
                                onClick = { dropdownExpanded = true },
                                label = { 
                                    Text(
                                        if (isPeriodSelected) selectedFilter else "Pilih Periode",
                                        fontSize = 12.sp
                                    ) 
                                },
                                trailingIcon = { Icon(Icons.Default.ArrowDropDown, null, modifier = Modifier.size(18.dp)) },
                                shape = RoundedCornerShape(16.dp)
                            )
                            DropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false }
                            ) {
                                listOf("Hari ini", "Minggu ini", "Bulan ini").forEach { period ->
                                    DropdownMenuItem(
                                        text = { Text(period) },
                                        onClick = {
                                            selectedFilter = period
                                            customStartDate = null
                                            customEndDate = null
                                            dropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Button Rentang Tanggal
                        FilterChip(
                            selected = selectedFilter == "Custom",
                            onClick = { 
                                pickingType = "start"
                                showRangePicker = true 
                            },
                            label = { Text("Rentang Tanggal", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Default.DateRange, null, modifier = Modifier.size(16.dp)) },
                            shape = RoundedCornerShape(16.dp)
                        )
                    }

                    if (selectedFilter == "Custom") {
                        val sdf = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { pickingType = "start"; showRangePicker = true },
                                modifier = Modifier.weight(1f).height(36.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = BorderStroke(0.5.dp, if (customStartDate == null) Color.LightGray else Color(0xFF1B5E20))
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
                                onClick = { pickingType = "end"; showRangePicker = true },
                                modifier = Modifier.weight(1f).height(36.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = BorderStroke(0.5.dp, if (customEndDate == null) Color.LightGray else Color(0xFF1B5E20))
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
                    Text("Catatan terbaru", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    ActionButton(
                        icon = Icons.Outlined.FileDownload,
                        label = "Ekspor data",
                        onClick = { showExportOptions = true }
                    )
                }
            }

            if (isLoading) {
                item { Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFF1B5E20)) } }
            } else if (paginatedList.isEmpty()) {
                item { 
                    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { 
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Inbox, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Tidak ada transaksi pada periode $selectedFilter", color = Color.Gray, fontSize = 13.sp)
                        }
                    } 
                }
            } else {
                items(paginatedList) { item ->
                    FinancialItem(item, currencyFormatter)
                }
                
                if (totalPages > 1) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { if (currentPage > 1) currentPage-- }, enabled = currentPage > 1) {
                                Icon(Icons.Default.ChevronLeft, contentDescription = "Prev")
                            }
                            Text(text = "Hal $currentPage dari $totalPages", fontSize = 12.sp, modifier = Modifier.padding(horizontal = 8.dp))
                            IconButton(onClick = { if (currentPage < totalPages) currentPage++ }, enabled = currentPage < totalPages) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Next")
                            }
                        }
                    }
                }
            }
            
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }

        if (showExportOptions) {
            AlertDialog(
                onDismissRequest = { showExportOptions = false },
                title = { Text("Pilih Format Ekspor", fontWeight = FontWeight.Bold) },
                text = { Text("Pilih format dokumen untuk mengunduh laporan laba rugi.") },
                confirmButton = {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                showExportOptions = false
                                val fileName = "Laporan_Keuangan_${selectedFilter.replace(" ", "_")}_${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.xls"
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
                                generatePdfReport(combinedList)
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
    }
}

@Composable
fun FinancialItem(item: Map<String, Any>, formatter: NumberFormat) {
    val isIncome = item["type"] == "income"
    val title = if (isIncome) item["namaPelanggan"].toString() else item["kategori"].toString()
    val amount = if (isIncome) item["totalPendapatan"] as? Long ?: 0L else item["jumlah"] as? Long ?: 0L
    val timestamp = item["timestamp"] as? com.google.firebase.Timestamp
    val dateStr = timestamp?.toDate()?.let { 
        SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(it)
    } ?: "-"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.4f))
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
                Text(dateStr, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
            }
            
            Text(
                (if (isIncome) "+ " else "- ") + "Rp ${formatter.format(amount)}",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isIncome) Color(0xFF2E7D32) else Color.Black
            )
        }
    }
}
