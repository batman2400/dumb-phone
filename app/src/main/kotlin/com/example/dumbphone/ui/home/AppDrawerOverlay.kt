package com.example.dumbphone.ui.home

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dumbphone.data.apps.AppInfo
import com.example.dumbphone.ui.theme.MonoHairlineDivider
import com.example.dumbphone.ui.theme.MonoMutedTextButton
import com.example.dumbphone.ui.theme.MonoSearchField
import com.example.dumbphone.ui.theme.MonoTextStyles
import com.example.dumbphone.ui.theme.MonoTheme
import com.example.dumbphone.ui.theme.pressScale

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
    val palette = MonoTheme.colors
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
            .background(palette.background)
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
                style = MonoTextStyles.SectionTitle.copy(color = palette.foreground),
            )
            MonoMutedTextButton(
                text = "Close",
                onClick = onClose,
                textColor = palette.muted,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        MonoSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search apps...",
            focusRequester = focusRequester,
        )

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
                        Column(modifier = Modifier.animateItem()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = row.letter,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = palette.muted,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                            MonoHairlineDivider()
                        }
                    }

                    is DrawerRow.Item -> {
                        val interactionSource = remember { MutableInteractionSource() }
                        Text(
                            text = row.app.label,
                            style = MonoTextStyles.DrawerApp.copy(color = palette.foreground),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .pressScale(interactionSource, pressedScale = 0.985f)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onLaunchApp(row.app.packageName) },
                                )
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
                        color = palette.muted,
                    )
                }
            }
        }
    }
}
