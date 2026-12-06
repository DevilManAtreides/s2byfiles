package com.s2by.files.feature.explorer.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics

/** Tap and long-press handling for file rows and tiles, with a press ripple and accessibility actions. */
@Composable
fun Modifier.fileGestures(
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier {
    val click by rememberUpdatedState(onClick)
    val longClick by rememberUpdatedState(onLongClick)
    val haptics = LocalHapticFeedback.current
    return this
        .indication(interaction, ripple())
        .semantics(mergeDescendants = true) {
            onClick { click(); true }
            onLongClick { longClick(); true }
        }
        .pointerInput(interaction) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val press = PressInteraction.Press(down.position)
                interaction.tryEmit(press)
                val slop = viewConfiguration.touchSlop
                var up: PointerInputChange? = null
                var cancelled = false
                val long = try {
                    withTimeout(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val c = event.changes.firstOrNull { it.id == down.id }
                            if (c == null) {
                                cancelled = true
                                break
                            }
                            if (c.changedToUp()) {
                                up = c
                                break
                            }
                            if (c.changedToUpIgnoreConsumed() || c.isConsumed || (c.position - down.position).getDistance() > slop) {
                                cancelled = true
                                break
                            }
                        }
                        false
                    }
                } catch (e: PointerEventTimeoutCancellationException) {
                    true
                }
                if (!long) {
                    val u = up
                    if (u != null && !cancelled) {
                        interaction.tryEmit(PressInteraction.Release(press))
                        u.consume()
                        click()
                    } else {
                        interaction.tryEmit(PressInteraction.Cancel(press))
                    }
                    return@awaitEachGesture
                }
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                while (true) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (c.changedToUpIgnoreConsumed()) {
                        interaction.tryEmit(PressInteraction.Release(press))
                        if (!c.isConsumed) {
                            c.consume()
                            longClick()
                        }
                        break
                    }
                    c.consume()
                }
            }
        }
}
