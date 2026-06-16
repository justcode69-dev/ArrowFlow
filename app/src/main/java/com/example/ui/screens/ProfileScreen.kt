package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.online.FirebaseSyncer
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit
) {
    val profile by viewModel.userProfile.collectAsState()
    val isAuth by FirebaseSyncer.isUserAuthenticated.collectAsState()
    val cloudUser by FirebaseSyncer.userUsername.collectAsState()
    val isSyncing by FirebaseSyncer.isSyncingCloud.collectAsState()

    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current

    // Text inputs state for OAuth simulator
    var usernameField by remember { mutableStateOf("") }
    var emailField by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1016))
            .testTag("profile_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(scrollState)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_btn")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go Back",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "PLAYER IDENTITY",
                        color = Color(0xFF00FFCC),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "USER PROFILE",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            // --- SOCIAL AUTH & CLOUD RECOVERY BLOCK ---
            if (!isAuth) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0x0EFFFFFF)),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color(0x13FFFFFF))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.CloudQueue, contentDescription = "Cloud Save", tint = Color(0xFF00FFCC))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(text = "FIREBASE CLOUD SYNC", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Authenticate securely to backup levels solved, ELO standings, and access multi-device state recovery.",
                            fontSize = 11.sp,
                            color = Color.Gray,
                            lineHeight = 15.sp
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // Text Field Inputs
                        OutlinedTextField(
                            value = usernameField,
                            onValueChange = { usernameField = it; inputError = null },
                            label = { Text("Display Username") },
                            leadingIcon = { Icon(imageVector = Icons.Default.Person, contentDescription = "User icon") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("oauth_username_input"),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00FFCC),
                                focusedLabelColor = Color(0xFF00FFCC),
                                unfocusedBorderColor = Color(0x2EFFFFFF)
                            )
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = emailField,
                            onValueChange = { emailField = it; inputError = null },
                            label = { Text("Secure Email ID") },
                            leadingIcon = { Icon(imageVector = Icons.Default.MailOutline, contentDescription = "Mail icon") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("oauth_email_input"),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00FFCC),
                                focusedLabelColor = Color(0xFF00FFCC),
                                unfocusedBorderColor = Color(0x2EFFFFFF)
                            )
                        )

                        if (inputError != null) {
                            Text(
                                text = inputError!!,
                                color = Color(0xFFFF0066),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                val rawUser = usernameField.trim()
                                val rawEmail = emailField.trim()
                                if (rawUser.length < 3 || rawEmail.length < 5 || !rawEmail.contains("@")) {
                                    inputError = "Please check input: Username (min 3 chars) & Email must be valid."
                                    return@Button
                                }
                                scope.launch {
                                    val success = FirebaseSyncer.authenticateUser(rawEmail, rawUser)
                                    if (success) {
                                        FirebaseSyncer.backupSaveToCloud(
                                            profile.currentLevel,
                                            profile.score,
                                            profile.hintsCount,
                                            profile.dailyStreak
                                        )
                                    }
                                }
                            },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FFCC), contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("oauth_submit_btn")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.Login, contentDescription = "Connect")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = "CONNECT VECTOR ACCOUNT", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                // AUTHENTICATED PROFILE STATUS CARD
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0x2200FFCC)),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Color(0xFF00FFCC).copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .background(Color(0xFF00FFCC), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(imageVector = Icons.Default.Verified, contentDescription = "Active account", tint = Color.Black)
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column {
                                    Text(text = "CLOUD LINKED", color = Color(0xFF00FFCC), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                    Text(text = "@$cloudUser", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            IconButton(
                                onClick = { FirebaseSyncer.logout() },
                                modifier = Modifier.testTag("auth_logout_btn")
                            ) {
                                Icon(imageVector = Icons.Default.ExitToApp, contentDescription = "Logout", tint = Color.LightGray)
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Divider(color = Color(0x1A00FFCC))

                        Spacer(modifier = Modifier.height(18.dp))

                        // Trigger cloud saves manually
                        Button(
                            onClick = {
                                scope.launch {
                                    FirebaseSyncer.backupSaveToCloud(
                                        profile.currentLevel,
                                        profile.score,
                                        profile.hintsCount,
                                        profile.dailyStreak
                                    )
                                }
                            },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F1016), contentColor = Color.White),
                            border = BorderStroke(1.dp, Color(0x3200FFCC)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_backup_sync_btn")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(imageVector = Icons.Default.Sync, contentDescription = "Syncing", tint = Color(0xFF00FFCC))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(text = "BACKUP CURRENT CONSOLE DATA", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // --- PERFORMANCE TELEMETRY GRID STATISTICS ---
            Text(
                text = "PERFORMANCE ANALYTICS",
                color = Color.Gray,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    StatCardWidget(title = "RATING ELO", value = "${profile.rankPoints}", icon = Icons.Default.Speed, color = Color(0xFF00CCFF))
                }
                Box(modifier = Modifier.weight(1f)) {
                    StatCardWidget(title = "HIGH SCORE", value = "${profile.score}", icon = Icons.Default.EmojiEvents, color = Color(0xFFFFCC00))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    StatCardWidget(title = "DAILY STREAK", value = "${profile.dailyStreak} Days", icon = Icons.Default.CalendarToday, color = Color(0xFFFF9900))
                }
                Box(modifier = Modifier.weight(1f)) {
                    StatCardWidget(title = "TOTAL HINTS USED", value = "${profile.totalHintsUsed}", icon = Icons.Default.Lightbulb, color = Color(0xFF9933FF))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // --- IN-APP PURCHASE PREMIUM AD FREE TIERS MOCK ---
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0x0EFFFFFF)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    1.5.dp,
                    if (profile.isAdFree) Color(0xFFFFCC00) else Color(0x13FFFFFF)
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.CardMembership, contentDescription = "Pro tag", tint = Color(0xFFFFCC00))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(text = "PRO VIP AD-FREE UPGRADE", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }

                        if (profile.isAdFree) {
                            Text(
                                text = "ACTIVE",
                                color = Color.Black,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .background(Color(0xFFFFCC00), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "Remove interstitial ads, double your daily energy caps, get a golden launcher skin support badge, and receive 10 Hints instantly!",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        lineHeight = 15.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (!profile.isAdFree) {
                        Button(
                            onClick = { viewModel.purchaseAdFree() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCC00), contentColor = Color.Black),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("purchase_pro_btn")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = Icons.Default.Paid, contentDescription = "Pay")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "SUPPORT DEV & UNLOCK - $0.99", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    } else {
                        Button(
                            onClick = {},
                            enabled = false,
                            colors = ButtonDefaults.buttonColors(disabledContainerColor = Color(0x11FFFFFF), disabledContentColor = Color.DarkGray),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "VIP BENEFITS UNLOCKED! THANK YOU!", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatCardWidget(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0x0BFFFFFF)),
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, Color(0x0AFFFFFF))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(imageVector = icon, contentDescription = title, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(14.dp))
            Text(text = title, color = Color.Gray, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            Text(text = value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
