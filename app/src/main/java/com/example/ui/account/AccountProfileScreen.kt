package com.example.ui.account

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.SavedChartEntity
import com.example.data.local.UserPreferences
import com.example.data.local.UserProfileEntity
import com.example.data.local.WorkspaceLayoutEntity
import com.example.ui.theme.LocalMarketColors
import com.example.viewmodel.MarketPulseViewModel

@Composable
fun AccountProfileScreen(
    viewModel: MarketPulseViewModel,
    user: UserProfileEntity?,
    preferences: UserPreferences,
    savedCharts: List<SavedChartEntity>,
    savedLayouts: List<WorkspaceLayoutEntity>,
    isFinnhubConfigured: Boolean,
    modifier: Modifier = Modifier
) {
    val marketColors = LocalMarketColors.current
    var isRegisterMode by remember { mutableStateOf(false) }
    var usernameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }

    // Zero-permission Android Photo Picker for Avatar
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && user != null) {
            viewModel.updateAvatar(user.id, uri.toString())
        }
    }

    // Android 13+ Runtime Notification Permission
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setNotificationsEnabled(granted)
        if (!granted) {
            viewModel.emitMessage("Notification permission denied; alerts will still appear in-app.")
        }
    }

    if (showChangePasswordDialog && user != null) {
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentPass,
                        onValueChange = { currentPass = it },
                        label = { Text("Current Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("New Password (min 6 chars)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.changePassword(user.id, currentPass, newPass)
                    currentPass = ""; newPass = ""
                    showChangePasswordDialog = false
                }) { Text("Update") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(marketColors.canvasBackground)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Account & Terminal Settings", style = MaterialTheme.typography.headlineSmall, color = marketColors.textPrimary)

        // 1. User Account Section
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, marketColors.border, RoundedCornerShape(12.dp))
        ) {
            if (user == null) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isRegisterMode) "Create Local Terminal Profile" else "Sign In to MarketPulse Profile",
                        style = MaterialTheme.typography.titleMedium,
                        color = marketColors.textPrimary
                    )
                    Text(
                        "Persists charts, watchlists, preferences, and paper trading credentials securely on-device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = marketColors.textSecondary
                    )
                    if (isRegisterMode) {
                        OutlinedTextField(
                            value = usernameInput,
                            onValueChange = { usernameInput = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("auth_username_input")
                        )
                    }
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                    )
                    Button(
                        onClick = {
                            if (isRegisterMode) {
                                viewModel.register(usernameInput, emailInput, passwordInput)
                            } else {
                                viewModel.login(emailInput, passwordInput)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("auth_submit_button")
                    ) {
                        Text(if (isRegisterMode) "Create Account" else "Sign In")
                    }
                    TextButton(
                        onClick = { isRegisterMode = !isRegisterMode },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(if (isRegisterMode) "Already have a profile? Sign In" else "Need a profile? Register")
                    }
                }
            } else {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(marketColors.panelElevated)
                                .clickable {
                                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (!user.avatarUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = user.avatarUri,
                                    contentDescription = "User avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.Person, contentDescription = "Default avatar", tint = marketColors.accent, modifier = Modifier.size(30.dp))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(user.username, style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
                        }
                        IconButton(onClick = {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Upload avatar", tint = marketColors.accent)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showChangePasswordDialog = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Password")
                        }
                        OutlinedButton(onClick = { viewModel.signOut() }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        // 2. Preferences & Notifications
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, marketColors.border, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Workspace Preferences", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Dark Terminal Theme", color = marketColors.textPrimary)
                        Text("Obsidian dark mode vs crisp daylight theme", fontSize = 11.sp, color = marketColors.textSecondary)
                    }
                    Switch(checked = preferences.darkTheme, onCheckedChange = { viewModel.toggleTheme() })
                }
                HorizontalDivider(color = marketColors.gridLine)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Device Alert Notifications", color = marketColors.textPrimary)
                        Text("Show system alerts when price or RSI targets hit", fontSize = 11.sp, color = marketColors.textSecondary)
                    }
                    Switch(
                        checked = preferences.notificationsEnabled,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.setNotificationsEnabled(wantEnable)
                            }
                        }
                    )
                }
                HorizontalDivider(color = marketColors.gridLine)
                Text("Default Paper Trading Leverage (${preferences.defaultLeverage}x)", style = MaterialTheme.typography.bodyMedium, color = marketColors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 5, 10, 20).forEach { lev ->
                        FilterChip(
                            selected = preferences.defaultLeverage == lev,
                            onClick = { viewModel.setDefaultLeverage(lev) },
                            label = { Text("${lev}x") }
                        )
                    }
                }
            }
        }

        // 3. Data Providers Status
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, marketColors.border, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Market Data Providers", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                ProviderStatusRow("Binance Crypto REST & WebSocket", true, "Real-time (No API key needed)")
                ProviderStatusRow("CryptoCompare News Feed", true, "Real-time public headlines")
                ProviderStatusRow(
                    "Finnhub Stocks / FX / Calendar",
                    isFinnhubConfigured,
                    if (isFinnhubConfigured) "Configured via Secrets" else "DEMO MODE — Set FINNHUB_API_KEY in Secrets"
                )
            }
        }

        // 4. Saved Charts & Layouts
        Surface(
            color = marketColors.panelSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, marketColors.border, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Bookmark, contentDescription = null, tint = marketColors.accent, modifier = Modifier.size(18.dp))
                    Text("Saved Charts (${savedCharts.size}) & Layouts (${savedLayouts.size})", style = MaterialTheme.typography.titleMedium, color = marketColors.textPrimary)
                }
                if (savedCharts.isEmpty() && savedLayouts.isEmpty()) {
                    Text("Save charts or multi-pane layouts from the Chart toolbar to restore them here.", style = MaterialTheme.typography.bodySmall, color = marketColors.textSecondary)
                } else {
                    savedCharts.forEach { sc ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.restoreSavedChart(sc) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(sc.name, style = MaterialTheme.typography.titleSmall, color = marketColors.textPrimary)
                                Text("${sc.symbol} • ${sc.timeframeLabel} • ${sc.chartType}", fontSize = 11.sp, color = marketColors.textSecondary)
                            }
                            IconButton(onClick = { viewModel.deleteSavedChart(sc.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete saved chart", tint = marketColors.bear)
                            }
                        }
                        HorizontalDivider(color = marketColors.gridLine)
                    }
                    savedLayouts.forEach { wl ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.restoreWorkspaceLayout(wl) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Layout: ${wl.name}", style = MaterialTheme.typography.titleSmall, color = marketColors.bull)
                                Text(wl.layoutMode, fontSize = 11.sp, color = marketColors.textSecondary)
                            }
                            IconButton(onClick = { viewModel.deleteWorkspaceLayout(wl.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete layout", tint = marketColors.bear)
                            }
                        }
                        HorizontalDivider(color = marketColors.gridLine)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ProviderStatusRow(name: String, active: Boolean, statusText: String) {
    val marketColors = LocalMarketColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = marketColors.textPrimary)
            Text(statusText, fontSize = 11.sp, color = if (active) marketColors.bull else marketColors.warning)
        }
        Surface(
            color = if (active) marketColors.bullAlpha else marketColors.warning.copy(alpha = 0.2f),
            shape = RoundedCornerShape(4.dp)
        ) {
            Text(
                if (active) "CONNECTED" else "DEMO",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) marketColors.bull else marketColors.warning,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
