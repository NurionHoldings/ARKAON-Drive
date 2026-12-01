package kr.nurion.arkaon.drive.data

import android.content.Context
import android.util.Log
import java.io.File
import java.time.Instant

object TrialLog {
    private const val TAG = "ArkaonTrial"
    private const val FILE = "trial.log"

    fun write(context: Context, event: String, detail: String) {
        val line = "${Instant.now()} $event $detail"
        Log.i(TAG, line)
        runCatching {
            File(context.applicationContext.filesDir, FILE).appendText(line + "\n")
        }
    }

    fun last(context: Context): String {
        val file = File(context.applicationContext.filesDir, FILE)
        if (!file.exists()) return ""
        return file.readLines().lastOrNull().orEmpty()
    }
}
