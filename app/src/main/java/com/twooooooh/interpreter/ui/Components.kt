package com.twooooooh.interpreter.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.twooooooh.interpreter.domain.CipherLanguage
import com.twooooooh.interpreter.ui.theme.KeyTextStyle
import com.twooooooh.interpreter.ui.theme.Space

/** Slim title bar: the title on the left, icon actions on the right. */
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = if (navigation != null) Space.xs else Space.l, end = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigation?.invoke()
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

/** A 40dp icon button (the only kind of small action button the app uses). */
@Composable
fun IconAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Equal-width options in one rounded container; the selected one is filled. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageSwitcher(
    selected: CipherLanguage,
    onSelect: (CipherLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedControl(
        options = CipherLanguage.entries.map { it.displayName },
        selectedIndex = CipherLanguage.entries.indexOf(selected),
        onSelect = { onSelect(CipherLanguage.entries[it]) },
        modifier = modifier.fillMaxWidth(),
    )
}

/** Small rounded option (used for the output selector and the key bar). */
@Composable
fun Pill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .border(1.dp, if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** A flat card with a small caps label and icon actions on top, [content] below and an optional [footer]. */
@Composable
fun PaneCard(
    label: String,
    modifier: Modifier = Modifier,
    toolbar: @Composable RowScope.() -> Unit = {},
    footer: (@Composable () -> Unit)? = null,
    onResize: ((Float) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Box {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .padding(start = Space.l, end = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                toolbar()
            }
            content()
            footer?.invoke()
        }
        // grip in the bottom-right corner: hold it and drag up / down to make the box smaller / larger
        if (onResize != null) ResizeGrip(onDrag = onResize, modifier = Modifier.align(Alignment.BottomEnd))
      }
    }
}

/** Three small diagonal lines; dragging them vertically reports the dragged pixels. */
@Composable
fun ResizeGrip(onDrag: (Float) -> Unit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val currentOnDrag by rememberUpdatedState(onDrag)
    Box(
        modifier = modifier
            .size(44.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    currentOnDrag(dragAmount)
                }
            },
        contentAlignment = Alignment.BottomEnd,
    ) {
        Canvas(Modifier.padding(10.dp).size(14.dp)) {
            val w = size.width
            val h = size.height
            val stroke = 1.6.dp.toPx()
            drawLine(color, Offset(w * 0.40f, h), Offset(w, h * 0.40f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.72f, h), Offset(w, h * 0.72f), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

class MenuItem(
    val label: String,
    val checked: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/** The ⋮ button with a dropdown of [items]. */
@Composable
fun OverflowMenu(items: List<MenuItem>) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction(Icons.Default.MoreVert, "More options", onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (item in items) {
                val trailing: (@Composable () -> Unit)? =
                    if (item.checked) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null
                DropdownMenuItem(
                    text = { Text(item.label) },
                    enabled = item.enabled,
                    onClick = {
                        open = false
                        item.onClick()
                    },
                    trailingIcon = trailing,
                )
            }
        }
    }
}

/** A key shown as a small rounded chip. The primary key (used for encoding) is highlighted. */
@Composable
fun KeyChip(text: String, primary: Boolean, modifier: Modifier = Modifier) {
    val container = if (primary) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val content = if (primary) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .background(container, MaterialTheme.shapes.small)
            .padding(horizontal = Space.s, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = KeyTextStyle.copy(fontSize = 15.sp), color = content)
    }
}

/** The message bar at the bottom ("Copied", "Input cleared" …): swipe it left or right to dismiss it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        key(data) {
            val dismissState = rememberSwipeToDismissBoxState(
                confirmValueChange = { value ->
                    if (value != SwipeToDismissBoxValue.Settled) {
                        data.dismiss()
                        true
                    } else {
                        false
                    }
                },
            )
            SwipeToDismissBox(
                state = dismissState,
                backgroundContent = {},
                content = { Snackbar(snackbarData = data) },
            )
        }
    }
}
