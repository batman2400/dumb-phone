package com.example.dumbphone.ui.home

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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

private sealed interface DrawerRow {
    data class Header(val letter: String) : DrawerRow
    data class Item(val app: AppInfo) : DrawerRow
}

@Composable
fun AppDrawerOverlay(
    apps: List<AppInfo>,
    onLaunchApp: (String) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    val rows = remember(apps, query) {
        val q = query.trim()
        val filtered = if (q.isEmpty()) {
            apps
        } else {
            apps.filter { it.label.contains(q, ignoreCase = true) }
        }
        buildList {
            var lastHeader = ""
            for (app in filtered) {
                val firstChar = app.label.firstOrNull()?.uppercaseChar()?.let {
                    if (it.isLetter()) it.toString() else "#"
                } ?: "#"
                if (firstChar != lastHeader) {
                    lastHeader = firstChar
                    add(DrawerRow.Header(firstChar))
                }
                add(DrawerRow.Item(app))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ALL APPS",
                style = MonoTextStyles.SectionTitle.copy(color = PureWhite),
            )
            MonoMutedTextButton(
                text = "[ Close ]",
                onClick = onClose,
                textColor = MutedGray,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, PureWhite, RoundedCornerShape(2.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Search apps...",
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 16.sp,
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
                    fontSize = 16.sp,
                    color = PureWhite,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
        ) {
            items(
                items = rows,
                key = { row ->
                    when (row) {
                        is DrawerRow.Header -> "h_${row.letter}"
                        is DrawerRow.Item -> "a_${row.app.packageName}"
                    }
                },
            ) { row ->
                when (row) {
                    is DrawerRow.Header -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = row.letter,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = MutedGray,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        MonoHairlineDivider()
                    }
                    is DrawerRow.Item -> {
                        Text(
                            text = row.app.label,
                            style = MonoTextStyles.DrawerApp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onLaunchApp(row.app.packageName) }
                                .padding(vertical = 13.dp),
                        )
                    }
                }
            }
            if (rows.isEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "No matching apps",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        color = MutedGray,
                    )
                }
            }
        }
    }
}
