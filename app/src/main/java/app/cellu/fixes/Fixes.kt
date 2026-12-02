package app.cellu.fixes

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import app.cellu.data.FixKind
import app.cellu.data.Issue
import app.cellu.data.Store

object Fixes {
    const val TARGET_TIMEOUT_MS = 30_000
    private const val K_TIMEOUT = "timeout"
    private const val K_BRIGHT_MODE = "bright_mode"

    fun canWrite(ctx: Context) = Settings.System.canWrite(ctx)

    fun isDirect(kind: FixKind) = kind == FixKind.WRITE_TIMEOUT || kind == FixKind.WRITE_BRIGHTNESS

    fun openWriteSettings(ctx: Context) = launch(ctx, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))

    /** Direct fixes change a system setting; the rest open the right system screen. Returns true if something was changed or opened. */
    fun apply(ctx: Context, issue: Issue): Boolean = when (issue.fix) {
        FixKind.WRITE_TIMEOUT -> writeOrAsk(ctx) {
            val cr = ctx.contentResolver
            Store.savePrev(ctx, K_TIMEOUT, Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 60_000))
            Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, TARGET_TIMEOUT_MS)
        }
        FixKind.WRITE_BRIGHTNESS -> writeOrAsk(ctx) {
            val cr = ctx.contentResolver
            Store.savePrev(ctx, K_BRIGHT_MODE, Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL))
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC)
        }
        FixKind.OPEN_NFC -> launch(ctx, Intent(Settings.ACTION_NFC_SETTINGS))
        FixKind.OPEN_BLUETOOTH -> launch(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        FixKind.OPEN_LOCATION -> launch(ctx, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        FixKind.OPEN_APP -> { Store.setPending(ctx, issue.pkg); launch(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${issue.pkg}"))) }
        FixKind.OPEN_SAVER -> launch(ctx, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
        FixKind.NONE -> false
    }

    fun openDisplay(ctx: Context) = launch(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS))

    fun undo(ctx: Context, kind: FixKind) {
        if (!canWrite(ctx)) return
        val cr = ctx.contentResolver
        when (kind) {
            FixKind.WRITE_TIMEOUT -> Store.prev(ctx, K_TIMEOUT)?.let { Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, it) }
            FixKind.WRITE_BRIGHTNESS -> Store.prev(ctx, K_BRIGHT_MODE)?.let { Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, it) }
            else -> Unit
        }
    }

    private fun writeOrAsk(ctx: Context, block: () -> Unit): Boolean {
        if (!canWrite(ctx)) { openWriteSettings(ctx); return false }
        return runCatching { block() }.isSuccess
    }

    private fun launch(ctx: Context, intent: Intent): Boolean = try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (_: ActivityNotFoundException) {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}
