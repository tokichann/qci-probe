package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DiagnosticRecordEntity
import com.example.data.local.DiagnosticRepository
import com.example.data.local.QciProbeDatabase
import com.example.data.qos.QosProbeEngine
import com.example.data.qos.QosProbeUiState
import com.example.data.rf.CellularTelemetryEngine
import com.example.data.rf.RfTelemetryState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination(val route: String) {
    RF("rf_dashboard"),
    QOS("qos_probe"),
    GUIDE("engineering_guide"),
    HISTORY("local_history")
}

enum class HistoryFilter(val label: String) {
    ALL("全部"),
    FIVE_G("5G"),
    FOUR_G("4G"),
    QOS_ONLY("仅压测"),
    VERIFIED_QCI("已标 QCI")
}

class QciProbeViewModel(application: Application) : AndroidViewModel(application) {

    private val telemetryEngine = CellularTelemetryEngine(application)
    private val qosEngine = QosProbeEngine()
    private val repository = DiagnosticRepository(
        QciProbeDatabase.getInstance(application).diagnosticRecordDao()
    )

    val rfState: StateFlow<RfTelemetryState> = telemetryEngine.state

    val records: StateFlow<List<DiagnosticRecordEntity>> = repository.records
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _selectedDestination = MutableStateFlow(AppDestination.RF)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val _qosState = MutableStateFlow<QosProbeUiState>(QosProbeUiState.Idle)
    val qosState: StateFlow<QosProbeUiState> = _qosState.asStateFlow()

    private val _historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    private val _compareMode = MutableStateFlow(false)
    val compareMode: StateFlow<Boolean> = _compareMode.asStateFlow()

    private val _compareSelectedIds = MutableStateFlow<List<Long>>(emptyList())
    val compareSelectedIds: StateFlow<List<Long>> = _compareSelectedIds.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private var activeProbeJob: Job? = null

    fun selectDestination(destination: AppDestination) {
        _selectedDestination.value = destination
    }

    fun startMonitoring() {
        telemetryEngine.startMonitoring()
    }

    fun stopMonitoring() {
        telemetryEngine.stopMonitoring()
    }

    fun refreshRfNow() {
        telemetryEngine.refreshNow()
    }

    fun emitNotice(message: String) {
        _snackbarMessage.tryEmit(message)
    }

    fun saveCurrentRfSnapshot() {
        val rf = rfState.value
        viewModelScope.launch {
            val entity = DiagnosticRecordEntity(
                timestampMillis = System.currentTimeMillis(),
                recordType = DiagnosticRecordEntity.TYPE_RF_SNAPSHOT,
                carrierName = rf.carrierName,
                mccMnc = rf.mccMnc,
                networkType = rf.networkTypeLabel,
                transportType = rf.transportLabel,
                band = rf.servingCell.band,
                arfcn = rf.servingCell.arfcn,
                pci = rf.servingCell.pci,
                rsrpDbm = rf.servingCell.rsrpDbm,
                rsrqDb = rf.servingCell.rsrqDb,
                sinrDb = rf.servingCell.sinrDb,
                cqi = rf.servingCell.cqi,
                idleRttAvgMs = null,
                idleRttMinMs = null,
                idleRttP95Ms = null,
                jitterMs = null,
                loadedRttAvgMs = null,
                latencyInflationMs = null,
                throughputMbps = null,
                packetLossPercent = null,
                sliceFlags = rf.capabilities.toCompactFlagString(),
                inferredTier = "射频快照 · ${rf.signalGrade.label}",
                inferredQciRange = "未执行 QoS 压测",
                verifiedQci = null,
                note = ""
            )
            repository.saveRecord(entity)
            _snackbarMessage.tryEmit("已保存当前射频快照到本机")
        }
    }

    fun startQosProbe() {
        if (activeProbeJob?.isActive == true) return
        val rfSnapshot = rfState.value
        if (!rfSnapshot.capabilities.isConnected) {
            _qosState.value = QosProbeUiState.Error("当前设备处于离线状态，请先开启移动数据或连接网络后再探测。")
            return
        }

        activeProbeJob = viewModelScope.launch {
            try {
                val report = qosEngine.runProbe(rfSnapshot) { running ->
                    _qosState.value = running
                }
                _qosState.value = QosProbeUiState.Completed(report = report, savedRecordId = null)
            } catch (_: CancellationException) {
                _qosState.value = QosProbeUiState.Idle
            } catch (e: Exception) {
                _qosState.value = QosProbeUiState.Error(
                    e.message ?: "网络探测失败，请稍后重试。"
                )
            }
        }
    }

    fun cancelQosProbe() {
        activeProbeJob?.cancel()
        activeProbeJob = null
        _qosState.value = QosProbeUiState.Idle
    }

    fun saveCurrentQosReport(verifiedQci: Int? = null, note: String = "") {
        val current = _qosState.value as? QosProbeUiState.Completed ?: return
        val report = current.report
        viewModelScope.launch {
            val existingId = current.savedRecordId
            if (existingId != null) {
                repository.updateVerification(existingId, verifiedQci, note)
                _snackbarMessage.tryEmit("已更新本机压测记录的实测 QCI 标注")
            } else {
                val id = repository.saveRecord(
                    DiagnosticRecordEntity(
                        timestampMillis = report.timestampMillis,
                        recordType = DiagnosticRecordEntity.TYPE_QOS_PROBE,
                        carrierName = report.capturedCarrier,
                        mccMnc = report.capturedMccMnc,
                        networkType = report.capturedNetworkType,
                        transportType = report.capturedTransport,
                        band = report.capturedBand,
                        arfcn = report.capturedArfcn,
                        pci = report.capturedPci,
                        rsrpDbm = report.capturedRsrpDbm,
                        rsrqDb = report.capturedRsrqDb,
                        sinrDb = report.capturedSinrDb,
                        cqi = report.capturedCqi,
                        idleRttAvgMs = report.idleRttAvgMs,
                        idleRttMinMs = report.idleRttMinMs,
                        idleRttP95Ms = report.idleRttP95Ms,
                        jitterMs = report.jitterMs,
                        loadedRttAvgMs = report.loadedRttAvgMs,
                        latencyInflationMs = report.latencyInflationMs,
                        throughputMbps = report.throughputMbps,
                        packetLossPercent = report.packetLossPercent,
                        sliceFlags = report.capturedSliceFlags,
                        inferredTier = report.tier.title,
                        inferredQciRange = report.inferredQciRange,
                        verifiedQci = verifiedQci,
                        note = note
                    )
                )
                _qosState.value = current.copy(savedRecordId = id)
                _snackbarMessage.tryEmit("已保存 QoS 压测报告到本机")
            }
        }
    }

    fun setHistoryFilter(filter: HistoryFilter) {
        _historyFilter.value = filter
    }

    fun toggleCompareMode() {
        val next = !_compareMode.value
        _compareMode.value = next
        if (!next) {
            _compareSelectedIds.value = emptyList()
        }
    }

    fun toggleCompareSelection(recordId: Long) {
        _compareSelectedIds.update { current ->
            when {
                current.contains(recordId) -> current - recordId
                current.size < 2 -> current + recordId
                else -> listOf(current.last(), recordId)
            }
        }
    }

    fun updateRecordVerification(id: Long, verifiedQci: Int?, note: String) {
        viewModelScope.launch {
            repository.updateVerification(id, verifiedQci, note)
            _snackbarMessage.tryEmit("已保存实测 QCI 与备注")
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            repository.deleteRecord(id)
            _compareSelectedIds.update { it - id }
            _snackbarMessage.tryEmit("已删除记录")
        }
    }

    fun clearAllRecords() {
        viewModelScope.launch {
            repository.clearAll()
            _compareSelectedIds.value = emptyList()
            _compareMode.value = false
            _snackbarMessage.tryEmit("已清空本机所有记录")
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeProbeJob?.cancel()
        telemetryEngine.stopMonitoring()
    }
}
