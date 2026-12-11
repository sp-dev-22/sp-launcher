package com.example.ui.screens

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.util.SystemWidgets

/**
 * Settings > System Widgets (v1.38.0, §21 light): pick a system
 * widget to add to Home, or remove an added one. No resize yet.
 * Bind flow: allocate an id, try bindAppWidgetIdIfAllowed, else the
 * system ACTION_APPWIDGET_BIND confirmation; then the provider's
 * configure activity when it has one. Cancel at any step deletes
 * the allocated id — no orphan widgets.
 */
@Composable
fun SystemWidgetsScreen(
    added: List<SystemWidgets.Added>,
    onAdd: (SystemWidgets.Added) -> Unit,
    onRemove: (SystemWidgets.Added) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val providers = remember { SystemWidgets.providers(context) }
    var pendingId by remember { mutableStateOf(-1) }
    var pendingInfo by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    fun finishAdd() {
        val info = pendingInfo ?: return
        if (pendingId >= 0) {
            onAdd(
                SystemWidgets.Added(
                    pendingId, info.provider.packageName, info.provider.className
                )
            )
            message = "${info.loadLabel(context.packageManager)} added to Home."
        }
        pendingId = -1
        pendingInfo = null
    }

    fun abandon() {
        if (pendingId >= 0) {
            try {
                SystemWidgets.host(context).deleteAppWidgetId(pendingId)
            } catch (_: Exception) {
            }
        }
        pendingId = -1
        pendingInfo = null
    }

    val configureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) finishAdd() else abandon()
    }

    fun maybeConfigure() {
        val info = pendingInfo ?: return
        val configure = info.configure
        if (configure == null) {
            finishAdd()
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingId)
            }
            try {
                configureLauncher.launch(intent)
            } catch (_: Exception) {
                finishAdd()
            }
        }
    }

    val bindLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) maybeConfigure() else abandon()
    }

    fun startAdd(info: AppWidgetProviderInfo) {
        message = null
        val host = SystemWidgets.host(context)
        val manager = SystemWidgets.manager(context)
        val id = try {
            host.allocateAppWidgetId()
        } catch (_: Exception) {
            message = "Could not add this widget."
            return
        }
        pendingId = id
        pendingInfo = info
        val bound = try {
            manager.bindAppWidgetIdIfAllowed(id, info.provider)
        } catch (_: Exception) {
            false
        }
        if (bound) {
            maybeConfigure()
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            }
            try {
                bindLauncher.launch(intent)
            } catch (_: Exception) {
                abandon()
                message = "Could not add this widget."
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("system_widgets_screen")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("system_widgets_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "System Widgets",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
        }
        Text(
            text = "Add Clock, Calendar, Weather and other system widgets to Home. " +
                "Long-press a widget on Home to remove it.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        if (message != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message!!,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            if (added.isNotEmpty()) {
                item {
                    Text(
                        text = "ON HOME",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                items(added, key = { it.id }) { widget ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = labelFor(context, widget),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = widget.pkg,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        IconButton(onClick = { onRemove(widget) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove widget")
                        }
                    }
                    HorizontalDivider()
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
            item {
                Text(
                    text = "AVAILABLE WIDGETS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            if (providers.isEmpty()) {
                item {
                    Text(
                        text = "No system widgets found on this phone.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            items(providers, key = { it.provider.flattenToString() }) { info ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { startAdd(info) }
                        .padding(vertical = 10.dp)
                        .testTag("system_widget_${info.provider.className}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = info.loadLabel(context.packageManager),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = appLabel(context, info.provider.packageName),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    Icon(Icons.Default.Add, contentDescription = "Add widget")
                }
                HorizontalDivider()
            }
            item { Spacer(modifier = Modifier.height(36.dp)) }
        }
    }
}

private fun appLabel(context: android.content.Context, pkg: String): String = try {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
} catch (_: Exception) {
    pkg
}

private fun labelFor(
    context: android.content.Context,
    widget: SystemWidgets.Added
): String = try {
    val info = SystemWidgets.manager(context).getAppWidgetInfo(widget.id)
    info?.loadLabel(context.packageManager) ?: widget.cls.substringAfterLast('.')
} catch (_: Exception) {
    widget.cls.substringAfterLast('.')
}
