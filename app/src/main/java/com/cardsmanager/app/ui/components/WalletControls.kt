@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cardsmanager.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.input.pointer.pointerInput
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletDimens
import com.cardsmanager.app.ui.theme.WalletMotion
import com.cardsmanager.app.ui.theme.WalletShapes
import com.cardsmanager.app.ui.theme.WalletSpacing
import com.cardsmanager.app.ui.theme.rememberReduceMotion
import java.util.Locale

@Composable
fun WalletTextField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    multiline: Boolean = false,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    focusRequester: FocusRequester? = null,
    bringIntoViewRequester: BringIntoViewRequester? = null
) {
    val colors = LocalWalletColors.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val container by animateColorAsState(
        targetValue = when {
            !enabled -> colors.surfacePressed
            focused -> colors.surfaceHigh
            else -> colors.fieldFill
        },
        animationSpec = androidx.compose.animation.core.tween(140),
        label = "field-container"
    )
    val border by animateColorAsState(
        targetValue = when {
            error != null -> colors.danger
            focused -> colors.accent.copy(alpha = 0.72f)
            else -> Color.Transparent
        },
        animationSpec = androidx.compose.animation.core.tween(140),
        label = "field-border"
    )
    val labelColor = when {
        error != null -> colors.danger
        focused -> colors.accent
        else -> colors.textSecondary
    }

    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (bringIntoViewRequester != null) {
                    Modifier.bringIntoViewRequester(bringIntoViewRequester)
                } else {
                    Modifier
                }
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, color = labelColor, style = MaterialTheme.typography.labelMedium)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .semantics {
                    contentDescription = label
                    if (error != null) error(error)
                }
                .heightIn(min = if (multiline) 104.dp else WalletDimens.fieldHeight),
            enabled = enabled,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = if (enabled) colors.textPrimary else colors.textTertiary
            ),
            cursorBrush = SolidColor(colors.accent),
            singleLine = !multiline,
            minLines = if (multiline) 3 else 1,
            maxLines = if (multiline) 6 else 1,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            interactionSource = source,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (multiline) 104.dp else WalletDimens.fieldHeight)
                        .clip(WalletShapes.field)
                        .background(container)
                        .border(1.dp, border, WalletShapes.field)
                        .padding(horizontal = 15.dp, vertical = if (multiline) 14.dp else 15.dp),
                    verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = colors.textTertiary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        innerTextField()
                    }
                }
            }
        )
        if (error != null) {
            Text(
                error,
                color = colors.danger,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val colors = LocalWalletColors.current
    val reduceMotion = rememberReduceMotion()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 700f),
        label = "chip-press"
    )
    Box(
        modifier = modifier
            .heightIn(min = WalletDimens.touchTarget)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .selectable(
                selected = selected,
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics {
                stateDescription = if (selected) "已选择" else "未选择"
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .background(if (!enabled) colors.surfacePressed else if (selected) colors.accent else colors.surface)
                .border(
                    if (focused) 2.dp else WalletDimens.hairline,
                    when {
                        focused -> colors.accent
                        selected -> Color.Transparent
                        else -> colors.divider
                    },
                    CircleShape
                )
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (!enabled) colors.textTertiary else if (selected) colors.onAccent else colors.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                color = if (!enabled) colors.textTertiary else if (selected) colors.onAccent else colors.textPrimary,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun <T> SegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = LocalWalletColors.current
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val useVerticalLayout = fontScale >= 1.4f || maxWidth < 300.dp
        val container = Modifier
            .fillMaxWidth()
            .clip(WalletShapes.field)
            .background(colors.segmentedTrack)

        if (useVerticalLayout) {
            Column(
                modifier = container.padding(4.dp).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                options.forEach { (value, label) ->
                    SegmentOption(
                        label = label,
                        selected = value == selected,
                        enabled = enabled,
                        onClick = { onSelect(value) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = container.height(56.dp).padding(4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                options.forEach { (value, label) ->
                    SegmentOption(
                        label = label,
                        selected = value == selected,
                        enabled = enabled,
                        onClick = { onSelect(value) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWalletColors.current
    val source = remember(label) { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val selectedBackground by animateColorAsState(
        targetValue = if (selected) colors.surfaceHigh else Color.Transparent,
        animationSpec = androidx.compose.animation.core.tween(160),
        label = "segment-background"
    )
    Box(
        modifier = modifier
            .shadow(if (selected) WalletDimens.controlElevation else 0.dp, WalletShapes.small)
            .clip(WalletShapes.small)
            .background(selectedBackground)
            .border(
                width = when {
                    focused -> 2.dp
                    selected -> 0.dp
                    else -> 0.dp
                },
                color = when {
                    focused -> colors.accent
                    selected -> colors.divider
                    else -> Color.Transparent
                },
                shape = WalletShapes.small
            )
            .selectable(
                selected = selected,
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics { stateDescription = if (selected) "已选择" else "未选择" }
            .padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (!enabled) colors.textTertiary else colors.textPrimary,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun WalletSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null
) {
    val colors = LocalWalletColors.current
    val reduceMotion = rememberReduceMotion()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val hovered by source.collectIsHoveredAsState()
    val thumbSize = WalletSpacing.xl
    val trackWidth = WalletDimens.touchTarget
    val trackHeight = thumbSize + WalletSpacing.xxs
    val thumbInset = (trackHeight - thumbSize) / 2
    val track by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.surfacePressed,
        animationSpec = if (reduceMotion) snap() else WalletMotion.quickFade(),
        label = "switch-track"
    )
    val thumb by animateColorAsState(
        targetValue = if (checked) colors.onAccent else if (colors.dark) colors.textPrimary else colors.surfaceHigh,
        animationSpec = if (reduceMotion) snap() else WalletMotion.quickFade(),
        label = "switch-thumb-color"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) trackWidth - thumbSize - thumbInset else thumbInset,
        animationSpec = if (reduceMotion) snap() else WalletMotion.springy(),
        label = "switch-thumb"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (pressed && enabled && !reduceMotion) WalletMotion.PressedScale else 1f,
        animationSpec = if (reduceMotion) snap() else WalletMotion.springy(),
        label = "switch-press"
    )
    Box(
        modifier = modifier
            .size(width = WalletDimens.toolbarHeight, height = WalletDimens.touchTarget)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .hoverable(source, enabled = enabled)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
                stateDescription = if (checked) "已开启" else "已关闭"
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(width = trackWidth + WalletSpacing.xs, height = trackHeight + WalletSpacing.xs)
                .background(if ((hovered || pressed) && enabled) colors.accentSoft else Color.Transparent, CircleShape)
                .border(
                    if (focused) WalletDimens.controlElevation else 0.dp,
                    if (focused) colors.accent else Color.Transparent,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(width = trackWidth, height = trackHeight)
                    .background(track, CircleShape)
                    .border(WalletDimens.hairline, colors.divider, CircleShape)
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                        .size(thumbSize)
                        .graphicsLayer { scaleX = thumbScale; scaleY = thumbScale }
                        .shadow(
                            WalletDimens.controlElevation,
                            CircleShape,
                            ambientColor = colors.controlShadow,
                            spotColor = colors.controlShadow
                        )
                        .background(thumb, CircleShape)
                        .padding(WalletDimens.hairline)
                        .border(WalletDimens.hairline, colors.surfaceHigh.copy(alpha = 0.6f), CircleShape)
                )
            }
        }
    }
}

@Composable
fun WalletDialog(
    title: String,
    message: String?,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "取消",
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val colors = LocalWalletColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .imePadding()
        ) {
            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(onDismiss) { detectTapGestures(onTap = { onDismiss() }) }
            )
            val panelMaxHeight = maxHeight - WalletSpacing.xl * 2f
            GlassSurface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(WalletSpacing.xl)
                    .widthIn(max = WalletDimens.dialogMaxWidth)
                    .fillMaxWidth()
                    .heightIn(max = panelMaxHeight)
                    .testTag("wallet_dialog"),
                shape = WalletShapes.dialog,
                fill = colors.surface,
                elevation = WalletDimens.controlElevation,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Column(
                        modifier = Modifier.padding(
                            start = WalletSpacing.xl,
                            end = WalletSpacing.xl,
                            top = WalletSpacing.xl,
                            bottom = WalletSpacing.lg
                        ),
                        verticalArrangement = Arrangement.spacedBy(WalletSpacing.xs)
                    ) {
                        Text(
                            title,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().semantics { heading() }
                        )
                        if (!message.isNullOrBlank()) {
                            Text(
                                message,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        content()
                    }
                    Box(Modifier.fillMaxWidth().height(WalletDimens.hairline).background(colors.divider))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DialogTextButton(
                            text = dismissText,
                            color = colors.accent,
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss
                        )
                        Box(Modifier.width(WalletDimens.hairline).height(WalletDimens.touchTarget).background(colors.divider))
                        DialogTextButton(
                            text = confirmText,
                            color = when {
                                !confirmEnabled -> colors.textTertiary
                                destructive -> colors.danger
                                else -> colors.accent
                            },
                            enabled = confirmEnabled,
                            modifier = Modifier.weight(1f),
                            onClick = onConfirm
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogTextButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .heightIn(min = WalletDimens.touchTarget)
            .background(if (focused) color.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = text,
                onClick = onClick
            )
            .semantics {
                contentDescription = text
                role = Role.Button
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null
) {
    val colors = LocalWalletColors.current
    Column(
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(title.uppercase(Locale.ROOT), color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        if (supporting != null) {
            Text(supporting, color = colors.textTertiary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ListDivider(modifier: Modifier = Modifier, startPadding: Int = 16) {
    val colors = LocalWalletColors.current
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startPadding.dp)
            .height(WalletDimens.hairline)
            .background(colors.divider)
    )
}
