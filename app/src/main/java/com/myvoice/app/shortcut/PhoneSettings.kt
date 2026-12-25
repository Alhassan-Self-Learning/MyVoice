package com.myvoice.app.shortcut

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import com.myvoice.app.R

/** Phones that need their own instructions, because each maker hides the power button setting elsewhere. */
enum class PhoneMaker {
    XIAOMI, SAMSUNG, OTHER;

    companion object {
        fun of(manufacturer: String): PhoneMaker = when (manufacturer.lowercase()) {
            "xiaomi", "redmi", "poco" -> XIAOMI
            "samsung" -> SAMSUNG
            else -> OTHER
        }

        val current get() = of(Build.MANUFACTURER)
    }
}

/** The page with the digital assistant app. Android has no dialog that lets an app ask for this role. */
fun Context.openAssistantSettings() = openFirst(
    Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
    Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
)

fun Context.openPhoneSettings() = openFirst(Intent(Settings.ACTION_SETTINGS))

/** Xiaomi's own permissions, such as showing over the lock screen, are on a page only Xiaomi phones have. */
fun Context.openXiaomiPermissions() = openFirst(
    Intent("miui.intent.action.APP_PERM_EDITOR")
        .setPackage("com.miui.securitycenter")
        .putExtra("extra_pkgname", packageName),
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
)

/** Where Xiaomi lets an app run again after the phone stopped it, which reminders depend on. */
fun Context.openXiaomiAutostart() = openFirst(
    Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
)

fun Context.openAppDetails() =
    openFirst(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

/** Opens the first page this phone has. */
private fun Context.openFirst(vararg pages: Intent) {
    for (page in pages) {
        try {
            return startActivity(page)
        } catch (_: ActivityNotFoundException) {
            // Try the next one.
        } catch (_: SecurityException) {
            // Some phones have the page but keep it to themselves.
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun Context.askToAddTile() = getSystemService(StatusBarManager::class.java).requestAddTileService(
    ComponentName(this, ListenTileService::class.java),
    getString(R.string.action_speak),
    Icon.createWithResource(this, R.drawable.ic_voice_mark),
    mainExecutor,
) {}

fun Context.canAskToAddWidget(): Boolean = AppWidgetManager.getInstance(this).isRequestPinAppWidgetSupported

fun Context.askToAddWidget() {
    AppWidgetManager.getInstance(this)
        .requestPinAppWidget(ComponentName(this, ListenWidget::class.java), null, null)
}
