package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BlurMode
import com.example.ui.theme.BlueAccent
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.pressScale
import com.example.viewmodel.EditorUiState
import com.example.wallpaper.WallpaperTarget

private enum class PreviewSurfaceMode(val label: String) {
    LOCK_SCREEN("Lock Screen"),
    HOME_SCREEN("Home Screen")
}

@Composable
fun WallpaperPreviewScreen(
    state: EditorUiState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onApplyTarget: (WallpaperTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    var previewMode by remember { mutableStateOf(PreviewSurfaceMode.LOCK_SCREEN) }
    var fillScaling by remember { mutableStateOf(true) }
    var pendingConfirmTarget by remember { mutableStateOf<WallpaperTarget?>(null) }

    val activeBitmap = state.previewBitmap ?: state.originalBitmap

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to editor"
                    )
                }
                Text(
                    text = "Wallpaper Preview",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            OutlinedButton(
                onClick = onSave,
                enabled = !state.isSavingOrApplying && activeBitmap != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(44.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save")
            }
        }

        // Lock Screen / Home Screen + Scaling Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PreviewSurfaceMode.entries.forEach { mode ->
                    val selected = previewMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) CyanAccent else Color.Transparent)
                            .clickable { previewMode = mode }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                    .clickable { fillScaling = !fillScaling }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (fillScaling) "Scale: Fill" else "Scale: Fit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Realistic Phone Frame Preview
        Box(
            modifier = Modifier
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(250.dp)
                    .aspectRatio(9f / 19.5f)
                    .clip(RoundedCornerShape(38.dp))
                    .background(Color.Black)
                    .border(3.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(38.dp))
            ) {
                val scaleType = if (fillScaling) ContentScale.Crop else ContentScale.Fit

                if (activeBitmap != null) {
                    Image(
                        bitmap = activeBitmap.asImageBitmap(),
                        contentDescription = "Wallpaper simulation",
                        contentScale = scaleType,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (previewMode == PreviewSurfaceMode.LOCK_SCREEN) {
                    LockScreenSimulationOverlay(
                        depthForegroundBitmap = if (state.params.blurMode == BlurMode.DEPTH && state.params.depthClockOverlap) state.depthForegroundBitmap else null,
                        scaleType = scaleType
                    )
                } else {
                    HomeScreenSimulationOverlay()
                }

                // Punch-hole camera & gesture pill
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .width(86.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.72f))
                )
            }
        }

        // Honest Depth / OS Compatibility Note
        if (state.params.blurMode == BlurMode.DEPTH) {
            LiquidGlassCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = CyanAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Clock overlap above shows BlurWall's Depth simulation. Native lock-screen clock occlusion depends on your Android OEM and launcher support.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Apply Buttons: Home Screen, Lock Screen, Both
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { pendingConfirmTarget = WallpaperTarget.BOTH },
                enabled = !state.isSavingOrApplying && activeBitmap != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CyanAccent,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .pressScale()
                    .testTag("preview_apply_both_button")
            ) {
                if (state.isSavingOrApplying) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Apply to Both (Home & Lock)", fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { pendingConfirmTarget = WallpaperTarget.HOME },
                    enabled = !state.isSavingOrApplying && activeBitmap != null,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("preview_apply_home_button")
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Home Screen")
                }

                OutlinedButton(
                    onClick = { pendingConfirmTarget = WallpaperTarget.LOCK },
                    enabled = !state.isSavingOrApplying && activeBitmap != null,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("preview_apply_lock_button")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lock Screen")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    // Android OS Confirmation Dialog before modifying system wallpaper
    pendingConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingConfirmTarget = null },
            icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = CyanAccent) },
            title = { Text("Set ${target.label}?") },
            text = {
                Text("BlurWall will render your wallpaper at full export resolution and apply it using Android WallpaperManager.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmTarget = null
                        onApplyTarget(target)
                    }
                ) {
                    Text("Set Wallpaper")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LockScreenSimulationOverlay(
    depthForegroundBitmap: Bitmap?,
    scaleType: ContentScale
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Status row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("BlurWall", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            Text("5G  100%", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }

        // Lock icon + Clock + Date (rendered behind depth cutout if Depth mode enabled!)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Friday, Dec 4",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "09:41",
                color = Color.White,
                fontSize = 54.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-2).sp
            )
        }

        // Foreground cutout placed ABOVE the clock to simulate iOS Depth Wallpaper
        if (depthForegroundBitmap != null) {
            Image(
                bitmap = depthForegroundBitmap.asImageBitmap(),
                contentDescription = "Depth clock overlap foreground",
                contentScale = scaleType,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Simulated Lock Screen Notifications
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 62.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SimulatedNotificationCard(
                title = "BlurWall Studio",
                body = "Wallpaper ready in QHD+ quality"
            )
            SimulatedNotificationCard(
                title = "Messages",
                body = "Your new lock screen looks crisp!"
            )
        }

        // Bottom quick actions
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.FlashlightOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SimulatedNotificationCard(title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.48f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Notifications,
            contentDescription = null,
            tint = CyanAccent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(title, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = Color.White.copy(alpha = 0.8f), fontSize = 9.sp)
        }
    }
}

@Composable
private fun HomeScreenSimulationOverlay() {
    Box(modifier = Modifier.fillMaxSize()) {
        // Status bar + Time widget
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("09:41", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Text("5G  100%", color = Color.White, fontSize = 10.sp)
            }

            // Frosted Search Widget
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Search", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
            }

            // App Icon Grid Simulation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SimulatedAppIcon(Icons.Rounded.PhotoCamera, "Camera", listOf(CyanAccent, BlueAccent))
                SimulatedAppIcon(Icons.Rounded.Palette, "Studio", listOf(Color(0xFF6366F1), CyanAccent))
                SimulatedAppIcon(Icons.Rounded.Settings, "Settings", listOf(Color(0xFF334155), Color(0xFF64748B)))
                SimulatedAppIcon(Icons.Rounded.Wallpaper, "BlurWall", listOf(BlueAccent, CyanAccent))
            }
        }

        // Frosted Dock
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black.copy(alpha = 0.46f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            repeat(4) { idx ->
                val colors = when (idx) {
                    0 -> listOf(Color(0xFF10B981), Color(0xFF059669))
                    1 -> listOf(CyanAccent, BlueAccent)
                    2 -> listOf(Color(0xFFF59E0B), Color(0xFFEA580C))
                    else -> listOf(Color(0xFF8B5CF6), Color(0xFF6366F1))
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(colors))
                )
            }
        }
    }
}

@Composable
private fun SimulatedAppIcon(
    icon: ImageVector,
    label: String,
    gradient: List<Color>
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(label, color = Color.White, fontSize = 8.sp)
    }
}
