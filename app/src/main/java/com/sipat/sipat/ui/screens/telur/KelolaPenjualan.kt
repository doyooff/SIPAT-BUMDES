package com.sipat.sipat.ui.screens.telur

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Egg
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
fun KelolaPenjualan(
    isAdmin: Boolean = false,
    onNavigateToCatatPenjualan: (String?) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current
    val currencyFormatter = NumberFormat.getNumberInstance(Locale("id", "ID"))
    
    var totalPenjualanDisplay by remember { mutableLongStateOf(0L) }
    var totalTelurTerjualDisplay by remember { mutableDoubleStateOf(0.0) }
    var stokTersisa by remember { mutableDoubleStateOf(0.0) }
    
    var searchQuery by remember { mutableStateOf("") }
    
    var selectedFilter by remember { mutableStateOf("Hari ini") }
    val quickFilters = listOf("Hari ini", "Minggu ini", "Bulan ini", "Semua")
    
    var showRangePicker by remember { mutableStateOf(false) }
    var pickingType by remember { mutableStateOf("start") }
    val datePickerState = rememberDatePickerState()
    
    var customStartDate by remember { mutableStateOf<Long?>(null) }
    var customEndDate by remember { mutableStateOf<Long?>(null) }

    var salesList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    val itemsPerPage = 5

    var showDeleteDialog by remember { mutableStateOf<String?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    
    // Remote Lock State
    var isHistoryUnlockedByAdmin by remember { mutableStateOf(false) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var showExportOptions by remember { mutableStateOf(false) }

    val filteredSales = remember(salesList, searchQuery, selectedFilter, customStartDate, customEndDate) {
        val now = Calendar.getInstance()
        
        salesList.filter { sale ->
            val name = (sale["namaPelanggan"] as? String) ?: ""
            val matchesSearch = name.contains(searchQuery, ignoreCase = true)
            
            val timestamp = (sale["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date()
            val saleCal = Calendar.getInstance().apply { time = timestamp }
            
            val matchesTime = when (selectedFilter) {
                "Hari ini" -> {
                    saleCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    saleCal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
                }
                "Minggu ini" -> {
                    val today = Calendar.getInstance()
                    val dayOfWeek = (today.get(Calendar.DAY_OF_WEEK) + 5) % 7
                    val start = (today.clone() as Calendar).apply {
                        add(Calendar.DAY_OF_YEAR, -dayOfWeek)
                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }
                    val end = (start.clone() as Calendar).apply {
                        add(Calendar.DAY_OF_YEAR, 7)
                    }
                    !timestamp.before(start.time) && timestamp.before(end.time)
                }
                "Bulan ini" -> {
                    saleCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    saleCal.get(Calendar.MONTH) == now.get(Calendar.MONTH)
                }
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
            matchesSearch && matchesTime
        }
    }

    // Helper for PDF Generation
    fun generatePdfReport(data: List<Map<String, Any>>) {
        val periodLabel = if (selectedFilter == "Custom" && customStartDate != null) {
            val sdf = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
            "${sdf.format(Date(customStartDate!!))} - ${sdf.format(Date(customEndDate ?: customStartDate!!))}"
        } else selectedFilter

        var sumQty = 0.0
        var sumTotal = 0L
        
        val tableRows = data.mapIndexed { index, sale ->
            val timestamp = (sale["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date()
            val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(timestamp)
            val name = sale["namaPelanggan"] ?: "-"
            val tipe = sale["tipeTelur"] ?: "Normal"
            val qty = (sale["jumlahTelur"] as? Number)?.toDouble() ?: 0.0
            val price = (sale["hargaPerUnit"] as? Number)?.toLong() ?: 0L
            val total = (sale["totalPendapatan"] as? Number)?.toLong() ?: 0L
            val status = sale["statusPembayaran"] ?: "-"
            
            sumQty += qty
            sumTotal += total
            
            "<tr><td>${index + 1}</td><td>$dateStr</td><td>$name</td><td>$tipe</td><td>${String.format(Locale("id", "ID"), "%.1f", qty)}</td><td>${currencyFormatter.format(price)}</td><td>${currencyFormatter.format(total)}</td><td>$status</td></tr>"
        }.joinToString("")

        val htmlContent = """
            <html><head><meta charset='utf-8'><style>
            body { font-family: Arial, sans-serif; padding: 20px; font-size: 12pt; }
            h2 { color: #1B5E20; text-align: center; font-size: 18pt; }
            p { font-size: 12pt; margin-bottom: 20px; }
            table { border-collapse: collapse; width: 100%; font-size: 10pt; }
            th, td { border: 1px solid black; padding: 8px; text-align: left; }
            th { background-color: #f2f2f2; }
            tr:nth-child(even) { background-color: #fafafa; }
            .footer { font-weight: bold; background-color: #eee; }
            </style></head><body>
            <h2>LAPORAN PENJUALAN TELUR</h2>
            <p>Periode: $periodLabel</p>
            <table>
            <thead><tr><th>No</th><th>Tanggal</th><th>Pelanggan</th><th>Tipe</th><th>Kg</th><th>Harga</th><th>Total</th><th>Status</th></tr></thead>
            <tbody>
            $tableRows
            <tr class='footer'><td colspan='4' style='text-align:center'>TOTAL</td><td>${String.format(Locale("id", "ID"), "%.1f", sumQty)}</td><td></td><td>${currencyFormatter.format(sumTotal)}</td><td></td></tr>
            </tbody>
            </table></body></html>
        """.trimIndent()

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
                val printAdapter = webView.createPrintDocumentAdapter("Laporan_Penjualan")
                printManager.print("Laporan Penjualan PDF", printAdapter, android.print.PrintAttributes.Builder().build())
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
                    writer.write("<h3>LAPORAN PENJUALAN TELUR</h3>")
                    writer.write("<p>Periode: $periodLabel</p>")
                    writer.write("<table>")
                    writer.write("<thead><tr><th>No</th><th>Tanggal</th><th>Pelanggan</th><th>Tipe</th><th>Jumlah (Kg)</th><th>Harga Satuan</th><th>Total Pendapatan</th><th>Status</th><th>Petugas</th></tr></thead>")
                    writer.write("<tbody>")
                    
                    var sumQty = 0.0
                    var sumTotal = 0L

                    filteredSales.forEachIndexed { index, sale ->
                        val timestamp = (sale["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date()
                        val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(timestamp)
                        val name = sale["namaPelanggan"] ?: "-"
                        val tipe = sale["tipeTelur"] ?: "Normal"
                        val qty = (sale["jumlahTelur"] as? Number)?.toDouble() ?: 0.0
                        val price = (sale["hargaPerUnit"] as? Number)?.toLong() ?: 0L
                        val total = (sale["totalPendapatan"] as? Number)?.toLong() ?: 0L
                        val status = sale["statusPembayaran"] ?: "-"
                        val petugas = sale["petugas"] ?: "-"
                        
                        sumQty += qty
                        sumTotal += total
                        
                        writer.write("<tr>")
                        writer.write("<td>${index + 1}</td>")
                        writer.write("<td>$dateStr</td>")
                        writer.write("<td>$name</td>")
                        writer.write("<td>$tipe</td>")
                        writer.write("<td>${String.format(Locale("id", "ID"), "%.1f", qty)}</td>")
                        writer.write("<td>${currencyFormatter.format(price)}</td>")
                        writer.write("<td>${currencyFormatter.format(total)}</td>")
                        writer.write("<td>$status</td>")
                        writer.write("<td>$petugas</td>")
                        writer.write("</tr>")
                    }

                    writer.write("</tbody>")
                    writer.write("<tfoot><tr style='background-color: #f2f2f2; font-weight: bold;'>")
                    writer.write("<td colspan='4' style='text-align: center;'>TOTAL</td>")
                    writer.write("<td>${String.format(Locale("id", "ID"), "%.1f", sumQty)}</td>")
                    writer.write("<td></td>")
                    writer.write("<td>${currencyFormatter.format(sumTotal)}</td>")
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

    DisposableEffect(Unit) {
        val regStock = db.collection("stok_global").document("telur").addSnapshotListener { snapshot, _ ->
            if (snapshot != null && snapshot.exists()) {
                stokTersisa = (snapshot.get("total") as? Number)?.toDouble() ?: 0.0
            }
        }

        val regSales = db.collection("penjualan").orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    salesList = snapshot.documents.map { 
                        val data = it.data?.toMutableMap() ?: mutableMapOf()
                        data["id"] = it.id
                        data
                    }
                }
            }
            
        val regSettings = db.collection("settings").document("app_config").addSnapshotListener { snapshot, _ ->
            isHistoryUnlockedByAdmin = snapshot?.getBoolean("isHistoryUnlocked") ?: false
        }

        onDispose {
            regStock.remove()
            regSales.remove()
            regSettings.remove()
        }
    }

    LaunchedEffect(filteredSales) {
        totalPenjualanDisplay = filteredSales.sumOf { (it["totalPendapatan"] as? Long) ?: 0L }
        totalTelurTerjualDisplay = filteredSales.sumOf { (it["jumlahTelur"] as? Number)?.toDouble() ?: 0.0 }
    }

    val totalPages = maxOf(1, (filteredSales.size + itemsPerPage - 1) / itemsPerPage)
    
    LaunchedEffect(searchQuery, selectedFilter, customStartDate, customEndDate) {
        currentPage = 1
    }

    val paginatedSales = filteredSales.drop((currentPage - 1) * itemsPerPage).take(itemsPerPage)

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

    if (showDeleteDialog != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = null },
            title = { Text("Hapus Penjualan") },
            text = { Text("Apakah Anda yakin ingin menghapus data penjualan ini? Stok telur akan dikembalikan.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val saleId = showDeleteDialog ?: return@TextButton
                        isDeleting = true
                        val saleToDelete = salesList.find { it["id"] == saleId }
                        val qty = (saleToDelete?.get("jumlahTelur") as? Number)?.toDouble() ?: 0.0
                        val batch = db.batch()
                        batch.delete(db.collection("penjualan").document(saleId))
                        val stockRef = db.collection("stok_global").document("telur")
                        batch.update(stockRef, "total", com.google.firebase.firestore.FieldValue.increment(qty))
                        batch.update(stockRef, "normal", com.google.firebase.firestore.FieldValue.increment(qty))
                        batch.commit().addOnSuccessListener {
                            isDeleting = false
                            showDeleteDialog = null
                            Toast.makeText(context, "Data berhasil dihapus & stok dikembalikan", Toast.LENGTH_SHORT).show()
                        }.addOnFailureListener {
                            isDeleting = false
                            Toast.makeText(context, "Gagal menghapus: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !isDeleting
                ) {
                    if (isDeleting) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    else Text("Hapus", color = Color.Red)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = null }) { Text("Batal") } }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            item {
                SalesStatCard(
                    title = if (selectedFilter == "Semua") "Total penjualan keseluruhan" else "Total penjualan terpilih",
                    value = "Rp ${currencyFormatter.format(totalPenjualanDisplay)}",
                    trend = if (selectedFilter == "Bulan ini") "+12.5% dari bulan lalu" else "Berdasarkan filter aktif",
                    icon = Icons.Outlined.AccountBalanceWallet,
                    iconColor = Color(0xFF1B5E20)
                )
            }

            item {
                SalesStatCard(
                    title = "Total telur terjual",
                    value = "${String.format(Locale.getDefault(), "%,.0f", totalTelurTerjualDisplay)} Kg",
                    trend = "Stok gudang: ${String.format(Locale.getDefault(), "%,.0f", stokTersisa)} Kg",
                    icon = Icons.Outlined.Egg,
                    iconColor = Color.LightGray
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Cari nama pelanggan...", fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = Color.White,
                        focusedContainerColor = Color.White,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent
                    ),
                    singleLine = true
                )
            }

            item {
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
                    val sdf = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Start Date Button
                        Surface(
                            onClick = { 
                                pickingType = "start"
                                showRangePicker = true 
                            },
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

                        // End Date Button
                        Surface(
                            onClick = { 
                                pickingType = "end"
                                showRangePicker = true 
                            },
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

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Catatan terbaru", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    ActionButton(
                        icon = Icons.Outlined.FileDownload, 
                        label = "Ekspor data",
                        onClick = { showExportOptions = true }
                    )
                }
            }

            if (paginatedSales.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("Tidak ada data ditemukan", color = Color.Gray)
                    }
                }
            } else {
                items(paginatedSales) { sale ->
                    SalesItem(
                        sale = sale, 
                        formatter = currencyFormatter,
                        isAdmin = isAdmin || isHistoryUnlockedByAdmin,
                        onEdit = { onNavigateToCatatPenjualan(sale["id"] as? String) },
                        onDelete = { showDeleteDialog = sale["id"] as? String }
                    )
                }
            }

            if (totalPages > 1) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (currentPage > 1) currentPage-- }, enabled = currentPage > 1) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Prev")
                        }
                        Text(text = "Halaman $currentPage dari $totalPages", fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp))
                        IconButton(onClick = { if (currentPage < totalPages) currentPage++ }, enabled = currentPage < totalPages) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next")
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(80.dp)) }
        }

        FloatingActionButton(
            onClick = { onNavigateToCatatPenjualan(null) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = Color(0xFF1B5E20),
            contentColor = Color.White,
            shape = CircleShape
        ) {
            Icon(Icons.Default.Add, contentDescription = "Tambah")
        }

        if (showExportOptions) {
            AlertDialog(
                onDismissRequest = { showExportOptions = false },
                title = { Text("Pilih Format Ekspor", fontWeight = FontWeight.Bold) },
                text = { Text("Pilih format dokumen untuk mengunduh laporan penjualan telur.") },
                confirmButton = {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                showExportOptions = false
                                val fileName = "Laporan_Penjualan_${selectedFilter.replace(" ", "_")}_${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.xls"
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
                                generatePdfReport(filteredSales)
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
fun SalesStatCard(title: String, value: String, trend: String, icon: ImageVector, iconColor: Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp), 
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(value, color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (title.contains("penjualan")) Icons.AutoMirrored.Filled.TrendingUp else Icons.Default.Inventory, 
                        contentDescription = null, 
                        tint = if (title.contains("penjualan")) Color(0xFF1B5E20) else Color.Gray, 
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(trend, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            Surface(
                shape = CircleShape,
                color = iconColor.copy(alpha = 0.1f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
fun SalesItem(
    sale: Map<String, Any>, 
    formatter: NumberFormat, 
    isAdmin: Boolean = false,
    onEdit: () -> Unit, 
    onDelete: () -> Unit
) {
    val name = (sale["namaPelanggan"] as? String) ?: "Pelanggan"
    val timestamp = sale["timestamp"] as? com.google.firebase.Timestamp
    val dateStr = timestamp?.toDate()?.let { SimpleDateFormat("dd MMMM yyyy • HH:mm", Locale("id", "ID")).format(it) } ?: "-"
    val weight = (sale["jumlahTelur"] as? Number)?.toDouble() ?: 0.0
    val total = (sale["totalPendapatan"] as? Long) ?: 0L
    val status = (sale["statusPembayaran"] as? String) ?: "Menunggu"
    val isVerified = status.contains("Lunas", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(0.5.dp, Color.LightGray.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFE8F5E9), modifier = Modifier.size(36.dp)) {
                        Box(contentAlignment = Alignment.Center) { 
                            Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(20.dp)) 
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black)
                        Text(dateStr, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val saleDate = timestamp?.toDate() ?: Date()
                    val sdfDay = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
                    val isToday = sdfDay.format(saleDate) == sdfDay.format(Date())

                    if (isToday || isAdmin) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) { 
                            Icon(Icons.Default.Edit, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(16.dp)) 
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) { 
                            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(16.dp)) 
                        }
                    } else {
                        Icon(
                            Icons.Default.Lock, 
                            contentDescription = "Terkunci", 
                            tint = Color.LightGray, 
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFF5F5F5)) { 
                    Text(
                        "${if (weight % 1.0 == 0.0) String.format(Locale("id", "ID"), "%.0f", weight) else String.format(Locale("id", "ID"), "%.1f", weight)} Kg", 
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), 
                        fontSize = 11.sp, 
                        fontWeight = FontWeight.Bold,
                        color = Color.DarkGray
                    ) 
                }
                Surface(shape = RoundedCornerShape(4.dp), color = if (isVerified) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)) { 
                    Text(
                        if (isVerified) "Terverifikasi" else "Menunggu", 
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), 
                        color = if (isVerified) Color(0xFF1B5E20) else Color(0xFFF57C00), 
                        fontSize = 11.sp, 
                        fontWeight = FontWeight.Bold
                    ) 
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Rp ${formatter.format(total)}", 
                color = Color(0xFF1B5E20), 
                fontWeight = FontWeight.ExtraBold, 
                fontSize = 16.sp
            )
        }
    }
}
