package com.nexus.gameplayer.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.data.VipManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun YouScreen() {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var profile by remember { mutableStateOf(VipManager.load(ctx)) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var showAdDialog by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("YOU • NEXUS ACCOUNT", color = Color(0xFF00D2FF), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(14.dp))

        // 1. User Profile / Login Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF00D2FF), Color(0xFF7C3AED)))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(profile.name, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        val badgeColor = if (profile.isVipActive) Color(0xFFF59E0B) else Color(0xFF475569)
                        Text(
                            if (profile.isVipActive) "VIP PRO" else "FREE",
                            color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(badgeColor).padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(profile.email, color = Color(0xFF94A3B8), fontSize = 12.sp)
                    if (profile.isVipActive && !profile.isLifetimePro) {
                        Text("VIP Active • ${profile.remainingHours}h remaining", color = Color(0xFF22C55E), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Button(
                    onClick = {
                        if (profile.isLoggedIn) {
                            profile = VipManager.signOut(ctx)
                            Toast.makeText(ctx, "Signed out", Toast.LENGTH_SHORT).show()
                        } else {
                            showLoginDialog = true
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (profile.isLoggedIn) Color(0xFF334155) else Color(0xFF00D2FF))
                ) {
                    Text(if (profile.isLoggedIn) "LOGOUT" else "LOGIN", color = if (profile.isLoggedIn) Color.White else Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Watch Ads Unlock Premium Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF132238)),
            modifier = Modifier.fillMaxWidth().border(1.5.dp, Color(0xFF00D2FF), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayCircle, null, tint = Color(0xFF00D2FF), modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("WATCH AD • UNLOCK 24H VIP", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Get Ultra Aim Pro, All 5 Slots & Zero Watermark free for 24h", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { showAdDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00D2FF))
                ) {
                    Text("WATCH REWARD AD (+24H PREMIUM)", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 3. Buy Premium Plans Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            modifier = Modifier.fillMaxWidth().border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("BUY NEXUS PREMIUM", color = Color(0xFFF59E0B), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(8.dp))
                listOf(
                    "No Ads Forever + Instant Game Launch",
                    "Cloud Sync for 5 Keymap Slots (Firebase Ready)",
                    "Pro Headshot Presets & Macro Studio",
                    "Priority Support & Early Updates"
                ).forEach { perk ->
                    Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF22C55E), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(perk, color = colors.onSurface, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { Toast.makeText(ctx, "Google Play Billing: Monthly VIP ₹99 — Ready to link Play Console!", Toast.LENGTH_LONG).show() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B))
                    ) {
                        Text("MONTHLY\n₹99", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { Toast.makeText(ctx, "Google Play Billing: Lifetime VIP ₹299 — Ready to link Play Console!", Toast.LENGTH_LONG).show() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B))
                    ) {
                        Text("LIFETIME PRO\n₹299", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 4. Cloud Keymap Sync Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("CLOUD KEYMAP SYNC", color = Color(0xFF00D2FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Last Sync: ${profile.lastSyncTime}", color = Color(0xFF94A3B8), fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (!profile.isLoggedIn) {
                            showLoginDialog = true
                            Toast.makeText(ctx, "Sign in first to sync your keymap slots!", Toast.LENGTH_SHORT).show()
                        } else {
                            val ts = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
                            profile = VipManager.markSynced(ctx, ts)
                            Toast.makeText(ctx, "All 5 Keymap Slots backed up to account!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED))
                ) {
                    Icon(Icons.Default.CloudUpload, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("BACKUP 5 KEYMAP SLOTS NOW", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    if (showLoginDialog) {
        AlertDialog(
            onDismissRequest = { showLoginDialog = false },
            title = { Text("Sign In to Nexus", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Gamer Name") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = emailInput, onValueChange = { emailInput = it }, label = { Text("Email Address") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    profile = VipManager.signIn(ctx, nameInput.trim(), emailInput.trim())
                    showLoginDialog = false
                    Toast.makeText(ctx, "Welcome ${profile.name}!", Toast.LENGTH_SHORT).show()
                }) { Text("SIGN IN") }
            },
            dismissButton = { TextButton(onClick = { showLoginDialog = false }) { Text("CANCEL") } }
        )
    }

    if (showAdDialog) {
        AlertDialog(
            onDismissRequest = { showAdDialog = false },
            title = { Text("Reward Ad Ready", fontWeight = FontWeight.Bold) },
            text = { Text("Complete this reward ad to unlock 24 Hours of Nexus VIP Premium for free!") },
            confirmButton = {
                Button(onClick = {
                    profile = VipManager.unlockViaAd(ctx, 24)
                    showAdDialog = false
                    Toast.makeText(ctx, "VIP Unlocked for 24 Hours!", Toast.LENGTH_LONG).show()
                }) { Text("CLAIM +24H VIP") }
            },
            dismissButton = { TextButton(onClick = { showAdDialog = false }) { Text("CLOSE") } }
        )
    }
}
