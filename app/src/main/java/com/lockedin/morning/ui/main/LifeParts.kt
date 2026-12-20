package com.lockedin.morning.ui.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lockedin.morning.ui.theme.Group
import com.lockedin.morning.ui.theme.LineRow

/** A Life page: one scrolling column. */
@Composable
internal fun LifePage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = GrowPage(title, onBack) { pad ->
    Column(
        Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
    )
}

/** Asks for the notification permission, if you did not allow it yet. */
@Composable
internal fun rememberAskNotices(): () -> Unit {
    val ctx = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    return {
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** The switch for a notice. Turning it on asks for the notification permission, if you did not allow it yet. */
@Composable
internal fun NoticeRow(title: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
    val ask = rememberAskNotices()
    fun change(v: Boolean) {
        set(v)
        if (v) ask()
    }
    Group {
        Column(Modifier.toggleable(on, role = Role.Switch, onValueChange = ::change)) {
            LineRow(Icons.Rounded.Notifications, title, sub, end = { Switch(on, null) })
        }
    }
}
