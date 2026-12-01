package app.cellu.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/** One place for touch feedback, so every interaction in the app feels the same. */
object Haptics {
    fun click(v: View) { v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
    fun tick(v: View) { v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 21) HapticFeedbackConstants.VIRTUAL_KEY else HapticFeedbackConstants.KEYBOARD_TAP) }
    fun confirm(v: View) { v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS) }
    fun reject(v: View) { v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS) }
    fun undo(v: View) { v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.GESTURE_END else HapticFeedbackConstants.VIRTUAL_KEY) }
}
