package com.photoia.cleaner.ui.screen

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.photoia.cleaner.client.screen.ScreenAccessibilityService

data class PermissionItem(
    val id: String,
    val title: String,
    val description: String,
    val icon: String,
    val isGranted: (Context) -> Boolean,
    val request: () -> Unit
)

@Composable
fun SetupScreen(onSetupComplete: () -> Unit) {
    val context = LocalContext.current

    // Track permission states — recompose when returning from settings
    var refreshKey by remember { mutableIntStateOf(0) }

    // Runtime permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshKey++ }

    // Overlay settings launcher
    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshKey++ }

    // Accessibility settings launcher
    val accessibilityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { refreshKey++ }

    val permissions = remember {
        buildPermissionList(
            context = context,
            requestRuntime = { perms -> permissionLauncher.launch(perms) },
            requestOverlay = {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                )
                overlayLauncher.launch(intent)
            },
            requestAccessibility = {
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                accessibilityLauncher.launch(intent)
            }
        )
    }

    // Count granted permissions (re-evaluated on refreshKey change)
    val grantedCount = remember(refreshKey) {
        permissions.count { it.isGranted(context) }
    }
    val allGranted = grantedCount == permissions.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        // App icon placeholder
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "\uD83E\uDDF9",  // broom emoji
                fontSize = 36.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Smart Cleaner Pro",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = "Enable these features for the best cleaning experience",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
        )

        // Progress
        LinearProgressIndicator(
            progress = { grantedCount.toFloat() / permissions.size },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )

        Text(
            text = "$grantedCount / ${permissions.size} features enabled",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        // Permission cards
        permissions.forEach { perm ->
            val granted = remember(refreshKey) { perm.isGranted(context) }
            PermissionCard(
                title = perm.title,
                description = perm.description,
                icon = perm.icon,
                isGranted = granted,
                onRequest = perm.request
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Continue button
        Button(
            onClick = onSetupComplete,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (allGranted) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = if (allGranted) "Start Cleaning" else "Continue Anyway",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (!allGranted) {
            Text(
                text = "Some features may not work without all permissions",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    icon: String,
    isGranted: Boolean,
    onRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isGranted)
                MaterialTheme.colorScheme.secondaryContainer
            else
                MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isGranted) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(text = if (isGranted) "\u2705" else icon, fontSize = 20.sp)
            }

            // Text
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Button
            if (!isGranted) {
                FilledTonalButton(
                    onClick = onRequest,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text("Enable", fontSize = 13.sp)
                }
            }
        }
    }
}

private fun buildPermissionList(
    context: Context,
    requestRuntime: (Array<String>) -> Unit,
    requestOverlay: () -> Unit,
    requestAccessibility: () -> Unit
): List<PermissionItem> {
    val list = mutableListOf<PermissionItem>()

    // 1. Notifications (Android 13+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        list.add(PermissionItem(
            id = "notifications",
            title = "Cleaning Reminders",
            description = "Get notified when your phone needs cleaning",
            icon = "\uD83D\uDD14",
            isGranted = { ctx -> hasPerm(ctx, Manifest.permission.POST_NOTIFICATIONS) },
            request = { requestRuntime(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) }
        ))
    }

    // 2. Storage
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        list.add(PermissionItem(
            id = "storage",
            title = "Storage Scanner",
            description = "Scan for junk files, duplicate photos and videos",
            icon = "\uD83D\uDCC1",
            isGranted = { ctx ->
                hasPerm(ctx, Manifest.permission.READ_MEDIA_IMAGES) &&
                        hasPerm(ctx, Manifest.permission.READ_MEDIA_VIDEO)
            },
            request = {
                requestRuntime(arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO
                ))
            }
        ))
    } else {
        list.add(PermissionItem(
            id = "storage",
            title = "Storage Scanner",
            description = "Scan for junk files, duplicate photos and videos",
            icon = "\uD83D\uDCC1",
            isGranted = { ctx -> hasPerm(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) },
            request = { requestRuntime(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)) }
        ))
    }

    // 3. Contacts
    list.add(PermissionItem(
        id = "contacts",
        title = "Contact Cleaner",
        description = "Find and merge duplicate contacts to free space",
        icon = "\uD83D\uDC64",
        isGranted = { ctx -> hasPerm(ctx, Manifest.permission.READ_CONTACTS) },
        request = { requestRuntime(arrayOf(Manifest.permission.READ_CONTACTS)) }
    ))

    // 4. Camera
    list.add(PermissionItem(
        id = "camera",
        title = "QR Scanner",
        description = "Scan QR codes and detect duplicate photos",
        icon = "\uD83D\uDCF7",
        isGranted = { ctx -> hasPerm(ctx, Manifest.permission.CAMERA) },
        request = { requestRuntime(arrayOf(Manifest.permission.CAMERA)) }
    ))

    // 5. Overlay
    list.add(PermissionItem(
        id = "overlay",
        title = "Quick Clean Widget",
        description = "Floating button for one-tap cleaning from any screen",
        icon = "\uD83D\uDCAB",
        isGranted = { ctx -> Settings.canDrawOverlays(ctx) },
        request = { requestOverlay() }
    ))

    // 6. Accessibility (hardest — last)
    list.add(PermissionItem(
        id = "accessibility",
        title = "Deep Clean",
        description = "Detect and stop battery-draining background apps",
        icon = "\u26A1",
        isGranted = { _ -> ScreenAccessibilityService.isAvailable() },
        request = { requestAccessibility() }
    ))

    return list
}

private fun hasPerm(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
