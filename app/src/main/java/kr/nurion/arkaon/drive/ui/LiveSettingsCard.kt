package kr.nurion.arkaon.drive.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kr.nurion.arkaon.drive.global.live.*
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LiveSettingsCard(onChanged: (LiveSettings) -> Unit = {}) {
    val context = LocalContext.current
    val store = remember(context) { LivePreferences(context) }
    var country by remember { mutableStateOf(store.country()) }
    var settings by remember { mutableStateOf(store.load(country)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, store) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                country = store.country()
                settings = store.load(country)
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    var expanded by remember { mutableStateOf(false) }
    var languageExpanded by remember { mutableStateOf(false) }
    val countries = remember { Locale.getISOCountries().sortedBy { Locale("", it).getDisplayCountry(Locale.KOREAN) } }
    fun update(value: LiveSettings) {
        settings = value
        store.save(country, value)
        onChanged(value)
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ARKAON LIVE", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
            Text("세션 연결됨 · 공식 안내 데이터 수신 전")
            Box {
                OutlinedButton(onClick = { expanded = true }) { Text(Locale("", country).getDisplayCountry(Locale.KOREAN)) }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    countries.forEach { code ->
                        DropdownMenuItem(text = { Text(Locale("", code).getDisplayCountry(Locale.KOREAN)) }, onClick = {
                            store.select(code); country = code; settings = store.load(code); onChanged(settings); expanded = false
                        })
                    }
                }
            }
            Text("사용자 안내 언어")
            Box {
                OutlinedButton(onClick = { languageExpanded = true }) {
                    Text(Locale.forLanguageTag(settings.language).getDisplayName(Locale.KOREAN))
                }
                DropdownMenu(expanded = languageExpanded, onDismissRequest = { languageExpanded = false }) {
                    GuidanceLanguage.supported().forEach { language ->
                        DropdownMenuItem(text = { Text(Locale.forLanguageTag(language).getDisplayName(Locale.KOREAN)) }, onClick = {
                            store.selectLanguage(language)
                            settings = store.load(country)
                            onChanged(settings)
                            languageExpanded = false
                        })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("사용자 언어 추가 안내", modifier = Modifier.weight(1f))
                Switch(checked = settings.mode == LiveMode.DUAL, onCheckedChange = {
                    update(settings.copy(mode = if (it) LiveMode.DUAL else LiveMode.LOCAL_ONLY))
                })
            }
            val enabled = settings.mode == LiveMode.DUAL
            Text(if (enabled) "현지어 + 사용자 언어 (연동 후 적용)" else "현지어만 안내")
            Text("아르카온 음량 ${(settings.volume * 100).roundToInt()}%")
            Slider(value = settings.volume, onValueChange = { update(settings.copy(volume = it)) }, enabled = enabled)
            Text("말하기 속도 ${(settings.speed * 100).roundToInt()}%")
            Slider(value = settings.speed, onValueChange = { update(settings.copy(speed = it)) }, valueRange = 0.7f..1.5f, enabled = enabled)
            Text("원본 종료 후 간격 ${settings.delayMs}ms")
            Slider(value = settings.delayMs.toFloat(), onValueChange = { update(settings.copy(delayMs = it.toLong())) }, valueRange = 0f..2000f, steps = 3, enabled = enabled)
            Row {
                FilterChip(selected = settings.detail == Detail.SHORT, onClick = { update(settings.copy(detail = Detail.SHORT)) }, label = { Text("간결") }, enabled = enabled)
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = settings.detail == Detail.STANDARD, onClick = { update(settings.copy(detail = Detail.STANDARD)) }, label = { Text("표준") }, enabled = enabled)
            }
            TextButton(onClick = { update(LiveSettings(language = settings.language)) }) { Text("이 국가 기본 설정 복원") }
            Text("끄면 대기 문장과 아르카온 음성만 취소합니다. 현지 내비게이션 안내는 바꾸지 않으며, 안내 데이터가 오기 전에는 추가 음성이 나오지 않습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    MapSelectorCard(country)
}
