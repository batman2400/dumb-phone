package com.example.dumbphone.ui.onboarding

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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.data.permissions.PermissionStatus
import com.example.dumbphone.ui.theme.AlertRed
import com.example.dumbphone.ui.theme.HairlineGray
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoPrimaryButton
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MutedGray
import com.example.dumbphone.ui.theme.PureBlack
import com.example.dumbphone.ui.theme.PureWhite
import com.example.dumbphone.ui.theme.SoftWhite

private enum class PickerTab { FAVORITES, ESSENTIALS }

@Composable
fun OnboardingScreen(
    permissions: PermissionStatus,
    installedApps: List<AppInfo>,
    defaultEssentials: List<String>,
    showNotificationRow: Boolean,
    onRequestDefaultHome: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onComplete: (favorites: List<String>, essentials: List<String>) -> Unit,
    onSkip: () -> Unit,
) {
    val selectedFavorites = remember { mutableStateListOf<String>() }
    val selectedEssentials = remember { mutableStateListOf<String>() }
    var initializedDefaults by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(PickerTab.FAVORITES) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(defaultEssentials, installedApps) {
        if (!initializedDefaults && installedApps.isNotEmpty()) {
            selectedEssentials.clear()
            selectedEssentials.addAll(defaultEssentials.take(4))
            selectedFavorites.clear()
            selectedFavorites.addAll(defaultEssentials.take(6))
            initializedDefaults = true
        }
    }

    val filteredApps = remember(installedApps, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) installedApps
        else installedApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "DUMB PHONE",
                style = MonoTextStyles.SectionTitle.copy(color = PureWhite, fontSize = 14.sp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Setup permissions and your plain-text app lists. No icons. No clutter.",
                style = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 14.sp,
                    color = MutedGray,
                ),
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "STEP 1–3 · SYSTEM PERMISSIONS", style = MonoTextStyles.SectionTitle)
            Spacer(modifier = Modifier.height(10.dp))

            PermissionChecklistRow(
                step = "01",
                title = "Default Home App",
                subtitle = "Replaces your standard launcher",
                granted = permissions.isDefaultHome,
                onGrant = onRequestDefaultHome,
            )
            MonoHairlineDivider()
            PermissionChecklistRow(
                step = "02",
                title = "Usage Access",
                subtitle = "Detects non-essential apps during lockdown",
                granted = permissions.hasUsageAccess,
                onGrant = onRequestUsageAccess,
            )
            MonoHairlineDivider()
            PermissionChecklistRow(
                step = "03",
                title = "Display Over Other Apps",
                subtitle = "Blocks non-whitelisted apps instantly",
                granted = permissions.hasOverlayPermission,
                onGrant = onRequestOverlay,
            )

            if (showNotificationRow) {
                MonoHairlineDivider()
                PermissionChecklistRow(
                    step = "04",
                    title = "Notifications (Optional)",
                    subtitle = "Displays active lockdown timer status",
                    granted = permissions.hasNotificationPermission,
                    onGrant = onRequestNotifications,
                )
            }

            if (!permissions.allCoreGranted) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Core permissions are required before activating Dumb Phone Mode.",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
                    color = AlertRed,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
            Text(text = "STEP 4 · INITIAL APPS", style = MonoTextStyles.SectionTitle)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PickerTabChip(
                    label = "Favorites (${selectedFavorites.size}/6)",
                    selected = activeTab == PickerTab.FAVORITES,
                    onClick = { activeTab = PickerTab.FAVORITES },
                    modifier = Modifier.weight(1f),
                )
                PickerTabChip(
                    label = "Essentials (${selectedEssentials.size}/4)",
                    selected = activeTab == PickerTab.ESSENTIALS,
                    onClick = { activeTab = PickerTab.ESSENTIALS },
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineGray, RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Filter installed apps...",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = MutedGray,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    cursorBrush = SolidColor(PureWhite),
                    textStyle = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = PureWhite,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            filteredApps.forEach { app ->
                val isSelected = if (activeTab == PickerTab.FAVORITES) {
                    app.packageName in selectedFavorites
                } else {
                    app.packageName in selectedEssentials
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (activeTab == PickerTab.FAVORITES) {
                                if (isSelected) selectedFavorites.remove(app.packageName)
                                else if (selectedFavorites.size < 6) selectedFavorites.add(app.packageName)
                            } else {
                                if (isSelected) selectedEssentials.remove(app.packageName)
                                else if (selectedEssentials.size < 4) selectedEssentials.add(app.packageName)
                            }
                        }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = app.label,
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 16.sp,
                        color = if (isSelected) PureWhite else SoftWhite,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (isSelected) "[ SELECTED ]" else "[ + ]",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = if (isSelected) PureWhite else MutedGray,
                    )
                }
                MonoHairlineDivider()
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        MonoPrimaryButton(
            text = "[ ENTER LAUNCHER ]",
            onClick = {
                onComplete(selectedFavorites.toList(), selectedEssentials.toList())
            },
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MonoMutedTextButton(
                text = "Skip for now",
                onClick = onSkip,
            )
        }
    }
}

@Composable
private fun PermissionChecklistRow(
    step: String,
    title: String,
    subtitle: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onGrant)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = "$step · $title",
                fontFamily = FontFamily.SansSerif,
                fontSize = 15.sp,
                color = PureWhite,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                color = MutedGray,
            )
        }
        Text(
            text = if (granted) "[ GRANTED ]" else "[ GRANT ]",
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = if (granted) MutedGray else PureWhite,
        )
    }
}

@Composable
private fun PickerTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .border(1.dp, if (selected) PureWhite else HairlineGray, RoundedCornerShape(2.dp))
            .background(PureBlack)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = if (selected) PureWhite else MutedGray,
        )
    }
}
