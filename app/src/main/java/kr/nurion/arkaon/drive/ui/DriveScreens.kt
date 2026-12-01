package kr.nurion.arkaon.drive.ui

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kr.nurion.arkaon.drive.DriveUiState
import kr.nurion.arkaon.drive.DriveViewModel
import kr.nurion.arkaon.drive.Page
import kr.nurion.arkaon.drive.Phase
import kr.nurion.arkaon.drive.logic.PlaceCandidate
import kr.nurion.arkaon.drive.update.UpdateSnapshot

@Composable
fun DriveApp(
    state: DriveUiState,
    model: DriveViewModel,
    onNeedPermissions: (includeWake: Boolean, includeLocation: Boolean, after: () -> Unit) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("ARKAON DRIVE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(
            when (state.page) {
                Page.Home -> "어디로 떠나시나요?"
                Page.Voice -> "목적지 확인"
                Page.Places -> "저장한 목적지"
                Page.Settings -> "연결 설정"
            },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        when (state.page) {
            Page.Home -> HomePage(state, model, onNeedPermissions)
            Page.Voice -> VoicePage(state, model)
            Page.Places -> PlacesPage(state, model)
            Page.Settings -> SettingsPage(state, model, onNeedPermissions)
        }
    }
}

@Composable
private fun HomePage(
    state: DriveUiState,
    model: DriveViewModel,
    onNeedPermissions: (includeWake: Boolean, includeLocation: Boolean, after: () -> Unit) -> Unit
) {
    val home = state.places.lastOrNull { it.role == kr.nurion.arkaon.drive.logic.PlaceRole.HOME }
    val work = state.places.lastOrNull { it.role == kr.nurion.arkaon.drive.logic.PlaceRole.WORK }
    val around: (() -> Unit) -> Unit = { action ->
        if (state.appKeySet) onNeedPermissions(false, true, action) else action()
    }
    Text("당신의 목소리가 길의 시작입니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    VoiceOrb(listening = false, label = "음성으로 말하기") {
        onNeedPermissions(false, false) { model.beginVoice() }
    }
    Text("“아르카온, 회사로 가자”", color = MaterialTheme.colorScheme.primary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Shortcut(home?.name ?: "우리 집", model::guideHome, Modifier.weight(1f))
        Shortcut(work?.name ?: "회사", model::guideWork, Modifier.weight(1f))
        Shortcut("최근 목적지", model::guideRecent, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ServiceCard("주유소", "주변 시설 검색", Modifier.weight(1f)) { around { model.nearbyGas() } }
        ServiceCard("주차장", "주변 시설 검색", Modifier.weight(1f)) { around { model.nearbyParking() } }
    }
    TextButton(
        onClick = { around { model.cheapestGas() } },
        modifier = Modifier.heightIn(min = 48.dp)
    ) { Text("가장 저렴한 주유소") }
    StatusCard(
        "T맵",
        if (state.tmapInstalled) "연결됨 ${state.tmapVersion}" else "설치되어 있지 않습니다."
    )
    StatusCard(
        "차량 블루투스",
        when {
            !state.carLink.permissionGranted -> "블루투스 권한이 필요합니다."
            !state.carLink.radioOn -> "블루투스가 꺼져 있습니다."
            state.carLink.devices.isEmpty() -> "연결된 차량 오디오가 없습니다."
            else -> "연결됨  ${state.carLink.devices.joinToString(", ")}"
        }
    )
    StatusCard("음성 대기", if (state.wakeEnabled) "“${state.draftPhrase}” 대기 중" else "꺼져 있습니다. 마이크는 해제되어 있습니다.")
    if (state.wakeEnabled) {
        Button(onClick = model::releaseStandby, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("음성 대기 중단")
        }
    }
    if (state.lastTrial.isNotBlank()) {
        StatusCard("시험 기록", state.lastTrial)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { model.open(Page.Places) }) { Text("저장 목적지") }
        TextButton(onClick = { model.open(Page.Settings) }) { Text("설정") }
    }
    if (!state.tmapInstalled) {
        TextButton(onClick = model::openTmapStore) { Text("T맵 설치") }
    }
    UpdateCard(state, model)
}

@Composable
private fun VoicePage(state: DriveUiState, model: DriveViewModel) {
    val hearing = state.phase is Phase.Listening ||
        state.phase is Phase.Confirming ||
        state.phase is Phase.ConfirmingName
    VoiceOrb(
        listening = hearing,
        label = if (hearing) "음성 인식 중입니다. 누르면 멈춥니다." else "음성으로 말하기"
    ) {
        if (hearing) model.cancel() else model.beginVoice()
    }
    Text(state.status, style = MaterialTheme.typography.titleMedium)
    if (state.transcript.isNotBlank()) {
        Text("들은 말  ${state.transcript}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val place = state.candidates.getOrNull(state.index)
    if (place != null) {
        CandidateCard(place, state.index + 1, state.candidates.size)
    }
    if (state.phase is Phase.Confirming || state.phase is Phase.ConfirmingName) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = model::confirm) { Text("안내") }
            if (state.phase is Phase.Confirming) {
                OutlinedButton(onClick = model::next) { Text("다음") }
            }
            OutlinedButton(onClick = model::cancel) { Text("취소") }
        }
        if (state.phase is Phase.Confirming) {
            TextButton(onClick = model::saveCurrent) { Text("이 목적지 저장") }
        }
    }
    if (state.phase is Phase.Failed || state.phase is Phase.Idle || state.phase is Phase.HandedOff) {
        Button(onClick = model::beginVoice) { Text("다시 말하기") }
    }
    TextButton(onClick = model::goHome) { Text("홈으로") }
    Text(
        "좌표가 확인된 뒤에만 출발합니다. 이름만 있으면 티맵 검색으로 넘기고, 안내 시작은 확인되기 전에 기록하지 않습니다.",
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun PlacesPage(state: DriveUiState, model: DriveViewModel) {
    var name by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    if (state.places.isEmpty()) {
        Text("저장된 목적지가 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    state.places.forEach { place ->
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(place.name, fontWeight = FontWeight.SemiBold)
                Text("${place.address}  ${place.latitude}, ${place.longitude}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row {
                    TextButton(onClick = { model.guideSaved(place) }) { Text("이 곳으로") }
                    TextButton(onClick = { model.assignRole(place.id, kr.nurion.arkaon.drive.logic.PlaceRole.HOME) }) { Text("집") }
                    TextButton(onClick = { model.assignRole(place.id, kr.nurion.arkaon.drive.logic.PlaceRole.WORK) }) { Text("회사") }
                    TextButton(onClick = { model.removePlace(place.id) }) { Text("삭제") }
                }
            }
        }
    }
    Text("직접 확인한 좌표만 추가하세요.", fontWeight = FontWeight.SemiBold)
    OutlinedTextField(name, { name = it }, label = { Text("이름") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(latitude, { latitude = it }, label = { Text("위도") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(longitude, { longitude = it }, label = { Text("경도") }, modifier = Modifier.fillMaxWidth())
    if (state.formError.isNotBlank()) Text(state.formError, color = MaterialTheme.colorScheme.error)
    Button(onClick = { model.addManual(name, latitude, longitude) }) { Text("저장") }
    TextButton(onClick = model::goHome) { Text("홈으로") }
}

@Composable
private fun SettingsPage(
    state: DriveUiState,
    model: DriveViewModel,
    onNeedPermissions: (includeWake: Boolean, includeLocation: Boolean, after: () -> Unit) -> Unit
) {
    var key by rememberSaveable { mutableStateOf(state.draftKey) }
    var url by rememberSaveable { mutableStateOf(state.draftUrl) }
    var phrase by rememberSaveable { mutableStateOf(state.draftPhrase) }
    var wake by rememberSaveable { mutableStateOf(state.wakeEnabled) }
    var carOnly by rememberSaveable { mutableStateOf(state.wakeOnlyInCar) }
    var history by rememberSaveable { mutableStateOf(state.historyConsent) }
    Text("T맵 앱 키는 이 기기에만 저장됩니다. 저장소에는 올리지 마세요.")
    OutlinedTextField(
        key,
        { key = it },
        label = { Text("T맵 앱 키") },
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(url, { url = it }, label = { Text("업데이트 주소") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(phrase, { phrase = it }, label = { Text("호출어") }, modifier = Modifier.fillMaxWidth())
    SwitchRow("호출어 사용", wake) { wake = it }
    SwitchRow("차량 블루투스에 연결됐을 때만", carOnly) { carOnly = it }
    SwitchRow("방문 이력을 이 기기에 저장", history) { history = it }
    if (state.formError.isNotBlank()) Text(state.formError, color = MaterialTheme.colorScheme.error)
    Button(onClick = {
        val save = {
            model.applySettings(key, url, phrase, wake, carOnly, history)
            Unit
        }
        if (wake) onNeedPermissions(true, false, save) else save()
    }) { Text("저장") }
    TextButton(onClick = model::goHome) { Text("홈으로") }
}

@Composable
private fun UpdateCard(state: DriveUiState, model: DriveViewModel) {
    val text = when (val update = state.update) {
        UpdateSnapshot.Checking -> "버전을 확인하고 있습니다."
        is UpdateSnapshot.Current -> "현재 배포와 같거나, 받을 파일이 아직 없습니다. ${update.versionName}"
        is UpdateSnapshot.Available -> "새 버전 ${update.info.versionName}. ${update.info.notes}"
        is UpdateSnapshot.Downloading -> "APK를 받는 중입니다."
        is UpdateSnapshot.ReadyToInstall -> "설치할 준비가 되었습니다."
        is UpdateSnapshot.Failed -> update.reason
    }
    StatusCard("업데이트", text) {
        when (state.update) {
            is UpdateSnapshot.Available -> TextButton(onClick = model::downloadUpdate) { Text("APK 받기") }
            is UpdateSnapshot.ReadyToInstall -> TextButton(onClick = model::installUpdate) { Text("설치") }
            else -> Unit
        }
    }
}

@Composable
private fun VoiceOrb(listening: Boolean, label: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .semantics {
                    contentDescription = label
                    role = Role.Button
                }
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(220.dp)
                    .background(Brush.radialGradient(listOf(Color(0x3354D7B7), Color.Transparent)), CircleShape)
            )
            Box(Modifier.size(176.dp).border(1.dp, Color(0x447CDECF), CircleShape))
            Box(Modifier.size(132.dp).border(1.dp, Color(0x447CDECF), CircleShape))
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color(0xFFB6FFEE), CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFFD0FFEF), Color(0xFF6CE8C4), Color(0xFF146F71)))),
                contentAlignment = Alignment.Center
            ) {
                Text(if (listening) "멈추기" else "말하기", color = Color(0xFF082F35), fontWeight = FontWeight.SemiBold)
            }
        }
        if (listening && !reduceMotion) ActiveWave() else StillWave(if (listening) 0.75f else 0.35f)
    }
}

@Composable
private fun ActiveWave() {
    val bases = listOf(8, 18, 10, 22, 12, 26, 14, 20, 11, 24, 16, 19, 9)
    val transition = rememberInfiniteTransition(label = "recognition-wave")
    Row(
        modifier = Modifier.fillMaxWidth().height(36.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        bases.forEachIndexed { index, base ->
            val scale by transition.animateFloat(
                initialValue = 0.45f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(520, delayMillis = index * 30), RepeatMode.Reverse),
                label = "bar$index"
            )
            WaveBar(base * scale)
        }
    }
}

@Composable
private fun StillWave(scale: Float) {
    val bases = listOf(8, 18, 10, 22, 12, 26, 14, 20, 11, 24, 16, 19, 9)
    Row(
        modifier = Modifier.fillMaxWidth().height(36.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        bases.forEach { base -> WaveBar(base * scale) }
    }
}

@Composable
private fun WaveBar(height: Float) {
    Box(
        Modifier
            .padding(horizontal = 2.dp)
            .width(3.dp)
            .height(height.dp)
            .background(Color(0xFF7ADDC6), RoundedCornerShape(4.dp))
    )
}

@Composable
private fun Shortcut(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        label,
        modifier = modifier
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = label
                role = Role.Button
            }
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun ServiceCard(title: String, body: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 72.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatusCard(title: String, body: String, extra: @Composable () -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(body)
            extra()
        }
    }
}

@Composable
private fun CandidateCard(place: PlaceCandidate, position: Int, total: Int) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$position / $total", color = MaterialTheme.colorScheme.primary)
            Text(place.name, style = MaterialTheme.typography.titleLarge)
            if (place.address.isNotBlank()) Text(place.address)
            Text("${place.latitude}, ${place.longitude}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
