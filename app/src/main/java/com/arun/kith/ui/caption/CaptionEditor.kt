package com.arun.kith.ui.caption

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arun.kith.R
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.CaptionFont
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.ui.KithMotion
import kotlin.math.roundToInt

private data class CaptionFontSpec(
    val label: String,
    val group: String,
    val family: FontFamily,
    val weight: FontWeight,
    val italic: Boolean,
    val letterSpacing: Double
)

private fun specFor(font: CaptionFont): CaptionFontSpec = when (font) {
    CaptionFont.BLUSH -> CaptionFontSpec(
        "Blush", "Girly", FontFamily(Font(R.font.pacifico_regular)), FontWeight.Normal, false, 0.1
    )
    CaptionFont.BUBBLE -> CaptionFontSpec(
        "Bubble", "Girly", FontFamily(Font(R.font.great_vibes_regular)), FontWeight.Normal, false, 0.2
    )
    CaptionFont.SCRIPT -> CaptionFontSpec(
        "Script", "Girly", FontFamily(Font(R.font.dancing_script)), FontWeight.Normal, false, 0.1
    )
    CaptionFont.ROUNDED -> CaptionFontSpec(
        "Rounded", "Girly", FontFamily(Font(R.font.quicksand)), FontWeight.Medium, false, 0.3
    )
    CaptionFont.CLASSIC -> CaptionFontSpec(
        "Classic", "Neutral", FontFamily(Font(R.font.lora)), FontWeight.Normal, false, 0.0
    )
    CaptionFont.CLEAN -> CaptionFontSpec(
        "Clean", "Neutral", FontFamily(Font(R.font.inter)), FontWeight.Medium, false, 0.0
    )
    CaptionFont.TYPE -> CaptionFontSpec(
        "Type", "Neutral", FontFamily(Font(R.font.jetbrains_mono)), FontWeight.Normal, false, 0.0
    )
}

fun captionTextStyle(
    design: CaptionDesign,
    glowColor: Color,
    fontSize: Int = 22,
    color: Color = Color.Unspecified
): TextStyle {
    val spec = specFor(design.font)
    return TextStyle(
        color = color,
        fontFamily = spec.family,
        fontWeight = if (design.bold) FontWeight.Bold else spec.weight,
        fontStyle = if (design.italic || spec.italic) FontStyle.Italic else FontStyle.Normal,
        fontSize = fontSize.sp,
        lineHeight = (fontSize + 6).sp,
        letterSpacing = spec.letterSpacing.toFloat().sp,
        textDecoration = if (design.underline) TextDecoration.Underline else null,
        shadow = if (design.glow) {
            Shadow(
                color = glowColor.copy(alpha = 1f),
                offset = Offset.Zero,
                blurRadius = 36f
            )
        } else {
            null
        }
    )
}

@Composable
fun CaptionLayer(
    caption: String,
    design: CaptionDesign,
    editing: Boolean,
    editable: Boolean,
    onStartEditing: () -> Unit,
    onDone: () -> Unit,
    onCaptionChange: (String) -> Unit,
    onDesignChange: (CaptionDesign) -> Unit,
    onRequestStyle: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null
) {
    BoxWithConstraints(modifier = modifier) {
        val parentWidthPx = constraints.maxWidth.toFloat()
        val parentHeightPx = constraints.maxHeight.toFloat()
        val maxCaptionWidth = maxWidth * 0.86f
        val latestDesign by rememberUpdatedState(design)
        val latestOnDesignChange by rememberUpdatedState(onDesignChange)
        var layerSize by remember { mutableStateOf(IntSize.Zero) }

        val interactionModifier = if (editable && !editing) {
            Modifier
                .pointerInput(editable, editing) {
                    if (editable && !editing) {
                        detectTapGestures(onTap = { onStartEditing() })
                    }
                }
                .pointerInput(parentWidthPx, parentHeightPx) {
                    if (parentWidthPx <= 0f || parentHeightPx <= 0f) return@pointerInput
                    detectTransformGestures { _, pan, zoom, rotation ->
                        val current = latestDesign
                        latestOnDesignChange(
                            current.copy(
                                x = current.x + pan.x / parentWidthPx,
                                y = current.y + pan.y / parentHeightPx,
                                scale = current.scale * zoom,
                                rotation = current.rotation + rotation
                            ).normalized()
                        )
                    }
                }
        } else {
            Modifier
        }

        val containerColor by animateColorAsState(
            targetValue = Color.Black.copy(alpha = if (editing) 0.8f else 0.58f),
            animationSpec = KithMotion.effects(),
            label = "kith-caption-container"
        )

        Surface(
            modifier = Modifier
                .widthIn(max = maxCaptionWidth)
                .heightIn(min = 48.dp)
                .onSizeChanged { layerSize = it }
                .offset {
                    val scaledWidth = layerSize.width * design.scale
                    val scaledHeight = layerSize.height * design.scale
                    val maxOffsetX = (parentWidthPx - scaledWidth).coerceAtLeast(0f)
                    val maxOffsetY = (parentHeightPx - scaledHeight).coerceAtLeast(0f)
                    IntOffset(
                        x = (design.x * parentWidthPx - scaledWidth / 2f)
                            .coerceIn(0f, maxOffsetX)
                            .roundToInt(),
                        y = (design.y * parentHeightPx - scaledHeight / 2f)
                            .coerceIn(0f, maxOffsetY)
                            .roundToInt()
                    )
                }
                .graphicsLayer {
                    scaleX = design.scale
                    scaleY = design.scale
                    rotationZ = design.rotation
                }
                .clickable(enabled = editable && !editing, onClick = onStartEditing)
                .then(interactionModifier),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            contentColor = Color.White
        ) {
            CaptionContent(
                caption = caption,
                design = design,
                editing = editing,
                onCaptionChange = onCaptionChange,
                onDone = onDone,
                onRequestStyle = onRequestStyle,
                focusRequester = focusRequester
            )
        }
    }
}

@Composable
private fun CaptionContent(
    caption: String,
    design: CaptionDesign,
    editing: Boolean,
    onCaptionChange: (String) -> Unit,
    onDone: () -> Unit,
    onRequestStyle: () -> Unit,
    focusRequester: FocusRequester?
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val glowColor = MaterialTheme.colorScheme.primary
    var hasFocused by remember { mutableStateOf(false) }

    // A fresh edit must not inherit the focus flag from the previous one, or the
    // initial "not focused" callback would immediately close the editor again.
    LaunchedEffect(editing) {
        if (!editing) hasFocused = false
    }

    Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (editing) {
            BasicTextField(
                value = caption,
                onValueChange = onCaptionChange,
                modifier = Modifier
                    .widthIn(min = 140.dp)
                    .then(
                        if (focusRequester != null) {
                            Modifier.focusRequester(focusRequester)
                        } else {
                            Modifier
                        }
                    )
                    .onFocusChanged { state ->
                        if (state.isFocused) {
                            hasFocused = true
                        } else if (hasFocused) {
                            onDone()
                        }
                    },
                textStyle = captionTextStyle(
                    design,
                    glowColor,
                    color = Color.White
                ),
                cursorBrush = SolidColor(glowColor),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                        onDone()
                    }
                ),
                decorationBox = { innerTextField ->
                    if (caption.isEmpty()) {
                        Text(
                            text = "Write a caption",
                            style = captionTextStyle(
                                design,
                                glowColor,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        )
                    }
                    innerTextField()
                }
            )
        } else {
            CaptionText(
                text = caption.ifBlank { "Add a caption" },
                design = design,
                glowColor = glowColor,
                maxLines = 3
            )
        }

        AnimatedVisibility(
            visible = editing,
            enter = expandVertically(animationSpec = KithMotion.spatial()),
            exit = shrinkVertically(animationSpec = KithMotion.spatial())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${caption.length}/${KithDomainRules.MAX_CAPTION_LENGTH}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onRequestStyle) {
                        Text("Style", color = Color.White)
                    }
                    TextButton(onClick = {
                        keyboardController?.hide()
                        onDone()
                    }) {
                        Text("Done", color = Color.White)
                    }
                }
            }
        }
    }
}

/**
 * Draws the caption twice when glow is on: a wide, coloured halo underneath and
 * the crisp white text on top. One text shadow alone is too faint at phone size.
 */
@Composable
private fun CaptionText(
    text: String,
    design: CaptionDesign,
    glowColor: Color,
    maxLines: Int,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start
) {
    val style = captionTextStyle(design, glowColor, color = Color.White)
    if (design.glow) {
        Box(modifier) {
            Text(
                text = text,
                style = style.copy(
                    color = glowColor.copy(alpha = 0.85f),
                    shadow = Shadow(
                        color = glowColor.copy(alpha = 0.9f),
                        offset = Offset.Zero,
                        blurRadius = 52f
                    )
                ),
                maxLines = maxLines,
                textAlign = textAlign
            )
            Text(
                text = text,
                style = style,
                maxLines = maxLines,
                textAlign = textAlign
            )
        }
    } else {
        Text(
            text = text,
            style = style,
            maxLines = maxLines,
            textAlign = textAlign,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptionStyleSheet(
    caption: String,
    design: CaptionDesign,
    onDesignChange: (CaptionDesign) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Caption style", style = MaterialTheme.typography.headlineSmall)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                shape = MaterialTheme.shapes.large,
                color = Color(0xFF111018)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    CaptionText(
                        text = caption.ifBlank { "Your caption" },
                        design = design,
                        glowColor = MaterialTheme.colorScheme.primary,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Text("Girly", style = MaterialTheme.typography.titleSmall)
            FontRow(
                fonts = listOf(
                    CaptionFont.BLUSH,
                    CaptionFont.BUBBLE,
                    CaptionFont.SCRIPT,
                    CaptionFont.ROUNDED
                ),
                selected = design.font,
                onSelect = { onDesignChange(design.copy(font = it)) }
            )

            Text("Neutral", style = MaterialTheme.typography.titleSmall)
            FontRow(
                fonts = listOf(CaptionFont.CLASSIC, CaptionFont.CLEAN, CaptionFont.TYPE),
                selected = design.font,
                onSelect = { onDesignChange(design.copy(font = it)) }
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = design.bold,
                    onClick = { onDesignChange(design.copy(bold = !design.bold)) },
                    label = { Text("Bold") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.FormatBold,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                FilterChip(
                    selected = design.italic,
                    onClick = { onDesignChange(design.copy(italic = !design.italic)) },
                    label = { Text("Italic") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.FormatItalic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                FilterChip(
                    selected = design.underline,
                    onClick = { onDesignChange(design.copy(underline = !design.underline)) },
                    label = { Text("Underline") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.FormatUnderlined,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
                FilterChip(
                    selected = design.glow,
                    onClick = { onDesignChange(design.copy(glow = !design.glow)) },
                    label = { Text("Glow") },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }

            Text(
                text = "Drag the caption to move it. Pinch to resize. Twist to tilt.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FontRow(
    fonts: List<CaptionFont>,
    selected: CaptionFont,
    onSelect: (CaptionFont) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(fonts, key = { it.name }) { font ->
            val spec = specFor(font)
            val selectedStyle = captionTextStyle(
                CaptionDesign(font = font),
                MaterialTheme.colorScheme.primary,
                fontSize = 25,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                modifier = Modifier
                    .width(74.dp)
                    .height(78.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .then(
                        if (selected == font) {
                            Modifier.border(
                                2.dp,
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.shapes.medium
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelect(font) },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Aa", style = selectedStyle, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = spec.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
