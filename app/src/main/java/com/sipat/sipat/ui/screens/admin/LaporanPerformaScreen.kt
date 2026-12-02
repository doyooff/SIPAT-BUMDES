package com.sipat.sipat.ui.screens.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaporanPerformaScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val db = FirebaseFirestore.getInstance()
    var selectedFilter by remember { mutableStateOf("7 Hari") }
    val quickFilters = listOf("7 Hari", "Bulan Ini", "Tahun Ini")
    
    var customDateRange by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    var productionReport by remember { mutableStateOf(ProductionReportData()) }
    var feedReport by remember { mutableStateOf(FeedReportData()) }
    var populationReport by remember { mutableStateOf(PopulationReportData()) }
    var financeReport by remember { mutableStateOf(FinanceReportData()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(selectedFilter, customDateRange) {
        isLoading = true
        val startCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        
        val endCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
        }

        if (selectedFilter == "Custom" && customDateRange != null) {
            startCal.timeInMillis = customDateRange!!.first
            endCal.timeInMillis = customDateRange!!.second
        } else {
            when (selectedFilter) {
                "7 Hari" -> startCal.add(Calendar.DAY_OF_YEAR, -7)
                "Bulan Ini" -> startCal.set(Calendar.DAY_OF_MONTH, 1)
                "Tahun Ini" -> startCal.set(Calendar.DAY_OF_YEAR, 1)
            }
        }
        
        val startTs = com.google.firebase.Timestamp(startCal.time)
        val endTs = com.google.firebase.Timestamp(endCal.time)
        
        // Parallel data fetching
        db.collection("produksi_telur").whereGreaterThanOrEqualTo("timestamp", startTs).whereLessThanOrEqualTo("timestamp", endTs).get().addOnSuccessListener { snap ->
            var normal = 0.0; var rusak = 0.0
            snap.documents.forEach { d ->
                normal += (d.get("telur_normal") as? Number)?.toDouble() ?: 0.0
                rusak += (d.get("telur_rusak") as? Number)?.toDouble() ?: 0.0
            }
            productionReport = ProductionReportData(normal, rusak)
        }

        db.collection("data_pakan").whereGreaterThanOrEqualTo("timestamp", startTs).whereLessThanOrEqualTo("timestamp", endTs).get().addOnSuccessListener { snap ->
            var masuk = 0.0; var pakai = 0.0
            snap.documents.forEach { d ->
                val qty = (d.get("jumlah") as? Number)?.toDouble() ?: 0.0
                if (d.getString("tipe") == "Masuk") masuk += qty else pakai += qty
            }
            feedReport = FeedReportData(masuk, pakai)
        }

        db.collection("data_populasi").whereGreaterThanOrEqualTo("timestamp", startTs).whereLessThanOrEqualTo("timestamp", endTs).get().addOnSuccessListener { snap ->
            var mati = 0; var afkir = 0
            snap.documents.forEach { d ->
                val qty = (d.getLong("jumlah") ?: 0L).toInt()
                if (d.getString("tipe") == "Kematian") mati += qty else afkir += qty
            }
            populationReport = PopulationReportData(mati, afkir)
        }

        db.collection("penjualan").whereGreaterThanOrEqualTo("timestamp", startTs).whereLessThanOrEqualTo("timestamp", endTs).get().addOnSuccessListener { sSnap ->
            var totalSalesVal = 0L; var qtyKg = 0.0; var qtyButir = 0L
            sSnap.documents.forEach { doc ->
                totalSalesVal += doc.getLong("totalPendapatan") ?: 0L
                val q = (doc.get("jumlahTelur") as? Number)?.toDouble() ?: 0.0
                if (doc.getString("unit") == "Kg") qtyKg += q else qtyButir += q.toLong()
            }
            db.collection("pengeluaran").whereGreaterThanOrEqualTo("timestamp", startTs).whereLessThanOrEqualTo("timestamp", endTs).get().addOnSuccessListener { eSnap ->
                val verifiedExps = eSnap.documents.filter { it.getString("statusVerifikasi") == "terverifikasi" }
                val totalExpVal = verifiedExps.sumOf { it.getLong("jumlah") ?: 0L }
                val catMap = mutableMapOf<String, Long>()
                verifiedExps.forEach { doc ->
                    val cat = doc.getString("kategori") ?: "Lainnya"
                    catMap[cat] = (catMap[cat] ?: 0L) + (doc.getLong("jumlah") ?: 0L)
                }
                financeReport = FinanceReportData(totalSalesVal, totalExpVal, qtyKg, qtyButir, catMap.toList().sortedByDescending { it.second }.take(3))
                isLoading = false
            }
        }
    }

    if (showDatePicker) {
        val dateRangePickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        if (dateRangePickerState.selectedStartDateMillis != null && dateRangePickerState.selectedEndDateMillis != null) {
                            customDateRange = Pair(dateRangePickerState.selectedStartDateMillis!!, dateRangePickerState.selectedEndDateMillis!!)
                            selectedFilter = "Custom"
                        }
                        showDatePicker = false
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = Color.Gray) }
            },
            shape = RoundedCornerShape(24.dp)
        ) {
            Box(modifier = Modifier.padding(8.dp)) {
                DateRangePicker(
                    state = dateRangePickerState,
                    modifier = Modifier.height(500.dp),
                    title = { 
                        Text(
                            "Rentang Waktu", 
                            modifier = Modifier.padding(start = 24.dp, top = 24.dp),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color(0xFF1B5E20)
                        ) 
                    },
                    headline = { 
                        Text(
                            "Pilih Tanggal", 
                            modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
                            fontSize = 12.sp,
                            color = Color.Gray
                        ) 
                    },
                    showModeToggle = false,
                    colors = DatePickerDefaults.colors(
                        containerColor = Color.White,
                        selectedDayContainerColor = Color(0xFF1B5E20),
                        todayContentColor = Color(0xFF1B5E20),
                        selectedDayContentColor = Color.White
                    )
                )
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Laporan Performa", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color(0xFF1B5E20)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF1B5E20))
                    }
                },
                actions = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.DateRange, contentDescription = "Custom Range", tint = Color(0xFF1B5E20))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF9FBF7))
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color(0xFFF9FBF7))
        ) {
            // Filter Tabs
            Surface(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF1F4ED)
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    quickFilters.forEach { filter ->
                        val isSelected = selectedFilter == filter
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().height(36.dp),
                                onClick = { selectedFilter = filter },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color.White else Color.Transparent,
                                shadowElevation = if (isSelected) 2.dp else 0.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = filter,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color(0xFF1B5E20) else Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF1B5E20))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Title for range
                    item {
                        if (selectedFilter == "Custom" && customDateRange != null) {
                            val sdf = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
                            Text(
                                "Periode: ${sdf.format(Date(customDateRange!!.first))} - ${sdf.format(Date(customDateRange!!.second))}",
                                fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray
                            )
                        }
                    }
                    
                    item {
                        val profit = financeReport.pendapatan - financeReport.pengeluaran
                        val formatter = NumberFormat.getCurrencyInstance(Locale("id", "ID")).apply { maximumFractionDigits = 0 }
                        
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1B5E20))
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text("Laba Bersih (${if(selectedFilter == "Custom") "Custom" else selectedFilter})", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    formatter.format(profit).replace("Rp", "Rp "),
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Pendapatan", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(formatter.format(financeReport.pendapatan).replace("Rp", "Rp "), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Pengeluaran", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(formatter.format(financeReport.pengeluaran).replace("Rp", "Rp "), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    
                    // Rest of the cards...
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val totalProd = productionReport.normal + productionReport.rusak
                            val qualityRate = if (totalProd > 0) (productionReport.normal / totalProd * 100).toInt() else 0
                            SmallPerformanceCard(
                                modifier = Modifier.weight(1f),
                                title = "Efisiensi Produksi",
                                value = "$qualityRate%",
                                subValue = "${String.format(Locale("id", "ID"), "%.1f", totalProd)} Kg Total",
                                icon = Icons.Default.PrecisionManufacturing,
                                color = if (qualityRate >= 95) Color(0xFF2E7D32) else Color(0xFFE65100)
                            )
                            SmallPerformanceCard(
                                modifier = Modifier.weight(1f),
                                title = "Pakan Terpakai",
                                value = "${feedReport.pakai.toInt()} Kg",
                                subValue = "Ayam: ${populationReport.mati} Mati",
                                icon = Icons.Default.Scale,
                                color = Color(0xFF1B5E20)
                            )
                        }
                    }
                    item { ReportSectionHeader("Rincian Operasional") }
                    item {
                        ReportCard(
                            title = "Produksi & Penjualan",
                            icon = Icons.Default.Inventory2,
                            iconColor = Color(0xFF5D4037),
                            items = listOf(
                                "Produksi Normal" to "${String.format(Locale("id", "ID"), "%.1f", productionReport.normal)} Kg",
                                "Produksi Rusak" to "${String.format(Locale("id", "ID"), "%.1f", productionReport.rusak)} Kg",
                                "Telur Terjual" to if (financeReport.telurTerjualKg > 0) "${financeReport.telurTerjualKg} Kg" else "${financeReport.telurTerjualButir} Butir"
                            )
                        )
                    }
                    item {
                        val formatter = NumberFormat.getCurrencyInstance(Locale("id", "ID")).apply { maximumFractionDigits = 0 }
                        val expenseItems = mutableListOf<Pair<String, String>>()
                        financeReport.expenseBreakdown.forEach { (cat, valSum) ->
                            expenseItems.add(cat to formatter.format(valSum).replace("Rp", "Rp "))
                        }
                        if (expenseItems.isEmpty()) expenseItems.add("Tidak ada pengeluaran" to "Rp 0")
                        ReportCard(
                            title = "Top Pengeluaran",
                            icon = Icons.Default.PieChart,
                            iconColor = Color(0xFFC62828),
                            items = expenseItems
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun SmallPerformanceCard(
    modifier: Modifier,
    title: String,
    value: String,
    subValue: String,
    icon: ImageVector,
    color: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(title, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
            Text(subValue, fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ReportSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.ExtraBold,
        color = Color(0xFF1B5E20),
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
fun ReportCard(
    title: String,
    icon: ImageVector,
    iconColor: Color,
    items: List<Pair<String, String>>,
    highlightLast: Boolean = false
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = iconColor.copy(alpha = 0.1f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = iconColor, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
            items.forEachIndexed { index, (label, value) ->
                val isLast = index == items.size - 1
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, color = if (label.startsWith("•")) Color.Gray.copy(alpha = 0.8f) else Color.Gray, fontSize = 13.sp)
                    Text(
                        value, 
                        fontWeight = if (highlightLast && isLast) FontWeight.ExtraBold else FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (highlightLast && isLast) Color(0xFF1B5E20) else Color.Black
                    )
                }
                if (!isLast) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp, color = Color(0xFFF1F4ED))
            }
        }
    }
}

data class ProductionReportData(val normal: Double = 0.0, val rusak: Double = 0.0)
data class FeedReportData(val masuk: Double = 0.0, val pakai: Double = 0.0)
data class PopulationReportData(val mati: Int = 0, val afkir: Int = 0)
data class FinanceReportData(
    val pendapatan: Long = 0L, 
    val pengeluaran: Long = 0L,
    val telurTerjualKg: Double = 0.0,
    val telurTerjualButir: Long = 0L,
    val expenseBreakdown: List<Pair<String, Long>> = emptyList()
)
