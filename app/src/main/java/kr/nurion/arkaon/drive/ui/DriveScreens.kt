package kr.nurion.arkaon.drive.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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
                Page.Home -> "말로 확인하고 T맵으로 출발"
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
    Text(
        if (state.tmapInstalled) "T맵 연결됨 ${state.tmapVersion}" else "T맵 없음",
        color = if (state.tmapInstalled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.titleMedium
    )
    val around: (() -> Unit) -> Unit = { action ->
        if (state.appKeySet) onNeedPermissions(false, true, action) else action()
    }
    Text("무엇을 도와드릴까요?", style = MaterialTheme.typography.headlineSmall)
    Text("“아르카온, 회사로 가자”", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(
        onClick = { onNeedPermissions(false, false) { model.beginVoice() } },
        modifier = Modifier.fillMaxWidth().height(64.dp)
    ) { Text("음성으로 말하기") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(onClick = model::guideHome, modifier = Modifier.weight(1f).height(72.dp)) {
            Text(home?.name ?: "우리 집")
        }
        Button(onClick = model::guideWork, modifier = Modifier.weight(1f).height(72.dp)) {
            Text(work?.name ?: "회사")
        }
    }
    Button(onClick = model::guideRecent, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("최근 목적지") }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { around { model.nearbyGas() } },
            modifier = Modifier.weight(1f).height(64.dp)
        ) { Text("주변 주유소") }
        OutlinedButton(
            onClick = { around { model.nearbyParking() } },
            modifier = Modifier.weight(1f).height(64.dp)
        ) { Text("주변 주차장") }
    }
    TextButton(onClick = { around { model.cheapestGas() } }) { Text("가장 저렴한 주유소") }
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
        Button(onClick = model::releaseStandby, modifier = Modifier.fillMaxWidth()) { Text("음성 대기 중단") }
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
