package com.lockedin.morning.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lockedin.morning.ui.theme.Box
import com.lockedin.morning.ui.theme.Column
import com.lockedin.morning.ui.theme.Row
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.text.*

@Composable
internal fun TabHeading(title: String, subtitle: String, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
            Text(subtitle, color = extra.muted, style = MaterialTheme.typography.bodyMedium)
        }
        actions()
    }
}

@Composable
internal fun HeaderButton(icon: ImageVector, label: String, click: () -> Unit) {
    IconButton(onClick = click) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(extra.cardHigh), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
internal fun TodayActions(open: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Action("Study desk", Icons.Rounded.GridView, MaterialTheme.colorScheme.primary) { open("desk/home") }
        Action("Timer", Icons.Rounded.Timer, tone.Mint) { open("study") }
        Action("Shorts", Icons.Rounded.Block, tone.Rose) { open("settings/BLOCK") }
        Action("Find", Icons.Rounded.Search, tone.Sky) { open("find") }
    }
}

@Composable
private fun RowScope.Action(label: String, icon: ImageVector, color: Color, click: () -> Unit) {
    Column(Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = click)
        .padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(MaterialTheme.shapes.medium).background(color.copy(alpha = .12f)), Alignment.Center) {
            Icon(icon, null, Modifier.size(24.dp), tint = color)
        }
        Spacer(Modifier.height(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}
