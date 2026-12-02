package com.sipat.sipat.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun VerifikasiDataScreen(paddingValues: PaddingValues = PaddingValues(0.dp)) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Belum Diverifikasi", "Riwayat")
    
    val db = FirebaseFirestore.getInstance()
    var allItems by remember { mutableStateOf<List<VerifikasiItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    
    // Pagination states
    var currentPage by remember { mutableIntStateOf(1) }
    val itemsPerPage = 5

    // State for Detail View
    var selectedItemForDetail by remember { mutableStateOf<VerifikasiItem?>(null) }

    DisposableEffect(Unit) {
        val locale = Locale("id", "ID")
        val dateFormat = SimpleDateFormat("dd MMM yyyy", locale)
        val currencyFormatter = NumberFormat.getCurrencyInstance(locale).apply {
            maximumFractionDigits = 0
        }

        // Real-time Listener for pengeluaran collection
        val regExpenses = db.collection("pengeluaran").orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val expItems = snapshot.documents.mapNotNull { doc ->
                        val statusPembayaran = doc.getString("statusPembayaran") ?: "Lunas"
                        if (statusPembayaran != "Lunas") return@mapNotNull null

                        val dateStr = doc.getString("tanggal") ?: dateFormat.format(doc.getTimestamp("timestamp")?.toDate() ?: Date())
                        val kategori = doc.getString("kategori") ?: "Pengeluaran"
                        VerifikasiItem(
                            id = doc.id,
                            collection = "pengeluaran",
                            type = "Pengeluaran ($kategori)",
                            user = doc.getString("petugas") ?: "Petugas",
                            date = dateStr,
                            label = doc.getString("keterangan") ?: dateStr,
                            value = currencyFormatter.format(doc.getLong("jumlah") ?: 0L).replace("Rp", "Rp "),
                            icon = Icons.Default.ShoppingCart,
                            iconBg = Color(0xFFE06666),
                            status = doc.getString("statusVerifikasi") ?: "pending",
                            timestamp = doc.getTimestamp("timestamp")?.toDate() ?: Date()
                        )
                    }
                    allItems = expItems
                }
                isLoading = false
            }
        
        onDispose {
            regExpenses.remove()
        }
    }

    val filteredList = if (selectedTabIndex == 0) {
        allItems.filter { it.status != "terverifikasi" }
    } else {
        allItems.filter { it.status == "terverifikasi" }
    }

    val totalPages = maxOf(1, (filteredList.size + itemsPerPage - 1) / itemsPerPage)
    val displayList = remember(filteredList, currentPage) {
        filteredList.drop((currentPage - 1) * itemsPerPage).take(itemsPerPage)
    }

    LaunchedEffect(selectedTabIndex) {
        currentPage = 1
    }

    // State for deletion
    var itemToDelete by remember { mutableStateOf<VerifikasiItem?>(null) }

    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("Hapus Data Verifikasi") },
            text = { Text("Apakah Anda yakin ingin menghapus data ini? Tindakan ini tidak dapat dibatalkan.") },
            confirmButton = {
                TextButton(onClick = {
                    val item = itemToDelete ?: return@TextButton
                    val batch = db.batch()
                    
                    // 1. Delete the expense
                    batch.delete(db.collection(item.collection).document(item.id))
                    
                    // 2. Reset linked pakan status if applicable
                    if (item.collection == "pengeluaran") {
                        // First find if any pakan is locked by this expense ID
                        db.collection("data_pakan")
                            .whereEqualTo("pending_expense_id", item.id)
                            .get()
                            .addOnSuccessListener { sn ->
                                if (!sn.isEmpty) {
                                    val pDoc = sn.documents[0]
                                    val total = (pDoc.get("harga_total") as? Number)?.toLong() ?: 0L
                                    val paid = (pDoc.get("terbayar") as? Number)?.toLong() ?: 0L
                                    
                                    val updateData = mutableMapOf<String, Any>(
                                        "status_pembayaran" to if (paid > 0) "Cicilan" else "Belum Bayar",
                                        "pending_expense_id" to ""
                                    )
                                    batch.update(pDoc.reference, updateData)
                                }
                                batch.commit()
                            }
                            .addOnFailureListener { batch.commit() }
                    } else {
                        batch.commit()
                    }

                    itemToDelete = null
                }) { Text("Hapus", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) { Text("Batal") }
            }
        )
    }

    if (selectedItemForDetail != null) {
        Dialog(
            onDismissRequest = { selectedItemForDetail = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            DetailVerifikasiPengeluaran(
                itemId = selectedItemForDetail!!.id,
                onBack = { selectedItemForDetail = null },
                onApprove = {
                    approveTransaction(db, selectedItemForDetail!!.id) {
                        selectedItemForDetail = null
                    }
                }
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF9FBF7))
                .padding(paddingValues)
        ) {
            // Tabs
            Surface(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF1F4ED)
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    tabs.forEachIndexed { index, title ->
                        val isSelected = selectedTabIndex == index
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { selectedTabIndex = index },
                                color = if (isSelected) Color.White else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                shadowElevation = if (isSelected) 2.dp else 0.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = title,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color(0xFF1B5E20) else Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Content
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF1B5E20))
                }
            } else if (displayList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (selectedTabIndex == 0) "Semua data pengeluaran sudah diverifikasi" else "Belum ada riwayat verifikasi pengeluaran",
                        color = Color.Gray
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    displayList.forEach { verifItem ->
                        VerifikasiCard(
                            item = verifItem, 
                            showApproveButton = selectedTabIndex == 0,
                            onDetail = { selectedItemForDetail = verifItem },
                            onApprove = {
                                approveTransaction(db, verifItem.id) { }
                            },
                            onDelete = { itemToDelete = verifItem }
                        )
                    }

                    if (totalPages > 1) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = Color.Gray
                            )
                            
                            IconButton(
                                onClick = { if (currentPage < totalPages) currentPage++ },
                                enabled = currentPage < totalPages
                            ) {
                                Icon(Icons.Default.ChevronRight, contentDescription = "Selanjutnya")
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

// Unified Approval Function
private fun approveTransaction(db: FirebaseFirestore, expId: String, onSuccess: () -> Unit) {
    db.collection("pengeluaran").document(expId).get().addOnSuccessListener { expDoc ->
        if (expDoc.exists()) {
            val batch = db.batch()
            val amount = expDoc.getLong("jumlah") ?: 0L
            val pakanId = expDoc.getString("pakanId") ?: ""
            
            val expenseRef = db.collection("pengeluaran").document(expId)
            batch.update(expenseRef, "statusVerifikasi", "terverifikasi")
            
            if (pakanId.isNotEmpty()) {
                db.collection("data_pakan").document(pakanId).get().addOnSuccessListener { pDoc ->
                    if (pDoc.exists()) {
                        val currentTerbayar = (pDoc.get("terbayar") as? Number)?.toLong() ?: 0L
                        val totalHarga = (pDoc.get("harga_total") as? Number)?.toLong() ?: 0L
                        val totalNewTerbayar = currentTerbayar + amount
                        
                        val pakanUpdates = hashMapOf<String, Any>(
                            "terbayar" to totalNewTerbayar,
                            "status_pembayaran" to if (totalNewTerbayar >= totalHarga) "Lunas" else "Cicilan",
                            "jumlah_cicilan_baru" to 0L,
                            "pending_expense_id" to "" // Clear the lock
                        )
                        batch.update(db.collection("data_pakan").document(pakanId), pakanUpdates)
                        
                        val activityRef = db.collection("aktivitas_terakhir").document()
                        batch.set(activityRef, hashMapOf(
                            "judul" to "Verifikasi Cicilan Pakan",
                            "deskripsi" to "Update sisa hutang oleh Admin",
                            "tipe" to "keuangan",
                            "petugas_nama" to "Admin Utama",
                            "timestamp" to com.google.firebase.Timestamp.now()
                        ))
                    }
                    // Always commit even if pDoc doesn't exist to ensure expense is approved
                    batch.commit().addOnSuccessListener { onSuccess() }
                }.addOnFailureListener {
                    // Fallback commit
                    batch.commit().addOnSuccessListener { onSuccess() }
                }
            } else {
                batch.commit().addOnSuccessListener { onSuccess() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailVerifikasiPengeluaran(
    itemId: String,
    onBack: () -> Unit,
    onApprove: () -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    var expenseData by remember { mutableStateOf<Map<String, Any>?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(itemId) {
        db.collection("pengeluaran").document(itemId).get()
            .addOnSuccessListener { doc ->
                expenseData = doc.data
                isLoading = false
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack, 
                            contentDescription = "Kembali",
                            tint = Color.DarkGray
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFFF1F4ED) 
                )
            )
        }
    ) { innerPadding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1B5E20))
            }
        } else if (expenseData != null) {
            val kategori = expenseData!!["kategori"] as? String ?: "-"
            val tanggal = expenseData!!["tanggal"] as? String ?: "-"
            val jumlah = expenseData!!["jumlah"] as? Long ?: 0L
            val petugas = expenseData!!["petugas"] as? String ?: "-"
            val keterangan = expenseData!!["keterangan"] as? String ?: "-"
            val buktiUrl = expenseData!!["buktiUrl"] as? String
            val statusVerifikasi = expenseData!!["statusVerifikasi"] as? String ?: "pending"
            
            val currencyFormatter = NumberFormat.getNumberInstance(Locale("id", "ID"))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF9FBF7))
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = if (statusVerifikasi == "terverifikasi") Color(0xFFE8F5E9) else Color(0xFFFFF7E6),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (statusVerifikasi == "terverifikasi") "Terverifikasi" else "Menunggu Verifikasi",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        color = if (statusVerifikasi == "terverifikasi") Color(0xFF2E7D32) else Color(0xFFB45F06),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE8F5E9)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(32.dp))
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text("Pengeluaran $kategori", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                Text(tanggal, fontSize = 14.sp, color = Color.Gray)
                Text("Dilaporkan oleh: $petugas", fontSize = 14.sp, color = Color.Gray, modifier = Modifier.padding(top = 4.dp))

                Spacer(modifier = Modifier.height(24.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        DetailRow("Item", keterangan)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), thickness = 0.5.dp, color = Color.LightGray)
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Pengeluaran", color = Color.Gray, fontSize = 14.sp)
                            Text("Rp ${currencyFormatter.format(jumlah)}", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    Text("Bukti Foto", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.Black)
                }
                
                Spacer(modifier = Modifier.height(12.dp))

                if (!buktiUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = buktiUrl,
                        contentDescription = "Bukti Foto",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.LightGray),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF1F1F1)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Tidak ada bukti foto", color = Color.Gray)
                    }
                }

                if (statusVerifikasi != "terverifikasi") {
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = onApprove,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38761D))
                    ) {
                        Text("Setujui Pengeluaran", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                
                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.Gray, fontSize = 14.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(value, color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
fun VerifikasiCard(item: VerifikasiItem, showApproveButton: Boolean, onDetail: () -> Unit, onApprove: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onDetail() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(item.iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(item.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = item.type, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black, maxLines = 1)
                    Text(text = "Oleh: ${item.user}", fontSize = 11.sp, color = Color.Gray)
                }
                
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color.LightGray, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFFF1F4ED),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label, 
                            fontSize = 12.sp, 
                            color = Color.Gray,
                            maxLines = 1
                        )
                        Text(
                            text = item.date,
                            fontSize = 10.sp,
                            color = Color.Gray.copy(alpha = 0.7f)
                        )
                    }
                    Text(text = item.value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.Black)
                }
            }

            if (showApproveButton) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDetail,
                        modifier = Modifier.weight(1f).height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(0.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF1B5E20)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1B5E20))
                    ) {
                        Text("Detail", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f).height(36.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38761D))
                    ) {
                        Text("Setujui", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = Color(0xFF38761D), modifier = Modifier.size(12.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Terverifikasi oleh Admin", color = Color(0xFF38761D), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

data class VerifikasiItem(
    val id: String,
    val collection: String,
    val type: String,
    val user: String,
    val date: String,
    val label: String,
    val value: String,
    val icon: ImageVector,
    val iconBg: Color,
    val status: String,
    val timestamp: Date
)
