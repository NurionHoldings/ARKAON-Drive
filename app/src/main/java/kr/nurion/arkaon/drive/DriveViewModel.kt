package kr.nurion.arkaon.drive

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kr.nurion.arkaon.drive.bluetooth.CarBluetoothMonitor
import kr.nurion.arkaon.drive.bluetooth.CarLink
import kr.nurion.arkaon.drive.data.AppSettings
import kr.nurion.arkaon.drive.data.DestinationStore
import kr.nurion.arkaon.drive.data.TrialLog
import kr.nurion.arkaon.drive.logic.ConfirmWord
import kr.nurion.arkaon.drive.logic.CoordinatePolicy
import kr.nurion.arkaon.drive.logic.CoordinateSource
import kr.nurion.arkaon.drive.logic.DeparturePolicy
import kr.nurion.arkaon.drive.logic.DestinationMatch
import kr.nurion.arkaon.drive.logic.DriveCommand
import kr.nurion.arkaon.drive.logic.DriveCommands
import kr.nurion.arkaon.drive.logic.EdcGate
import kr.nurion.arkaon.drive.logic.HandoffStage
import kr.nurion.arkaon.drive.logic.NameSearchStage
import kr.nurion.arkaon.drive.logic.StartGuidancePolicy
import kr.nurion.arkaon.drive.logic.PlaceCandidate
import kr.nurion.arkaon.drive.logic.PlaceRole
import kr.nurion.arkaon.drive.logic.SavedDestination
import kr.nurion.arkaon.drive.logic.TripEvents
import kr.nurion.arkaon.drive.logic.VisitRecall
import kr.nurion.arkaon.drive.logic.VoiceIntent
import kr.nurion.arkaon.drive.logic.toCandidate
import kr.nurion.arkaon.drive.global.live.LiveBridge
import kr.nurion.arkaon.drive.global.live.LiveSettings
import kr.nurion.arkaon.drive.location.CurrentFix
import kr.nurion.arkaon.drive.tmap.TmapNavigator
import kr.nurion.arkaon.drive.tmap.TmapOilSearch
import kr.nurion.arkaon.drive.tmap.TmapPoiSearch
import kr.nurion.arkaon.drive.tmap.searchNearby
import kr.nurion.arkaon.drive.tmap.TmapStatus
import kr.nurion.arkaon.drive.update.UpdateChecker
import kr.nurion.arkaon.drive.update.UpdateSnapshot
import kr.nurion.arkaon.drive.voice.VoiceIO
import kr.nurion.arkaon.drive.wake.WakeWordService
import java.util.UUID

enum class Page { Home, Voice, Places, Settings }

sealed interface Phase {
    data object Idle : Phase
    data object Listening : Phase
    data object Searching : Phase
    data object Confirming : Phase
    data class ConfirmingName(val query: String, val reason: String) : Phase
    data object HandedOff : Phase
    data class Failed(val message: String) : Phase
}

data class DriveUiState(
    val page: Page = Page.Home,
    val phase: Phase = Phase.Idle,
    val status: String = "대기 중",
    val transcript: String = "",
    val candidates: List<PlaceCandidate> = emptyList(),
    val index: Int = 0,
    val tmapInstalled: Boolean = false,
    val tmapVersion: String = "",
    val lastTrial: String = "",
    val carLink: CarLink = CarLink(permissionGranted = false, radioOn = false, devices = emptyList()),
    val places: List<SavedDestination> = emptyList(),
    val update: UpdateSnapshot = UpdateSnapshot.Checking,
    val appKeySet: Boolean = false,
    val draftKey: String = "",
    val draftUrl: String = AppLinks.UPDATE_URL,
    val draftPhrase: String = AppLinks.WAKE_DEFAULT,
    val wakeEnabled: Boolean = false,
    val wakeOnlyInCar: Boolean = true,
    val historyConsent: Boolean = false,
    val formError: String = "",
    val recognizing: Boolean = false
)

class DriveViewModel(app: Application) : AndroidViewModel(app) {
    private val settings = AppSettings(app)
    private val store = DestinationStore(app)
    private val voice = VoiceIO(app)
    private val live = LiveBridge(app)
    private val bluetooth = CarBluetoothMonitor(app)
    private val fix = CurrentFix(app)
    private val _ui = MutableStateFlow(DriveUiState())
    val ui: StateFlow<DriveUiState> = _ui
    private var misses = 0
    private var repeatSearch: (() -> Unit)? = null

    init {
        bluetooth.start()
        viewModelScope.launch {
            bluetooth.link.collect { link -> _ui.update { it.copy(carLink = link) } }
        }
        viewModelScope.launch {
            voice.recognizing.collect { active -> _ui.update { it.copy(recognizing = active) } }
        }
        refresh()
    }

    fun refresh() {
        bluetooth.refresh()
        val app = getApplication<Application>()
        val install = TmapStatus.inspect(app)
        _ui.update {
            it.copy(
                tmapInstalled = install.installed,
                tmapVersion = if (install.installed) "${install.versionName} (${install.versionCode})" else "",
                lastTrial = TrialLog.last(app),
                places = store.all(),
                appKeySet = settings.tmapAppKey.isNotBlank(),
                draftKey = settings.tmapAppKey,
                draftUrl = settings.updateUrl,
                draftPhrase = settings.wakePhrase,
                wakeEnabled = settings.wakeEnabled,
                wakeOnlyInCar = settings.wakeOnlyInCar,
                historyConsent = settings.historyConsent
            )
        }
        viewModelScope.launch {
            val info = runCatching {
                withContext(Dispatchers.IO) { UpdateChecker.fetch(settings.updateUrl) }
            }.getOrNull()
            val snapshot = if (info == null) {
                UpdateChecker.snapshot(app, versionCode(), null).let { current ->
                    if (current is UpdateSnapshot.Checking) UpdateSnapshot.Failed("버전 확인에 실패했습니다.") else current
                }
            } else {
                UpdateChecker.snapshot(app, versionCode(), info)
            }
            _ui.update { it.copy(update = snapshot) }
        }
    }

    fun open(page: Page) {
        _ui.update { it.copy(page = page, formError = "") }
    }

    fun goHome() {
        voice.stop()
        misses = 0
        _ui.update { it.copy(page = Page.Home, phase = Phase.Idle, status = "대기 중") }
        resumeWake()
    }

    fun beginVoice() = listenFor("무엇을 도와드릴까요?")

    fun beginFromWake(query: String?) {
        if (query.isNullOrBlank()) {
            beginVoice()
        } else {
            pauseWake()
            _ui.update { it.copy(page = Page.Voice, transcript = query) }
            handleCommand(query)
        }
    }

    fun confirm() {
        val pending = _ui.value.phase as? Phase.ConfirmingName
        when {
            pending != null -> openNameSearch(pending.query)
            DeparturePolicy.mayRequestGuidance(coordinatesReady(), ConfirmWord.Confirm) -> handOff()
            else -> refuseUnconfirmed()
        }
    }

    fun next() {
        val pending = _ui.value.phase as? Phase.ConfirmingName
        if (pending != null) {
            offerNameSearch(pending.query, "다음 후보는 없습니다. ${pending.reason}")
            return
        }
        voice.stop()
        val state = _ui.value
        if (state.index + 1 >= state.candidates.size) {
            _ui.update { it.copy(status = "다음 후보가 없습니다.") }
            voice.speak("다음 후보가 없습니다.")
            return
        }
        _ui.update { it.copy(index = it.index + 1) }
        misses = 0
        ask()
    }

    fun cancel() {
        voice.stop()
        _ui.update { it.copy(phase = Phase.Idle, status = "취소했습니다.") }
        voice.speak("취소했습니다.") { resumeWake() }
    }

    fun saveCurrent() {
        val place = _ui.value.candidates.getOrNull(_ui.value.index) ?: return
        store.add(
            SavedDestination(
                id = UUID.randomUUID().toString(),
                name = place.name,
                address = place.address,
                latitude = place.latitude,
                longitude = place.longitude,
                source = place.source,
                savedAtEpochMs = System.currentTimeMillis()
            )
        )
        _ui.update { it.copy(places = store.all(), status = "저장했습니다. ${place.name}") }
    }

    fun addManual(name: String, latitude: String, longitude: String) {
        val lat = latitude.trim().toDoubleOrNull()
        val lon = longitude.trim().toDoubleOrNull()
        if (name.isBlank() || lat == null || lon == null || !CoordinatePolicy.isUsable(lat, lon)) {
            _ui.update { it.copy(formError = "이름과 국내 범위의 위도, 경도가 필요합니다.") }
            return
        }
        store.add(
            SavedDestination(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                address = "직접 확인한 좌표",
                latitude = lat,
                longitude = lon,
                source = CoordinateSource.USER_CONFIRMED,
                savedAtEpochMs = System.currentTimeMillis()
            )
        )
        _ui.update { it.copy(places = store.all(), formError = "", status = "목적지를 저장했습니다.") }
    }

    fun removePlace(id: String) {
        store.remove(id)
        _ui.update { it.copy(places = store.all()) }
    }

    fun guideSaved(place: SavedDestination) {
        pauseWake()
        _ui.update {
            it.copy(
                page = Page.Voice,
                candidates = listOf(place.toCandidate()),
                index = 0,
                transcript = place.name
            )
        }
        misses = 0
        ask()
    }

    fun guideHome() = guideRegistered(PlaceRole.HOME, "등록된 집이 없습니다.")

    fun guideWork() = guideRegistered(PlaceRole.WORK, "등록된 회사가 없습니다.")

    fun guideRecent() {
        val latest = store.history().firstOrNull()
        if (latest == null) tell("최근 목적지가 없습니다.") else guideSaved(latest)
    }

    fun nearbyGas() = searchAround(AroundKind.GAS)

    fun nearbyParking() = searchAround(AroundKind.PARKING)

    fun cheapestGas() = searchAround(AroundKind.CHEAP)

    fun assignRole(id: String, role: PlaceRole) {
        store.setRole(id, role)
        _ui.update { it.copy(places = store.all(), status = "지정했습니다.") }
    }

    fun applySettings(
        key: String,
        url: String,
        phrase: String,
        wake: Boolean,
        carOnly: Boolean,
        history: Boolean
    ): Boolean {
        if (phrase.trim().length < 2) {
            _ui.update { it.copy(formError = "호출어는 두 글자 이상이어야 합니다.") }
            return false
        }
        if (!url.trim().startsWith("https://")) {
            _ui.update { it.copy(formError = "업데이트 주소는 https 로 시작해야 합니다.") }
            return false
        }
        if (wake && missingPermissions(includeWake = true).isNotEmpty()) {
            _ui.update { it.copy(formError = "호출어를 켜려면 마이크, 블루투스, 알림 권한이 필요합니다.") }
            return false
        }
        settings.tmapAppKey = key
        settings.updateUrl = url
        settings.wakePhrase = phrase
        settings.wakeOnlyInCar = carOnly
        settings.historyConsent = history
        settings.wakeEnabled = wake
        val app = getApplication<Application>()
        val service = Intent(app, WakeWordService::class.java)
        if (wake) {
            val started = runCatching { ContextCompat.startForegroundService(app, service) }.isSuccess
            if (!started) {
                settings.wakeEnabled = false
                _ui.update { it.copy(formError = "호출어 서비스를 시작하지 못했습니다.") }
                refresh()
                return false
            }
        } else {
            app.stopService(service)
        }
        _ui.update { it.copy(formError = "") }
        refresh()
        return true
    }

    fun downloadUpdate() {
        val available = _ui.value.update as? UpdateSnapshot.Available ?: return
        UpdateChecker.enqueue(getApplication(), available.info)
        refresh()
    }

    fun installUpdate() {
        val ready = _ui.value.update as? UpdateSnapshot.ReadyToInstall ?: return
        UpdateChecker.install(getApplication(), ready.file, ready.downloadId)
    }

    fun releaseStandby() {
        settings.wakeEnabled = false
        val app = getApplication<Application>()
        app.startService(Intent(app, WakeWordService::class.java).setAction(AppLinks.ACTION_RELEASE))
        TrialLog.write(app, "MIC_RELEASE", "user")
        _ui.update { it.copy(wakeEnabled = false, status = "음성 대기를 멈추고 마이크를 해제했습니다.", lastTrial = TrialLog.last(app)) }
    }

    fun openTmapStore() {
        TmapStatus.openStore(getApplication())
    }

    fun missingPermissions(includeWake: Boolean, includeLocation: Boolean = false): Array<String> {
        val needed = mutableListOf<String>()
        if (!micGranted()) needed += Manifest.permission.RECORD_AUDIO
        if (Build.VERSION.SDK_INT >= 31 && !granted(Manifest.permission.BLUETOOTH_CONNECT)) {
            needed += Manifest.permission.BLUETOOTH_CONNECT
        }
        if (includeWake && Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (includeLocation) {
            if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) needed += Manifest.permission.ACCESS_FINE_LOCATION
            if (!granted(Manifest.permission.ACCESS_COARSE_LOCATION)) needed += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        return needed.toTypedArray()
    }

    fun applyLiveSettings(value: LiveSettings) {
        live.apply(value)
    }

    override fun onCleared() {
        live.shutdown()
        voice.shutdown()
        bluetooth.stop()
        super.onCleared()
    }

    private fun listenFor(prompt: String) {
        if (!micGranted()) {
            fail("마이크 권한이 필요합니다.")
            return
        }
        pauseWake()
        _ui.update {
            it.copy(page = Page.Voice, phase = Phase.Listening, transcript = "", candidates = emptyList(), status = prompt)
        }
        voice.speakThenListen(prompt, carAudio(), ::handleCommand, ::fail)
    }

    private fun handleCommand(text: String) {
        _ui.update { it.copy(transcript = text) }
        live.command(text)?.let {
            tell(it)
            return
        }
        if (refuseUnverifiedStart(text)) return
        when (val command = DriveCommands.parse(text, settings.wakePhrase)) {
            DriveCommand.Wake -> listenFor("명령을 말씀해 주세요.")
            DriveCommand.GoHome -> guideRegistered(PlaceRole.HOME, "등록된 집이 없습니다.")
            DriveCommand.GoWork -> guideRegistered(PlaceRole.WORK, "등록된 회사가 없습니다.")
            is DriveCommand.GoPlace -> onQuery(command.query)
            DriveCommand.NearbyGas -> searchAround(AroundKind.GAS)
            DriveCommand.NearbyParking -> searchAround(AroundKind.PARKING)
            DriveCommand.CheapestGas -> searchAround(AroundKind.CHEAP)
            DriveCommand.ChangeDestination -> listenFor(EdcGate.CHANGE)
            DriveCommand.Remaining -> tell(EdcGate.REMAINING)
            DriveCommand.StopGuidance -> tell(EdcGate.STOP)
            is DriveCommand.Recall -> recall(command.query)
            DriveCommand.Unknown -> onQuery(text)
        }
    }

    private fun guideRegistered(role: PlaceRole, missing: String) {
        val place = store.roleOf(role)
        if (place == null) {
            tell(missing)
            return
        }
        _ui.update {
            it.copy(page = Page.Voice, candidates = listOf(place.toCandidate()), index = 0, transcript = place.name)
        }
        handOff()
    }

    private fun recall(query: String) {
        if (!settings.historyConsent && store.history().isEmpty()) {
            tell("방문 이력을 저장하지 않고 있습니다. 설정에서 동의한 뒤 다시 말해 주세요.")
            return
        }
        val found = VisitRecall.match(query, store.history())
        if (found.isEmpty()) {
            tell("지난 방문에서 그 장소를 찾지 못했습니다.")
            return
        }
        misses = 0
        _ui.update { it.copy(candidates = found.map { it.toCandidate() }, index = 0, transcript = query) }
        ask("지난번 방문한 ${found.first().name}. 그곳으로 안내할까요?")
    }

    private fun searchAround(kind: AroundKind) {
        repeatSearch = { searchAround(kind) }
        val spokenQuery = if (kind == AroundKind.PARKING) "주차장" else "주유소"
        TrialLog.write(getApplication(), TripEvents.SEARCH_REQUESTED, "query=$spokenQuery")
        if (settings.tmapAppKey.isBlank()) {
            TrialLog.write(getApplication(), TripEvents.SEARCH_RESULTS_RECEIVED, "count=0 query=$spokenQuery")
            val reason = if (kind == AroundKind.CHEAP) {
                "가격 비교에는 티맵 앱 키가 필요합니다."
            } else {
                "좌표 검색에는 티맵 앱 키가 필요합니다."
            }
            offerNameSearch(spokenQuery, reason)
            return
        }
        val fine = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = granted(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (!fine && !coarse) {
            tell("주변 검색에는 위치 권한이 필요합니다.")
            return
        }
        val label = when (kind) {
            AroundKind.GAS -> "주변 주유소"
            AroundKind.PARKING -> "주변 주차장"
            AroundKind.CHEAP -> "가장 저렴한 주유소"
        }
        pauseWake()
        _ui.update { it.copy(page = Page.Voice, phase = Phase.Searching, status = "$label 검색 중") }
        viewModelScope.launch {
            val point = withContext(Dispatchers.IO) { fix.read() }
            if (point == null || !CoordinatePolicy.isUsable(point.first, point.second)) {
                tell("현재 위치를 확인하지 못했습니다.")
                return@launch
            }
            val found = runCatching {
                withContext(Dispatchers.IO) {
                    when (kind) {
                        AroundKind.GAS -> TmapPoiSearch.searchNearby(settings.tmapAppKey, "주유소", point.first, point.second)
                        AroundKind.PARKING -> TmapPoiSearch.searchNearby(settings.tmapAppKey, "주차장", point.first, point.second)
                        AroundKind.CHEAP -> TmapOilSearch.cheapestGasoline(settings.tmapAppKey, point.first, point.second)
                    }
                }
            }
            val places = found.getOrElse {
                val message = it.message ?: "주변 검색에 실패했습니다."
                TrialLog.write(getApplication(), "TMAP_API", message)
                TrialLog.write(getApplication(), TripEvents.SEARCH_RESULTS_RECEIVED, "count=0 query=$label")
                offerNameSearch(label, message)
                return@launch
            }
            TrialLog.write(getApplication(), TripEvents.SEARCH_RESULTS_RECEIVED, "count=${places.size} query=$label")
            if (places.isEmpty()) {
                offerNameSearch(label, "$label 좌표를 찾지 못했습니다.")
                return@launch
            }
            misses = 0
            _ui.update { it.copy(candidates = places, index = 0, transcript = label) }
            val first = places.first()
            val custom = if (kind == AroundKind.CHEAP) "가장 저렴한 ${first.name}. ${first.address}. 이 곳으로 안내할까요?" else null
            ask(custom)
        }
    }

    private fun tell(message: String) {
        voice.stop()
        _ui.update { it.copy(page = Page.Voice, phase = Phase.Idle, status = message) }
        voice.speak(message) { resumeWake() }
    }

    private fun onQuery(text: String) {
        repeatSearch = { onQuery(text) }
        _ui.update { it.copy(phase = Phase.Searching, transcript = text, status = "“$text” 검색 중") }
        TrialLog.write(getApplication(), TripEvents.SEARCH_REQUESTED, "query=$text")
        viewModelScope.launch {
            val local = DestinationMatch.rank(text, store.all()).map { it.toCandidate() }
            val key = settings.tmapAppKey
            var remoteNote = ""
            val remote = if (key.isBlank()) {
                emptyList()
            } else {
                runCatching { withContext(Dispatchers.IO) { TmapPoiSearch.search(key, text) } }
                    .onFailure {
                        remoteNote = it.message ?: "T맵 검색에 실패했습니다."
                        TrialLog.write(getApplication(), "TMAP_API", remoteNote)
                    }
                    .getOrDefault(emptyList())
            }
            val found = (local + remote).distinctBy { "${it.name}|${it.latitude}|${it.longitude}" }
            TrialLog.write(getApplication(), TripEvents.SEARCH_RESULTS_RECEIVED, "count=${found.size} query=$text")
            if (found.isEmpty()) {
                val reason = when {
                    remoteNote.isNotBlank() -> remoteNote
                    key.isBlank() -> "저장한 좌표가 없습니다."
                    else -> "조건에 맞는 좌표를 찾지 못했습니다."
                }
                offerNameSearch(text, reason)
                return@launch
            }
            misses = 0
            _ui.update { it.copy(candidates = found, index = 0, formError = remoteNote) }
            ask()
        }
    }

    private fun ask(custom: String? = null) {
        val state = _ui.value
        val places = state.candidates
        val place = places.getOrNull(state.index) ?: return fail("안내할 후보가 없습니다.")
        val spoken = custom ?: buildString {
            if (places.size > 1 && state.index == 0) {
                append("${places.size}곳을 찾았습니다. ")
                places.forEachIndexed { itemIndex, item ->
                    append(VoiceIntent.ordinalLabel(itemIndex)).append(" ").append(item.name).append(". ")
                }
            }
            if (places.size > 1) append(VoiceIntent.ordinalLabel(state.index)).append(" ")
            append(place.name)
            if (place.address.isNotBlank()) append(". ").append(place.address)
            append(". 이 곳으로 출발할까요?")
        }
        _ui.update { it.copy(page = Page.Voice, phase = Phase.Confirming, status = spoken) }
        voice.speakThenListen("$spoken 번호, 출발, 다른 곳, 다시 검색, 취소라고 말씀해 주세요.", carAudio(), ::onAnswer, ::fail)
    }

    private fun refuseUnverifiedStart(text: String): Boolean {
        if (!StartGuidancePolicy.isCommand(text)) return false
        val selected = StartGuidancePolicy.select(
            AppLinks.TMAP_PACKAGE,
            confirmedDestination = false,
            freshRequest = false,
            buttons = emptyList()
        )
        if (selected != null) return false
        tell("안내 시작 버튼을 확인하지 못해 길안내를 시작하지 않습니다.")
        return true
    }

    private fun onAnswer(text: String) {
        _ui.update { it.copy(transcript = text) }
        if (refuseUnverifiedStart(text)) return
        when (val command = VoiceIntent.parse(text)) {
            ConfirmWord.Confirm -> confirm()
            ConfirmWord.Depart -> if (DeparturePolicy.mayRequestGuidance(coordinatesReady(), command)) handOff() else refuseUnconfirmed()
            is ConfirmWord.Select -> selectCandidate(command.index, command.proceed)
            ConfirmWord.Next -> next()
            ConfirmWord.Again -> again()
            ConfirmWord.Cancel -> cancel()
            ConfirmWord.Unknown -> {
                misses += 1
                if (misses >= 2) fail("확인을 알아듣지 못했습니다.") else {
                    val pending = _ui.value.phase as? Phase.ConfirmingName
                    if (pending != null) offerNameSearch(pending.query, pending.reason) else ask()
                }
            }
        }
    }

    private fun selectCandidate(index: Int, proceed: Boolean) {
        val state = _ui.value
        if (state.phase is Phase.ConfirmingName || state.candidates.isEmpty()) {
            refuseUnconfirmed()
            return
        }
        if (index !in state.candidates.indices) {
            val message = "${VoiceIntent.ordinalLabel(index)} 후보는 없습니다. ${state.candidates.size}곳까지 있습니다."
            _ui.update { it.copy(status = message) }
            voice.speakThenListen(message, carAudio(), ::onAnswer, ::fail)
            return
        }
        misses = 0
        _ui.update { it.copy(index = index) }
        val command = ConfirmWord.Select(index, proceed)
        if (proceed && DeparturePolicy.mayRequestGuidance(coordinatesReady(), command)) handOff() else ask()
    }

    private fun again() {
        val repeat = repeatSearch
        if (repeat == null) fail("다시 검색할 말이 없습니다.") else repeat()
    }

    private fun refuseUnconfirmed() {
        val message = "목적지가 확정되지 않아 출발하지 않습니다."
        val pending = _ui.value.phase as? Phase.ConfirmingName
        _ui.update { it.copy(status = message) }
        if (pending != null) {
            voice.speakThenListen(
                "$message ${pending.query}. 검색으로 넘기려면 안내, 그만두려면 취소라고 말씀해 주세요.",
                carAudio(),
                ::onAnswer,
                ::fail
            )
        } else if (_ui.value.candidates.isNotEmpty()) {
            ask()
        } else {
            fail(message)
        }
    }

    private fun coordinatesReady(): Boolean {
        val state = _ui.value
        if (state.phase is Phase.ConfirmingName) return false
        val place = state.candidates.getOrNull(state.index) ?: return false
        return CoordinatePolicy.isUsable(place.latitude, place.longitude)
    }

    private fun offerNameSearch(query: String, reason: String) {
        if (!micGranted()) {
            fail("마이크 권한이 필요합니다.")
            return
        }
        val name = query.trim()
        if (name.length < 2) {
            fail("검색할 이름이 너무 짧습니다.")
            return
        }
        if (!TmapStatus.isInstalled(getApplication())) {
            fail("T맵이 설치되어 있지 않습니다.")
            return
        }
        val spoken = "$reason $name. 티맵 검색으로 넘길까요?"
        pauseWake()
        misses = 0
        _ui.update {
            it.copy(
                page = Page.Voice,
                phase = Phase.ConfirmingName(name, reason),
                candidates = emptyList(),
                transcript = name,
                status = spoken
            )
        }
        voice.speakThenListen("$spoken 안내, 취소라고 말씀해 주세요.", carAudio(), ::onAnswer, ::fail)
    }

    private fun openNameSearch(query: String) {
        voice.stop()
        val record = TmapNavigator.openSearch(getApplication(), query)
        when (record.stage) {
            NameSearchStage.SEARCH_OPENED -> {
                val message = "티맵 검색을 열었습니다. 장소를 고른 뒤의 길안내 시작은 확인하지 않습니다."
                _ui.update {
                    it.copy(
                        phase = Phase.HandedOff,
                        status = message,
                        lastTrial = TrialLog.last(getApplication())
                    )
                }
                voice.speak(message) { resumeWake() }
            }
            NameSearchStage.TMAP_MISSING -> fail("T맵이 설치되어 있지 않습니다.")
            NameSearchStage.QUERY_TOO_SHORT -> fail("검색할 이름이 너무 짧습니다.")
            NameSearchStage.SEARCH_OPEN_FAILED -> fail("티맵 검색을 열지 못했습니다.")
        }
    }

    private fun handOff() {
        voice.stop()
        val place = _ui.value.candidates.getOrNull(_ui.value.index) ?: return fail("안내할 후보가 없습니다.")
        if (!CoordinatePolicy.isUsable(place.latitude, place.longitude)) {
            fail("확인된 국내 좌표가 아니라 길안내를 열지 않습니다.")
            return
        }
        TrialLog.write(
            getApplication(),
            TripEvents.DESTINATION_CONFIRMED,
            "goal=${place.name} lat=${place.latitude} lon=${place.longitude} source=${place.source}"
        )
        val handoff = TmapNavigator.openRoute(getApplication(), place)
        when (handoff.stage) {
            HandoffStage.APP_OPENED -> {
                if (settings.historyConsent) store.rememberVisit(place, _ui.value.transcript)
                val message = if (handoff.replacedPreviousRequest) {
                    "새 목적지로 길안내를 다시 요청했습니다. 기존 안내가 바뀌었는지는 확인되지 않았습니다."
                } else {
                    "길안내를 요청했습니다. 실제 안내 시작은 아직 확인되지 않았습니다."
                }
                _ui.update {
                    it.copy(
                        phase = Phase.HandedOff,
                        places = store.all(),
                        status = message,
                        lastTrial = TrialLog.last(getApplication())
                    )
                }
                voice.speak(message) { resumeWake() }
            }
            HandoffStage.TMAP_MISSING -> fail("T맵이 설치되어 있지 않습니다.")
            HandoffStage.BLOCKED_COORDINATE -> fail("확인된 국내 좌표가 아니라 길안내를 열지 않습니다.")
            HandoffStage.APP_OPEN_FAILED -> fail("티맵을 열지 못했습니다.")
        }
    }

    private fun fail(message: String) {
        voice.stop()
        _ui.update { it.copy(page = Page.Voice, phase = Phase.Failed(message), status = message) }
        voice.speak(message) { resumeWake() }
    }

    private fun pauseWake() {
        if (!settings.wakeEnabled) return
        val app = getApplication<Application>()
        app.startService(Intent(app, WakeWordService::class.java).setAction(AppLinks.ACTION_PAUSE))
    }

    private fun resumeWake() {
        if (!settings.wakeEnabled) return
        val app = getApplication<Application>()
        app.startService(Intent(app, WakeWordService::class.java).setAction(AppLinks.ACTION_RESUME))
    }

    private fun carAudio(): Boolean = bluetooth.link.value.devices.isNotEmpty()

    private fun micGranted(): Boolean = granted(Manifest.permission.RECORD_AUDIO)

    private fun granted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(getApplication(), permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun versionCode(): Int {
        val app = getApplication<Application>()
        val info = if (Build.VERSION.SDK_INT >= 33) {
            app.packageManager.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            app.packageManager.getPackageInfo(app.packageName, 0)
        }
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else {
            @Suppress("DEPRECATION")
            info.versionCode
        }
    }

    private enum class AroundKind { GAS, PARKING, CHEAP }
}
