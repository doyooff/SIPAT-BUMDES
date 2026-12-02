package com.sipat.sipat

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.sipat.sipat.ui.theme.SIPATTheme
import com.sipat.sipat.ui.screens.auth.LoginScreen
import com.sipat.sipat.ui.screens.dashboard.AdminDashboard
import com.sipat.sipat.ui.screens.dashboard.PetugasDashboard
import com.sipat.sipat.ui.screens.dashboard.StafAdminDashboard
import com.sipat.sipat.ui.screens.telur.InputProduksiTelur
import com.sipat.sipat.ui.screens.telur.RiwayatProduksiTelur
import com.sipat.sipat.ui.screens.telur.CatatPenjualanTelur
import com.sipat.sipat.ui.screens.pakan.InputStokPakan
import com.sipat.sipat.ui.screens.pakan.RiwayatStokPakan
import com.sipat.sipat.ui.screens.populasi.InputPopulasiAyam
import com.sipat.sipat.ui.screens.populasi.RiwayatPopulasiAyam
import com.sipat.sipat.ui.screens.profile.EditProfileScreen
import com.sipat.sipat.ui.screens.admin.TambahPenggunaScreen
import com.sipat.sipat.ui.screens.admin.EditPenggunaScreen
import com.sipat.sipat.ui.screens.admin.LaporanPerformaScreen
import com.sipat.sipat.ui.screens.keuangan.CatatPengeluaran
import com.sipat.sipat.ui.components.DashboardWrapper
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        
        enableEdgeToEdge()
        
        val imageLoader = ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(this.cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.02)
                    .build()
            }
            .build()
        Coil.setImageLoader(imageLoader)

        setContent {
            val context = LocalContext.current
            val sharedPref = remember { context.getSharedPreferences("SIPAT_PREF", Context.MODE_PRIVATE) }
            
            // Logika Logout Otomatis: Cek jika tidak aktif selama 24 jam
            remember {
                val lastActive = sharedPref.getLong("lastActive", 0L)
                val currentTime = System.currentTimeMillis()
                val oneDayInMillis = 24 * 60 * 60 * 1000L
                val expired = lastActive > 0 && (currentTime - lastActive > oneDayInMillis)
                
                if (expired && sharedPref.getString("userId", null) != null) {
                    sharedPref.edit().clear().apply()
                    true
                } else {
                    // Perbarui waktu aktif setiap kali aplikasi dimulai
                    sharedPref.edit().putLong("lastActive", currentTime).apply()
                    false
                }
            }

            SIPATTheme {
                val db = FirebaseFirestore.getInstance()
                
                var isLoggedIn by remember { mutableStateOf(sharedPref.getString("userId", null) != null) }
                var userName by remember { mutableStateOf(sharedPref.getString("username", "") ?: "") }
                var userRole by remember { mutableStateOf(sharedPref.getString("role", "") ?: "") }
                var userId by remember { mutableStateOf(sharedPref.getString("userId", "") ?: "") }
                var isDemoMode by remember { mutableStateOf(sharedPref.getBoolean("isDemo", false)) }
                var profileImageUrl by remember { mutableStateOf<String?>(null) }
                
                var currentSubScreen by remember { mutableStateOf("dashboard") }
                var selectedTab by remember { mutableStateOf("dashboard") }
                
                var editingUserId by remember { mutableStateOf<String?>(null) }
                var editingSaleId by remember { mutableStateOf<String?>(null) }
                var editingExpenseId by remember { mutableStateOf<String?>(null) }
                var editingProduksiId by remember { mutableStateOf<String?>(null) }
                var editingPakanId by remember { mutableStateOf<String?>(null) }
                var editingPopulasiId by remember { mutableStateOf<String?>(null) }
                
                // State khusus untuk pembayaran pakan
                var payFeedData by remember { mutableStateOf<Map<String, Any>?>(null) }
                
                if (!isLoggedIn) {
                    LoginScreen(onLoginSuccess = { name, role, id, isDemo ->
                        sharedPref.edit().apply {
                            putString("username", name)
                            putString("role", role)
                            putString("userId", id)
                            putBoolean("isDemo", isDemo)
                            putLong("lastActive", System.currentTimeMillis())
                            apply()
                        }
                        
                        userName = name
                        userRole = role
                        userId = id
                        isDemoMode = isDemo
                        isLoggedIn = true
                    })
                } else {
                    // Pelacakan Status Online
                    DisposableEffect(userId) {
                        if (userId.isNotEmpty()) {
                            db.collection("users").document(userId).update("isOnline", true)
                        }
                        onDispose {
                            if (userId.isNotEmpty()) {
                                db.collection("users").document(userId).update("isOnline", false)
                            }
                        }
                    }

                    val onLogoutAction = {
                        if (isDemoMode) {
                            cleanupDemoData(db, userId)
                        }
                        sharedPref.edit().clear().apply()
                        isLoggedIn = false
                        userName = ""
                        userRole = ""
                        userId = ""
                        isDemoMode = false
                        currentSubScreen = "dashboard"
                        selectedTab = "dashboard"
                    }

                    when (userRole) {
                        "Admin" -> {
                            when (currentSubScreen) {
                                "edit_profil" -> EditProfileScreen(
                                    userId = userId,
                                    currentName = userName,
                                    currentRole = userRole,
                                    onBack = { currentSubScreen = "dashboard" },
                                    onSaveSuccess = { newName ->
                                        userName = newName
                                        currentSubScreen = "dashboard"
                                    }
                                )
                                "tambah_pengguna" -> TambahPenggunaScreen(
                                    onBack = { currentSubScreen = "dashboard" },
                                    onSuccess = { currentSubScreen = "dashboard" }
                                )
                                "edit_pengguna" -> EditPenggunaScreen(
                                    userId = editingUserId ?: "",
                                    onBack = { currentSubScreen = "dashboard" },
                                    onSuccess = { currentSubScreen = "dashboard" }
                                )
                                "laporan_performa" -> LaporanPerformaScreen(
                                    onBack = { currentSubScreen = "dashboard" }
                                )
                                else -> AdminDashboard(
                                    userId = userId,
                                    name = userName, 
                                    profileImageUrl = profileImageUrl,
                                    onLogout = onLogoutAction,
                                    onNavigateToEditProfile = { currentSubScreen = "edit_profil" },
                                    onNavigateToTambahPengguna = { currentSubScreen = "tambah_pengguna" },
                                    onNavigateToEditPengguna = { 
                                        editingUserId = it
                                        currentSubScreen = "edit_pengguna" 
                                    },
                                    onNavigateToLaporanPerforma = { currentSubScreen = "laporan_performa" },
                                    selectedTab = selectedTab,
                                    onTabSelected = { selectedTab = it }
                                )
                            }
                        }
                        "Staf Administrasi" -> {
                            when (currentSubScreen) {
                                "edit_profil" -> EditProfileScreen(
                                    userId = userId,
                                    currentName = userName,
                                    currentRole = userRole,
                                    onBack = { currentSubScreen = "dashboard" },
                                    onSaveSuccess = { newName ->
                                        userName = newName
                                        currentSubScreen = "dashboard"
                                    }
                                )
                                "catat_penjualan" -> CatatPenjualanTelur(
                                    userId = userId,
                                    userName = userName,
                                    profileImageUrl = profileImageUrl,
                                    editId = editingSaleId,
                                    onBack = { 
                                        currentSubScreen = "dashboard"
                                        editingSaleId = null
                                    },
                                    onSaveSuccess = { 
                                        currentSubScreen = "dashboard"
                                        editingSaleId = null
                                    }
                                )
                                "catat_pengeluaran" -> CatatPengeluaran(
                                    userId = userId,
                                    userName = userName,
                                    editId = editingExpenseId,
                                    initialPakanData = payFeedData,
                                    onBack = { 
                                        currentSubScreen = "dashboard" 
                                        editingExpenseId = null
                                        payFeedData = null
                                    },
                                    onSaveSuccess = { 
                                        currentSubScreen = "dashboard" 
                                        editingExpenseId = null
                                        payFeedData = null
                                    }
                                )
                                "input_pakan_staf" -> InputStokPakan(
                                    userId = userId,
                                    userName = userName,
                                    editId = editingPakanId,
                                    onBack = { 
                                        currentSubScreen = "dashboard"
                                        editingPakanId = null
                                    },
                                    onSaveSuccess = {
                                        currentSubScreen = "dashboard"
                                        editingPakanId = null
                                    }
                                )
                                else -> StafAdminDashboard(
                                    userId = userId,
                                    name = userName, 
                                    profileImageUrl = profileImageUrl,
                                    onLogout = onLogoutAction,
                                    onNavigateToProfile = { currentSubScreen = "edit_profil" },
                                    onNavigateToCatatPenjualan = { 
                                        editingSaleId = it
                                        currentSubScreen = "catat_penjualan" 
                                    },
                                    onNavigateToCatatPengeluaran = { 
                                        editingExpenseId = it
                                        currentSubScreen = "catat_pengeluaran" 
                                    },
                                    onNavigateToEditPakan = { id ->
                                        // Cari data pakan untuk dikirim ke pengeluaran
                                        db.collection("data_pakan").document(id).get().addOnSuccessListener { 
                                            if (it.exists()) {
                                                val data = it.data?.toMutableMap() ?: mutableMapOf()
                                                data["id"] = it.id
                                                payFeedData = data
                                                currentSubScreen = "catat_pengeluaran"
                                            }
                                        }
                                    },
                                    selectedTab = selectedTab,
                                    onTabSelected = { selectedTab = it }
                                )
                            }
                        }
                        "Petugas Kandang" -> {
                            when (currentSubScreen) {
                                "edit_profil" -> EditProfileScreen(
                                    userId = userId,
                                    currentName = userName,
                                    currentRole = userRole,
                                    onBack = { currentSubScreen = "dashboard" },
                                    onSaveSuccess = { newName ->
                                        userName = newName
                                        currentSubScreen = "dashboard"
                                    }
                                )
                                "input_produksi" -> InputProduksiTelur(
                                    userId = userId,
                                    userName = userName,
                                    profileImageUrl = profileImageUrl,
                                    editId = editingProduksiId,
                                    onBack = { 
                                        if (editingProduksiId != null) {
                                            currentSubScreen = "riwayat_produksi"
                                        } else {
                                            currentSubScreen = "dashboard"
                                        }
                                        editingProduksiId = null
                                    },
                                    onSaveSuccess = {
                                        if (editingProduksiId != null) {
                                            currentSubScreen = "riwayat_produksi"
                                        } else {
                                            currentSubScreen = "dashboard"
                                        }
                                        editingProduksiId = null
                                    }
                                )
                                "riwayat_produksi" -> RiwayatProduksiTelur(
                                    isAdmin = userRole == "Admin",
                                    onBack = { currentSubScreen = "dashboard" },
                                    onEditEntry = { entry ->
                                        editingProduksiId = entry.id
                                        currentSubScreen = "input_produksi"
                                    },
                                    onDeleteEntry = { entry ->
                                        val batch = db.batch()
                                        batch.delete(db.collection("produksi_telur").document(entry.id))
                                        val stockRef = db.collection("stok_global").document("telur")
                                        val stockUpdates = hashMapOf<String, Any>(
                                            "total" to FieldValue.increment(-entry.total_telur),
                                            "normal" to FieldValue.increment(-entry.telur_normal),
                                            "broken" to FieldValue.increment(-entry.telur_rusak)
                                        )
                                        batch.set(stockRef, stockUpdates, SetOptions.merge())
                                        
                                        // Log aktivitas penghapusan
                                        val activityRef = db.collection("aktivitas_terakhir").document()
                                        batch.set(activityRef, hashMapOf(
                                            "judul" to "Hapus Produksi Telur",
                                            "deskripsi" to "${entry.total_telur} kg dihapus",
                                            "tipe" to "telur",
                                            "petugas_id" to userId,
                                            "petugas_nama" to userName,
                                            "timestamp" to com.google.firebase.Timestamp.now()
                                        ))
                                        
                                        batch.commit()
                                    }
                                )
                                "input_pakan" -> InputStokPakan(
                                    userId = userId,
                                    userName = userName,
                                    editId = editingPakanId,
                                    onBack = { 
                                        currentSubScreen = if (editingPakanId != null) "riwayat_pakan" else "dashboard"
                                        editingPakanId = null
                                    },
                                    onSaveSuccess = {
                                        currentSubScreen = if (editingPakanId != null) "riwayat_pakan" else "dashboard"
                                        editingPakanId = null
                                    }
                                )
                                "riwayat_pakan" -> RiwayatStokPakan(
                                    isAdmin = userRole == "Admin",
                                    onBack = { currentSubScreen = "dashboard" },
                                    onEditEntry = { entry ->
                                        editingPakanId = entry.id
                                        currentSubScreen = "input_pakan"
                                    },
                                    onDeleteEntry = { entry ->
                                        val batch = db.batch()
                                        batch.delete(db.collection("data_pakan").document(entry.id))
                                        val reversal = if (entry.tipe == "Pakai") entry.jumlah else -entry.jumlah
                                        val stockRef = db.collection("stok_global").document("pakan")
                                        batch.set(stockRef, hashMapOf("total" to FieldValue.increment(reversal)), SetOptions.merge())
                                        
                                        // Log aktivitas penghapusan
                                        val activityRef = db.collection("aktivitas_terakhir").document()
                                        batch.set(activityRef, hashMapOf(
                                            "judul" to "Hapus Data Pakan",
                                            "deskripsi" to "${entry.jumlah} kg (${entry.tipe}) dihapus",
                                            "tipe" to "pakan",
                                            "petugas_id" to userId,
                                            "petugas_nama" to userName,
                                            "timestamp" to com.google.firebase.Timestamp.now()
                                        ))
                                        
                                        batch.commit()
                                    }
                                )
                                "input_populasi" -> InputPopulasiAyam(
                                    userId = userId,
                                    userName = userName,
                                    editId = editingPopulasiId,
                                    onBack = { 
                                        currentSubScreen = if (editingPopulasiId != null) "riwayat_populasi" else "dashboard"
                                        editingPopulasiId = null
                                    },
                                    onSaveSuccess = {
                                        currentSubScreen = if (editingPopulasiId != null) "riwayat_populasi" else "dashboard"
                                        editingPopulasiId = null
                                    }
                                )
                                "riwayat_populasi" -> RiwayatPopulasiAyam(
                                    isAdmin = userRole == "Admin",
                                    onBack = { currentSubScreen = "dashboard" },
                                    onEditEntry = { entry ->
                                        editingPopulasiId = entry.id
                                        currentSubScreen = "input_populasi"
                                    },
                                    onDeleteEntry = { entry ->
                                        val batch = db.batch()
                                        batch.delete(db.collection("data_populasi").document(entry.id))
                                        val reversal = if (entry.tipe == "Kematian") entry.jumlah else -entry.jumlah
                                        val stockRef = db.collection("stok_global").document("populasi")
                                        batch.set(stockRef, hashMapOf("total" to FieldValue.increment(reversal), "last_updated" to com.google.firebase.Timestamp.now()), SetOptions.merge())
                                        
                                        // Log aktivitas penghapusan
                                        val activityRef = db.collection("aktivitas_terakhir").document()
                                        batch.set(activityRef, hashMapOf(
                                            "judul" to "Hapus Data Populasi",
                                            "deskripsi" to "${entry.jumlah} ekor (${entry.tipe}) dihapus",
                                            "tipe" to "populasi",
                                            "petugas_id" to userId,
                                            "petugas_nama" to userName,
                                            "timestamp" to com.google.firebase.Timestamp.now()
                                        ))

                                        batch.commit()
                                    }
                                )
                                else -> {
                                    PetugasDashboard(
                                        userId = userId,
                                        name = userName, 
                                        onLogout = onLogoutAction,
                                        onNavigateToInput = { currentSubScreen = "input_produksi" },
                                        onNavigateToRiwayat = { currentSubScreen = "riwayat_produksi" },
                                        onNavigateToPakan = { currentSubScreen = "input_pakan" },
                                        onNavigateToRiwayatPakan = { currentSubScreen = "riwayat_pakan" },
                                        onNavigateToPopulasi = { currentSubScreen = "input_populasi" },
                                        onNavigateToRiwayatPopulasi = { currentSubScreen = "riwayat_populasi" },
                                        onNavigateToEditProfile = { currentSubScreen = "edit_profil" },
                                        selectedTab = selectedTab,
                                        onTabSelected = { selectedTab = it }
                                    )
                                }
                            }
                        }
                        else -> {
                            DefaultDashboard(
                                name = userName, 
                                role = userRole, 
                                profileImageUrl = profileImageUrl,
                                onLogout = onLogoutAction
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Simpan waktu terakhir aplikasi aktif
        getSharedPreferences("SIPAT_PREF", Context.MODE_PRIVATE)
            .edit()
            .putLong("lastActive", System.currentTimeMillis())
            .apply()
    }

    private fun cleanupDemoData(db: FirebaseFirestore, userId: String) {
        val collections = listOf(
            "produksi_telur", "data_pakan", "data_populasi", "penjualan", "pengeluaran", "aktivitas_terakhir"
        )

        collections.forEach { col ->
            db.collection(col).whereEqualTo("petugas_id", userId).get().addOnSuccessListener { snapshot ->
                if (snapshot.isEmpty) return@addOnSuccessListener
                
                val batch = db.batch()
                snapshot.documents.forEach { doc ->
                    // Penanganan khusus untuk pengembalian stok sebelum penghapusan
                    when (col) {
                        "produksi_telur" -> {
                            val n = (doc.get("telur_normal") as? Number)?.toDouble() ?: 0.0
                            val r = (doc.get("telur_rusak") as? Number)?.toDouble() ?: 0.0
                            val t = (doc.get("total_telur") as? Number)?.toDouble() ?: 0.0
                            batch.update(db.collection("stok_global").document("telur"), mapOf(
                                "total" to FieldValue.increment(-t),
                                "normal" to FieldValue.increment(-n),
                                "broken" to FieldValue.increment(-r)
                            ))
                        }
                        "data_pakan" -> {
                            val qty = (doc.get("jumlah") as? Number)?.toLong() ?: 0L
                            val tipe = doc.getString("tipe") ?: ""
                            val adj = if (tipe == "Pakai") qty else -qty
                            batch.update(db.collection("stok_global").document("pakan"), "total", FieldValue.increment(adj))
                        }
                        "data_populasi" -> {
                            val qty = (doc.get("jumlah") as? Number)?.toLong() ?: 0L
                            val tipe = doc.getString("tipe") ?: ""
                            val adj = if (tipe == "Kematian") qty else -qty
                            batch.update(db.collection("stok_global").document("populasi"), "total", FieldValue.increment(adj))
                        }
                        "penjualan" -> {
                            val qty = (doc.get("jumlahTelur") as? Number)?.toDouble() ?: 0.0
                            val type = doc.getString("tipeTelur") ?: "Normal"
                            val field = if (type == "Normal") "normal" else "broken"
                            batch.update(db.collection("stok_global").document("telur"), mapOf(
                                "total" to FieldValue.increment(qty),
                                field to FieldValue.increment(qty)
                            ))
                        }
                    }
                    batch.delete(doc.reference)
                }
                batch.commit()
            }
        }
    }
}

@Composable
fun DefaultDashboard(name: String, role: String, profileImageUrl: String? = null, onLogout: () -> Unit) {
    DashboardWrapper(
        title = "Dashboard", 
        profileImageUrl = profileImageUrl,
        onLogout = onLogout
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Selamat Datang, $name", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Role: $role", fontSize = 16.sp, color = Color.Gray)
        }
    }
}
