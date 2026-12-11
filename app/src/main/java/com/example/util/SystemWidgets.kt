package com.example.util

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * System Widgets, light version (v1.38.0, §21): host Android system
 * widgets (Clock, Calendar, Weather...) on Home. Add/remove only —
 * no resize yet. Only added widgets are hosted, so Android 12 Go
 * stays light. Added widgets persist as JSON in preferences; a stale
 * id after a backup restore is dropped gracefully, never a crash.
 */
object SystemWidgets {

    private const val HOST_ID = 1024

    data class Added(val id: Int, val pkg: String, val cls: String) {
        val component: ComponentName get() = ComponentName(pkg, cls)
    }

    @Volatile
    private var host: AppWidgetHost? = null

    fun host(context: Context): AppWidgetHost =
        host ?: synchronized(this) {
            host ?: AppWidgetHost(context.applicationContext, HOST_ID).also { host = it }
        }

    fun manager(context: Context): AppWidgetManager =
        AppWidgetManager.getInstance(context.applicationContext)

    /** Installed widget providers, sorted by label. */
    fun providers(context: Context): List<AppWidgetProviderInfo> =
        try {
            manager(context).installedProviders
                .sortedBy { it.loadLabel(context.packageManager).lowercase() }
        } catch (_: Exception) {
            emptyList()
        }

    fun parse(json: String): List<Added> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optInt("id", -1)
            val pkg = o.optString("pkg", "")
            val cls = o.optString("cls", "")
            if (id < 0 || pkg.isBlank() || cls.isBlank()) null else Added(id, pkg, cls)
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun serialize(list: List<Added>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("id", it.id); put("pkg", it.pkg); put("cls", it.cls)
            })
        }
        return arr.toString()
    }

    /**
     * True when [added] is still bound to its provider. After a backup
     * restore on another phone the id is usually stale — such entries
     * are pruned instead of crashing Home.
     */
    fun isAlive(context: Context, added: Added): Boolean = try {
        val info = manager(context).getAppWidgetInfo(added.id)
        info != null && info.provider == added.component
    } catch (_: Exception) {
        false
    }
}
