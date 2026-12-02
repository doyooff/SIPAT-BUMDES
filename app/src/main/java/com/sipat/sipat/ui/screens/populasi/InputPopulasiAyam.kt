package com.sipat.sipat.ui.screens.populasi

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
import com.sipat.sipat.model.PopulasiEntry
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputPopulasiAyam(
    userId: String = "",
    userName: String = "",
    editId: String? = null,
    onBack: () -> Unit,
    onSaveSuccess: () -> Unit
) {
    BackHandler(onBack = onBack)

    var changeType by remember { mutableStateOf("Kematian") }
    var amount by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    var originalAmount by remember { mutableLongStateOf(0L) }
    var originalType by remember { mutableStateOf("") }

    val calendar = Calendar.getInstance()
    var selectedDate by remember { mutableStateOf(calendar.time) }

    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current
    val currencyFormatter = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) }

    LaunchedEffect(editId) {
        if (!editId.isNullOrEmpty()) {
            isLoading = true
            db.collection("data_populasi").document(editId).get().addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    val entry = snapshot.toObject(PopulasiEntry::class.java)
                    if (entry != null) {
                        changeType = entry.tipe
                        amount = currencyFormatter.format(entry.jumlah)
                        notes = entry.catatan
                        selectedDate = entry.timestamp?.toDate() ?: Date()
                        originalAmount = entry.jumlah
                        originalType = entry.tipe
                    }
                }
                isLoading = false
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
                title = { Text(if (editId != null) "Edit Populasi Ayam" else "Catat Populasi Ayam", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Color(0xFF1B5E20), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.Close, contentDescription = "Batal", tint = Color.Black) } },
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
                    Text("Jenis perubahan", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Kematian", "Tambah Bibit").forEach { type ->
                            FilterChip(selected = changeType == type, onClick = { changeType = type }, label = { Text(type) }, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    Text("Jumlah ayam (ekor)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1B5E20))
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(value = amount, onValueChange = { input -> val clean = input.replace(".", "").filter { it.isDigit() }; amount = if (clean.isEmpty()) "" else currencyFormatter.format(clean.toLong()) }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("0", fontSize = 14.sp) }, shape = RoundedCornerShape(12.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    Spacer(modifier = Modifier.height(20.dp)); Text("Catatan tambahan", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.Gray); Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, modifier = Modifier.fillMaxWidth().height(100.dp), shape = RoundedCornerShape(12.dp))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val valAmount = amount.replace(".", "").toLongOrNull() ?: 0L
                    if (valAmount <= 0) return@Button
                    isLoading = true; val adjustment = if (changeType == "Kematian") -valAmount else valAmount
                    val populationData = hashMapOf("tipe" to changeType, "jumlah" to valAmount, "catatan" to notes, "tanggal" to SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(selectedDate), "waktu" to SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), "petugas_id" to userId, "timestamp" to Timestamp(selectedDate))
                    val batch = db.batch(); val historyRef = if (editId != null) db.collection("data_populasi").document(editId) else db.collection("data_populasi").document(); val stockRef = db.collection("stok_global").document("populasi"); val activityRef = db.collection("aktivitas_terakhir").document()
                    val activityTitle = if (editId != null) "Edit Data Populasi" else (if (changeType == "Kematian") "Kematian Ayam" else "Penambahan Bibit Ayam")
                    batch.set(historyRef, populationData, SetOptions.merge()); batch.set(activityRef, hashMapOf("judul" to activityTitle, "deskripsi" to "$valAmount Ekor", "tipe" to "populasi", "petugas_id" to userId, "petugas_nama" to userName, "timestamp" to Timestamp(selectedDate)))
                    val oldAdj = if (originalType == "Kematian") -originalAmount else originalAmount; val diff = if (editId != null) adjustment - oldAdj else adjustment
                    batch.set(stockRef, hashMapOf("total" to FieldValue.increment(diff), "last_updated" to Timestamp.now()), SetOptions.merge())
                    batch.commit().addOnSuccessListener { isLoading = false; Toast.makeText(context, "Data Tersimpan", Toast.LENGTH_SHORT).show(); onSaveSuccess() }.addOnFailureListener { isLoading = false }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)), enabled = !isLoading
            ) { if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp)) else Text(if(editId != null) "Simpan Perubahan" else "Simpan Data Populasi", fontWeight = FontWeight.Bold, fontSize = 15.sp) }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
