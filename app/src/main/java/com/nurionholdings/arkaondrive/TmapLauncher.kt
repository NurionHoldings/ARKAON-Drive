package com.nurionholdings.arkaondrive

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Stage 1: safely open the installed TMAP app; navigation handoff is pending official spec verification. */
class TmapLauncher(private val context: Context) {
    fun openApp(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(TMAP_PACKAGE) ?: return false
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
    companion object { private const val TMAP_PACKAGE = "com.skt.tmap.ku" }
}
