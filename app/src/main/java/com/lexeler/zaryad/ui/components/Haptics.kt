package com.lexeler.zaryad.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/*
 * Тактильная обратная связь. Идёт через View.performHapticFeedback — без разрешения
 * VIBRATE, с системным fallback. CONFIRM появился на API 30, ниже — мягкий VIRTUAL_KEY.
 */

/** Чёткий удар-подтверждение (закрытие кольца, празднование). */
fun View.hapticConfirm() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    } else {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}

/** Тихий тик — половина кольца, мелкий выбор. */
fun View.hapticTick() {
    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
}

/** Тяжёлый щелчок — отметить привычку, финал. */
fun View.hapticHeavy() {
    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
}

/** Лёгкое касание — снять отметку, второстепенное действие. */
fun View.hapticLight() {
    performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
}

/** Стандартный клик — старт. */
fun View.hapticClick() {
    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
}
