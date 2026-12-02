package com.sipat.sipat.ui.screens.profile

import android.content.Context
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sipat.sipat.ui.components.BitmapUtils
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    userId: String,
    currentName: String,
    currentRole: String,
    onBack: () -> Unit,
    onSaveSuccess: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf(currentName) }
    var email by remember { mutableStateOf("${currentName.lowercase().replace(" ", ".")}@agro-layer.id") }
    var phone by remember { mutableStateOf("+62 812 3456 7890") }
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    
    var profileImageUrl by remember { mutableStateOf<String?>(null) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    
    var oldPasswordVisible by remember { mutableStateOf(false) }
    var newPasswordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var alertMessage by remember { mutableStateOf("") }
    var alertTitle by remember { mutableStateOf("") }

    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val storage = FirebaseStorage.getInstance()

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedImageUri = uri
    }

    LaunchedEffect(userId) {
        if (userId.isNotEmpty()) {
            db.collection("users").document(userId).get()
                .addOnSuccessListener { doc ->
                    if (doc != null && doc.exists()) {
                        fullName = doc.getString("namaLengkap") ?: ""
                        username = doc.getString("username") ?: currentName
                        email = doc.getString("email") ?: email
                        phone = doc.getString("phone") ?: phone
                        oldPassword = doc.getString("password") ?: ""
                        profileImageUrl = doc.getString("profileImageUrl")
                    }
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Edit Profil",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = Color(0xFF1B5E20),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color(0xFF1B5E20))
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (fullName.isEmpty()) {
                                alertTitle = "Data Tidak Lengkap"
                                alertMessage = "Nama tidak boleh kosong"
                                showErrorDialog = true
                                return@TextButton
                            }
                            if (username.isEmpty()) {
                                alertTitle = "Data Tidak Lengkap"
                                alertMessage = "Username tidak boleh kosong"
                                showErrorDialog = true
                                return@TextButton
                            }
                            
                            isLoading = true
                            
                            val sharedPref = context.getSharedPreferences("SIPAT_PREF", Context.MODE_PRIVATE)

                            fun updateFirestore(imageUrl: String?) {
                                db.collection("users").document(userId).get().addOnSuccessListener { doc ->
                                    val dbPassword = doc.getString("password") ?: ""
                                    
                                    if (newPassword.isNotEmpty()) {
                                        if (oldPassword != dbPassword) {
                                            isLoading = false
                                            alertTitle = "Kesalahan"
                                            alertMessage = "Kata sandi lama salah!"
                                            showErrorDialog = true
                                            return@addOnSuccessListener
                                        }
                                    }

                                    val userUpdate = mutableMapOf<String, Any>(
                                        "namaLengkap" to fullName,
                                        "username" to username,
                                        "email" to email,
                                        "phone" to phone
                                    )
                                    if (newPassword.isNotEmpty()) {
                                        userUpdate["password"] = newPassword
                                    }
                                    if (imageUrl != null) {
                                        userUpdate["profileImageUrl"] = imageUrl
                                    }

                                    db.collection("users").document(userId)
                                        .update(userUpdate)
                                        .addOnSuccessListener {
                                            sharedPref.edit().putString("username", username).apply()
                                            isLoading = false
                                            alertTitle = "Berhasil"
                                            alertMessage = "Profil berhasil diperbarui!"
                                            showSuccessDialog = true
                                        }
                                        .addOnFailureListener { e ->
                                            isLoading = false
                                            alertTitle = "Gagal"
                                            alertMessage = "Gagal update: ${e.message}"
                                            showErrorDialog = true
                                        }
                                }
                            }

                            if (selectedImageUri != null) {
                                val compressedData = BitmapUtils.compressImage(context, selectedImageUri!!)
                                if (compressedData != null) {
                                    val storageRef = storage.reference.child("profile_images/${userId}_${System.currentTimeMillis()}.jpg")
                                    storageRef.putBytes(compressedData)
                                        .addOnSuccessListener {
                                            storageRef.downloadUrl.addOnSuccessListener { uri ->
                                                val newUrl = uri.toString()
                                                if (!profileImageUrl.isNullOrEmpty()) {
                                                    try {
                                                        storage.getReferenceFromUrl(profileImageUrl!!).delete()
                                                    } catch (e: Exception) {
                                                    }
                                                }
                                                updateFirestore(newUrl)
                                            }
                                        }
                                        .addOnFailureListener { e ->
                                            isLoading = false
                                            alertTitle = "Gagal"
                                            alertMessage = "Gagal upload foto: ${e.message}"
                                            showErrorDialog = true
                                        }
                                } else {
                                    isLoading = false
                                    alertTitle = "Gagal"
                                    alertMessage = "Gagal mengolah foto"
                                    showErrorDialog = true
                                }
                            } else {
                                updateFirestore(null)
                            }
                        },
                        enabled = !isLoading
                    ) {
                        Text("Simpan", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold)
                    }
                },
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
                    TextButton(onClick = { 
                        showSuccessDialog = false
                        onSaveSuccess(username)
                    }) {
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
                title = { Text(alertTitle, fontWeight = FontWeight.Bold, color = Color.Red) },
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
                .padding(paddingValues)
                .imePadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier.clickable { launcher.launch("image/*") }
            ) {
                Surface(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .border(2.dp, Color.White, CircleShape),
                    color = Color.LightGray
                ) {
                    if (selectedImageUri != null) {
                        AsyncImage(
                            model = selectedImageUri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else if (!profileImageUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = profileImageUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.padding(20.dp),
                            tint = Color.Gray
                        )
                    }
                }
                Surface(
                    modifier = Modifier.size(32.dp),
                    shape = CircleShape,
                    color = Color(0xFF1B5E20),
                    border = androidx.compose.foundation.BorderStroke(2.dp, Color.White)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Badge, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(currentRole, color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(modifier = Modifier.height(32.dp))

            EditField(label = "Nama lengkap", value = fullName, onValueChange = { fullName = it })
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Jabatan", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = currentRole,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Gray) },
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = Color(0xFFE8E8E8).copy(alpha = 0.5f),
                        unfocusedBorderColor = Color.LightGray
                    )
                )
                Text(
                    "Jabatan hanya dapat diubah oleh administrator sistem.",
                    fontSize = 11.sp,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 4.dp),
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            EditField(
                label = "Email", 
                value = email, 
                onValueChange = { email = it },
                leadingIcon = Icons.Default.Email
            )

            Spacer(modifier = Modifier.height(16.dp))
            EditField(
                label = "Nomor telepon", 
                value = phone, 
                onValueChange = { phone = it },
                leadingIcon = Icons.Default.Phone
            )

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(thickness = 1.dp, color = Color.Gray.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(24.dp))

            EditField(
                label = "Username", 
                value = username, 
                onValueChange = { username = it },
                leadingIcon = Icons.Default.AlternateEmail
            )

            Spacer(modifier = Modifier.height(16.dp))

            PasswordField(
                label = "Kata sandi lama",
                value = oldPassword,
                onValueChange = { oldPassword = it },
                visible = oldPasswordVisible,
                onToggleVisibility = { oldPasswordVisible = !oldPasswordVisible }
            )

            Spacer(modifier = Modifier.height(16.dp))

            PasswordField(
                label = "Kata sandi baru",
                value = newPassword,
                onValueChange = { newPassword = it },
                visible = newPasswordVisible,
                onToggleVisibility = { newPasswordVisible = !newPasswordVisible }
            )

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

@Composable
fun EditField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, tint = Color.Black) } },
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.Gray,
                focusedBorderColor = Color(0xFF1B5E20)
            )
        )
    }
}

@Composable
fun PasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    onToggleVisibility: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            placeholder = { Text("••••••••", color = Color.DarkGray, fontWeight = FontWeight.Bold) },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Black) },
            trailingIcon = {
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = null,
                        tint = Color.Black
                    )
                }
            },
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.Gray,
                focusedBorderColor = Color(0xFF1B5E20)
            )
        )
    }
}
