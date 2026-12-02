package com.sipat.sipat.ui.screens.telur

import androidx.activity.compose.BackHandler
import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatatPenjualanTelur(
    userId: String = "",
    userName: String = "",
    profileImageUrl: String? = null,
    editId: String? = null,
    onBack: () -> Unit,
    onSaveSuccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val calendar = Calendar.getInstance()
    val db = FirebaseFirestore.getInstance()
    
    var selectedDate by remember { mutableStateOf(calendar.time) }
    var namaPelanggan by remember { mutableStateOf("") }
    var tipeTelur by remember { mutableStateOf("Normal") }
    var jumlahTelur by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("Kg") }
    var hargaPerUnit by remember { mutableStateOf("") }
    var statusPembayaran by remember { mutableStateOf("Lunas (Paid)") }
    var catatan by remember { mutableStateOf("") }
    
    var originalQty by remember { mutableDoubleStateOf(0.0) }
    var originalType by remember { mutableStateOf("Normal") }
    var isLoading by remember { mutableStateOf(false) }
    
    var showErrorDialog by remember { mutableStateOf(false) }
    var alertTitle by remember { mutableStateOf("") }
    var alertMessage by remember { mutableStateOf("") }

    val totalPendapatan = try {
        val qty = jumlahTelur.toDoubleOrNull() ?: 0.0
        val cleanHarga = hargaPerUnit.replace(".", "").toDoubleOrNull() ?: 0.0
        (qty * cleanHarga).toLong()
    } catch (e: Exception) { 0L }

    val currencyFormatter = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }
    val datePickerDialog = DatePickerDialog(context, { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance(); cal.set(year, month, dayOfMonth); selectedDate = cal.time
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)
    )

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editId != null) "Edit Penjualan" else "Catat Penjualan", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color(0xFF1B5E20)) } },
                actions = { Spacer(modifier = Modifier.width(48.dp)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8F9FA))
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))
                .padding(top = paddingValues.calculateTopPadding())
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // 1. Header: Tanggal (STYLE SEMULA)
            Card(
                modifier = Modifier.fillMaxWidth().clickable { datePickerDialog.show() },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFE8F5E9),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF1B5E20))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Tanggal Penjualan", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID")).format(selectedDate), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.LightGray)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    LabelText("Nama pelanggan / pembeli")
                    OutlinedTextField(
                        value = namaPelanggan, onValueChange = { namaPelanggan = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Contoh: Toko Sinar Jaya", fontSize = 14.sp) },
                        shape = RoundedCornerShape(10.dp),
                        leadingIcon = { Icon(Icons.Default.Person, null, modifier = Modifier.size(18.dp)) },
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Gray),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // ROW UNTUK JUMLAH DAN HARGA
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            LabelText("Jumlah (Kg)")
                            OutlinedTextField(
                                value = jumlahTelur,
                                onValueChange = { if (it.all { char -> char.isDigit() || char == '.' }) jumlahTelur = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("0", fontSize = 14.sp) },
                                shape = RoundedCornerShape(10.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Gray),
                                singleLine = true
                            )
                        }
                        Column(modifier = Modifier.weight(1.2f)) {
                            LabelText("Harga / Kg")
                            OutlinedTextField(
                                value = hargaPerUnit,
                                onValueChange = { input -> 
                                    val clean = input.replace(".", "").filter { it.isDigit() }
                                    hargaPerUnit = if (clean.isEmpty()) "" else currencyFormatter.format(clean.toLong())
                                    val priceVal = clean.toLongOrNull() ?: 0L
                                    tipeTelur = if (priceVal == 10000L) "Rusak" else "Normal"
                                },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Rp 0", fontSize = 14.sp) },
                                shape = RoundedCornerShape(10.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = if (tipeTelur == "Rusak") Color(0xFFC62828) else Color.Gray,
                                    focusedBorderColor = if (tipeTelur == "Rusak") Color(0xFFC62828) else Color(0xFF1B5E20)
                                ),
                                singleLine = true
                            )
                        }
                    }
                    
                    // Info Stok & Deteksi Tipe
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        var liveSpecificStock by remember { mutableDoubleStateOf(0.0) }
                        LaunchedEffect(tipeTelur) {
                            val field = if (tipeTelur == "Normal") "normal" else "broken"
                            db.collection("stok_global").document("telur").addSnapshotListener { sn, _ ->
                                liveSpecificStock = (sn?.get(field) as? Number)?.toDouble() ?: 0.0
                            }
                        }
                        Text("Stok $tipeTelur: ${String.format("%.1f", liveSpecificStock)} Kg", fontSize = 11.sp, color = if (liveSpecificStock <= 0) Color.Red else Color.Gray)
                        Text("Tipe: $tipeTelur", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (tipeTelur == "Rusak") Color(0xFFC62828) else Color(0xFF2E7D32))
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // TOTAL PENDAPATAN (Style Semula - Compact Version)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFFF1F8E9),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total pendapatan", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "Rp ${currencyFormatter.format(totalPendapatan)}",
                                    color = Color(0xFF1B5E20),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Icon(
                                Icons.Default.Payments, 
                                contentDescription = null, 
                                tint = Color.LightGray.copy(alpha = 0.5f),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LabelText("Status pembayaran")
                    OutlinedTextField(
                        value = statusPembayaran, onValueChange = { },
                        readOnly = true, enabled = false,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledBorderColor = Color.Gray,
                            disabledTextColor = Color.Black
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    LabelText("Catatan Tambahan")
                    OutlinedTextField(
                        value = catatan, onValueChange = { catatan = it },
                        modifier = Modifier.fillMaxWidth().height(85.dp),
                        placeholder = { Text("Ketik catatan...", fontSize = 14.sp) },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Gray)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (namaPelanggan.isEmpty() || jumlahTelur.isEmpty() || hargaPerUnit.isEmpty()) {
                        Toast.makeText(context, "Mohon lengkapi data", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isLoading = true
                    val qty = jumlahTelur.toDoubleOrNull() ?: 0.0
                    val cleanPrice = hargaPerUnit.replace(".", "").toLongOrNull() ?: 0L
                    
                    db.collection("stok_global").document("telur").get().addOnSuccessListener { stockDoc ->
                        val checkField = if (tipeTelur == "Normal") "normal" else "broken"
                        val specificStock = (stockDoc.get(checkField) as? Number)?.toDouble() ?: 0.0
                        val available = if (editId != null && tipeTelur == originalType) specificStock + originalQty else specificStock

                        if (qty > (available + 0.001)) {
                            alertTitle = "Stok Tidak Cukup"; alertMessage = "Sisa stok $tipeTelur: ${String.format("%.1f", specificStock)} kg."; showErrorDialog = true; isLoading = false; return@addOnSuccessListener
                        }

                        val batch = db.batch()
                        val ref = if (editId != null) db.collection("penjualan").document(editId) else db.collection("penjualan").document()
                        batch.set(ref, hashMapOf(
                            "tanggal" to SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(selectedDate),
                            "namaPelanggan" to namaPelanggan, "tipeTelur" to tipeTelur, "jumlahTelur" to qty, "unit" to unit, "hargaPerUnit" to cleanPrice,
                            "totalPendapatan" to (qty * cleanPrice).toLong(), "statusPembayaran" to statusPembayaran, "catatan" to catatan,
                            "petugas" to userName, "petugas_id" to userId, "timestamp" to com.google.firebase.Timestamp(selectedDate)
                        ))
                        batch.set(db.collection("aktivitas_terakhir").document(), hashMapOf("judul" to (if(editId!=null)"Edit Jual Telur" else "Jual Telur"), "deskripsi" to "$qty Kg ke $namaPelanggan", "tipe" to "keuangan", "petugas_id" to userId, "petugas_nama" to userName, "timestamp" to com.google.firebase.Timestamp(selectedDate)))
                        
                        if (editId != null) {
                            val revertF = if (originalType == "Normal") "normal" else "broken"
                            batch.update(db.collection("stok_global").document("telur"), "total", com.google.firebase.firestore.FieldValue.increment(originalQty))
                            batch.update(db.collection("stok_global").document("telur"), revertF, com.google.firebase.firestore.FieldValue.increment(originalQty))
                        }
                        batch.update(db.collection("stok_global").document("telur"), "total", com.google.firebase.firestore.FieldValue.increment(-qty))
                        batch.update(db.collection("stok_global").document("telur"), if(tipeTelur=="Normal") "normal" else "broken", com.google.firebase.firestore.FieldValue.increment(-qty))

                        batch.commit().addOnSuccessListener { isLoading = false; onSaveSuccess() }.addOnFailureListener { isLoading = false }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
            ) {
                if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                else { Icon(Icons.Default.Save, null, modifier = Modifier.size(20.dp)); Spacer(modifier = Modifier.width(8.dp)); Text("Simpan Penjualan", fontWeight = FontWeight.Bold) }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        if (showErrorDialog) {
            AlertDialog(onDismissRequest = { showErrorDialog = false }, title = { Text(alertTitle, fontWeight = FontWeight.Bold, color = Color.Red) }, text = { Text(alertMessage) }, confirmButton = { TextButton(onClick = { showErrorDialog = false }) { Text("Tutup", fontWeight = FontWeight.Bold) } }, shape = RoundedCornerShape(16.dp), containerColor = Color.White)
        }
    }
}

@Composable
fun LabelText(text: String) {
    Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.padding(bottom = 4.dp))
}
