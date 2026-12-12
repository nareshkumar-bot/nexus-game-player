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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.gameplayer.data.VipManager
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun YouScreen() {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var profile by remember { mutableStateOf(VipManager.load(ctx)) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var showAdDialog by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }

    LaunchedEffect(profile.vipExpiresAtMs) {
        while (profile.vipExpiresAtMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
        nowMs = System.currentTimeMillis()
    }

    val remSec = ((profile.vipExpiresAtMs - nowMs).coerceAtLeast(0L)) / 1000L
    val isVipLive = remSec > 0L
    val hrs = remSec / 3600
    val mins = (remSec % 3600) / 60
    val secs = remSec % 60
    val countdownText = String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("YOU • NEXUS ACCOUNT", color = Color(0xFF00D2FF), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            if (isVipLive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF132A1E))
                        .border(1.dp, Color(0xFF22C55E), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Timer, null, tint = Color(0xFF22C55E), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("VIP $countdownText", color = Color(0xFF22C55E), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // 1. User Profile / Login Card
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = colors.surface), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(52.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF00D2FF), Color(0xFF7C3AED)))),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(28.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(profile.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (isVipLive) "VIP PRO" else "FREE",
                            color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (isVipLive) Color(0xFFF59E0B) else Color(0xFF64748B)).padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text(profile.email, color = Color(0xFF94A3B8), fontSize = 12.sp)
                    if (isVipLive) {
                        Text("Active Time Left: $countdownText", color = Color(0xFF22C55E), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = {
                        if (profile.isLoggedIn) { profile = VipManager.signOut(ctx); Toast.makeText(ctx, "Signed out", Toast.LENGTH_SHORT).show() }
                        else showLoginDialog = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (profile.isLoggedIn) Color(0xFF334155) else Color(0xFF00D2FF))
                ) {
                    Text(if (profile.isLoggedIn) "LOGOUT" else "LOGIN", color = if (profile.isLoggedIn) Color.White else Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Watch Ads Unlock 1 Hour VIP Card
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
                        Text("WATCH 1 AD • UNLOCK 1 HOUR VIP", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Text("1 Ad = +1 Hour Premium (Stack multiple ads to extend time)", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { showAdDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00D2FF))
                ) {
                    Text("WATCH REWARD AD (+1 HOUR VIP)", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 3. Affordable VIP Plans (No Lifetime)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            modifier = Modifier.fillMaxWidth().border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = Color(0xFFF59E0B), modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("NEXUS VIP PASS (BUDGET PLANS)", color = Color(0xFFF59E0B), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(8.dp))
                listOf("Ad-Free Experience + Instant Boost Launch", "Cloud Backup for 5 Keymap Slots", "Pro Headshot Presets & Macro Studio").forEach { perk ->
                    Row(modifier = Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF22C55E), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(perk, color = colors.onSurface, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))

                @Composable
                fun PlanBtn(title: String, price: String, sub: String, highlight: Boolean, mod: Modifier) {
                    Button(
                        onClick = { Toast.makeText(ctx, "Selected $title ($price) — Play Billing Ready!", Toast.LENGTH_SHORT).show() },
                        modifier = mod,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (highlight) Color(0xFFF59E0B) else Color(0xFF1E293B))
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(title, color = if (highlight) Color.Black else Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(price, color = if (highlight) Color.Black else Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                            Text(sub, color = if (highlight) Color(0xFF1E293B) else Color(0xFF22C55E), fontSize = 9.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PlanBtn("1 MONTH", "₹19", "Starter", false, Modifier.weight(1f))
                    PlanBtn("2 MONTHS", "₹35", "Save ₹3", false, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PlanBtn("3 MONTHS", "₹49", "Save ₹8 • Popular", true, Modifier.weight(1f))
                    PlanBtn("6 MONTHS", "₹89", "Save ₹25 • Best", false, Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 4. Cloud Keymap Sync Card
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = colors.surface), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("CLOUD KEYMAP SYNC", color = Color(0xFF00D2FF), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Last Sync: ${profile.lastSyncTime}", color = Color(0xFF94A3B8), fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (!profile.isLoggedIn) { showLoginDialog = true; Toast.makeText(ctx, "Sign in first to sync!", Toast.LENGTH_SHORT).show() }
                        else {
                            val ts = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date())
                            profile = VipManager.markSynced(ctx, ts)
                            Toast.makeText(ctx, "All 5 Keymap Slots backed up!", Toast.LENGTH_SHORT).show()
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
            text = { Text("Watch this short reward ad to add +1 Hour of Nexus VIP Premium to your timer!") },
            confirmButton = {
                Button(onClick = {
                    profile = VipManager.unlockViaAd(ctx, 1)
                    nowMs = System.currentTimeMillis()
                    showAdDialog = false
                    Toast.makeText(ctx, "+1 Hour VIP Added!", Toast.LENGTH_LONG).show()
                }) { Text("CLAIM +1 HOUR VIP") }
            },
            dismissButton = { TextButton(onClick = { showAdDialog = false }) { Text("CLOSE") } }
        )
    }
}
