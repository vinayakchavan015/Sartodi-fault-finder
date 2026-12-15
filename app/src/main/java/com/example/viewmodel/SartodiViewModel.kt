package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DiscussionCategory
import com.example.data.DiscussionNote
import com.example.data.FaultLog
import com.example.data.FaultStatus
import com.example.data.FeederConfig
import com.example.data.FeederSection
import com.example.data.FeederType
import com.example.data.RelayFlag
import com.example.data.SartodiRepository
import com.example.domain.FaultCurrentAnalysisResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class IsolationHistoryStep(
    val stepNumber: Int,
    val switchOpened: String,
    val trialResultHealthy: Boolean,
    val summary: String
)

data class FaultIsolationSession(
    val feederId: String,
    val feederCode: String,
    val feederName: String,
    val relayFlag: RelayFlag,
    val simulationMode: Boolean,
    val hiddenFaultIndex: Int?,
    val lowIndex: Int,
    val highIndex: Int,
    val sectionCount: Int,
    val steps: List<IsolationHistoryStep> = emptyList(),
    val localizedSectionIndex: Int? = null,
    val suggestedCause: String = ""
) {
    val activeSplitIndex: Int
        get() = (lowIndex + highIndex) / 2

    val completed: Boolean
        get() = localizedSectionIndex != null
}

class SartodiViewModel(
    private val repository: SartodiRepository,
    private val currentUserId: String
) : ViewModel() {

    val feedersState: StateFlow<UiState<List<FeederConfig>>> =
        repository.observeFeeders(currentUserId)
            .map<List<FeederConfig>, UiState<List<FeederConfig>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing feeders", root)
                emit(UiState.Error(root.localizedMessage ?: "फिडर डेटा लोड करता आला नाही."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val discussionsState: StateFlow<UiState<List<DiscussionNote>>> =
        repository.observeDiscussions(currentUserId)
            .map<List<DiscussionNote>, UiState<List<DiscussionNote>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing discussions", root)
                emit(UiState.Error(root.localizedMessage ?: "चर्चा नोंदी लोड करता आल्या नाहीत."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val faultLogsState: StateFlow<UiState<List<FaultLog>>> =
        repository.observeFaultLogs(currentUserId)
            .map<List<FaultLog>, UiState<List<FaultLog>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing fault logs", root)
                emit(UiState.Error(root.localizedMessage ?: "फॉल्ट इतिहास लोड करता आला नाही."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _selectedFeederId = MutableStateFlow<String?>(null)
    val selectedFeederId: StateFlow<String?> = _selectedFeederId.asStateFlow()

    private val _isolationSession = MutableStateFlow<FaultIsolationSession?>(null)
    val isolationSession: StateFlow<FaultIsolationSession?> = _isolationSession.asStateFlow()

    private val _busCouplerClosed = MutableStateFlow(false)
    val busCouplerClosed: StateFlow<Boolean> = _busCouplerClosed.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    init {
        viewModelScope.launch {
            val seedResult = repository.seedInitialDataIfNeeded(currentUserId)
            if (seedResult.isFailure) {
                _snackbarMessage.tryEmit("प्रारंभिक डेटा सिंक करताना त्रुटी आली.")
            }
        }
    }

    fun selectFeeder(feederId: String?) {
        _selectedFeederId.value = feederId
    }

    fun toggleBusCoupler() {
        val next = !_busCouplerClosed.value
        _busCouplerClosed.value = next
        _snackbarMessage.tryEmit(
            if (next) "11 kV G.O. Bus Coupler CLOSED — T/F-1 व T/F-2 पॅरलल (2×5 MVA)"
            else "11 kV G.O. Bus Coupler OPEN — Bus-1 (T/F-1) व Bus-2 (T/F-2) स्वतंत्र"
        )
    }

    fun toggleVcb(feeder: FeederConfig) {
        viewModelScope.launch {
            val nextClosed = !feeder.vcbClosed
            // If closing VCB while an unisolated active fault is energized, simulate protective trip
            val faultIdx = feeder.faultSectionIndex.toInt()
            val faultStillConnected = faultIdx >= 0 && nextClosed && (0..faultIdx).all { idx ->
                feeder.sections.getOrNull(idx)?.switchClosed == true
            }

            if (faultStillConnected) {
                val res = repository.updateFeederSwitching(
                    userId = currentUserId,
                    feederId = feeder.id,
                    vcbClosed = false,
                    relayFlag = if (feeder.parsedRelay == RelayFlag.NORMAL) RelayFlag.EF else feeder.parsedRelay,
                    faultSectionIndex = feeder.faultSectionIndex,
                    sections = feeder.sections,
                    loadAmps = 0L
                )
                if (res.isSuccess) {
                    _snackbarMessage.tryEmit("संरक्षण रिले ट्रिप! फॉल्ट विभाग (${faultIdx + 1}) अद्याप जोडलेला आहे — आधी AB स्विच उघडा.")
                } else {
                    _snackbarMessage.tryEmit("VCB स्थिती अपडेट अयशस्वी.")
                }
                return@launch
            }

            val nextRelay = if (nextClosed && feeder.faultSectionIndex < 0L) RelayFlag.NORMAL else feeder.parsedRelay
            val energizedRatio = if (!nextClosed || feeder.sections.isEmpty()) 0.0 else {
                val liveSections = feeder.sections.indices.count { idx ->
                    (0..idx).all { feeder.sections[it].switchClosed }
                }
                liveSections.toDouble() / feeder.sections.size.toDouble()
            }
            val baseLoad = when (feeder.code) {
                "205" -> 78L
                "204" -> 64L
                "203" -> 86L
                else -> 72L
            }
            val computedLoad = (baseLoad * energizedRatio).toLong().coerceIn(0L, 400L)

            val res = repository.updateFeederSwitching(
                userId = currentUserId,
                feederId = feeder.id,
                vcbClosed = nextClosed,
                relayFlag = nextRelay,
                faultSectionIndex = feeder.faultSectionIndex,
                sections = feeder.sections,
                loadAmps = computedLoad
            )
            if (res.isSuccess) {
                _snackbarMessage.tryEmit(
                    if (nextClosed) "${feeder.code} VCB चालू (CLOSED) केला."
                    else "${feeder.code} VCB बंद (OPEN) केला."
                )
            } else {
                _snackbarMessage.tryEmit("VCB बदल जतन करताना त्रुटी आली.")
            }
        }
    }

    fun toggleAbSwitch(feeder: FeederConfig, sectionIndex: Int) {
        if (sectionIndex !in feeder.sections.indices) return
        viewModelScope.launch {
            val updatedSections = feeder.sections.mapIndexed { idx, sec ->
                if (idx == sectionIndex) sec.copy(switchClosed = !sec.switchClosed) else sec
            }
            val toggled = updatedSections[sectionIndex]
            val res = repository.updateFeederSwitching(
                userId = currentUserId,
                feederId = feeder.id,
                vcbClosed = feeder.vcbClosed,
                relayFlag = feeder.parsedRelay,
                faultSectionIndex = feeder.faultSectionIndex,
                sections = updatedSections,
                loadAmps = feeder.loadAmps
            )
            if (res.isSuccess) {
                _snackbarMessage.tryEmit(
                    "${toggled.switchName} स्विच ${if (toggled.switchClosed) "बंद (CLOSED)" else "उघडा (OPEN)"} केला."
                )
            } else {
                _snackbarMessage.tryEmit("AB स्विच अपडेट अयशस्वी.")
            }
        }
    }

    fun injectOrClearFault(feeder: FeederConfig, sectionIndex: Int, relayFlag: RelayFlag) {
        viewModelScope.launch {
            val isClearing = sectionIndex < 0
            val restoredSections = if (isClearing) {
                feeder.sections.map { it.copy(switchClosed = true) }
            } else {
                feeder.sections
            }
            val res = repository.updateFeederSwitching(
                userId = currentUserId,
                feederId = feeder.id,
                vcbClosed = isClearing,
                relayFlag = if (isClearing) RelayFlag.NORMAL else relayFlag,
                faultSectionIndex = sectionIndex.toLong(),
                sections = restoredSections,
                loadAmps = if (isClearing) 60L else 0L
            )
            if (res.isSuccess) {
                _snackbarMessage.tryEmit(
                    if (isClearing) "${feeder.code} वरील फॉल्ट निवारण होऊन पुरवठा पूर्ववत झाला."
                    else "${feeder.code} विभाग ${sectionIndex + 1} वर ${relayFlag.code} फॉल्ट ट्रिप नोंदवला!"
                )
            } else {
                _snackbarMessage.tryEmit("फॉल्ट स्थिती अपडेट अयशस्वी.")
            }
        }
    }

    fun saveFeederTopology(
        feederId: String,
        name: String,
        feederType: FeederType,
        conductor: String,
        lengthKm: Double,
        loadAmps: Long,
        sections: List<FeederSection>
    ) {
        viewModelScope.launch {
            val res = repository.updateFeederTopology(
                userId = currentUserId,
                feederId = feederId,
                name = name,
                feederType = feederType,
                conductor = conductor,
                lengthKm = lengthKm,
                loadAmps = loadAmps,
                sections = sections
            )
            if (res.isSuccess) {
                _snackbarMessage.tryEmit("फिडर SLD माहिती यशस्वीरित्या अद्ययावत झाली.")
            } else {
                _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "SLD जतन करताना त्रुटी आली.")
            }
        }
    }

    // --- Split-Half Fault Isolation Session ---

    fun startFaultIsolation(
        feeder: FeederConfig,
        relayFlag: RelayFlag,
        simulationMode: Boolean
    ) {
        val count = feeder.sections.size.coerceAtLeast(1)
        val hiddenIdx = if (simulationMode) {
            if (feeder.faultSectionIndex in 0 until count) feeder.faultSectionIndex.toInt()
            else Random.nextInt(count)
        } else {
            null
        }
        val activeRelay = if (relayFlag == RelayFlag.NORMAL) RelayFlag.EF else relayFlag
        _isolationSession.value = FaultIsolationSession(
            feederId = feeder.id,
            feederCode = feeder.code,
            feederName = feeder.name,
            relayFlag = activeRelay,
            simulationMode = simulationMode,
            hiddenFaultIndex = hiddenIdx,
            lowIndex = 0,
            highIndex = count - 1,
            sectionCount = count,
            localizedSectionIndex = if (count == 1) 0 else null,
            suggestedCause = if (count == 1) defaultCauseForRelay(activeRelay, feeder.sections.firstOrNull()) else ""
        )
    }

    fun recordSplitTrialOutcome(
        feeder: FeederConfig,
        trialHeldHealthy: Boolean
    ) {
        val current = _isolationSession.value ?: return
        if (current.completed) return

        val splitIdx = current.activeSplitIndex
        val nextSwitchIdx = (splitIdx + 1).coerceAtMost(feeder.sections.lastIndex)
        val switchLabel = feeder.sections.getOrNull(nextSwitchIdx)?.switchName ?: "AB-${splitIdx + 2}"

        // In simulation mode, compute ground truth automatically so the user gets realistic training!
        val actualHealthy = if (current.simulationMode && current.hiddenFaultIndex != null) {
            current.hiddenFaultIndex > splitIdx
        } else {
            trialHeldHealthy
        }

        val newLow = if (actualHealthy) (splitIdx + 1).coerceAtMost(current.highIndex) else current.lowIndex
        val newHigh = if (actualHealthy) current.highIndex else splitIdx

        val stepSummary = if (actualHealthy) {
            "$switchLabel उघडल्यावर VCB ट्रायल यशस्वी -> विभाग १ ते ${splitIdx + 1} निरोगी! फॉल्ट पुढे आहे."
        } else {
            "$switchLabel उघडल्यावरही VCB पुन्हा ट्रिप -> फॉल्ट मागील भागात (विभाग ${newLow + 1} ते ${newHigh + 1}) आहे."
        }

        val nextStep = IsolationHistoryStep(
            stepNumber = current.steps.size + 1,
            switchOpened = switchLabel,
            trialResultHealthy = actualHealthy,
            summary = stepSummary
        )

        val localized = if (newLow == newHigh) newLow else null
        val localizedSection = localized?.let { feeder.sections.getOrNull(it) }
        val cause = if (localized != null) {
            defaultCauseForRelay(current.relayFlag, localizedSection)
        } else {
            ""
        }

        _isolationSession.value = current.copy(
            lowIndex = newLow,
            highIndex = newHigh,
            steps = current.steps + nextStep,
            localizedSectionIndex = localized,
            suggestedCause = cause
        )

        // Reflect switching state on SLD in Firestore so diagram mirrors live isolation!
        val updatedSections = feeder.sections.mapIndexed { idx, sec ->
            if (localized != null) {
                // Keep upstream healthy sections closed, open the faulty section's AB switch
                sec.copy(switchClosed = idx < localized)
            } else {
                sec.copy(switchClosed = idx <= splitIdx)
            }
        }
        viewModelScope.launch {
            repository.updateFeederSwitching(
                userId = currentUserId,
                feederId = feeder.id,
                vcbClosed = actualHealthy && (localized == null || localized > 0),
                relayFlag = current.relayFlag,
                faultSectionIndex = (localized ?: -1).toLong(),
                sections = updatedSections,
                loadAmps = if (actualHealthy) 35L else 0L
            )
        }
    }

    fun clearIsolationSession() {
        _isolationSession.value = null
    }

    fun saveFaultLogFromSession(
        session: FaultIsolationSession,
        sectionName: String,
        cause: String,
        notes: String
    ) {
        viewModelScope.launch {
            val res = repository.addFaultLog(
                userId = currentUserId,
                feederCode = session.feederCode,
                feederName = session.feederName,
                relayType = session.relayFlag,
                isolatedSection = sectionName,
                faultCause = cause,
                stepsTaken = session.steps.size.toLong(),
                status = FaultStatus.LOCATED,
                notes = notes
            )
            if (res.isSuccess) {
                _snackbarMessage.tryEmit("फॉल्ट शोध नोंद क्लाउडवर जतन झाली.")
            } else {
                _snackbarMessage.tryEmit("फॉल्ट नोंद जतन करताना त्रुटी आली.")
            }
        }
    }

    fun applyFaultCurrentAnalysisToSld(
        feeder: FeederConfig,
        analysis: FaultCurrentAnalysisResult
    ) {
        viewModelScope.launch {
            val faultIdx = analysis.predictedSectionIndex.coerceIn(0, feeder.sections.lastIndex.coerceAtLeast(0))
            // Keep healthy upstream sections CLOSED and open the isolating AB switch right at the faulted area
            val updatedSections = feeder.sections.mapIndexed { idx, sec ->
                sec.copy(switchClosed = idx < faultIdx)
            }
            val canRestoreUpstream = faultIdx > 0
            val restoredLoad = if (canRestoreUpstream) {
                ((feeder.loadAmps.coerceAtLeast(40L) * analysis.restorablePercent) / 100L).coerceIn(10L, 400L)
            } else {
                0L
            }
            val res = repository.updateFeederSwitching(
                userId = currentUserId,
                feederId = feeder.id,
                vcbClosed = canRestoreUpstream,
                relayFlag = analysis.detectedPattern.relayFlag,
                faultSectionIndex = faultIdx.toLong(),
                sections = updatedSections,
                loadAmps = restoredLoad
            )
            _selectedFeederId.value = feeder.id
            if (res.isSuccess) {
                val msg = if (canRestoreUpstream) {
                    "${analysis.isolatingSwitchName} उघडून मागील ${analysis.restorablePercent}% फिडर SLD वर रिस्टोअर केला!"
                } else {
                    "${feeder.code} विभाग १ वर ${analysis.detectedPattern.code} फॉल्ट SLD वर दाखवला."
                }
                _snackbarMessage.tryEmit(msg)
            } else {
                _snackbarMessage.tryEmit("SLD अद्ययावत करताना त्रुटी आली.")
            }
        }
    }

    fun saveFaultCurrentAnalysisLog(
        feeder: FeederConfig,
        analysis: FaultCurrentAnalysisResult
    ) {
        viewModelScope.launch {
            val sectionName = analysis.predictedSection?.name ?: "विभाग ${analysis.predictedSectionIndex + 1}"
            val cause = "${analysis.detectedPattern.marathiTitle} (${analysis.peakFaultAmps} A)"
            val kmStr = String.format(java.util.Locale.US, "%.1f", analysis.estimatedDistanceKm)
            val secStr = String.format(java.util.Locale.US, "%.1f", analysis.ctSecondaryAmps)
            val couplerTag = if (analysis.busCouplerClosed) "Coupler CLOSED (2×5 MVA)" else "Coupler OPEN (1×5 MVA)"
            val notes = "इम्पीडन्स अंदाज: ~$kmStr किमी (खांब ${analysis.estimatedPoleFrom}–${analysis.estimatedPoleTo}) • CT 200/5 Sec: ${secStr}A • $couplerTag • ${analysis.isolatingSwitchName} उघडून ${analysis.restorablePercent}% रिस्टोअर प्लॅन."
            val res = repository.addFaultLog(
                userId = currentUserId,
                feederCode = feeder.code,
                feederName = feeder.name,
                relayType = analysis.detectedPattern.relayFlag,
                isolatedSection = sectionName,
                faultCause = cause,
                stepsTaken = 1L,
                status = FaultStatus.LOCATED,
                notes = notes
            )
            if (res.isSuccess) {
                _snackbarMessage.tryEmit("फॉल्ट करंट विश्लेषण नोंद क्लाउडवर जतन झाली.")
            } else {
                _snackbarMessage.tryEmit("फॉल्ट नोंद जतन करताना त्रुटी आली.")
            }
        }
    }

    fun restoreFaultLog(log: FaultLog) {
        if (log.parsedStatus == FaultStatus.RESTORED) return
        viewModelScope.launch {
            val res = repository.markFaultLogRestored(
                userId = currentUserId,
                logId = log.id,
                closingNotes = "दुरुस्ती पूर्ण करून ११ kV पुरवठा पूर्ववत केला."
            )
            if (res.isSuccess) {
                _snackbarMessage.tryEmit("${log.feederCode} पुरवठा पूर्ववत म्हणून नोंदवले.")
            } else {
                _snackbarMessage.tryEmit("स्थिती अपडेट अयशस्वी.")
            }
        }
    }

    fun deleteFaultLog(logId: String) {
        viewModelScope.launch {
            val res = repository.deleteFaultLog(currentUserId, logId)
            if (res.isSuccess) {
                _snackbarMessage.tryEmit("फॉल्ट नोंद हटवली.")
            }
        }
    }

    // --- Discussions CRUD ---

    fun addDiscussion(
        feederCode: String,
        category: DiscussionCategory,
        title: String,
        body: String,
        authorLabel: String
    ) {
        viewModelScope.launch {
            val res = repository.addDiscussionNote(
                userId = currentUserId,
                feederCode = feederCode,
                category = category,
                title = title,
                body = body,
                authorLabel = authorLabel
            )
            if (res.isSuccess) {
                _snackbarMessage.tryEmit("नवीन विचार विनिमय नोंद जोडली गेली.")
            } else {
                _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "नोंद जतन करता आली नाही.")
            }
        }
    }

    fun toggleDiscussionResolved(note: DiscussionNote) {
        viewModelScope.launch {
            repository.toggleNoteResolved(currentUserId, note.id, !note.resolved)
        }
    }

    fun upvoteDiscussion(note: DiscussionNote) {
        viewModelScope.launch {
            repository.upvoteNote(currentUserId, note.id, note.upvotes)
        }
    }

    fun deleteDiscussion(noteId: String) {
        viewModelScope.launch {
            val res = repository.deleteDiscussionNote(currentUserId, noteId)
            if (res.isSuccess) {
                _snackbarMessage.tryEmit("चर्चा नोंद हटवली.")
            }
        }
    }

    private fun defaultCauseForRelay(relay: RelayFlag, section: FeederSection?): String {
        val hint = section?.faultHint?.takeIf { it.isNotBlank() }
        return when (relay) {
            RelayFlag.EF -> hint ?: "पिन इन्सुलेटर पंक्चर किंवा झाडाची फांदी अर्थ होणे"
            RelayFlag.OC -> hint ?: "फेज-टू-फेज जंपर स्पर्श किंवा कंडक्टर शॉर्ट"
            RelayFlag.OC_EF -> hint ?: "कंडक्टर तुटून क्रॉस आर्म/जमिनीवर पडणे"
            RelayFlag.INST -> hint ?: "जवळचा हाय-करंट शॉर्ट / DTC HT बुशिंग फ्लॅशओव्हर"
            RelayFlag.NORMAL -> hint ?: "लाइन तपासणी"
        }
    }

    private companion object {
        const val TAG = "SartodiVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
