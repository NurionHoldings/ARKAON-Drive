package kr.nurion.arkaon.drive.ui

import android.content.Intent
import android.content.Context
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kr.nurion.arkaon.drive.global.maps.*
import java.util.Locale

@Composable
fun MapSelectorCard(country: String) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(MapMode.WALK) }
    var error by remember { mutableStateOf("") }
    val prefs = remember(context) { context.getSharedPreferences("arkaon_map_preferences", Context.MODE_PRIVATE) }
    val key = "$country." + mode.name
    var preferred by remember(key) { mutableStateOf(prefs.getString(key, null)) }
    var refresh by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh++ }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ARKAON MAP SELECTOR", color = MaterialTheme.colorScheme.primary)
            Text(Locale("", country).getDisplayCountry(Locale.KOREAN) + " 지도 후보")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MapMode.values().forEach { item ->
                    FilterChip(selected = mode == item, onClick = { mode = item }, label = {
                        Text(when(item) { MapMode.WALK -> "도보"; MapMode.DRIVE -> "차량"; MapMode.TRANSIT -> "대중교통" })
                    })
                }
            }
            val candidates = MapCatalog.candidates(country, mode).sortedByDescending { it.name == preferred }
            if (candidates.isEmpty()) Text("검토된 후보가 없습니다.")
            candidates.forEach { candidate ->
                val launch = remember(candidate, refresh) { candidate.packageName?.let { context.packageManager.getLaunchIntentForPackage(it) } }
                Text(candidate.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "추천 후보 · " + when {
                        candidate.packageName == null -> "설치 상태 미확인"
                        launch != null -> "설치됨"
                        else -> "설치 또는 실행 상태 미확인"
                    } + " · 통역 연동 검증 전"
                )
                TextButton(onClick = {
                    preferred = candidate.name
                    prefs.edit().putString(key, candidate.name).apply()
                }) { Text(if (preferred == candidate.name) "선호 지도로 저장됨" else "선호 지도 저장") }
                if (launch != null) {
                    OutlinedButton(onClick = {
                        error = if (runCatching { context.startActivity(launch) }.isSuccess) "" else "지도 앱을 열 수 없습니다."
                    }) { Text("지도 앱 실행") }
                } else {
                OutlinedButton(onClick = {
                    val url = candidate.packageName?.let { "https://play.google.com/store/apps/details?id=" + it } ?: candidate.officialSite
                    error = if (runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.isSuccess) "" else "설치 안내 페이지를 열 수 없습니다."
                }) { Text(if (candidate.packageName == null) "공식 사이트 확인" else "Google Play 설치 페이지") }
                }
            }
            Text("설치 전 개발사와 지역 지원 여부를 확인하세요. 설치 후 위치 권한, 언어, 목적지 검색을 확인하세요. 아르카온 실시간 통역은 별도 검증이 필요합니다.")
            if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }
}
