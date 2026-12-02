package com.sipat.sipat.ui.screens.admin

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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sipat.sipat.ui.components.InputLabelField
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPenggunaScreen(
    userId: String,
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()

    var namaLengkap by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var nomorTelepon by remember { mutableStateOf("") }
    var jabatan by remember { mutableStateOf("Pilih Jabatan") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Aktif") }
    var isDemo by remember { mutableStateOf(false) }
    
    var passwordVisible by remember { mutableStateOf(false) }
    var jabatanExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    val roles = listOf("Petugas Kandang", "Staf Administrasi", "Admin")
    val statusOptions = listOf("Aktif", "Nonaktif")

    BackHandler(onBack = onBack)

    LaunchedEffect(userId) {
        if (userId.isNotEmpty()) {
            db.collection("users").document(userId).get()
                .addOnSuccessListener { doc ->
                    if (doc != null && doc.exists()) {
                        namaLengkap = doc.getString("namaLengkap") ?: ""
                        email = doc.getString("email") ?: ""
                        nomorTelepon = doc.getString("nomorTelepon") ?: ""
                        jabatan = doc.getString("role") ?: "Pilih Jabatan"
                        username = doc.getString("username") ?: ""
                        password = doc.getString("password") ?: ""
                        val statusRaw = doc.get("status")
                        status = if (statusRaw is String) statusRaw else "Aktif"
                        isDemo = doc.getBoolean("isDemo") ?: false
                    }
                    isLoading = false
                }
                .addOnFailureListener {
                    isLoading = false
                    Toast.makeText(context, "Gagal memuat data", Toast.LENGTH_SHORT).show()
                    onBack()
                }
        } else {
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Pengguna", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF1B5E20))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8F9FA))
            )
        }
    ) { paddingValues ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1B5E20))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF8F9FA))
                    .padding(paddingValues)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Profil Dasar Section
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Profil Dasar", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), fontSize = 16.sp)
                    
                    InputLabelField(
                        label = "Nama Lengkap",
                        value = namaLengkap,
                        onValueChange = { namaLengkap = it },
                        placeholder = "Masukkan nama lengkap",
                        icon = Icons.Default.Person
                    )

                    InputLabelField(
                        label = "Email",
                        value = email,
                        onValueChange = { email = it },
                        placeholder = "contoh@bumdes.com",
                        icon = Icons.Default.Email,
                        keyboardType = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Email)
                    )

                    InputLabelField(
                        label = "Nomor Telepon",
                        value = nomorTelepon,
                        onValueChange = { nomorTelepon = it },
                        placeholder = "08xx xxxx xxxx",
                        icon = Icons.Default.Phone,
                        keyboardType = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )

                    // Jabatan Dropdown
                    Column {
                        Text("Jabatan", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.padding(bottom = 8.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = jabatan,
                                onValueChange = {},
                                readOnly = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = { Icon(Icons.Default.Work, contentDescription = null, tint = Color.Black) },
                                trailingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.Black) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = Color.Gray,
                                    focusedTextColor = Color.Black,
                                    unfocusedTextColor = Color.Black
                                )
                            )
                            Box(modifier = Modifier.matchParentSize().clickable { jabatanExpanded = true })
                            DropdownMenu(
                                expanded = jabatanExpanded,
                                onDismissRequest = { jabatanExpanded = false }
                            ) {
                                roles.forEach { role ->
                                    DropdownMenuItem(
                                        text = { Text(role) },
                                        onClick = {
                                            jabatan = role
                                            jabatanExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Status Dropdown
                    Column {
                        Text("Status Akun", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.padding(bottom = 8.dp))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = status,
                                onValueChange = {},
                                readOnly = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = Color.Black) },
                                trailingIcon = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.Black) },
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = Color.Gray,
                                    focusedTextColor = Color.Black,
                                    unfocusedTextColor = Color.Black
                                )
                            )
                            Box(modifier = Modifier.matchParentSize().clickable { statusExpanded = true })
                            DropdownMenu(
                                expanded = statusExpanded,
                                onDismissRequest = { statusExpanded = false }
                            ) {
                                statusOptions.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt) },
                                        onClick = {
                                            status = opt
                                            statusExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Kredensial & Keamanan Section
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Kredensial & Keamanan", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32), fontSize = 16.sp)

                    InputLabelField(
                        label = "Username",
                        value = username,
                        onValueChange = { username = it },
                        placeholder = "Masukkan username",
                        icon = Icons.Default.AlternateEmail
                    )

                    Column {
                        Text("Kata Sandi", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.padding(bottom = 8.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("••••••••", color = Color.DarkGray, fontWeight = FontWeight.Bold) },
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Black) },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = Color.Black
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Gray)
                        )
                    }

                    // Demo Account Option
                    Surface(
                        color = if (isDemo) Color(0xFFFFF3E0) else Color(0xFFF1F1F1),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    if (isDemo) Icons.Default.Science else Icons.Default.PersonSearch,
                                    contentDescription = null,
                                    tint = if (isDemo) Color(0xFFE65100) else Color.Gray
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Akun Demo", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                    Text("Data terhapus otomatis saat logout", fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                            Switch(
                                checked = isDemo,
                                onCheckedChange = { isDemo = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFFE65100))
                            )
                        }
                    }
                }

                // Save Button
                Button(
                    onClick = {
                        if (namaLengkap.isEmpty() || username.isEmpty() || password.isEmpty() || jabatan == "Pilih Jabatan") {
                            Toast.makeText(context, "Mohon lengkapi data wajib", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        isSaving = true
                        val updateData = mapOf(
                            "namaLengkap" to namaLengkap,
                            "email" to email,
                            "nomorTelepon" to nomorTelepon,
                            "role" to jabatan,
                            "username" to username,
                            "password" to password,
                            "status" to status,
                            "isDemo" to isDemo,
                            "updatedAt" to com.google.firebase.Timestamp.now()
                        )

                        db.collection("users").document(userId)
                            .update(updateData)
                            .addOnSuccessListener {
                                isSaving = false
                                Toast.makeText(context, "Pengguna berhasil diperbarui", Toast.LENGTH_SHORT).show()
                                onSuccess()
                            }
                            .addOnFailureListener { e ->
                                isSaving = false
                                Toast.makeText(context, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                    enabled = !isSaving
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    } else {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Perubahan", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
                
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
