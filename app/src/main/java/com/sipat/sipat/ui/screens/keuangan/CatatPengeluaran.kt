package com.sipat.sipat.ui.screens.keuangan

import android.app.DatePickerDialog
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sipat.sipat.ui.components.BitmapUtils
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatatPengeluaran(
    userId: String = "",
    userName: String = "",
    editId: String? = null,
    initialPakanData: Map<String, Any>? = null,
    onBack: () -> Unit,
    onSaveSuccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val storage = FirebaseStorage.getInstance()
    val calendar = Calendar.getInstance()
    val currencyFormatter = remember { NumberFormat.getNumberInstance(Locale("id", "ID")) } as NumberFormat

    var jumlah by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(calendar.time) }
    var kategori by remember { mutableStateOf("Pakan") }
    var keterangan by remember { mutableStateOf("") }
    var statusPembayaran by remember { mutableStateOf("Lunas") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var existingImageUrl by remember { mutableStateOf<String?>(null) }
    
    var kategoriExpanded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var existingPakanId by remember { mutableStateOf("") }
    var sisaTagihanPakan by remember { mutableLongStateOf(0L) }

    LaunchedEffect(initialPakanData) {
        if (initialPakanData != null) {
            val total = (initialPakanData["harga_total"] as? Number)?.toLong() ?: 0L
            val sudahBayar = (initialPakanData["terbayar"] as? Number)?.toLong() ?: 0L
            sisaTagihanPakan = total - sudahBayar
            jumlah = currencyFormatter.format(sisaTagihanPakan)
            kategori = "Pakan"
            val qty = initialPakanData["jumlah"] ?: "?"
            val tglStr = initialPakanData["tanggal"] ?: "-"
            keterangan = "Cicilan pakan ${qty}kg tgl $tglStr"
            statusPembayaran = "Lunas"
            existingPakanId = initialPakanData["id"].toString()
        }
    }

    LaunchedEffect(editId) {
        if (editId != null) {
            db.collection("pengeluaran").document(editId).get().addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    val amountLong = doc.getLong("jumlah") ?: 0L
                    jumlah = currencyFormatter.format(amountLong)
                    selectedDate = doc.getTimestamp("timestamp")?.toDate() ?: calendar.time
                    kategori = doc.getString("kategori") ?: "Pakan"
                    keterangan = doc.getString("keterangan") ?: ""
                    statusPembayaran = doc.getString("statusPembayaran") ?: "Lunas"
                    existingImageUrl = doc.getString("buktiUrl")
                    existingPakanId = doc.getString("pakanId") ?: ""
                }
            }
        }
    }

    val datePickerDialog = DatePickerDialog(context, { _, year, month, dayOfMonth ->
            val cal = Calendar.getInstance(); cal.set(year, month, dayOfMonth); selectedDate = cal.time
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)
    )

    val launcher = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri: Uri? -> selectedImageUri = uri }
    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editId != null) "Edit Pengeluaran" else "Catat Pengeluaran", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color(0xFF1B5E20)) } },
                actions = { Spacer(modifier = Modifier.width(48.dp)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8F9FA))
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8F9FA))
                .padding(top = innerPadding.calculateTopPadding())
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // 1. Header: Tanggal (STYLE SEMULA - COMPACT)
            Card(
                modifier = Modifier.fillMaxWidth().clickable { datePickerDialog.show() },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Color(0xFFE8F5E9), modifier = Modifier.size(28.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.CalendarToday, null, modifier = Modifier.size(14.dp), tint = Color(0xFF1B5E20)) } }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Tanggal Pengeluaran", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("id", "ID")).format(selectedDate), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
                    }
                    Spacer(modifier = Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(18.dp), tint = Color.LightGray)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    LabelText("Jumlah (IDR)")
                    if (initialPakanData != null) { 
                        Text("Sisa tagihan pakan: Rp ${currencyFormatter.format(sisaTagihanPakan)}", fontSize = 11.sp, color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Rp", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF2E7D32))
                        TextField(
                            value = jumlah, 
                            onValueChange = { input -> 
                                val clean = input.replace(".", "").filter { it.isDigit() }
                                if (clean.isEmpty()) jumlah = "" 
                                else { 
                                    try { 
                                        val valInput = clean.toLong()
                                        if (initialPakanData != null && valInput > sisaTagihanPakan) { 
                                            Toast.makeText(context, "Maksimal: Rp ${currencyFormatter.format(sisaTagihanPakan)}", Toast.LENGTH_SHORT).show()
                                            jumlah = currencyFormatter.format(sisaTagihanPakan) 
                                        } else { jumlah = currencyFormatter.format(valInput) } 
                                    } catch (e: Exception) {} 
                                } 
                            }, 
                            placeholder = { Text("0", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.Gray) }, 
                            modifier = Modifier.weight(1f), 
                            colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent), 
                            textStyle = LocalTextStyle.current.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black), 
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, autoCorrectEnabled = false),
                            singleLine = true
                        )
                    }
                    HorizontalDivider(color = Color.Gray.copy(alpha = 0.3f))

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            LabelText("Kategori")
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = kategori, onValueChange = {}, readOnly = true, 
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp), 
                                    trailingIcon = { if (initialPakanData == null) Icon(Icons.Default.KeyboardArrowDown, null, modifier = Modifier.size(18.dp)) else Icon(Icons.Default.Lock, null, modifier = Modifier.size(16.dp), tint = Color.Gray) }, 
                                    colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color(0xFFF1F1F1).copy(alpha = 0.5f), unfocusedBorderColor = Color.Gray, focusedTextColor = Color.Black, unfocusedTextColor = Color.Black),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                                )
                                if (initialPakanData == null) Box(modifier = Modifier.matchParentSize().clickable { kategoriExpanded = true })
                                DropdownMenu(
                                    expanded = kategoriExpanded,
                                    onDismissRequest = { kategoriExpanded = false },
                                    modifier = Modifier.background(Color.White).width(200.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) { 
                                    val categories = listOf(
                                        "Pakan" to Icons.Default.Inventory,
                                        "Gaji Karyawan" to Icons.Default.Payments,
                                        "Vitamin" to Icons.Default.Science,
                                        "Listrik & Air" to Icons.Default.FlashOn,
                                        "Akomodasi" to Icons.Default.LocalShipping
                                    )
                                    categories.forEach { (cat, icon) -> 
                                        DropdownMenuItem(
                                            text = { Text(cat, fontSize = 14.sp, fontWeight = FontWeight.Medium) },
                                            leadingIcon = { Icon(icon, null, modifier = Modifier.size(18.dp), tint = Color(0xFF1B5E20)) },
                                            onClick = { kategori = cat; kategoriExpanded = false }
                                        ) 
                                    } 
                                }
                            }
                        }
                        
                        Column(modifier = Modifier.weight(1f)) {
                            LabelText("Status Bayar")
                            Box(modifier = Modifier.fillMaxWidth()) {
                                var statusExpanded by remember { mutableStateOf(false) }
                                OutlinedTextField(
                                    value = statusPembayaran, onValueChange = {}, readOnly = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    trailingIcon = { Icon(Icons.Default.KeyboardArrowDown, null, modifier = Modifier.size(18.dp)) },
                                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Gray),
                                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp)
                                )
                                Box(modifier = Modifier.matchParentSize().clickable { statusExpanded = true })
                                DropdownMenu(
                                    expanded = statusExpanded,
                                    onDismissRequest = { statusExpanded = false },
                                    modifier = Modifier.background(Color.White).width(180.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    val options = if (initialPakanData != null) {
                                        listOf("Lunas" to Icons.Default.CheckCircle, "Cicilan" to Icons.Default.Update)
                                    } else {
                                        listOf("Lunas" to Icons.Default.CheckCircle, "Belum Bayar" to Icons.Default.ErrorOutline)
                                    }
                                    options.forEach { (status, icon) ->
                                        DropdownMenuItem(
                                            text = { Text(status, fontSize = 14.sp, fontWeight = FontWeight.Medium) }, 
                                            leadingIcon = { 
                                                Icon(
                                                    icon, null, modifier = Modifier.size(18.dp), 
                                                    tint = if (status == "Lunas") Color(0xFF2E7D32) else Color(0xFFC62828)
                                                ) 
                                            },
                                            onClick = { 
                                                statusPembayaran = status
                                                if (initialPakanData != null) {
                                                    val qty = initialPakanData["jumlah"] ?: "?"
                                                    val tglStr = initialPakanData["tanggal"] ?: "-"
                                                    if (status == "Lunas") {
                                                        jumlah = currencyFormatter.format(sisaTagihanPakan)
                                                        keterangan = "Pelunasan pakan ${qty}kg tgl $tglStr"
                                                    } else {
                                                        keterangan = "Cicilan pakan ${qty}kg tgl $tglStr"
                                                    }
                                                }
                                                statusExpanded = false 
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LabelText("Keterangan")
                    OutlinedTextField(
                        value = keterangan, onValueChange = { keterangan = it }, 
                        modifier = Modifier.fillMaxWidth().height(85.dp),
                        placeholder = { Text("Detail pengeluaran...", fontSize = 14.sp) }, 
                        shape = RoundedCornerShape(10.dp), 
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false), 
                        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color(0xFFF1F8E9).copy(alpha = 0.2f), unfocusedBorderColor = Color.Gray)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    LabelText("Bukti Nota")
                    Box(
                        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF1F8E9).copy(alpha = 0.2f)).border(1.dp, Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(10.dp)).clickable { launcher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) { 
                        if (selectedImageUri != null) AsyncImage(model = selectedImageUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) 
                        else if (!existingImageUrl.isNullOrEmpty()) AsyncImage(model = existingImageUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) 
                        else Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.AddPhotoAlternate, null, modifier = Modifier.size(24.dp)); Spacer(modifier = Modifier.width(8.dp)); Text("Klik untuk unggah nota", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (jumlah == "0" || jumlah.isEmpty()) { Toast.makeText(context, "Jumlah tidak boleh kosong", Toast.LENGTH_SHORT).show(); return@Button }
                    isLoading = true
                    fun saveData(imageUrl: String?) {
                        val cleanJumlah = jumlah.replace(".", "").toLongOrNull() ?: 0L
                        val pengeluaranData = hashMapOf("jumlah" to cleanJumlah, "tanggal" to SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(selectedDate), "kategori" to kategori, "keterangan" to keterangan, "statusPembayaran" to statusPembayaran, "buktiUrl" to (imageUrl ?: existingImageUrl), "pakanId" to existingPakanId, "petugas" to userName, "petugas_id" to userId, "timestamp" to com.google.firebase.Timestamp(selectedDate), "statusVerifikasi" to "pending")
                        val batch = db.batch(); val expenseRef = if (editId != null) db.collection("pengeluaran").document(editId) else db.collection("pengeluaran").document(); batch.set(expenseRef, pengeluaranData)
                        if (initialPakanData != null) { val pakanId = initialPakanData["id"].toString(); val pakanRef = db.collection("data_pakan").document(pakanId); batch.update(pakanRef, hashMapOf<String, Any>("status_pembayaran" to "Menunggu Verifikasi", "bukti_bayar_url" to (imageUrl ?: ""), "waktu_bayar" to com.google.firebase.Timestamp.now(), "petugas_bayar_id" to userId, "petugas_bayar_nama" to userName, "jumlah_cicilan_baru" to cleanJumlah, "pending_expense_id" to expenseRef.id))
                        batch.set(db.collection("aktivitas_terakhir").document(), hashMapOf("judul" to "Bayar Cicilan Pakan", "deskripsi" to "Rp $jumlah (Menunggu Verif)", "tipe" to "keuangan", "petugas_id" to userId, "petugas_nama" to userName, "timestamp" to com.google.firebase.Timestamp.now())) }
                        else batch.set(db.collection("aktivitas_terakhir").document(), hashMapOf("judul" to (if (editId != null) "Edit Pengeluaran" else "Catat Pengeluaran"), "deskripsi" to "Rp $jumlah ($kategori)", "tipe" to "keuangan", "petugas_id" to userId, "petugas_nama" to userName, "timestamp" to com.google.firebase.Timestamp(selectedDate)))
                        batch.commit().addOnSuccessListener { isLoading = false; Toast.makeText(context, if (initialPakanData != null) "Pembayaran dikirim untuk verifikasi" else "Pengeluaran berhasil disimpan", Toast.LENGTH_SHORT).show(); onSaveSuccess() }.addOnFailureListener { isLoading = false; Toast.makeText(context, "Gagal: ${it.message}", Toast.LENGTH_SHORT).show() }
                    }
                    if (selectedImageUri != null) { val comp = BitmapUtils.compressImage(context, selectedImageUri!!); if (comp != null) { val ref = storage.reference.child("pengeluaran/${System.currentTimeMillis()}.jpg"); ref.putBytes(comp).addOnSuccessListener { ref.downloadUrl.addOnSuccessListener { uri -> saveData(uri.toString()) } }.addOnFailureListener { isLoading = false; Toast.makeText(context, "Gagal upload gambar", Toast.LENGTH_SHORT).show() } } else { isLoading = false; Toast.makeText(context, "Gagal mengolah gambar", Toast.LENGTH_SHORT).show() } } else saveData(null)
                },
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20), contentColor = Color.White), enabled = !isLoading
            ) { if (isLoading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp)) else { Icon(Icons.Default.Save, null, modifier = Modifier.size(20.dp)); Spacer(modifier = Modifier.width(8.dp)); Text(if (editId != null) "Perbarui Pengeluaran" else "Simpan Pengeluaran", fontWeight = FontWeight.Bold) } }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun LabelText(text: String) {
    Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.padding(bottom = 4.dp))
}
