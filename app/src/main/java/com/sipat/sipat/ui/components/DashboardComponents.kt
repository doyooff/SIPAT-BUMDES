package com.sipat.sipat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardWrapper(
    title: String,
    showCustomTopBar: Boolean = false,
    showTopBar: Boolean = true,
    selectedTab: String = "dashboard",
    onTabSelected: (String) -> Unit = {},
    profileImageUrl: String? = null,
    onLogout: () -> Unit,
    onProfileClick: () -> Unit = {},
    onBackClick: (() -> Unit)? = null,
    showMenuIcon: Boolean = false,
    showNotificationIcon: Boolean = true,
    bottomItems: List<BottomNavItem> = listOf(
        BottomNavItem("Dashboard", Icons.Default.GridView, "dashboard"),
        BottomNavItem("Profile", Icons.Default.Person, "profile")
    ),
    content: @Composable (PaddingValues) -> Unit
) {
    var showLogoutDialog by remember { mutableStateOf(false) }

    // Logout Confirmation Dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Konfirmasi Logout", fontWeight = FontWeight.Bold) },
            text = { Text("Apakah Anda yakin ingin keluar dari sistem SIPAT?") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("Keluar", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Batal", color = Color.Gray, fontWeight = FontWeight.Bold)
                }
            },
            shape = RoundedCornerShape(16.dp),
            containerColor = Color.White
        )
    }

    Scaffold(
        topBar = {
            if (showTopBar) {
                if (showCustomTopBar) {
                    Surface(
                        color = Color(0xFFF8F9FA), // Professional Off-White
                        modifier = Modifier.statusBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (onBackClick != null) {
                                IconButton(onClick = onBackClick) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF1B5E20))
                                }
                            } else {
                                // Only show profile icon on the left if we are on dashboard tab
                                if (selectedTab == "dashboard") {
                                    if (showMenuIcon) {
                                        IconButton(onClick = { /* Handle Menu */ }) {
                                            Icon(Icons.Default.Menu, contentDescription = "Menu", tint = Color(0xFF1B5E20))
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(Color.LightGray)
                                                .clickable { onProfileClick() }
                                        ) {
                                            if (!profileImageUrl.isNullOrEmpty()) {
                                                AsyncImage(
                                                    model = profileImageUrl,
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                                )
                                            } else {
                                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.align(Alignment.Center))
                                            }
                                        }
                                    }
                                } else {
                                    // Spacer for alignment in profile tab
                                    Spacer(modifier = Modifier.size(40.dp))
                                }
                            }

                            Text(
                                text = title,
                                color = Color(0xFF1B5E20),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )

                            Row {
                                // Only show notification or spacer on the right, remove profile icon from non-dashboard tabs
                                if (selectedTab == "dashboard") {
                                    if (showNotificationIcon) {
                                        IconButton(onClick = { /* Handle Notif */ }) {
                                            Icon(Icons.Outlined.Notifications, contentDescription = "Notification", tint = Color(0xFF1B5E20))
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.size(40.dp))
                                    }
                                } else {
                                    // For other tabs (Penjualan, Pengeluaran, etc), just a spacer
                                    Spacer(modifier = Modifier.size(40.dp))
                                }
                            }
                        }
                    }
                } else {
                    TopAppBar(
                        title = { Text(title) },
                        actions = {
                            IconButton(onClick = { showLogoutDialog = true }) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout")
                            }
                        }
                    )
                }
            }
        },
        bottomBar = {
            if (showCustomTopBar) {
                Surface(
                    color = Color.White,
                    shadowElevation = 12.dp
                ) {
                    Column {
                        HorizontalDivider(thickness = 0.5.dp, color = Color.LightGray.copy(alpha = 0.5f))
                        BottomAppBar(
                            containerColor = Color.White,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .navigationBarsPadding()
                                .height(64.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                            bottomItems.forEach { item ->
                                BottomTabItem(
                                    label = item.label,
                                    icon = item.icon,
                                    isSelected = selectedTab == item.route,
                                    onClick = { onTabSelected(item.route) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    ) { paddingValues ->
        content(paddingValues)
    }
}

data class BottomNavItem(
    val label: String,
    val icon: ImageVector,
    val route: String
)


@Composable
fun RowScope.BottomTabItem(label: String, icon: ImageVector, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Icon(
                icon, 
                contentDescription = null, 
                tint = if (isSelected) Color(0xFF1B5E20) else Color.Gray,
                modifier = Modifier.size(22.dp)
            )
            Text(
                label, 
                color = if (isSelected) Color(0xFF1B5E20) else Color.Gray, 
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ActionButton(icon: ImageVector, label: String, onClick: () -> Unit = {}) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFE8F5E9),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, color = Color(0xFF1B5E20), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun InfoCard(
    modifier: Modifier, 
    label: String, 
    value: String, 
    unit: String, 
    icon: ImageVector, 
    iconColor: Color,
    containerColor: Color = Color.White,
    contentColor: Color = Color.Black,
    showArrow: Boolean = false
) {
    Card(
        modifier = modifier.border(0.5.dp, Color.Gray.copy(alpha = 0.2f), RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
                if (showArrow) {
                    Icon(
                        Icons.Default.ChevronRight, 
                        contentDescription = null, 
                        tint = if (containerColor == Color.White) Color.LightGray else contentColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(label, color = if (containerColor == Color.White) Color.DarkGray else contentColor.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, color = contentColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Text(unit, color = if (containerColor == Color.White) Color.DarkGray else contentColor.copy(alpha = 0.8f), fontSize = 12.sp, modifier = Modifier.padding(bottom = 2.dp), fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun ActivityItem(title: String, time: String, icon: ImageVector, description: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFFF1F8E9),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color(0xFF1B5E20), modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(title, color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (!description.isNullOrEmpty()) {
                Text(description, color = Color.Black.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(time, color = Color.DarkGray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun InputLabelField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    keyboardType: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default
) {
    Column {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black, modifier = Modifier.padding(bottom = 8.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder, color = Color.DarkGray, fontWeight = FontWeight.Medium) },
            shape = RoundedCornerShape(12.dp),
            leadingIcon = { Icon(icon, contentDescription = null, tint = Color.Black) },
            keyboardOptions = keyboardType,
            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Gray)
        )
    }
}
