package com.sipat.sipat.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun ManajemenPenggunaScreen(
    paddingValues: PaddingValues = PaddingValues(0.dp),
    onNavigateToTambahPengguna: () -> Unit,
    onNavigateToEditPengguna: (String) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    var userList by remember { mutableStateOf<List<UserModel>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val regUsers = db.collection("users")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    isLoading = false
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val users = snapshot.documents.mapNotNull { doc ->
                        try {
                            UserModel(
                                id = doc.id,
                                nama = doc.getString("namaLengkap") ?: doc.getString("username") ?: "User",
                                jabatan = doc.getString("role") ?: "Staff",
                                status = doc.getString("status") ?: "Aktif",
                                imageUrl = doc.getString("profileImageUrl"),
                                isOnline = doc.getBoolean("isOnline") ?: false,
                                isDemo = doc.getBoolean("isDemo") ?: false
                            )
                        } catch (ex: Exception) {
                            null
                        }
                    }
                    userList = users
                    isLoading = false
                }
            }
        
        onDispose {
            regUsers.remove()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9FBF7))
            .padding(paddingValues)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // Summary Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Total Pengguna Card
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(90.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("TOTAL PENGGUNA", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Text(userList.size.toString(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
                }
            }

            // Sesi Aktif Card
            val onlineUsers = userList.filter { it.isOnline && it.jabatan != "Admin" }
            val onlineStaffCount = onlineUsers.size
            
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(90.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("SESI AKTIF", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20).copy(alpha = 0.7f))
                    
                    if (onlineStaffCount > 0) {
                        val firstUser = onlineUsers.first()
                        val mainText = if (onlineStaffCount == 1) firstUser.nama else "$onlineStaffCount Pengguna"
                        val subText = if (onlineStaffCount == 1) firstUser.jabatan else "Staf & Petugas"
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = mainText, 
                                fontSize = 14.sp, 
                                fontWeight = FontWeight.Bold, 
                                color = Color.Black,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Surface(color = Color(0xFF2E7D32), shape = CircleShape) {
                                Box(modifier = Modifier.size(6.dp)) 
                            }
                        }
                        Text(
                            text = subText, 
                            fontSize = 10.sp, 
                            color = Color(0xFF2E7D32), 
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("0", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(color = Color.Gray, shape = CircleShape) {
                                Box(modifier = Modifier.size(6.dp)) 
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Semua Offline", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Header and Add Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Daftar\nPengguna", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            
            Button(
                onClick = onNavigateToTambahPengguna,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38761D)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tambah Pengguna\nBaru", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // User List
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1B5E20))
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                items(
                    items = userList,
                    key = { it.id }
                ) { user ->
                    UserCard(
                        user = user,
                        onEdit = { onNavigateToEditPengguna(user.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun UserCard(user: UserModel, onEdit: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val db = FirebaseFirestore.getInstance()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Profile Image
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(Color.LightGray)
            ) {
                if (!user.imageUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = user.imageUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.align(Alignment.Center))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Info
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(user.nama, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.Black)
                    if (user.isDemo) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = Color(0xFFFFF3E0),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "DEMO", 
                                fontSize = 8.sp, 
                                fontWeight = FontWeight.ExtraBold, 
                                color = Color(0xFFE65100),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (user.isOnline) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(color = Color(0xFF2E7D32), shape = CircleShape) {
                            Box(modifier = Modifier.size(6.dp))
                        }
                    }
                }
                Text(user.jabatan, fontSize = 11.sp, color = Color.Gray)
            }

            // Status Badge
            Surface(
                color = if (user.status == "Aktif") Color(0xFFC8E6C9) else Color(0xFFE0E0E0),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = user.status,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (user.status == "Aktif") Color(0xFF2E7D32) else Color.Gray
                )
            }

            // Options Menu
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = Color.Gray)
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = { 
                            expanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus", color = Color.Red) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red) },
                        onClick = {
                            expanded = false
                            db.collection("users").document(user.id).delete()
                        }
                    )
                }
            }
        }
    }
}

data class UserModel(
    val id: String,
    val nama: String,
    val jabatan: String,
    val status: String,
    val imageUrl: String?,
    val isOnline: Boolean = false,
    val isDemo: Boolean = false
)
