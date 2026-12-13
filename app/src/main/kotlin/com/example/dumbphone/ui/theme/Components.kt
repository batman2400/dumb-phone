package com.example.dumbphone.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val MonoButtonShape = RoundedCornerShape(8.dp)
val MonoCardShape = RoundedCornerShape(10.dp)
val MonoPillShape = RoundedCornerShape(6.dp)

@Composable
fun MonoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = MonoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = if (enabled) palette.foreground else palette.hairline,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "primaryBtnBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled) palette.background else palette.muted,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "primaryBtnFg",
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MonoButtonShape,
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor,
            disabledContentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .pressScale(interactionSource, enabled = enabled),
    ) {
        Text(
            text = text,
            color = contentColor,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
fun MonoOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color = MonoTheme.colors.foreground,
    textColor: Color = MonoTheme.colors.foreground,
    enabled: Boolean = true,
) {
    val palette = MonoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val resolvedBorder by animateColorAsState(
        targetValue = if (enabled) borderColor else palette.hairline,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "outlinedBtnBorder",
    )
    val resolvedText by animateColorAsState(
        targetValue = if (enabled) textColor else palette.muted,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "outlinedBtnText",
    )

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MonoButtonShape,
        border = BorderStroke(1.dp, resolvedBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = palette.background,
            contentColor = resolvedText,
            disabledContentColor = resolvedText,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .height(50.dp)
            .pressScale(interactionSource, enabled = enabled),
    ) {
        Text(
            text = text,
            color = resolvedText,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
fun MonoMutedTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = MonoTheme.colors.muted,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val animatedColor by animateColorAsState(
        targetValue = textColor,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "mutedBtnText",
    )

    TextButton(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MonoPillShape,
        colors = ButtonDefaults.textButtonColors(contentColor = animatedColor),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier.pressScale(interactionSource, pressedScale = 0.96f),
    ) {
        Text(
            text = text,
            color = animatedColor,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
fun MonoHairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = MonoTheme.colors.hairline,
    )
}

@Composable
fun MonoPill(
    text: String,
    modifier: Modifier = Modifier,
    borderColor: Color = MonoTheme.colors.hairline,
    textColor: Color = MonoTheme.colors.muted,
    backgroundColor: Color = MonoTheme.colors.surfaceSubtle,
    onClick: (() -> Unit)? = null,
) {
    val animatedBorder by animateColorAsState(
        targetValue = borderColor,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "pillBorder",
    )
    val animatedText by animateColorAsState(
        targetValue = textColor,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "pillText",
    )
    val animatedBg by animateColorAsState(
        targetValue = backgroundColor,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "pillBg",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val baseMod = modifier
        .clip(MonoPillShape)
        .background(animatedBg, MonoPillShape)
        .border(1.dp, animatedBorder, MonoPillShape)
    val finalMod = if (onClick != null) {
        baseMod
            .pressScale(interactionSource, pressedScale = 0.96f)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    } else {
        baseMod
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = finalMod.padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MonoTextStyles.CounterSmall.copy(color = animatedText),
        )
    }
}

@Composable
fun MonoSelectableCard(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val palette = MonoTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val borderColor by animateColorAsState(
        targetValue = if (selected) palette.foreground else palette.hairline,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "cardBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.surfaceSubtle else palette.background,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "cardBg",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) 1.5.dp else 1.dp,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "cardBorderWidth",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .pressScale(interactionSource)
            .clip(MonoCardShape)
            .background(bgColor, MonoCardShape)
            .border(borderWidth, borderColor, MonoCardShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun MonoCheckIndicator(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = MonoTheme.colors
    val fillColor by animateColorAsState(
        targetValue = if (checked) palette.foreground else Color.Transparent,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "checkFill",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) palette.foreground else palette.hairline,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "checkBorder",
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(MonoMotion.DurationStandard, easing = MonoMotion.EaseOut),
        label = "checkStroke",
    )
    val strokeColor = palette.background

    Canvas(modifier = modifier.size(20.dp)) {
        val radius = 5.dp.toPx()
        drawRoundRect(
            color = fillColor,
            cornerRadius = CornerRadius(radius, radius),
        )
        drawRoundRect(
            color = borderColor,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 1.4.dp.toPx()),
        )
        if (checkProgress > 0.01f) {
            val fullPath = Path().apply {
                moveTo(size.width * 0.27f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.69f)
                lineTo(size.width * 0.74f, size.height * 0.34f)
            }
            val measure = PathMeasure()
            measure.setPath(fullPath, false)
            val partial = Path()
            measure.getSegment(0f, measure.length * checkProgress, partial, true)
            drawPath(
                path = partial,
                color = strokeColor,
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
fun MonoTogglePill(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = MonoTheme.colors
    val trackColor by animateColorAsState(
        targetValue = if (checked) palette.foreground else palette.surfaceSubtle,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "toggleTrack",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) palette.foreground else palette.hairline,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "toggleBorder",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) palette.background else palette.muted,
        animationSpec = tween(MonoMotion.DurationQuick),
        label = "toggleThumb",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 2.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "toggleThumbOffset",
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .width(44.dp)
            .height(24.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, borderColor, CircleShape),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(18.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

@Composable
fun MonoSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    val palette = MonoTheme.colors

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(MonoButtonShape)
            .background(palette.surfaceSubtle, MonoButtonShape)
            .border(1.dp, palette.hairline, MonoButtonShape)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        MonoSearchIcon(color = palette.muted)
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    color = palette.muted,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(palette.foreground),
                textStyle = TextStyle(
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 15.sp,
                    color = palette.foreground,
                ),
                modifier = if (focusRequester != null) {
                    Modifier.fillMaxWidth().focusRequester(focusRequester)
                } else {
                    Modifier.fillMaxWidth()
                },
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(tween(MonoMotion.DurationQuick)) + scaleIn(initialScale = 0.8f),
            exit = fadeOut(tween(MonoMotion.DurationQuick)) + scaleOut(targetScale = 0.8f),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
            ) {
                MonoCloseIcon(color = palette.muted)
            }
        }
    }
}

@Composable
fun MonoSearchIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(16.dp)) {
        val stroke = 1.5.dp.toPx()
        val radius = size.minDimension * 0.31f
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(
            color = color,
            radius = radius,
            center = center,
            style = Stroke(width = stroke),
        )
        drawLine(
            color = color,
            start = Offset(center.x + radius * 0.72f, center.y + radius * 0.72f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun MonoCloseIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(12.dp)) {
        val stroke = 1.5.dp.toPx()
        val inset = size.minDimension * 0.2f
        drawLine(
            color = color,
            start = Offset(inset, inset),
            end = Offset(size.width - inset, size.height - inset),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width - inset, inset),
            end = Offset(inset, size.height - inset),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun MonoBackArrowIcon(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(16.dp)) {
        val stroke = 1.6.dp.toPx()
        val midY = size.height * 0.5f
        val leftX = size.width * 0.2f
        val rightX = size.width * 0.82f
        val head = size.height * 0.26f
        drawLine(
            color = color,
            start = Offset(rightX, midY),
            end = Offset(leftX, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(leftX + head, midY - head),
            end = Offset(leftX, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(leftX + head, midY + head),
            end = Offset(leftX, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun MonoBrandEmblem(
    color: Color,
    @Suppress("UNUSED_PARAMETER") mutedColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(56.dp)) {
        val logoHeight = size.height * 0.92f
        val logoWidth = logoHeight * (294f / 628f)
        val left = (size.width - logoWidth) / 2f
        val top = (size.height - logoHeight) / 2f

        val cornerRadius = logoWidth * (17f / 294f)
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(logoWidth, logoWidth),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
        )

        val dotRadius = logoWidth * (37f / 294f)
        val pitch = logoWidth * (110f / 294f)
        val gapBelowScreen = logoWidth * (41f / 294f)
        val firstCx = left + dotRadius
        val firstCy = top + logoWidth + gapBelowScreen + dotRadius

        for (row in 0 until 3) {
            for (col in 0 until 3) {
                drawCircle(
                    color = color,
                    radius = dotRadius,
                    center = Offset(
                        x = firstCx + col * pitch,
                        y = firstCy + row * pitch,
                    ),
                )
            }
        }
    }
}
