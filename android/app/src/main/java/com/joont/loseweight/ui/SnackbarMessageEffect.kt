package com.joont.loseweight.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull

@Composable
internal fun <T : Any> SnackbarMessageEffect(
    snackbarHostState: SnackbarHostState,
    message: T?,
    onConsume: () -> Unit,
    show: suspend (T) -> Unit,
) {
    val latestMessage by rememberUpdatedState(message)
    val latestOnConsume by rememberUpdatedState(onConsume)
    val latestShow by rememberUpdatedState(show)
    LaunchedEffect(snackbarHostState) {
        snapshotFlow { latestMessage }
            .filterNotNull()
            .collectLatest { current ->
                latestOnConsume()
                latestShow(current)
            }
    }
}
