package com.sipat.sipat.ui.screens.keuangan

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.ImageNotSupported
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.webkit.WebView
import android.webkit.WebViewClient
import com.sipat.sipat.ui.components.ActionButton
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KelolaPengeluaran(
    isAdmin: Boolean = false,
    onNavigateToCatatPengeluaran: (String?) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current
    val currencyFormatter = NumberFormat.getNumberInstance(Locale("id", "ID"))
    
    var totalDisplay by remember { mutableLongStateOf(0L) }
    var kategoriTerbesar by remember { mutableStateOf("-") }
    var persentaseKategori by remember { mutableIntStateOf(0) }
    
    var searchQuery by remember { mutableStateOf("") }
    
    // Improved Filter States
    var selectedFilter by remember { mutableStateOf("Hari ini") }
    val quickFilters = listOf("Hari ini", "Minggu ini", "Bulan ini", "Semua")
    
    var showRangePicker by remember { mutableStateOf(false) }
    var pickingType by remember { mutableStateOf("start") }
    val datePickerState = rememberDatePickerState()
    
    var customStartDate by remember { mutableStateOf<Long?>(null) }
    var customEndDate by remember { mutableStateOf<Long?>(null) }

    var expenseList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    val itemsPerPage = 5

    var showDeleteDialog by remember { mutableStateOf<String?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var showImagePreview by remember { mutableStateOf<String?>(null) }
    
    var isHistoryUnlockedByAdmin by remember { mutableStateOf(false) }
    var showExportOptions by remember { mutableStateOf(false) }

    val filteredExpenses = remember(expenseList, searchQuery, selectedFilter, customStartDate, customEndDate) {
        val now = Calendar.getInstance()

        expenseList.filter { exp ->
            val ket = (exp["keterangan"] as? String) ?: ""
            val cat = (exp["kategori"] as? String) ?: ""
            val matchesSearch = ket.contains(searchQuery, ignoreCase = true) || cat.contains(searchQuery, ignoreCase = true)
            
            val timestamp = (exp["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date()
            val expCal = Calendar.getInstance().apply { time = timestamp }

            val matchesTime = when (selectedFilter) {
                "Hari ini" -> {
                    expCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    expCal.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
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
                    expCal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    expCal.get(Calendar.MONTH) == now.get(Calendar.MONTH)
                }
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
            matchesSearch && matchesTime
        }
    }

    // Helper for PDF Generation
    fun generatePdfReport(data: List<Map<String, Any>>) {
        val periodLabel = if (selectedFilter == "Custom" && customStartDate != null) {
            val sdf = SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID"))
            "${sdf.format(Date(customStartDate!!))} - ${sdf.format(Date(customEndDate ?: customStartDate!!))}"
        } else selectedFilter

        var sumTotal = 0L
        
        val tableRows = data.mapIndexed { index, exp ->
            val timestamp = (exp["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date()
            val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(timestamp)
            val cat = exp["kategori"] ?: "-"
            val ket = exp["keterangan"] ?: "-"
            val amount = (exp["jumlah"] as? Number)?.toLong() ?: 0L
            val statusBayar = exp["statusPembayaran"] ?: "-"
            val statusVerif = exp["statusVerifikasi"] ?: "pending"
            
            if (statusVerif == "terverifikasi") sumTotal += amount
            
            "<tr><td>${index + 1}</td><td>$dateStr</td><td>$cat</td><td>$ket</td><td>${currencyFormatter.format(amount)}</td><td>$statusBayar</td><td>$statusVerif</td></tr>"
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
            <h2>LAPORAN PENGELUARAN</h2>
            <p>Periode: $periodLabel</p>
            <table>
            <thead><tr><th>No</th><th>Tanggal</th><th>Kategori</th><th>Keterangan</th><th>Jumlah (Rp)</th><th>Status Bayar</th><th>Verifikasi</th></tr></thead>
            <tbody>
            $tableRows
            <tr class='footer'><td colspan='4' style='text-align:center'>TOTAL TERVERIFIKASI</td><td>${currencyFormatter.format(sumTotal)}</td><td colspan='2'></td></tr>
            </tbody>
            </table></body></html>
        """.trimIndent()

        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(android.content.Context.PRINT_SERVICE) as android.print.PrintManager
                val printAdapter = webView.createPrintDocumentAdapter("Laporan_Pengeluaran")
                printManager.print("Laporan Pengeluaran PDF", printAdapter, android.print.PrintAttributes.Builder().build())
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
                    writer.write("<h3>LAPORAN PENGELUARAN</h3>")
                    writer.write("<p>Periode: $periodLabel</p>")
                    writer.write("<table>")
                    writer.write("<thead><tr><th>No</th><th>Tanggal</th><th>Kategori</th><th>Keterangan</th><th>Jumlah (Rp)</th><th>Status Pembayaran</th><th>Verifikasi</th><th>Petugas</th></tr></thead>")
                    writer.write("<tbody>")
                    
                    var sumTotal = 0L

                    filteredExpenses.forEachIndexed { index, exp ->
                        val timestamp = (exp["timestamp"] as? com.google.firebase.Timestamp)?.toDate() ?: Date()
                        val dateStr = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(timestamp)
                        val cat = exp["kategori"] ?: "-"
                        val ket = exp["keterangan"] ?: "-"
                        val amount = (exp["jumlah"] as? Number)?.toLong() ?: 0L
                        val statusBayar = exp["statusPembayaran"] ?: "-"
                        val statusVerif = exp["statusVerifikasi"] ?: "pending"
                        val petugas = exp["petugas"] ?: "-"
                        
                        if (statusVerif == "terverifikasi") sumTotal += amount
                        
                        writer.write("<tr>")
                        writer.write("<td>${index + 1}</td>")
                        writer.write("<td>$dateStr</td>")
                        writer.write("<td>$cat</td>")
                        writer.write("<td>$ket</td>")
                        writer.write("<td>${currencyFormatter.format(amount)}</td>")
                        writer.write("<td>$statusBayar</td>")
                        writer.write("<td>$statusVerif</td>")
                        writer.write("<td>$petugas</td>")
                        writer.write("</tr>")
                    }

                    writer.write("</tbody>")
                    writer.write("<tfoot><tr style='background-color: #f2f2f2; font-weight: bold;'>")
                    writer.write("<td colspan='4' style='text-align: center;'>TOTAL TERVERIFIKASI</td>")
                    writer.write("<td>${currencyFormatter.format(sumTotal)}</td>")
                    writer.write("<td colspan='3'></td>")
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
        val regExpenses = db.collection("pengeluaran").orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    expenseList = snapshot.documents.map { 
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
            regExpenses.remove()
            regSettings.remove()
        }
    }

    LaunchedEffect(filteredExpenses) {
        val verifiedOnly = filteredExpenses.filter { it["statusVerifikasi"] == "terverifikasi" }
        val total = verifiedOnly.sumOf { (it["jumlah"] as? Long) ?: 0L }
        totalDisplay = total

        val categoryMap = mutableMapOf<String, Long>()
        verifiedOnly.forEach { exp ->
            val cat = exp["kategori"] as? String ?: "Lainnya"
            val amount = exp["jumlah"] as? Long ?: 0L
            categoryMap[cat] = (categoryMap[cat] ?: 0L) + amount
        }

        if (categoryMap.isNotEmpty()) {
            val maxEntry = categoryMap.maxBy { it.value }
            kategoriTerbesar = maxEntry.key
            persentaseKategori = if (total > 0) ((maxEntry.value.toDouble() / total) * 100).toInt() else 0
        } else {
            kategoriTerbesar = "-"
            persentaseKategori = 0
        }
    }

    val totalPages = maxOf(1, (filteredExpenses.size + itemsPerPage - 1) / itemsPerPage)
    
    LaunchedEffect(searchQuery, selectedFilter, customStartDate, customEndDate) {
        currentPage = 1
    }

    val paginatedExpenses = filteredExpenses.drop((currentPage - 1) * itemsPerPage).take(itemsPerPage)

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
            title = { Text("Hapus Pengeluaran") },
            text = { Text("Apakah Anda yakin ingin menghapus data pengeluaran ini?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val expId = showDeleteDialog ?: return@TextButton
                        isDeleting = true
                        
                        val expToDelete = expenseList.find { it["id"] == expId }
                        val linkedPakanId = expToDelete?.get("pakanId") as? String ?: ""
                        val statusVerif = expToDelete?.get("statusVerifikasi") as? String ?: "pending"
                        val amount = (expToDelete?.get("jumlah") as? Long) ?: 0L
                        val buktiUrl = expToDelete?.get("buktiUrl") as? String ?: ""

                        // 1. Delete image from Storage
                        if (buktiUrl.isNotEmpty()) {
                            try { FirebaseStorage.getInstance().getReferenceFromUrl(buktiUrl).delete() } catch (e: Exception) {}
                        }

                        val batch = db.batch()
                        batch.delete(db.collection("pengeluaran").document(expId))

                        fun applyPakanReset(pakanId: String) {
                            db.collection("data_pakan").document(pakanId).get().addOnSuccessListener { pDoc ->
                                if (pDoc.exists()) {
                                    val totalHarga = (pDoc.get("harga_total") as? Number)?.toLong() ?: 0L
                                    var currentTerbayar = (pDoc.get("terbayar") as? Number)?.toLong() ?: 0L
                                    
                                    if (statusVerif == "terverifikasi") {
                                        currentTerbayar = (currentTerbayar - amount).coerceAtLeast(0L)
                                    }
                                    
                                    val newStatus = when {
                                        currentTerbayar <= 0 -> "Belum Bayar"
                                        currentTerbayar < totalHarga -> "Cicilan"
                                        else -> "Lunas"
                                    }
                                    
                                    val pakanUpdates = mutableMapOf<String, Any>(
                                        "terbayar" to currentTerbayar,
                                        "status_pembayaran" to newStatus,
                                        "jumlah_cicilan_baru" to 0L,
                                        "pending_expense_id" to ""
                                    )
                                    batch.update(db.collection("data_pakan").document(pakanId), pakanUpdates)
                                    batch.commit().addOnSuccessListener {
                                        isDeleting = false; showDeleteDialog = null
                                        Toast.makeText(context, "Data dihapus & status dikembalikan", Toast.LENGTH_SHORT).show()
                                    }
                                } else { batch.commit().addOnSuccessListener { isDeleting = false; showDeleteDialog = null } }
                            }
                        }

                        if (linkedPakanId.isEmpty() && (expToDelete?.get("kategori") == "Pakan")) {
                            // SMART RECOVERY: Try to find by pending lock if ID is empty
                            db.collection("data_pakan").whereEqualTo("pending_expense_id", expId).get().addOnSuccessListener { sn ->
                                if (!sn.isEmpty) applyPakanReset(sn.documents[0].id)
                                else batch.commit().addOnSuccessListener { isDeleting = false; showDeleteDialog = null }
                            }.addOnFailureListener { batch.commit().addOnSuccessListener { isDeleting = false; showDeleteDialog = null } }
                        } else if (linkedPakanId.isNotEmpty()) {
                            applyPakanReset(linkedPakanId)
                        } else {
                            batch.commit().addOnSuccessListener { isDeleting = false; showDeleteDialog = null }
                        }
                    },
                    enabled = !isDeleting
                ) {
                    if (isDeleting) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    else Text("Hapus", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = null }) { Text("Batal") }
            }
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExpenseStatCard(
                        modifier = Modifier.weight(1f),
                        title = if (selectedFilter == "Semua") "TOTAL TERVERIFIKASI" else "TERVERIFIKASI (FILTER)",
                        value = "Rp ${currencyFormatter.format(totalDisplay)}",
                        trend = "Hanya data yang disetujui",
                        isPositiveTrend = false
                    )
                    ExpenseStatCard(
                        modifier = Modifier.weight(1f),
                        title = "KATEGORI TERBESAR",
                        value = kategoriTerbesar,
                        trend = "$persentaseKategori% dari total",
                        isPositiveTrend = true
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Cari catatan pengeluaran...", fontSize = 14.sp) },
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
                    val sdf = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Catatan terbaru", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    ActionButton(
                        icon = Icons.Outlined.FileDownload,
                        label = "Ekspor data",
                        onClick = { showExportOptions = true }
                    )
                }
            }

            if (paginatedExpenses.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("Tidak ada data ditemukan", color = Color.Gray)
                    }
                }
            } else {
                items(paginatedExpenses) { exp ->
                    ExpenseItem(
                        exp = exp,
                        formatter = currencyFormatter,
                        isAdmin = isAdmin || isHistoryUnlockedByAdmin,
                        onEdit = { onNavigateToCatatPengeluaran(exp["id"] as? String) },
                        onDelete = { showDeleteDialog = exp["id"] as? String },
                        onViewImage = { url -> showImagePreview = url }
                    )
                }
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

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }

        FloatingActionButton(
            onClick = { onNavigateToCatatPengeluaran(null) },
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
                text = { Text("Pilih format dokumen untuk mengunduh laporan pengeluaran.") },
                confirmButton = {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                showExportOptions = false
                                val fileName = "Laporan_Pengeluaran_${selectedFilter.replace(" ", "_")}_${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.xls"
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
                                generatePdfReport(filteredExpenses)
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

    if (showImagePreview != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showImagePreview = null }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
            ) {
                coil.compose.AsyncImage(
                    model = showImagePreview,
                    contentDescription = "Bukti Pembayaran",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                )
                IconButton(
                    onClick = { showImagePreview = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun ExpenseStatCard(
    modifier: Modifier,
    title: String,
    value: String,
    trend: String,
    isPositiveTrend: Boolean
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (isPositiveTrend) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                    contentDescription = null,
                    tint = if (isPositiveTrend) Color(0xFF2E7D32) else Color(0xFFC62828),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(trend, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun ExpenseItem(
    exp: Map<String, Any>,
    formatter: NumberFormat,
    isAdmin: Boolean = false,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewImage: (String) -> Unit
) {
    val context = LocalContext.current
    val kategori = (exp["kategori"] as? String) ?: "Lainnya"
    val keterangan = (exp["keterangan"] as? String) ?: ""
    val timestamp = exp["timestamp"] as? com.google.firebase.Timestamp
    val dateStr = timestamp?.toDate()?.let { 
        SimpleDateFormat("dd MMM yyyy • ", Locale("id", "ID")).format(it) + kategori 
    } ?: kategori
    val amount = (exp["jumlah"] as? Long) ?: 0L
    val status = (exp["statusPembayaran"] as? String) ?: "Lunas"
    val statusVerif = (exp["statusVerifikasi"] as? String) ?: "pending"
    val buktiUrl = exp["buktiUrl"] as? String
    
    val isVerified = statusVerif == "terverifikasi"
    val isUnpaid = status == "Belum Bayar"
    
    val icon = when (kategori) {
        "Pakan" -> Icons.Default.Restaurant
        "Gaji Karyawan" -> Icons.Default.Payments
        "Vitamin" -> Icons.Default.MedicalServices
        "Listrik & Air" -> Icons.Default.FlashOn
        "Akomodasi" -> Icons.Default.LocalShipping
        else -> Icons.Default.Description
    }

    val iconBgColor = when (kategori) {
        "Pakan" -> Color(0xFFE8F5E9)
        "Gaji Karyawan" -> Color(0xFFE3F2FD)
        "Vitamin" -> Color(0xFFFCE4EC)
        "Listrik & Air" -> Color(0xFFFFF3E0)
        "Akomodasi" -> Color(0xFFF3E5F5)
        else -> Color(0xFFF5F5F5)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(
            0.5.dp, 
            if (status == "Lunas") Color.LightGray.copy(alpha = 0.4f) else Color(0xFFEF9A9A).copy(alpha = 0.6f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = iconBgColor,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = Color.DarkGray, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(kategori, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black)
                        Text(dateStr, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                
                val expDate = timestamp?.toDate() ?: Date()
                val sdfDay = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
                val isToday = sdfDay.format(expDate) == sdfDay.format(Date())

                if (isToday || isAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(16.dp))
                        }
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
            
            if (keterangan.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("\"$keterangan\"", style = androidx.compose.ui.text.TextStyle(fontStyle = FontStyle.Italic), color = Color.Gray, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Rp ${formatter.format(amount)}", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = when {
                            isVerified -> Color(0xFFE8F5E9)
                            isUnpaid -> Color(0xFFFFEBEE)
                            else -> Color(0xFFFFF3E0)
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = when {
                                isVerified -> "Terverifikasi"
                                isUnpaid -> "Belum bayar"
                                else -> "Menunggu Verifikasi"
                            },
                            color = when {
                                isVerified -> Color(0xFF2E7D32)
                                isUnpaid -> Color(0xFFC62828)
                                else -> Color(0xFFF57C00)
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (!buktiUrl.isNullOrEmpty()) Color(0xFFE8F5E9) else Color(0xFFF5F5F5),
                        modifier = Modifier.clickable { 
                            if (!buktiUrl.isNullOrEmpty()) {
                                onViewImage(buktiUrl)
                            } else {
                                Toast.makeText(context, "Tidak ada bukti gambar", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (!buktiUrl.isNullOrEmpty()) Icons.Outlined.Image else Icons.Outlined.ImageNotSupported,
                                contentDescription = null,
                                tint = if (!buktiUrl.isNullOrEmpty()) Color(0xFF1B5E20) else Color.Gray,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (!buktiUrl.isNullOrEmpty()) "Lihat bukti" else "Tanpa bukti",
                                color = if (!buktiUrl.isNullOrEmpty()) Color(0xFF1B5E20) else Color.Gray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
