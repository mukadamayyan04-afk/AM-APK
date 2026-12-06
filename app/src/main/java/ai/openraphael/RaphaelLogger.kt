package ai.openraphael

import android.util.Log

object RaphaelLogger {
    private const val TAG = "OpenRaphael"

    fun info(component: String, message: String) {
        Log.i(TAG, "[$component] $message")
    }

    fun warn(component: String, message: String) {
        Log.w(TAG, "[$component] $message")
    }

    fun error(component: String, message: String, throwable: Throwable? = null) {
        // Never pass API keys, tokens, prompts, or message bodies to this logger.
        Log.e(TAG, "[$component] $message", throwable)
    }
}
