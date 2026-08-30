package com.trackmate.app.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel

// ─────────────────────────────────────────────
//  Design tokens — mirrors HomeColors/AddConversationColors (same palette, per-file convention)
// ─────────────────────────────────────────────
private object ProfileColors {
    val bg = Color(0xFFF0F2F5)
    val border = Color(0xFFD4DAE6)
    val accent = Color(0xFF2C4A8F)
    val textPrimary = Color(0xFF0F1F3D)
    val textSub = Color(0xFF5A6A85)
    val danger = Color(0xFFC0392B)
}

/**
 * Bare-bones profile screen reachable from the Home drawer — shows the signed-in user's initial
 * avatar, display name, user id, and a Logout button. Reacts to logout itself (rather than relying
 * on HomeScreen's own [LaunchedEffect]) since Navigation Compose disposes Home's composition while
 * this screen is on top of it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val user by viewModel.user.collectAsState()

    LaunchedEffect(user) {
        if (user == null) onLoggedOut()
    }

    Scaffold(
        containerColor = ProfileColors.bg,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            "Profile",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = ProfileColors.textPrimary,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = ProfileColors.textPrimary,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ProfileColors.bg,
                        titleContentColor = ProfileColors.textPrimary,
                    ),
                )
                HorizontalDivider(color = ProfileColors.border, thickness = 1.dp)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ProfileColors.accent.copy(alpha = 0.1f))
                    .border(1.dp, ProfileColors.accent.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = user?.displayName?.trim()?.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = ProfileColors.accent,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                user?.displayName.orEmpty(),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = ProfileColors.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(user?.userId.orEmpty(), fontSize = 12.sp, color = ProfileColors.textSub)
            Spacer(Modifier.height(32.dp))
            OutlinedButton(
                onClick = viewModel::logout,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ProfileColors.danger),
                border = BorderStroke(1.dp, ProfileColors.danger),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Logout", fontWeight = FontWeight.Bold)
            }
        }
    }
}
