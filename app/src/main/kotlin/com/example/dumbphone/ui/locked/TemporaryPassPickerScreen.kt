package com.example.dumbphone.ui.locked

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoPill
import com.example.dumbphone.ui.theme.MonoSearchField
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MonoTheme
import com.example.dumbphone.ui.theme.pressScale

@Composable
fun TemporaryPassPickerScreen(
    eligibleApps: List<AppInfo>,
    hasFreeTempPass: Boolean,
    remainingPassesToday: Int,
    onSelectApp: (AppInfo) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val palette = MonoTheme.colors
    var query by remember { mutableStateOf("") }

    val filtered = remember(eligibleApps, query) {
        val q = query.trim()
        if (q.isEmpty()) eligibleApps
        else eligibleApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "TEMPORARY APP PASS · 5 MIN",
                style = MonoTextStyles.SectionTitle.copy(color = palette.foreground),
            )
            MonoMutedTextButton(
                text = "Close",
                onClick = onClose,
                textColor = palette.muted,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        val infoText = if (hasFreeTempPass) {
            "First emergency pass today is free (5 min). Subsequent passes cost 1 ad each. Settings and Play Store stay blocked."
        } else {
            "Free pass used today. Pick an app to unlock for 5 min with 1 ad ($remainingPassesToday left today)."
        }
        Text(
            text = infoText,
            fontFamily = FontFamily.SansSerif,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = palette.muted,
        )

        Spacer(modifier = Modifier.height(14.dp))
        MonoSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search allowed pass apps...",
        )

        Spacer(modifier = Modifier.height(12.dp))

        val badgeLabel = if (hasFreeTempPass) "Free · 5m" else "1 Ad · 5m"
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filtered, key = { it.packageName }) { app ->
                val interactionSource = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .pressScale(interactionSource, pressedScale = 0.985f)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelectApp(app) },
                        )
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = app.label,
                        style = MonoTextStyles.DrawerApp.copy(color = palette.foreground),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                    )
                    MonoPill(
                        text = badgeLabel,
                        borderColor = if (hasFreeTempPass) palette.foreground else palette.hairline,
                        textColor = if (hasFreeTempPass) palette.foreground else palette.muted,
                    )
                }
                MonoHairlineDivider()
            }
        }
    }
}
