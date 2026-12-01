package kr.nurion.arkaon.drive.tmap

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kr.nurion.arkaon.drive.AppLinks
import kr.nurion.arkaon.drive.data.TrialLog
import kr.nurion.arkaon.drive.logic.CoordinatePolicy
import kr.nurion.arkaon.drive.logic.HandoffPolicy
import kr.nurion.arkaon.drive.logic.HandoffStage
import kr.nurion.arkaon.drive.logic.NameSearchPolicy
import kr.nurion.arkaon.drive.logic.NameSearchStage
import kr.nurion.arkaon.drive.logic.PlaceCandidate
import kr.nurion.arkaon.drive.logic.TripEvents

data class TmapInstall(
    val installed: Boolean,
    val versionName: String,
    val versionCode: Long
)

data class HandoffRecord(
    val stage: HandoffStage,
    val versionName: String,
    val versionCode: Long,
    val replacedPreviousRequest: Boolean,
    val guidanceStarted: Boolean = HandoffPolicy.GUIDANCE_STARTED,
    val detail: String
)

data class NameSearchRecord(
    val stage: NameSearchStage,
    val guidanceStarted: Boolean = NameSearchPolicy.GUIDANCE_STARTED,
    val detail: String
)

object TmapStatus {
    fun inspect(context: Context): TmapInstall {
        return try {
            val info = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(
                    AppLinks.TMAP_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(AppLinks.TMAP_PACKAGE, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            TmapInstall(true, info.versionName ?: "", code)
        } catch (_: PackageManager.NameNotFoundException) {
            TmapInstall(false, "", 0)
        }
    }

    fun isInstalled(context: Context): Boolean = inspect(context).installed

    fun openStore(context: Context) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse(AppLinks.TMAP_STORE))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(market) }
            .onFailure {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${AppLinks.TMAP_PACKAGE}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
    }
}

object TmapNavigator {
    private var lastLaunchAt = 0L

    fun openRoute(context: Context, place: PlaceCandidate): HandoffRecord {
        val install = TmapStatus.inspect(context)
        TrialLog.write(
            context,
            "TMAP_PACKAGE",
            "installed=${install.installed} version=${install.versionName} code=${install.versionCode}"
        )
        val coordinateOk = CoordinatePolicy.isUsable(place.latitude, place.longitude)
        if (!coordinateOk || !install.installed) {
            val stage = HandoffPolicy.stage(coordinateOk, install.installed, false)
            if (!install.installed) TmapStatus.openStore(context)
            val record = record(stage, install, false, "goal=${place.name}")
            TrialLog.write(context, stage.name, record.detail)
            return record
        }
        val replaced = lastLaunchAt != 0L
        val uri = Uri.parse("tmap://route").buildUpon()
            .appendQueryParameter("goalname", place.name)
            .appendQueryParameter("goalx", place.longitude.toString())
            .appendQueryParameter("goaly", place.latitude.toString())
            .appendQueryParameter("reqCoordType", "WGS84GEO")
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .setPackage(AppLinks.TMAP_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        val stage = HandoffPolicy.stage(true, true, launched)
        if (launched) lastLaunchAt = System.currentTimeMillis()
        val detail = "goal=${place.name} lat=${place.latitude} lon=${place.longitude} replaced=$replaced guidanceStarted=false"
        val handoff = record(stage, install, replaced, detail)
        if (launched) {
            TrialLog.write(context, TripEvents.APP_OPENED, detail)
            TrialLog.write(context, TripEvents.GUIDANCE_REQUESTED, detail)
            if (replaced) TrialLog.write(context, "ROUTE_REPLACE_REQUEST", detail)
        } else {
            TrialLog.write(context, stage.name, detail)
        }
        return handoff
    }

    fun openSearch(context: Context, query: String): NameSearchRecord {
        val install = TmapStatus.inspect(context)
        TrialLog.write(
            context,
            "TMAP_PACKAGE",
            "installed=${install.installed} version=${install.versionName} code=${install.versionCode}"
        )
        val name = query.trim()
        if (name.length < 2 || !install.installed) {
            val stage = NameSearchPolicy.stage(name, install.installed, false)
            if (!install.installed) TmapStatus.openStore(context)
            val record = NameSearchRecord(stage, detail = "query=$name guidanceStarted=false")
            TrialLog.write(context, stage.name, record.detail)
            return record
        }
        val uri = Uri.parse("tmap://search").buildUpon()
            .appendQueryParameter("name", name)
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .setPackage(AppLinks.TMAP_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        val stage = NameSearchPolicy.stage(name, true, launched)
        val detail = "query=$name guidanceStarted=false"
        val record = NameSearchRecord(stage, detail = detail)
        TrialLog.write(context, stage.name, detail)
        if (launched) TrialLog.write(context, TripEvents.APP_OPENED, detail)
        return record
    }

    private fun record(
        stage: HandoffStage,
        install: TmapInstall,
        replaced: Boolean,
        detail: String
    ) = HandoffRecord(stage, install.versionName, install.versionCode, replaced, HandoffPolicy.GUIDANCE_STARTED, detail)
}
