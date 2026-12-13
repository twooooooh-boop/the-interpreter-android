package com.twooooooh.interpreter.ui.interpreter

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.twooooooh.interpreter.data.LayoutMode
import com.twooooooh.interpreter.domain.CipherLanguage
import com.twooooooh.interpreter.domain.CipherTables
import com.twooooooh.interpreter.domain.Interpreter
import com.twooooooh.interpreter.domain.KeymapState
import com.twooooooh.interpreter.domain.Letters
import com.twooooooh.interpreter.domain.Mode
import com.twooooooh.interpreter.ui.AppTopBar
import com.twooooooh.interpreter.ui.IconAction
import com.twooooooh.interpreter.ui.LanguageSwitcher
import com.twooooooh.interpreter.ui.MenuItem
import com.twooooooh.interpreter.ui.OverflowMenu
import com.twooooooh.interpreter.ui.PaneCard
import com.twooooooh.interpreter.ui.Pill
import com.twooooooh.interpreter.ui.theme.CipherTextStyle
import com.twooooooh.interpreter.ui.theme.KeyTextStyle
import com.twooooooh.interpreter.ui.theme.Space
import kotlinx.coroutines.launch

// Which output is shown: a key index (0, 1, 2 …) or one of these special views.
private const val VIEW_WORDS = -4    // Interpret: word by word, other meanings of a key faded under the letter
private const val VIEW_NORMAL = -3   // Interpret: plain decoded text
private const val VIEW_ALL = -2

private data class ViewChip(val view: Int, val label: String)

/** One output of a "Key n" pill; [number] is the key number shown to the user (Key 1 = 1). */
private class KeyOutput(val chip: String, val title: String, val text: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterpreterScreen(
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: InterpreterViewModel = viewModel(),
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val keymap by viewModel.keymap.collectAsStateWithLifecycle()
    val layoutMode by viewModel.layoutMode.collectAsStateWithLifecycle()
    val interpret = mode == Mode.INTERPRET
    val imeVisible = WindowInsets.isImeVisible

    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var inputFocused by remember { mutableStateOf(false) }
    val input = field.text
    val tables = remember(keymap, language) { keymap.tables(language) }

    // One output per key number (Key 1, Key 2 …) in BOTH modes:
    //  Reverse:   the text encoded with every letter's n-th key.
    //  Interpret: the text decoded as if it was written with every letter's n-th key (decoded text).
    val keyOutputs = remember(input, mode, tables) {
        if (interpret) {
            Interpreter.readings(input, tables).mapIndexed { i, r -> KeyOutput("${i + 1}", "${i + 1} · ${r.caption}", r.text) }
        } else {
            Interpreter.allVariants(input, tables).mapIndexed { i, text -> KeyOutput("${i + 1}", "KEY ${i + 1}", text) }
        }
    }
    val normalText = remember(input, mode, tables) { if (interpret) Interpreter.decode(input, tables) else "" }
    // Interpret: does any symbol of the input stand for more than one letter?
    val ambiguous = remember(input, mode, tables) { interpret && Interpreter.hasAmbiguity(input, tables) }

    var selection by rememberSaveable(mode) { mutableStateOf(if (interpret) VIEW_WORDS else 0) }

    val chips = remember(ambiguous, interpret, keyOutputs) {
        buildList<ViewChip> {
            if (interpret && ambiguous) add(ViewChip(VIEW_WORDS, "Words"))
            if (ambiguous || keyOutputs.size > 1) {
                keyOutputs.forEachIndexed { i, out -> add(ViewChip(i, out.chip)) }
                if (keyOutputs.size > 1) add(ViewChip(VIEW_ALL, "All"))
            }
        }
    }
    val view = when {
        chips.isEmpty() -> if (interpret) VIEW_NORMAL else 0
        chips.any { it.view == selection } -> selection
        else -> chips.first().view
    }

    val wordLayout = remember(input, tables, view, interpret) {
        if (interpret && view == VIEW_WORDS) Interpreter.readWords(input, tables) else null
    }
    val cards = remember(keyOutputs) { keyOutputs.map { it.title to it.text } }
    val output = when (view) {
        VIEW_WORDS, VIEW_NORMAL -> normalText
        VIEW_ALL -> cards.joinToString("\n\n") { it.second }
        else -> keyOutputs.getOrNull(view)?.text.orEmpty()
    }

    val outputLabel = when {
        view == VIEW_ALL -> "ALL ${cards.size} OUTPUTS"
        interpret -> "NORMAL TEXT"
        else -> "ENCODED"
    }

    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    // ---- editing helpers (cursor aware) ------------------------------------------------------
    fun insertText(text: String) {
        val start = minOf(field.selection.start, field.selection.end)
        val end = maxOf(field.selection.start, field.selection.end)
        field = TextFieldValue(field.text.replaceRange(start, end, text), TextRange(start + text.length))
    }

    fun clearWithUndo() {
        val previous = field
        field = TextFieldValue("")
        scope.launch {
            val result = snackbar.showSnackbar("Input cleared", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) field = previous
        }
    }

    suspend fun saveNow(onNeedFolder: () -> Unit) {
        when (val outcome = viewModel.save(input)) {
            is SaveOutcome.Saved -> snackbar.showSnackbar("Saved to ${outcome.where}")
            SaveOutcome.NeedsFolder -> onNeedFolder()
            SaveOutcome.Failed -> snackbar.showSnackbar("Could not save. Pick the folder again in the Saves tab.")
        }
    }

    // First save (or lost access): ask where sessions should be stored, then save.
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) {
            scope.launch { snackbar.showSnackbar("No folder chosen - nothing was saved") }
        } else {
            viewModel.setSaveFolder(uri)
            scope.launch { saveNow(onNeedFolder = {}) }
        }
    }

    fun copy(text: String, message: String) {
        clipboard.setText(AnnotatedString(text))
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun useOutputAsInput() {
        val text = output
        // decoded text goes back in as Reverse input; encoded output goes in as Interpret input
        viewModel.setMode(if (interpret) Mode.REVERSE else Mode.INTERPRET)
        field = TextFieldValue(text, TextRange(text.length))
    }

    // ---- layout ------------------------------------------------------------------------------
    // Box sizes are fractions of the free space; dragging the grip in a box's bottom-right corner changes them.
    var stackedSplit by rememberSaveable { mutableStateOf(0.42f) }   // share of the input box (stacked layout)
    var splitInput by rememberSaveable { mutableStateOf(1f) }
    var splitOutput by rememberSaveable { mutableStateOf(1f) }
    val pxPerDp = LocalDensity.current.density

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val split = when (layoutMode) {
            LayoutMode.AUTO -> maxWidth >= 600.dp
            LayoutMode.SIDE_BY_SIDE -> true
            LayoutMode.STACKED -> false
        }
        val textStyle = if (split) CipherTextStyle.copy(fontSize = 16.sp, lineHeight = 24.sp) else CipherTextStyle
        val outputStyle = if (split) CipherTextStyle.copy(fontSize = 17.sp, lineHeight = 26.sp)
        else CipherTextStyle.copy(fontSize = 21.sp, lineHeight = 32.sp)

        val inputPane: @Composable (Modifier, (Float) -> Unit) -> Unit = { paneModifier, resize ->
            InputPane(
                interpret = interpret,
                value = field,
                onValueChange = { field = it },
                onFocusChange = { inputFocused = it },
                tables = tables,
                textStyle = textStyle,
                onPaste = { clipboard.getText()?.text?.let { insertText(it) } },
                onClear = { clearWithUndo() },
                onResize = resize,
                modifier = paneModifier,
            )
        }
        val outputPane: @Composable (Modifier, (Float) -> Unit) -> Unit = { paneModifier, resize ->
            OutputPane(
                label = outputLabel,
                chips = chips,
                view = view,
                onSelectView = { selection = it },
                output = output,
                wordLayout = wordLayout,
                cards = cards,
                textStyle = outputStyle,
                onCopy = { text, message -> copy(text, message) },
                onUseAsInput = { useOutputAsInput() },
                onResize = resize,
                modifier = paneModifier,
            )
        }

        Column(Modifier.fillMaxSize()) {
            AppTopBar("Interpreter") {
                IconAction(
                    icon = Icons.Default.Save,
                    description = "Save session",
                    onClick = { scope.launch { saveNow { folderLauncher.launch(null) } } },
                    enabled = input.isNotBlank(),
                )
                OverflowMenu(
                    listOf(
                        MenuItem("Layout: automatic", layoutMode == LayoutMode.AUTO) { viewModel.setLayoutMode(LayoutMode.AUTO) },
                        MenuItem("Layout: side by side", layoutMode == LayoutMode.SIDE_BY_SIDE) { viewModel.setLayoutMode(LayoutMode.SIDE_BY_SIDE) },
                        MenuItem("Layout: stacked", layoutMode == LayoutMode.STACKED) { viewModel.setLayoutMode(LayoutMode.STACKED) },
                    ),
                )
            }

            // while the keyboard is open the switcher and direction bar step aside, so the boxes keep their room
            // (they slide and fade instead of popping, so the boxes glide with the keyboard)
            val barEnter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(220))
            val barExit = shrinkVertically(animationSpec = tween(220)) + fadeOut(animationSpec = tween(220))
            AnimatedVisibility(visible = !imeVisible, enter = barEnter, exit = barExit) {
                LanguageSwitcher(
                    selected = language,
                    onSelect = viewModel::setLanguage,
                    modifier = Modifier.padding(horizontal = Space.l),
                )
            }

            // Everything under the switcher is laid out with weights, so both boxes always end INSIDE the
            // screen: above the tab bar, with padding all around. The keyboard only changes how it is shared.
            var splitHeightPx by remember { mutableStateOf(0) }     // side by side: height of the row of boxes
            var inputPx by remember { mutableStateOf(0) }           // stacked: height of each box
            var outputPx by remember { mutableStateOf(0) }
            val minPanePx = 88f * pxPerDp                           // a box never gets smaller than 88 dp

            // pixels dragged -> new fraction (never below the minimum, never above 1)
            fun grow(current: Float, dragPx: Float, totalPx: Int): Float {
                if (totalPx <= 0) return current
                return (current + dragPx / totalPx).coerceIn((minPanePx / totalPx).coerceAtMost(1f), 1f)
            }

            if (split) {
                AnimatedVisibility(visible = !imeVisible, enter = barEnter, exit = barExit) {
                    DirectionBar(
                        interpret = interpret,
                        onToggle = { viewModel.setMode(if (interpret) Mode.REVERSE else Mode.INTERPRET) },
                        modifier = Modifier.padding(vertical = Space.s),
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = Space.l, end = Space.l, bottom = Space.l)
                        .onSizeChanged { splitHeightPx = it.height },
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    val minFraction = if (splitHeightPx > 0) (minPanePx / splitHeightPx).coerceAtMost(1f) else 0.3f
                    inputPane(
                        Modifier.weight(1f).fillMaxHeight(splitInput.coerceIn(minFraction, 1f)),
                        { splitInput = grow(splitInput, it, splitHeightPx) },
                    )
                    outputPane(
                        Modifier.weight(1f).fillMaxHeight(splitOutput.coerceIn(minFraction, 1f)),
                        { splitOutput = grow(splitOutput, it, splitHeightPx) },
                    )
                }
            } else {
                // one shared split: dragging a box bigger makes the other one smaller, the total never changes
                val space = inputPx + outputPx
                val minShare = if (space > 0) (minPanePx / space).coerceAtMost(0.5f) else 0.2f
                // while typing the input gets the larger share (eased in and out with the keyboard)
                val typingBoost by animateFloatAsState(
                    targetValue = if (imeVisible) 1f else 0f,
                    animationSpec = tween(220),
                    label = "typingBoost",
                )
                val share = (stackedSplit + (maxOf(stackedSplit, 0.62f) - stackedSplit) * typingBoost)
                    .coerceIn(minShare, 1f - minShare)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = Space.l, end = Space.l, bottom = Space.l),
                ) {
                    Spacer(Modifier.height(Space.xs))
                    inputPane(
                        Modifier.fillMaxWidth().weight(share).onSizeChanged { inputPx = it.height },
                        { if (space > 0) stackedSplit = (share + it / space).coerceIn(minShare, 1f - minShare) },
                    )
                    Spacer(Modifier.height(Space.s))
                    AnimatedVisibility(visible = !imeVisible, enter = barEnter, exit = barExit) {
                        DirectionBar(
                            interpret = interpret,
                            onToggle = { viewModel.setMode(if (interpret) Mode.REVERSE else Mode.INTERPRET) },
                            modifier = Modifier.padding(bottom = Space.s),
                        )
                    }
                    outputPane(
                        Modifier.fillMaxWidth().weight(1f - share).onSizeChanged { outputPx = it.height },
                        { if (space > 0) stackedSplit = (share - it / space).coerceIn(minShare, 1f - minShare) },
                    )
                }
            }
        }
    }
}

// ================================================================================================
// Direction toggle
// ================================================================================================

/** One tap flips between Interpret (encoded → normal) and Reverse (normal → encoded). */
@Composable
private fun DirectionBar(interpret: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onToggle),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                Text(
                    text = if (interpret) "Encoded  →  Normal" else "Normal  →  Encoded",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = Icons.Default.SwapVert,
                    contentDescription = "Switch direction",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.height(18.dp),
                )
            }
        }
    }
}

// ================================================================================================
// Input
// ================================================================================================

@Composable
private fun InputPane(
    interpret: Boolean,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    tables: CipherTables,
    textStyle: TextStyle,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onResize: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    // Interpret mode: recognised keys are tinted, symbols that cannot be read are underlined in red.
    val keyColor = MaterialTheme.colorScheme.primary
    val unknownColor = MaterialTheme.colorScheme.error
    val tokens = remember(value.text, tables, interpret) {
        if (interpret) Interpreter.tokenize(value.text, tables) else emptyList<Interpreter.Token>()
    }
    val transformation = remember(value.text, tokens, keyColor, unknownColor) {
        HighlightTransformation(value.text, tokens, keyColor, unknownColor)
    }
    val unknownCount = remember(tokens) { tokens.count { it.kind == Interpreter.TokenKind.UNKNOWN } }

    PaneCard(
        label = if (interpret) "ENCODED" else "NORMAL TEXT",
        modifier = modifier,
        onResize = onResize,
        toolbar = {
            IconAction(Icons.Default.ContentPaste, "Paste", onClick = onPaste)
            IconAction(Icons.Default.Clear, "Clear input", onClick = onClear, enabled = value.text.isNotEmpty())
        },
        footer = {
            Text(
                text = buildString {
                    append(value.text.length).append(" chars")
                    if (unknownCount > 0) append("  ·  ").append(unknownCount).append(" unknown")
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (unknownCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s),
            )
        },
    ) {
        // The whole area is tappable, not just the text.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    focusRequester.requestFocus()
                    keyboard?.show()
                }
                .padding(horizontal = Space.l),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                ),
                visualTransformation = transformation,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { onFocusChange(it.isFocused) },
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth()) {
                        if (value.text.isEmpty()) {
                            Text(
                                text = if (interpret) "Paste or type encoded text…" else "Type normal text…",
                                style = textStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                        inner()
                    }
                },
            )
        }
    }
}

/** Colours recognised keys and underlines unknown symbols; does not change the text or the cursor. */
private class HighlightTransformation(
    private val source: String,
    private val tokens: List<Interpreter.Token>,
    private val keyColor: Color,
    private val unknownColor: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (tokens.isEmpty() || text.text != source) return TransformedText(text, OffsetMapping.Identity)
        val styled = buildAnnotatedString {
            append(text.text)
            for (t in tokens) {
                when (t.kind) {
                    Interpreter.TokenKind.KEY -> addStyle(SpanStyle(color = keyColor), t.start, t.end)
                    Interpreter.TokenKind.UNKNOWN -> addStyle(
                        SpanStyle(color = unknownColor, textDecoration = TextDecoration.Underline),
                        t.start,
                        t.end,
                    )
                    Interpreter.TokenKind.PASS -> Unit
                }
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

// ================================================================================================
// Output
// ================================================================================================

@Composable
private fun OutputPane(
    label: String,
    chips: List<ViewChip>,
    view: Int,
    onSelectView: (Int) -> Unit,
    output: String,
    wordLayout: Interpreter.WordLayout?,
    cards: List<Pair<String, String>>,
    textStyle: TextStyle,
    onCopy: (text: String, message: String) -> Unit,
    onUseAsInput: () -> Unit,
    onResize: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    PaneCard(
        label = label,
        modifier = modifier,
        onResize = onResize,
        toolbar = {
            IconAction(
                Icons.Default.SwapVert,
                "Use as input",
                onClick = onUseAsInput,
                enabled = output.isNotEmpty() && view != VIEW_ALL,
            )
            IconAction(
                Icons.Default.ContentCopy,
                "Copy",
                onClick = {
                    if (view == VIEW_ALL) onCopy(output, "Copied all ${cards.size} outputs") else onCopy(output, "Copied")
                },
                enabled = output.isNotEmpty(),
            )
        },
        footer = {
            Text(
                text = "${output.length} chars" + if (view == VIEW_WORDS) "  ·  faded letters = other possible meanings" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s),
            )
        },
    ) {
        if (chips.isNotEmpty()) OutputSelector(chips = chips, view = view, onSelect = onSelectView)

        val areaModifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.l)

        when {
            view == VIEW_WORDS && wordLayout != null -> {
                InterlinearView(layout = wordLayout, textStyle = textStyle, modifier = areaModifier)
            }
            view == VIEW_ALL -> {
                Column(modifier = areaModifier, verticalArrangement = Arrangement.spacedBy(Space.m)) {
                    for ((title, text) in cards) {
                        OutputCard(
                            title = title,
                            text = text,
                            textStyle = textStyle,
                            onCopy = { onCopy(text, "Copied ${title.lowercase()}") },
                        )
                    }
                }
            }
            else -> {
                Box(modifier = areaModifier) {
                    SelectionContainer {
                        Text(
                            text = output,
                            style = textStyle,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/** Words · KEY 1 2 3 · All: the pills wrap, so none is ever cut off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OutputSelector(chips: List<ViewChip>, view: Int, onSelect: (Int) -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Space.l, end = Space.l, bottom = Space.s),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        var keyCaptionShown = false
        for (chip in chips) {
            if (chip.view >= 0 && !keyCaptionShown) {
                keyCaptionShown = true
                Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "KEY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Space.xs),
                    )
                }
            }
            Pill(label = chip.label, selected = view == chip.view, onClick = { onSelect(chip.view) })
        }
    }
}

/**
 * Word by word. Every letter shows what its key means first; when a key can also mean other
 * letters, those are listed under it, faded (three rows are visible, more scroll).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterlinearView(
    layout: Interpreter.WordLayout,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (line in layout.lines) {
            if (line.isEmpty()) {
                Spacer(Modifier.height(6.dp))
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (word in line) WordView(word = word, textStyle = textStyle)
                }
            }
        }
        if (layout.truncated) {
            Text(
                text = "Only the first words are shown here. Use a Key pill for the whole text.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WordView(word: Interpreter.WordReading, textStyle: TextStyle) {
    if (!word.hasAlternates) {
        Text(text = word.decoded, style = textStyle, color = MaterialTheme.colorScheme.tertiary)
    } else {
        Row {
            for (cell in word.cells) LetterCell(cell = cell, textStyle = textStyle)
        }
    }
}

@Composable
private fun LetterCell(cell: Interpreter.Cell, textStyle: TextStyle) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = cell.text,
            style = textStyle,
            color = if (cell.unknown) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
        )
        if (cell.alternates.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .heightIn(max = 66.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                for (alternate in cell.alternates) {
                    Text(
                        text = alternate,
                        style = KeyTextStyle.copy(fontSize = 13.sp, lineHeight = 20.sp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    )
                }
            }
        }
    }
}

/** One output with its own copy button (used by the "All" view). */
@Composable
private fun OutputCard(title: String, text: String, textStyle: TextStyle, onCopy: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = Space.m, end = Space.xs, top = Space.xs, bottom = Space.m)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconAction(Icons.Default.ContentCopy, "Copy $title", onClick = onCopy)
            }
            SelectionContainer {
                Text(
                    text = text,
                    style = textStyle,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(end = Space.s),
                )
            }
        }
    }
}
