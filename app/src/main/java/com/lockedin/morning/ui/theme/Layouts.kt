package com.lockedin.morning.ui.theme

import com.lockedin.morning.ui.ease.easeSay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposeCompilerApi
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/*
 * Row, Column, Box and Text of Compose, with the same look and the same parameters, but with much less code at each place
 * that uses them. They make the app about 10 percent smaller. Use these, not the ones from androidx.compose.
 */

@OptIn(ComposeCompilerApi::class)
@Composable
inline fun Row(modifier: Modifier = Modifier, horizontalArrangement: Arrangement.Horizontal = Arrangement.Start, verticalAlignment: Alignment.Vertical = Alignment.Top,
               content: @Composable RowScope.() -> Unit) {
    Nodes.row(currentComposer, modifier, horizontalArrangement, verticalAlignment)
    Nodes.ROW.content()
    currentComposer.endNode()
}

@OptIn(ComposeCompilerApi::class)
@Composable
inline fun Column(modifier: Modifier = Modifier, verticalArrangement: Arrangement.Vertical = Arrangement.Top, horizontalAlignment: Alignment.Horizontal = Alignment.Start,
                  content: @Composable ColumnScope.() -> Unit) {
    Nodes.column(currentComposer, modifier, verticalArrangement, horizontalAlignment)
    Nodes.COLUMN.content()
    currentComposer.endNode()
}

@OptIn(ComposeCompilerApi::class)
@Composable
inline fun Box(modifier: Modifier = Modifier, contentAlignment: Alignment = Alignment.TopStart, propagateMinConstraints: Boolean = false,
               content: @Composable BoxScope.() -> Unit) {
    Nodes.box(currentComposer, modifier, contentAlignment, propagateMinConstraints)
    Nodes.BOX.content()
    currentComposer.endNode()
}

/** A box with nothing in it. */
@Composable
fun Box(modifier: Modifier) = androidx.compose.foundation.layout.Box(modifier)

/** Text with only the options that most texts use. For more options, Kotlin takes the one from ui.text. */
@Composable
fun Text(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, style: TextStyle = LocalTextStyle.current) =
    com.lockedin.morning.ui.ease.easeText(text).let { if (it == null) androidx.compose.material3.Text(text, modifier.easeSay(text), color, style = style) else androidx.compose.material3.Text(it, modifier.easeSay(text), color, style = style) }
