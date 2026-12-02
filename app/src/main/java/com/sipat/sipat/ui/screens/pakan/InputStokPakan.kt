package com.sipat.sipat.ui.screens.pakan

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sipat.sipat.model.PakanEntry
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputStokPakan(
    userId: String = "",
    userName: String = "",
    editId: String? = null,
    onBack: () -> Unit,
    onSaveSuccess: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var pricePerKg by remember { mutableStateOf("") }
    var totalPrice by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    
    var currentStock by remember { mutableLongStateOf(0L) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var alertMessage by remember { mutableStateOf("") }
    var alertTitle by remember { mutableStateOf("") }

    var originalAmount by remember { mutableLongStateOf(0L) }
    var originalTipe by remember { mutableStateOf("") }
    var currentTerbayar by remember { mutableLongStateOf(0L) }
    var originalStatus by remember { mutableStateOf("") }

    val calendar = Calendar.getInstance()
    var selectedDate by remember { mutableStateOf(calendar.time) }

    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current
    val currencyFormatter = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }

    LaunchedEffect(Unit) {
        db.collection("stok_global").document("pakan")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    currentStock = (snapshot.get("total") as? Number)?.toLong() ?: 0L
                }
            }
    }

    LaunchedEffect(amount, pricePerKg) {
        if (selectedTab == 1) {
            val amt = amount.replace(".", "").toLongOrNull() ?: 0L
            val price = pricePerKg.replace(".", "").toLongOrNull() ?: 0L
            val total = amt * price
            totalPrice = if (total > 0) currencyFormatter.format(total) else ""
        }
    }

    LaunchedEffect(editId) {
        if (!editId.isNullOrEmpty()) {
            isLoading = true
            db.collection("data_pakan").document(editId).get().addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    val entry = snapshot.toObject(PakanEntry::class.java)
                    if (entry != null) {
                        selectedTab = if (entry.tipe == "Pakai") 0 else 1
                        amount = currencyFormatter.format(entry.jumlah)
                        val calculatedPrice = if (entry.jumlah > 0) entry.harga_total / entry.jumlah else 0L
                        pricePerKg = if (calculatedPrice > 0) currencyFormatter.format(calculatedPrice) else ""
                        totalPrice = if (entry.harga_total > 0) currencyFormatter.format(entry.harga_total) else ""
                        selectedDate = entry.timestamp?.toDate() ?: Date()
                        originalAmount = entry.jumlah
                        originalTipe = entry.tipe
                        originalStatus = entry.status_pembayaran
                        db.collection("pengeluaran").whereEqualTo("pakanId", editId).whereEqualTo("statusVerifikasi", "terverifikasi").get()
                            .addOnSuccessListener { expSnap ->
                                currentTerbayar = expSnap.documents.sumOf { it.getLong("jumlah") ?: 0L }
                                isLoading = false
                            }.addOnFailureListener { currentTerbayar = entry.terbayar; isLoading = false }
                    } else isLoading = false
                } else isLoading = false
            }.addOnFailureListener { isLoading = false }
        }
    }

    val datePickerDialog = DatePickerDialog(context, { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance(); cal.set(year, month, dayOfMonth); selectedDate = cal.time
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editId != null) "Edit Data Pakan" else "Catat Data Pakan", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Color(0xFF1B5E20), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.Close, contentDescription = "Batal") } },
                actions = { Spacer(modifier = Modifier.width(48.dp)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8F9FA))
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.fillMaxSize().background(Color(0xFFF8F9FA)).padding(top = paddingValues.calculateTopPadding()).imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth().clickable { datePickerDialog.show() }, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(1.dp)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Color(0xFFE8F5E9), modifier = Modifier.size(32.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(16.dp), tint = Color(0xFF1B5E20)) } }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column { Text("Tanggal Input", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold); Text(SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID")).format(selectedDate), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black) }
                    Spacer(modifier = Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, null, tint = Color.LightGray)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Surface(color = Color(0xFFF1F3EE), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            listOf("Pemakaian", "Tambah Stok").forEachIndexed { index, label ->
                                Surface(modifier = Modifier.weight(1f).fillMaxHeight().clickable { selectedTab = index }, shape = RoundedCornerShape(8.dp), color = if (selectedTab == index) Color.White else Color.Transparent) {
                                    Box(contentAlignment = Alignment.Center) { Text(label, fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal, color = if (selectedTab == index) Color(0xFF1B5E20) else Color.Gray) }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(if (selectedTab == 0) "Jumlah pakai (kg)" else "Jumlah tambah (kg)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1B5E20))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = amount, onValueChange = { input -> val clean = input.replace(".", "").filter { it.isDigit() }; amount = if (clean.isEmpty()) "" else currencyFormatter.format(clean.toLong()) }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("0", fontSize = 14.sp) }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    if (selectedTab == 1) {
                        Spacer(modifier = Modifier.height(20.dp)); Text("Harga per kg (Rp)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Gray); Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = pricePerKg, onValueChange = { input -> val clean = input.replace(".", "").filter { it.isDigit() }; pricePerKg = if (clean.isEmpty()) "" else currencyFormatter.format(clean.toLong()) }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("0", fontSize = 14.sp) }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val valAmount = amount.replace(".", "").toLongOrNull() ?: 0L
                    if (valAmount <= 0) { Toast.makeText(context, "Jumlah pakan harus diisi", Toast.LENGTH_SHORT).show(); return@Button }
                    if (selectedTab == 1) { val valPrice = pricePerKg.replace(".", "").toLongOrNull() ?: 0L; if (valPrice <= 0) { Toast.makeText(context, "Harga per kg harus diisi", Toast.LENGTH_SHORT).show(); return@Button } }
                    if (selectedTab == 0) { val availableStock = if (editId != null && originalTipe == "Pakai") currentStock + originalAmount else currentStock; if (valAmount > availableStock) { alertTitle = "Stok Tidak Cukup"; alertMessage = "Sisa stok pakan adalah $availableStock kg."; showErrorDialog = true; return@Button } }
                    
                    isLoading = true; val transactionType = if (selectedTab == 0) "Pakai" else "Tambah"
                    val rawAmount = amount.replace(".", "").toLongOrNull() ?: 0L
                    val rawPrice = pricePerKg.replace(".", "").toLongOrNull() ?: 0L
                    val calculatedTotal = if (selectedTab == 1) rawAmount * rawPrice else 0L
                    
                    val pakanData = mutableMapOf<String, Any>("jenis_pakan" to "Pakan Layer", "jumlah" to rawAmount, "tipe" to transactionType, "harga_total" to calculatedTotal, "tanggal" to SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(selectedDate), "waktu" to SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), "petugas_id" to userId, "timestamp" to Timestamp(selectedDate))
                    if (selectedTab == 1) { pakanData["terbayar"] = currentTerbayar; if (originalStatus == "Menunggu Verifikasi" && editId != null) pakanData["status_pembayaran"] = "Menunggu Verifikasi" else pakanData["status_pembayaran"] = when { currentTerbayar >= calculatedTotal && calculatedTotal > 0 -> "Lunas"; currentTerbayar > 0 -> "Cicilan"; else -> "Belum Bayar" } } else pakanData["status_pembayaran"] = "-"
                    
                    val batch = db.batch(); val historyRef = if (editId != null) db.collection("data_pakan").document(editId) else db.collection("data_pakan").document(); val stockRef = db.collection("stok_global").document("pakan"); val activityRef = db.collection("aktivitas_terakhir").document()
                    val activityTitle = if (editId != null) (if (selectedTab == 0) "Edit Pemakaian Pakan" else "Edit Stok Pakan") else (if (selectedTab == 0) "Pemakaian Pakan" else "Penambahan Stok Pakan")
                    batch.set(historyRef, pakanData, SetOptions.merge()); batch.set(activityRef, hashMapOf("judul" to activityTitle, "deskripsi" to "$valAmount kg", "tipe" to "pakan", "petugas_id" to userId, "petugas_nama" to userName, "timestamp" to Timestamp(selectedDate)))
                    val oldAdj = if (originalTipe == "Pakai") -originalAmount else originalAmount; val newAdj = if (transactionType == "Pakai") -valAmount else valAmount; val diff = if (editId != null) newAdj - oldAdj else newAdj
                    batch.set(stockRef, hashMapOf("total" to FieldValue.increment(diff)), SetOptions.merge())
                    batch.commit().addOnSuccessListener { isLoading = false; Toast.makeText(context, if(editId != null) "Data Diperbarui" else "Data Disimpan", Toast.LENGTH_SHORT).show(); onSaveSuccess() }.addOnFailureListener { isLoading = false }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)), enabled = !isLoading
            ) { if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp)) else Text(if(editId != null) "Simpan Perubahan" else "Simpan Data Pakan", fontWeight = FontWeight.Bold, fontSize = 15.sp) }

            Spacer(modifier = Modifier.height(32.dp))
        }

        if (showErrorDialog) {
            AlertDialog(onDismissRequest = { showErrorDialog = false }, title = { Text(alertTitle, fontWeight = FontWeight.Bold, color = Color.Red) }, text = { Text(alertMessage) }, confirmButton = { TextButton(onClick = { showErrorDialog = false }) { Text("Tutup", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold) } }, shape = RoundedCornerShape(16.dp), containerColor = Color.White)
        }
    }
}
