package app.cellu.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import app.cellu.BuildConfig
import app.cellu.R
import app.cellu.data.Store
import app.cellu.update.Check
import app.cellu.update.Updater
import kotlin.concurrent.thread

private sealed class UState {
    object Idle : UState(); object Checking : UState(); object Latest : UState(); object Offline : UState()
    data class Found(val r: app.cellu.update.Release) : UState()
    object Downloading : UState(); object BadFile : UState()
}

@Composable
fun UpdatePanel() {
    val ctx = LocalContext.current
    val view = LocalView.current
    val main = remember { Handler(Looper.getMainLooper()) }
    var on by remember { mutableStateOf(Store.updateCheck(ctx)) }
    var st by remember { mutableStateOf<UState>(UState.Idle) }
    fun run() {
        st = UState.Checking
        thread {
            val c = Updater.check()
            main.post {
                Store.setLastUpdateCheck(ctx, System.currentTimeMillis())
                st = when (c) { is Check.Newer -> UState.Found(c.release); Check.UpToDate -> UState.Latest; Check.Unreachable -> UState.Offline }
            }
        }
    }
    LaunchedEffect(Unit) { if (on && System.currentTimeMillis() - Store.lastUpdateCheck(ctx) > 24L * 3600 * 1000) run() }
    ToggleRow(stringResource(R.string.update_title), stringResource(R.string.update_body, BuildConfig.VERSION_NAME), on) { v -> Haptics.tick(view); on = v; Store.setUpdateCheck(ctx, v) }
    Panel {
        when (val s = st) {
            UState.Idle -> SecondaryButton(stringResource(R.string.update_check)) { Haptics.click(view); run() }
            UState.Checking -> Body(stringResource(R.string.update_checking))
            UState.Latest -> Body(stringResource(R.string.update_latest), muted = false)
            UState.Offline -> { Body(stringResource(R.string.update_offline)); SecondaryButton(stringResource(R.string.update_check)) { Haptics.click(view); run() } }
            UState.BadFile -> { Body(stringResource(R.string.update_bad)); SecondaryButton(stringResource(R.string.update_check)) { Haptics.click(view); run() } }
            UState.Downloading -> Body(stringResource(R.string.update_downloading))
            is UState.Found -> {
                Body(stringResource(R.string.update_found, s.r.version), muted = false)
                PrimaryButton(stringResource(R.string.update_install)) {
                    Haptics.click(view)
                    if (!Updater.canInstall(ctx)) { Updater.openInstallPermission(ctx) } else {
                        st = UState.Downloading
                        thread {
                            val f = Updater.download(ctx, s.r)
                            main.post { if (f == null) st = UState.BadFile else { st = UState.Idle; Updater.install(ctx, f) } }
                        }
                    }
                }
            }
        }
    }
}
