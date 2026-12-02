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
fun TambahPenggunaScreen(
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
    var isDemoAccount by remember { mutableStateOf(false) }
    
    var passwordVisible by remember { mutableStateOf(false) }
    var jabatanExpanded by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }

    val roles = listOf("Petugas Kandang", "Staf Administrasi", "Admin")

    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tambah Pengguna", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF1B5E20))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF8F9FA))
            )
        }
    ) { paddingValues ->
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
            // Header Image Placeholder
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFE8F5E9)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(30.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Lengkapi data untuk mendaftarkan akun\nbaru dalam SIPAT BUMDes",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontSize = 12.sp,
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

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
                                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Gray)
                            )
                        Box(modifier = Modifier.matchParentSize().clickable { jabatanExpanded = true })
                        DropdownMenu(
                            expanded = jabatanExpanded,
                            onDismissRequest = { jabatanExpanded = false },
                            modifier = Modifier.fillMaxWidth(0.9f)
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
                        placeholder = { Text("Min. 8 Karakter", color = Color.DarkGray, fontWeight = FontWeight.Bold) },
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
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.LightGray)
                    )
                }

                // Demo Account Option
                Surface(
                    color = if (isDemoAccount) Color(0xFFFFF3E0) else Color(0xFFF1F1F1),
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
                                if (isDemoAccount) Icons.Default.Science else Icons.Default.PersonSearch,
                                contentDescription = null,
                                tint = if (isDemoAccount) Color(0xFFE65100) else Color.Gray
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Akun Demo", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                Text("Data terhapus otomatis saat logout", fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                        Switch(
                            checked = isDemoAccount,
                            onCheckedChange = { isDemoAccount = it },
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

                    isLoading = true
                    val userData = hashMapOf(
                        "namaLengkap" to namaLengkap,
                        "email" to email,
                        "nomorTelepon" to nomorTelepon,
                        "role" to jabatan,
                        "username" to username,
                        "password" to password,
                        "status" to "Aktif",
                        "isDemo" to isDemoAccount,
                        "createdAt" to com.google.firebase.Timestamp.now()
                    )

                    db.collection("users")
                        .add(userData)
                        .addOnSuccessListener {
                            isLoading = false
                            Toast.makeText(context, "Pengguna berhasil ditambahkan", Toast.LENGTH_SHORT).show()
                            onSuccess()
                        }
                        .addOnFailureListener { e ->
                            isLoading = false
                            Toast.makeText(context, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simpan Pengguna Baru", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
            
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
