package com.arun.kith.ui.caption

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Slider
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arun.kith.R
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.CaptionFont
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.ui.KithMotion
import kotlin.math.PI
import kotlin.math.abs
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

/**
 * Picks a pill and chrome colour that keep the caption readable: dark text gets
 * a light pill, light text keeps the familiar dark pill.
 */
internal fun captionPillColor(textColor: Color, editing: Boolean): Color {
    val darkText = textColor.luminance() < 0.4f
    return if (darkText) {
        Color.White.copy(alpha = if (editing) 0.92f else 0.86f)
    } else {
        Color.Black.copy(alpha = if (editing) 0.8f else 0.58f)
    }
}

internal fun captionChromeColor(textColor: Color): Color {
    return if (textColor.luminance() < 0.4f) Color(0xFF1A1A1A) else Color.White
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

        // While a gesture is in flight the caption is drawn from this local copy
        // at frame rate. Only the final value is handed back to the screen, so a
        // drag no longer recomposes the whole camera for every pointer sample.
        var renderedDesign by remember { mutableStateOf(design) }
        LaunchedEffect(design) {
            renderedDesign = design
        }
        val rendered = renderedDesign
        val latestOnDesignChange by rememberUpdatedState(onDesignChange)

        val interactionModifier = if (editable && !editing) {
            Modifier
                .pointerInput(parentWidthPx, parentHeightPx) {
                    if (parentWidthPx <= 0f || parentHeightPx <= 0f) return@pointerInput
                    detectCaptionGestures(
                        onTransform = { pan, zoom, rotation ->
                            renderedDesign = renderedDesign.copy(
                                x = (renderedDesign.x + pan.x / parentWidthPx).coerceIn(0f, 1f),
                                y = (renderedDesign.y + pan.y / parentHeightPx).coerceIn(0f, 1f),
                                scale = (renderedDesign.scale * zoom).coerceIn(0.6f, 2.2f),
                                rotation = renderedDesign.rotation + rotation
                            )
                        },
                        onGestureEnd = { wasTap ->
                            if (wasTap) {
                                onStartEditing()
                            } else {
                                latestOnDesignChange(renderedDesign.normalized())
                            }
                        }
                    )
                }
        } else {
            Modifier
        }

        val containerColor by animateColorAsState(
            targetValue = captionPillColor(rendered.colorArgb.let { Color(it.toInt()) }, editing),
            animationSpec = KithMotion.effects(),
            label = "kith-caption-container"
        )

        Surface(
            modifier = Modifier
                .widthIn(max = maxCaptionWidth)
                .heightIn(min = 48.dp)
                .layout { measurable, layerConstraints ->
                    val placeable = measurable.measure(layerConstraints)
                    val w = placeable.width.toFloat()
                    val h = placeable.height.toFloat()
                    val halfVisualW = (w * rendered.scale) / 2f
                    val halfVisualH = (h * rendered.scale) / 2f
                    val centerX = if (halfVisualW * 2f >= parentWidthPx) {
                        parentWidthPx / 2f
                    } else {
                        (rendered.x * parentWidthPx).coerceIn(halfVisualW, parentWidthPx - halfVisualW)
                    }
                    val centerY = if (halfVisualH * 2f >= parentHeightPx) {
                        parentHeightPx / 2f
                    } else {
                        (rendered.y * parentHeightPx).coerceIn(halfVisualH, parentHeightPx - halfVisualH)
                    }
                    val xPx = (centerX - w / 2f).roundToInt()
                    val yPx = (centerY - h / 2f).roundToInt()
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(xPx, yPx)
                    }
                }
                .graphicsLayer {
                    scaleX = rendered.scale
                    scaleY = rendered.scale
                    rotationZ = rendered.rotation
                }
                .clickable(enabled = editable && !editing, onClick = onStartEditing)
                .then(interactionModifier),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            contentColor = Color.White
        ) {
            CaptionContent(
                caption = caption,
                design = rendered,
                chromeColor = captionChromeColor(Color(rendered.colorArgb.toInt())),
                editing = editing,
                onCaptionChange = onCaptionChange,
                onDone = onDone,
                onRequestStyle = onRequestStyle,
                focusRequester = focusRequester
            )
        }
    }
}

/**
 * Transform detector with a real gesture end callback and tap detection.
 * The stock `detectTransformGestures` never tells you when the fingers lift,
 * which forced a state write on every single pointer sample.
 */
private suspend fun PointerInputScope.detectCaptionGestures(
    onTransform: (pan: Offset, zoom: Float, rotation: Float) -> Unit,
    onGestureEnd: (wasTap: Boolean) -> Unit
) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var pastTouchSlop = false
        val touchSlop = viewConfiguration.touchSlop
        var zoom = 1f
        var rotation = 0f
        var pan = Offset.Zero
        var canceled = false

        do {
            val event = awaitPointerEvent()
            canceled = event.changes.any { it.isConsumed }
            if (!canceled) {
                val zoomChange = event.calculateZoom()
                val rotationChange = event.calculateRotation()
                val panChange = event.calculatePan()

                if (!pastTouchSlop) {
                    zoom *= zoomChange
                    rotation += rotationChange
                    pan += panChange
                    val centroidSize = event.calculateCentroidSize(useCurrent = false)
                    val zoomMotion = abs(1 - zoom) * centroidSize
                    val rotationMotion = abs(rotation * PI.toFloat() * centroidSize / 180f)
                    val panMotion = pan.getDistance()
                    if (zoomMotion > touchSlop || rotationMotion > touchSlop || panMotion > touchSlop) {
                        pastTouchSlop = true
                    }
                }

                if (pastTouchSlop) {
                    if (zoomChange != 1f || rotationChange != 0f || panChange != Offset.Zero) {
                        onTransform(panChange, zoomChange, rotationChange)
                    }
                    event.changes.forEach { change ->
                        if (change.positionChanged()) change.consume()
                    }
                }
            }
        } while (!canceled && event.changes.any { it.pressed })

        onGestureEnd(!pastTouchSlop && !canceled)
    }
}

@Composable
private fun CaptionContent(
    caption: String,
    design: CaptionDesign,
    chromeColor: Color,
    editing: Boolean,
    onCaptionChange: (String) -> Unit,
    onDone: () -> Unit,
    onRequestStyle: () -> Unit,
    focusRequester: FocusRequester?
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val textColor = Color(design.colorArgb)
    var hasFocused by remember { mutableStateOf(false) }

    // A fresh edit must not inherit the focus flag from the previous one, or the
    // initial "not focused" callback would immediately close the editor again.
    LaunchedEffect(editing) {
        if (!editing) hasFocused = false
    }

    fun finishEditing() {
        hasFocused = false
        keyboardController?.hide()
        onDone()
    }

    Column(
        modifier = Modifier
            .animateContentSize(animationSpec = KithMotion.page())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (editing) {
            BasicTextField(
                value = caption,
                onValueChange = onCaptionChange,
                modifier = Modifier
                    .widthIn(min = 160.dp)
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
                            finishEditing()
                        }
                    },
                textStyle = captionTextStyle(
                    design,
                    textColor,
                    color = textColor
                ),
                cursorBrush = SolidColor(textColor),
                maxLines = MAX_CAPTION_LINES,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { finishEditing() }
                ),
                decorationBox = { innerTextField ->
                    if (caption.isEmpty()) {
                        Text(
                            text = "Write a caption",
                            style = captionTextStyle(
                                design,
                                textColor,
                                color = chromeColor.copy(alpha = 0.65f)
                            )
                        )
                    }
                    innerTextField()
                }
            )
        } else {
            if (caption.isBlank()) {
                Text(
                    text = "Add a caption",
                    style = captionTextStyle(
                        design,
                        chromeColor,
                        color = chromeColor.copy(alpha = 0.8f)
                    ),
                    maxLines = 1
                )
            } else {
                CaptionText(
                    text = caption,
                    design = design,
                    maxLines = MAX_CAPTION_LINES
                )
            }
        }

        AnimatedVisibility(
            visible = editing,
            enter = expandVertically(animationSpec = KithMotion.page()) + fadeIn(KithMotion.effects()),
            exit = shrinkVertically(animationSpec = KithMotion.page()) + fadeOut(KithMotion.effects())
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${caption.length}/${KithDomainRules.MAX_CAPTION_LENGTH}",
                    style = MaterialTheme.typography.labelSmall,
                    color = chromeColor.copy(alpha = 0.72f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(
                    onClick = {
                        hasFocused = false
                        keyboardController?.hide()
                        onRequestStyle()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Style", color = chromeColor)
                }
                TextButton(
                    onClick = { finishEditing() },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Done", color = chromeColor)
                }
            }
        }
    }
}

private const val MAX_CAPTION_LINES = 4

/**
 * Draws the caption twice when glow is on: a wide halo underneath and the crisp
 * text on top. The halo uses `matchParentSize` so the Box shrink-wraps to the
 * foreground text without forcing `fillMaxWidth` while keeping identical width.
 */
@Composable
private fun CaptionText(
    text: String,
    design: CaptionDesign,
    maxLines: Int,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start
) {
    val textColor = Color(design.colorArgb)
    val style = captionTextStyle(design, textColor, color = textColor)
    if (design.glow) {
        Box(modifier = modifier, propagateMinConstraints = true) {
            Text(
                text = text,
                style = style.copy(
                    color = textColor.copy(alpha = 0.85f),
                    shadow = Shadow(
                        color = textColor.copy(alpha = 0.9f),
                        offset = Offset.Zero,
                        blurRadius = 52f
                    )
                ),
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier.matchParentSize()
            )
            Text(
                text = text,
                style = style,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign
            )
        }
    } else {
        Text(
            text = text,
            style = style,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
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
                .verticalScroll(rememberScrollState())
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

            Text("Colour", style = MaterialTheme.typography.titleSmall)
            CaptionColorPicker(
                color = Color(design.colorArgb.toInt()),
                onColorChange = {
                    onDesignChange(
                        design.copy(colorArgb = it.toArgb().toLong() and 0xFFFFFFFFL)
                    )
                }
            )

            Text("Position", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NudgeButton(Icons.Rounded.ArrowBack, "Move left") {
                    onDesignChange(design.copy(x = (design.x - 0.06f).coerceIn(0.04f, 0.96f)))
                }
                NudgeButton(Icons.Rounded.ArrowForward, "Move right") {
                    onDesignChange(design.copy(x = (design.x + 0.06f).coerceIn(0.04f, 0.96f)))
                }
                NudgeButton(Icons.Rounded.KeyboardArrowUp, "Move up") {
                    onDesignChange(design.copy(y = (design.y - 0.06f).coerceIn(0.04f, 0.96f)))
                }
                NudgeButton(Icons.Rounded.KeyboardArrowDown, "Move down") {
                    onDesignChange(design.copy(y = (design.y + 0.06f).coerceIn(0.04f, 0.96f)))
                }
            }

            Text("Size", style = MaterialTheme.typography.titleSmall)
            ValueSlider(
                label = "Caption size",
                value = design.scale,
                valueRange = 0.6f..2.2f,
                display = "${(design.scale * 100).toInt()}%",
                onValueChange = { onDesignChange(design.copy(scale = it)) }
            )

            Text("Tilt", style = MaterialTheme.typography.titleSmall)
            ValueSlider(
                label = "Caption tilt",
                value = design.rotation,
                valueRange = 0f..360f,
                display = "${design.rotation.toInt()} deg",
                onValueChange = { onDesignChange(design.copy(rotation = it)) }
            )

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
                    .widthIn(min = 74.dp)
                    .heightIn(min = 78.dp)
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

/**
 * Three gradient bars (hue, saturation, brightness) plus a live preview swatch.
 * Each bar maps exactly to one HSV component, so the sliders never disagree with
 * the selected colour.
 */
@Composable
private fun CaptionColorPicker(
    color: Color,
    onColorChange: (Color) -> Unit
) {
    val hsv = remember(color) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }
    }
    val hue = hsv[0]
    val saturation = hsv[1]
    val brightness = hsv[2]

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Text(
                text = "Text colour",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        GradientSlider(
            label = "Hue",
            fraction = hue / 360f,
            brush = Brush.horizontalGradient(
                (0..12).map { Color.hsv(it * 30f, 1f, 1f) }
            ),
            onFractionChange = { fraction ->
                onColorChange(
                    Color.hsv(
                        fraction * 360f,
                        if (saturation < 0.08f) 1f else saturation,
                        if (brightness < 0.08f) 1f else brightness
                    )
                )
            }
        )

        GradientSlider(
            label = "Saturation",
            fraction = saturation,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.hsv(hue, 0f, brightness),
                    Color.hsv(hue, 1f, brightness)
                )
            ),
            onFractionChange = { fraction ->
                onColorChange(Color.hsv(hue, fraction, brightness))
            }
        )

        GradientSlider(
            label = "Brightness",
            fraction = brightness,
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Black,
                    Color.hsv(hue, if (saturation < 0.08f) 1f else saturation, 1f)
                )
            ),
            onFractionChange = { fraction ->
                onColorChange(
                    Color.hsv(hue, if (saturation < 0.08f) 1f else saturation, fraction)
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradientSlider(
    label: String,
    fraction: Float,
    brush: Brush,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Slider(
        value = fraction.coerceIn(0f, 1f),
        onValueChange = onFractionChange,
        valueRange = 0f..1f,
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        thumb = {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(
                        2.dp,
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        CircleShape
                    )
            )
        },
        track = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(brush)
            )
        }
    )
}


@Composable
private fun NudgeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp)
    ) {
        Icon(icon, contentDescription = label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ValueSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    display: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = label }
        )
        Text(
            text = display,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 44.dp)
        )
    }
}
