package com.lockedin.morning.ui.theme

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

// Keep the shared defaults in one place. The underlying Text and AppCard still
// handle accessibility, theme changes and the actual layout.
@Composable
@NonRestartableComposable
fun FullCard(content: @Composable ColumnScope.() -> Unit) =
    AppCard(Modifier.fillMaxWidth(), content = content)

@Composable
@NonRestartableComposable
fun VerticalGap(height: Dp) = Spacer(Modifier.height(height))

@Composable
@NonRestartableComposable
fun HorizontalGap(width: Dp) = Spacer(Modifier.width(width))

@Composable
@NonRestartableComposable
fun MediumTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.titleMedium)

@Composable
@NonRestartableComposable
fun SupportingText(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, extra.muted, MaterialTheme.typography.bodySmall)

@Composable
@NonRestartableComposable
fun MutedText(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, extra.muted)

@Composable
@NonRestartableComposable
fun TextAction(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    TextButton(onClick, modifier, enabled) { Text(label) }
