package com.example.dumbphone.ui.locked

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.dumbphone.ui.theme.HairlineGray
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MutedGray
import com.example.dumbphone.ui.theme.PureBlack
import com.example.dumbphone.ui.theme.PureWhite

@Composable
fun TemporaryPassPickerScreen(
    eligibleApps: List<AppInfo>,
    hasFreeTempPass: Boolean,
    remainingPassesToday: Int,
    onSelectApp: (AppInfo) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    var query by remember { mutableStateOf("") }

    val filtered = remember(eligibleApps, query) {
        val q = query.trim()
        if (q.isEmpty()) eligibleApps
        else eligibleApps.filter { it.label.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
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
                style = MonoTextStyles.SectionTitle.copy(color = PureWhite),
            )
            MonoMutedTextButton(
                text = "[ Close ]",
                onClick = onClose,
                textColor = MutedGray,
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
            color = MutedGray,
        )

        Spacer(modifier = Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, HairlineGray, RoundedCornerShape(2.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Search allowed pass apps...",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    color = MutedGray,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                cursorBrush = SolidColor(PureWhite),
                textStyle = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    color = PureWhite,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        val badgeLabel = if (hasFreeTempPass) "[ FREE 5m ]" else "[ 1 AD · 5m ]"
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(filtered, key = { it.packageName }) { app ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectApp(app) }
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = app.label,
                        style = MonoTextStyles.DrawerApp,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Text(
                        text = badgeLabel,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = if (hasFreeTempPass) PureWhite else MutedGray,
                    )
                }
                MonoHairlineDivider()
            }
        }
    }
}
