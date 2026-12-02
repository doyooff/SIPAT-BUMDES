package com.sipat.sipat.ui.screens.telur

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sipat.sipat.model.ProduksiEntry
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputProduksiTelur(
    userId: String = "",
    userName: String = "",
    profileImageUrl: String? = null,
    editId: String? = null,
    onBack: () -> Unit,
    onSaveSuccess: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var normalEggs by remember { mutableStateOf("") }
    var brokenEggs by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    
    var originalNormal by remember { mutableDoubleStateOf(0.0) }
    var originalBroken by remember { mutableDoubleStateOf(0.0) }
    var originalTotal by remember { mutableDoubleStateOf(0.0) }
    
    var showSuccessDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var alertMessage by remember { mutableStateOf("") }
    var alertTitle by remember { mutableStateOf("") }

    val calendar = Calendar.getInstance()
    var selectedDate by remember { mutableStateOf(calendar.time) }
    
    val totalEggs = (normalEggs.toDoubleOrNull() ?: 0.0) + (brokenEggs.toDoubleOrNull() ?: 0.0)
    
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    LaunchedEffect(editId) {
        if (!editId.isNullOrEmpty()) {
            isLoading = true
            db.collection("produksi_telur").document(editId).get().addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    val entry = snapshot.toObject(ProduksiEntry::class.java)
                    if (entry != null) {
                        normalEggs = if (entry.telur_normal % 1.0 == 0.0) entry.telur_normal.toInt().toString() else entry.telur_normal.toString()
                        brokenEggs = if (entry.telur_rusak % 1.0 == 0.0) entry.telur_rusak.toInt().toString() else entry.telur_rusak.toString()
                        notes = entry.catatan
                        selectedDate = entry.timestamp?.toDate() ?: Date()
                        originalNormal = entry.telur_normal
                        originalBroken = entry.telur_rusak
                        originalTotal = entry.total_telur
                    }
                }
                isLoading = false
            }.addOnFailureListener { isLoading = false }
        }
    }
    
    val sdfDate = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
    val sdfTime = SimpleDateFormat("HH:mm", Locale.getDefault())
    val displayDate = sdfDate.format(selectedDate)
    val currentTime = sdfTime.format(Date())

    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance()
            cal.set(year, month, dayOfMonth)
            selectedDate = cal.time
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        if (editId != null) "Edit Produksi Telur" else "Catat Produksi Telur",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = Color(0xFF1B5E20),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.Close, contentDescription = "Batal", tint = Color.Black)
                    }
                },
                actions = { Spacer(modifier = Modifier.width(48.dp)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8F9FA))
            )
        }
    ) { paddingValues ->
        if (showSuccessDialog) {
            AlertDialog(
                onDismissRequest = { showSuccessDialog = false },
                title = { Text(alertTitle, fontWeight = FontWeight.Bold) },
                text = { Text(alertMessage) },
                confirmButton = {
                    TextButton(onClick = { showSuccessDialog = false }) {
                        Text("OK", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }

        if (showErrorDialog) {
            AlertDialog(
                onDismissRequest = { showErrorDialog = false },
                title = { Text(alertTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) },
                text = { Text(alertMessage) },
                confirmButton = {
                    TextButton(onClick = { showErrorDialog = false }) {
                        Text("Tutup", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))
                .padding(top = paddingValues.calculateTopPadding())
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // 1. Header: Tanggal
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
                        Text("Tanggal Produksi", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID")).format(selectedDate), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.LightGray)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Kartu Input Data Utama
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Input produksi baru (kg)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Normal", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = normalEggs,
                                onValueChange = { if(it.all { char -> char.isDigit() || char == '.' }) normalEggs = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("0", fontSize = 14.sp, color = Color.Gray) },
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF1B5E20),
                                    unfocusedBorderColor = Color.Gray,
                                    focusedTextColor = Color.Black,
                                    unfocusedTextColor = Color.Black,
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                )
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Rusak", fontSize = 11.sp, color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = brokenEggs,
                                onValueChange = { if(it.all { char -> char.isDigit() || char == '.' }) brokenEggs = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("0", fontSize = 14.sp, color = Color.Gray) },
                                shape = RoundedCornerShape(12.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF1B5E20),
                                    unfocusedBorderColor = Color.Gray,
                                    focusedTextColor = Color.Black,
                                    unfocusedTextColor = Color.Black,
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE8F5E9))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total produksi:", fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20), fontSize = 13.sp)
                        Text(
                            if (totalEggs % 1.0 == 0.0) String.format(Locale("id", "ID"), "%.0f Kg", totalEggs)
                            else String.format(Locale("id", "ID"), "%.1f Kg", totalEggs),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1B5E20)
                        )
                    }

                    Text("Catatan tambahan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        modifier = Modifier.fillMaxWidth().height(90.dp),
                        placeholder = { Text("Ketik catatan...", fontSize = 13.sp, color = Color.Gray) },
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            autoCorrectEnabled = false
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF1B5E20),
                            unfocusedBorderColor = Color.Gray,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black,
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            Button(
                onClick = {
                    if (totalEggs <= 0.0) {
                        alertTitle = "Data Tidak Lengkap"
                        alertMessage = "Jumlah telur tidak boleh kosong"
                        showErrorDialog = true
                        return@Button
                    }
                    isLoading = true
                    val currentNormal = normalEggs.toDoubleOrNull() ?: 0.0
                    val currentBroken = brokenEggs.toDoubleOrNull() ?: 0.0
                    val productionData = hashMapOf(
                        "tanggal" to displayDate,
                        "waktu" to currentTime,
                        "telur_normal" to currentNormal,
                        "telur_rusak" to currentBroken,
                        "total_telur" to totalEggs,
                        "catatan" to notes,
                        "petugas" to userName,
                        "petugas_id" to userId,
                        "timestamp" to Timestamp(selectedDate)
                    )

                    val batch = db.batch()
                    val historyRef = if (editId != null) db.collection("produksi_telur").document(editId) else db.collection("produksi_telur").document()
                    val stockRef = db.collection("stok_global").document("telur")
                    val activityRef = db.collection("aktivitas_terakhir").document()
                    
                    val activityTitle = if (editId != null) "Edit Produksi Telur" else "Catat Produksi Telur"
                    val activityData = hashMapOf(
                        "judul" to activityTitle,
                        "deskripsi" to "Produksi ${if (totalEggs % 1.0 == 0.0) totalEggs.toInt() else String.format(Locale.getDefault(), "%.1f", totalEggs)} Kg ($normalEggs Normal, $brokenEggs Rusak)",
                        "tipe" to "telur",
                        "petugas_id" to userId,
                        "petugas_nama" to userName,
                        "timestamp" to Timestamp(selectedDate)
                    )

                    batch.set(historyRef, productionData, SetOptions.merge())
                    val diffTotal = totalEggs - originalTotal
                    val diffNormal = currentNormal - originalNormal
                    val diffBroken = currentBroken - originalBroken
                    val stockUpdates = hashMapOf(
                        "total" to FieldValue.increment(diffTotal),
                        "normal" to FieldValue.increment(diffNormal),
                        "broken" to FieldValue.increment(diffBroken)
                    )
                    batch.set(stockRef, stockUpdates, SetOptions.merge())
                    batch.set(activityRef, activityData)

                    batch.commit().addOnSuccessListener {
                        isLoading = false
                        Toast.makeText(context, if (editId != null) "Data Diperbarui" else "Data Disimpan", Toast.LENGTH_SHORT).show()
                        onSaveSuccess()
                    }.addOnFailureListener { e ->
                        isLoading = false
                        alertTitle = "Gagal"
                        alertMessage = "Gagal simpan: ${e.message}"
                        showErrorDialog = true
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20), contentColor = Color.White),
                enabled = !isLoading
            ) {
                if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                else {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (editId != null) "Simpan Perubahan" else "Simpan Data Produksi", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
