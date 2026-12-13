package com.twooooooh.interpreter.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.twooooooh.interpreter.ui.interpreter.InterpreterScreen
import com.twooooooh.interpreter.ui.saves.SavesScreen
import com.twooooooh.interpreter.ui.settings.SettingsScreen

private enum class Destination(val label: String, val icon: ImageVector) {
    INTERPRETER("Interpreter", Icons.Default.Edit),
    SAVES("Saves", Icons.AutoMirrored.Filled.List),
    SETTINGS("Settings", Icons.Default.Settings),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen() {
    val imeVisible = WindowInsets.isImeVisible
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val stateHolder = rememberSaveableStateHolder()   // keeps each tab's fields when you switch away and back

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SwipeableSnackbarHost(snackbar) },
        bottomBar = {
            // hide the tab bar while the keyboard is open, so typing gets the room
            AnimatedVisibility(
                visible = !imeVisible,
                enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(220)),
                exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(animationSpec = tween(220)),
            ) {
                NavigationBar {
                    Destination.entries.forEachIndexed { index, destination ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = { selected = index },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { inner ->
        Box(
            Modifier
                .padding(inner)
                .consumeWindowInsets(inner)
                .imePadding(),
        ) {
            val current = Destination.entries[selected]
            stateHolder.SaveableStateProvider(current.name) {
                when (current) {
                    Destination.INTERPRETER -> InterpreterScreen(snackbar)
                    Destination.SAVES -> SavesScreen(snackbar)
                    Destination.SETTINGS -> SettingsScreen(snackbar)
                }
            }
        }
    }
}
