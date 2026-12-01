package kr.nurion.arkaon.drive.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import kr.nurion.arkaon.drive.data.AppSettings
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val versionName: String,
    val versionCode: Int,
    val apkReady: Boolean,
    val apkUrl: String,
    val sha256: String,
    val notes: String,
    val minSdk: Int
)

sealed interface UpdateSnapshot {
    data object Checking : UpdateSnapshot
    data class Current(val versionName: String) : UpdateSnapshot
    data class Available(val info: ReleaseInfo) : UpdateSnapshot
    data class Downloading(val info: ReleaseInfo) : UpdateSnapshot
    data class ReadyToInstall(val info: ReleaseInfo, val file: File?, val downloadId: Long) : UpdateSnapshot
    data class Failed(val reason: String) : UpdateSnapshot
}

object UpdateChecker {
    fun fetch(url: String): ReleaseInfo {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("버전 파일을 읽지 못했습니다.")
            val json = JSONObject(body)
            return ReleaseInfo(
                versionName = json.optString("versionName"),
                versionCode = json.optInt("versionCode"),
                apkReady = json.optBoolean("apkReady"),
                apkUrl = json.optString("apkUrl"),
                sha256 = json.optString("sha256"),
                notes = json.optString("notes"),
                minSdk = json.optInt("minSdk", 26)
            )
        } finally {
            connection.disconnect()
        }
    }

    fun snapshot(context: Context, currentVersionCode: Int, info: ReleaseInfo?): UpdateSnapshot {
        val settings = AppSettings(context)
        val downloadId = settings.pendingDownloadId
        if (downloadId > 0) {
            val manager = context.getSystemService(DownloadManager::class.java)
            val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId))
            cursor?.use {
                if (it != null && it.moveToFirst()) {
                    val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val local = it.getString(it.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                    val title = info ?: ReleaseInfo("", 0, true, "", "", "", 26)
                    when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            val file = localUriToFile(local)
                            return UpdateSnapshot.ReadyToInstall(
                                title,
                                file?.takeIf { it.exists() },
                                downloadId
                            )
                        }
                        DownloadManager.STATUS_FAILED -> {
                            settings.pendingDownloadId = -1L
                            return UpdateSnapshot.Failed("APK 다운로드에 실패했습니다.")
                        }
                        DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PAUSED ->
                            return UpdateSnapshot.Downloading(title)
                    }
                }
            }
        }
        if (info == null) return UpdateSnapshot.Checking
        if (info.versionCode > currentVersionCode && info.apkReady && info.apkUrl.startsWith("https://")) {
            return UpdateSnapshot.Available(info)
        }
        if (info.versionCode > currentVersionCode && !info.apkReady) {
            return UpdateSnapshot.Current(info.versionName.ifBlank { "게시 준비 중" })
        }
        return UpdateSnapshot.Current(info.versionName.ifBlank { "현재 버전" })
    }

    fun enqueue(context: Context, info: ReleaseInfo): Long {
        val manager = context.getSystemService(DownloadManager::class.java)
        val request = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("ARKAON DRIVE ${info.versionName}")
            .setDescription(info.notes)
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                "arkaon-drive-${info.versionName}.apk"
            )
        val id = manager.enqueue(request)
        AppSettings(context).pendingDownloadId = id
        return id
    }

    fun install(context: Context, file: File?, downloadId: Long) {
        if (android.os.Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = when {
            file != null && file.exists() -> FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            downloadId > 0 -> context.getSystemService(DownloadManager::class.java).getUriForDownloadedFile(downloadId)
            else -> null
        } ?: return
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun localUriToFile(local: String?): File? {
        if (local.isNullOrBlank()) return null
        val uri = Uri.parse(local)
        val path = uri.path ?: return null
        return File(path)
    }
}
