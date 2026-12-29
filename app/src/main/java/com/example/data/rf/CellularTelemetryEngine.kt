package com.example.data.rf

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CellularTelemetryEngine(
    private val context: Context
) {
    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(RfTelemetryState())
    val state: StateFlow<RfTelemetryState> = _state.asStateFlow()

    private var pollingJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var telephonyCallback: Any? = null
    private var latestDisplayOverride: Int = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NONE
    private var latestSignalStrength: SignalStrength? = null
    private var isMonitoring = false

    fun hasPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

    fun startMonitoring() {
        if (isMonitoring) {
            refreshNow()
            return
        }
        isMonitoring = true
        registerNetworkCallback()
        registerTelephonyCallbackIfPermitted()
        pollingJob?.cancel()
        pollingJob = engineScope.launch {
            while (isActive) {
                sampleTelemetry()
                delay(2500L)
            }
        }
    }

    fun stopMonitoring() {
        isMonitoring = false
        pollingJob?.cancel()
        pollingJob = null
        unregisterNetworkCallback()
        unregisterTelephonyCallback()
    }

    fun refreshNow() {
        if (isMonitoring) {
            registerTelephonyCallbackIfPermitted()
        }
        engineScope.launch {
            sampleTelemetry()
        }
    }

    private fun registerNetworkCallback() {
        val cm = connectivityManager ?: return
        if (networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                refreshNow()
            }

            override fun onLost(network: Network) {
                refreshNow()
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    private fun unregisterNetworkCallback() {
        val cm = connectivityManager ?: return
        val cb = networkCallback ?: return
        runCatching { cm.unregisterNetworkCallback(cb) }
        networkCallback = null
    }

    @SuppressLint("MissingPermission")
    private fun registerTelephonyCallbackIfPermitted() {
        val tm = telephonyManager ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (!hasPhoneStatePermission() || telephonyCallback != null) return

        val callback = object : TelephonyCallback(),
            TelephonyCallback.DisplayInfoListener,
            TelephonyCallback.SignalStrengthsListener {
            override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                latestDisplayOverride = telephonyDisplayInfo.overrideNetworkType
                refreshNow()
            }

            override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                latestSignalStrength = signalStrength
                refreshNow()
            }
        }
        runCatching {
            tm.registerTelephonyCallback(context.mainExecutor, callback)
            telephonyCallback = callback
        }
    }

    private fun unregisterTelephonyCallback() {
        val tm = telephonyManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = telephonyCallback as? TelephonyCallback ?: return
            runCatching { tm.unregisterTelephonyCallback(cb) }
            telephonyCallback = null
        }
    }

    @SuppressLint("MissingPermission")
    private fun sampleTelemetry() {
        val phonePerm = hasPhoneStatePermission()
        val locPerm = hasLocationPermission()
        val capabilities = readNetworkCapabilities()

        val tm = telephonyManager
        if (tm == null) {
            _state.update {
                it.copy(
                    hasPhoneStatePermission = phonePerm,
                    hasLocationPermission = locPerm,
                    simPresent = false,
                    carrierName = "设备不支持蜂窝调制解调器",
                    capabilities = capabilities,
                    lastUpdatedMillis = System.currentTimeMillis()
                )
            }
            return
        }

        val simState = runCatching { tm.simState }.getOrDefault(TelephonyManager.SIM_STATE_UNKNOWN)
        val simPresent = simState == TelephonyManager.SIM_STATE_READY
        val rawOperator = runCatching {
            tm.networkOperatorName.takeIf { !it.isNullOrBlank() } ?: tm.simOperatorName
        }.getOrNull()
        val mccMnc = runCatching {
            tm.networkOperator.takeIf { !it.isNullOrBlank() } ?: tm.simOperator
        }.getOrDefault("")
        val carrierName = FrequencyBandMapper.resolveCarrierDisplayName(rawOperator, mccMnc)
        val isRoaming = runCatching { tm.isNetworkRoaming }.getOrDefault(false)

        val dataNetType = if (phonePerm) {
            runCatching { tm.dataNetworkType }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
        } else {
            TelephonyManager.NETWORK_TYPE_UNKNOWN
        }
        val (networkTypeLabel, isNsa) = resolveNetworkTypeLabel(dataNetType, latestDisplayOverride)

        val allCells: List<CellInfo> = if (locPerm) {
            runCatching { tm.allCellInfo ?: emptyList() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        var servingCell = extractServingCell(allCells, networkTypeLabel)
        val neighborCells = extractNeighborCells(allCells)

        // Fallback to SignalStrength if cell list lacked RSRP/SINR (e.g. without fine location)
        if (servingCell.rsrpDbm == null) {
            val ss = latestSignalStrength ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { tm.signalStrength }.getOrNull()
            } else {
                null
            }
            if (ss != null) {
                servingCell = enrichFromSignalStrength(servingCell, ss, networkTypeLabel)
            }
        }

        val now = System.currentTimeMillis()
        val statusNote = when {
            !phonePerm || !locPerm -> "授予「电话状态 + 位置」权限后可读取完整基站 PCI、频段及邻区参数"
            !simPresent -> "未检测到可用 SIM 卡或处于飞行模式"
            allCells.isEmpty() -> "当前基带未上报服务小区详情（可尝试关闭飞行模式或切至蜂窝数据）"
            else -> null
        }

        _state.update { prev ->
            val updatedHistory = if (servingCell.rsrpDbm != null || servingCell.sinrDb != null) {
                (prev.signalHistory + SignalSample(now, servingCell.rsrpDbm, servingCell.sinrDb))
                    .takeLast(40)
            } else {
                prev.signalHistory
            }
            prev.copy(
                hasPhoneStatePermission = phonePerm,
                hasLocationPermission = locPerm,
                simPresent = simPresent,
                carrierName = carrierName,
                mccMnc = if (mccMnc.isNotBlank()) mccMnc else "--",
                networkTypeLabel = networkTypeLabel,
                isNrNsaOverride = isNsa,
                isRoaming = isRoaming,
                servingCell = servingCell,
                neighborCells = neighborCells,
                capabilities = capabilities,
                signalHistory = updatedHistory,
                lastUpdatedMillis = now,
                statusNote = statusNote
            )
        }
    }

    private fun readNetworkCapabilities(): NetworkCapabilityFlags {
        val cm = connectivityManager ?: return NetworkCapabilityFlags()
        val activeNetwork = cm.activeNetwork ?: return NetworkCapabilityFlags()
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkCapabilityFlags()

        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val notMetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

        val isNotCongested = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_CONGESTED)
        } else {
            null
        }

        val prioritizeLatency = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_PRIORITIZE_LATENCY)
        } else {
            false
        }

        val prioritizeBandwidth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_PRIORITIZE_BANDWIDTH)
        } else {
            false
        }

        val downKbps = caps.linkDownstreamBandwidthKbps.takeIf { it > 0 }
        val upKbps = caps.linkUpstreamBandwidthKbps.takeIf { it > 0 }

        return NetworkCapabilityFlags(
            isCellularActive = isCellular,
            isWifiActive = isWifi,
            isConnected = true,
            hasInternetValidated = validated,
            isNotCongested = isNotCongested,
            isNotMetered = notMetered,
            hasPrioritizeLatency = prioritizeLatency,
            hasPrioritizeBandwidth = prioritizeBandwidth,
            linkDownstreamKbps = downKbps,
            linkUpstreamKbps = upKbps
        )
    }

    private fun resolveNetworkTypeLabel(dataType: Int, overrideType: Int): Pair<String, Boolean> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            when (overrideType) {
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA,
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE -> return "5G NSA" to true
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED -> return "5G+ (NR-CA)" to false
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA -> return "4G+ (LTE-CA)" to false
                TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO -> return "4.5G (LTE-Pro)" to false
            }
        }
        return when (dataType) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G SA" to false
            TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE" to false
            TelephonyManager.NETWORK_TYPE_HSPAP,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_UMTS -> "3G WCDMA" to false
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_GPRS,
            TelephonyManager.NETWORK_TYPE_GSM -> "2G GSM" to false
            else -> "--" to false
        }
    }

    private fun extractServingCell(cells: List<CellInfo>, fallbackRat: String): ServingCellInfo {
        val registered = cells.filter { it.isRegistered }
        val primary = registered.firstOrNull { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && it is CellInfoNr }
            ?: registered.firstOrNull { it is CellInfoLte }
            ?: registered.firstOrNull()
            ?: return ServingCellInfo(rat = fallbackRat)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && primary is CellInfoNr) {
            val id = primary.cellIdentity as? CellIdentityNr
            val ss = primary.cellSignalStrength as? CellSignalStrengthNr
            val arfcn = id?.nrarfcn?.takeIf { it != CellInfo.UNAVAILABLE && it > 0 }
            val pci = id?.pci?.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            val nci = id?.nci?.takeIf { it != CellInfo.UNAVAILABLE_LONG && it >= 0 }
            val tac = id?.tac?.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            val rsrp = ss?.ssRsrp?.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-30 }
                ?: ss?.csiRsrp?.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-30 }
            val rsrq = ss?.ssRsrq?.takeIf { it != CellInfo.UNAVAILABLE && it in -45..0 }
            val sinr = ss?.ssSinr?.takeIf { it != CellInfo.UNAVAILABLE && it in -30..50 }
            val cqi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ss?.csiCqiReport?.firstOrNull()?.takeIf { it in 0..15 }
            } else null

            return ServingCellInfo(
                rat = "5G NR",
                band = FrequencyBandMapper.mapNrArfcnToBand(arfcn),
                arfcn = arfcn,
                pci = pci,
                ci = nci,
                tac = tac,
                rsrpDbm = rsrp,
                rsrqDb = rsrq,
                sinrDb = sinr,
                cqi = cqi
            )
        }

        if (primary is CellInfoLte) {
            val id: CellIdentityLte = primary.cellIdentity
            val ss: CellSignalStrengthLte = primary.cellSignalStrength
            val earfcn = id.earfcn.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            val pci = id.pci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            val ci = id.ci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }?.toLong()
            val tac = id.tac.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
            val bw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                id.bandwidth.takeIf { it != CellInfo.UNAVAILABLE && it > 0 }
            } else null
            val rsrp = ss.rsrp.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-30 }
                ?: ss.dbm.takeIf { it in -150..-30 }
            val rsrq = ss.rsrq.takeIf { it != CellInfo.UNAVAILABLE && it in -45..0 }
            val sinr = ss.rssnr.takeIf { it != CellInfo.UNAVAILABLE && it in -30..50 }
            val cqi = ss.cqi.takeIf { it != CellInfo.UNAVAILABLE && it in 0..15 }
            val ta = ss.timingAdvance.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }

            return ServingCellInfo(
                rat = "4G LTE",
                band = FrequencyBandMapper.mapLteEarfcnToBand(earfcn),
                arfcn = earfcn,
                pci = pci,
                ci = ci,
                tac = tac,
                bandwidthKhz = bw,
                rsrpDbm = rsrp,
                rsrqDb = rsrq,
                sinrDb = sinr,
                cqi = cqi,
                timingAdvance = ta
            )
        }

        if (primary is CellInfoWcdma) {
            return ServingCellInfo(
                rat = "3G WCDMA",
                pci = primary.cellIdentity.psc.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
                rsrpDbm = primary.cellSignalStrength.dbm.takeIf { it in -150..-30 }
            )
        }

        if (primary is CellInfoGsm) {
            return ServingCellInfo(
                rat = "2G GSM",
                rsrpDbm = primary.cellSignalStrength.dbm.takeIf { it in -150..-30 }
            )
        }

        return ServingCellInfo(rat = fallbackRat)
    }

    private fun extractNeighborCells(cells: List<CellInfo>): List<NeighborCellInfo> {
        return cells
            .filter { !it.isRegistered }
            .mapNotNull { info ->
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info is CellInfoNr -> {
                        val id = info.cellIdentity as? CellIdentityNr
                        val ss = info.cellSignalStrength as? CellSignalStrengthNr
                        val arfcn = id?.nrarfcn?.takeIf { it != CellInfo.UNAVAILABLE && it > 0 }
                        NeighborCellInfo(
                            rat = "5G NR",
                            band = FrequencyBandMapper.mapNrArfcnToBand(arfcn),
                            pci = id?.pci?.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
                            arfcn = arfcn,
                            rsrpDbm = ss?.ssRsrp?.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-30 },
                            rsrqDb = ss?.ssRsrq?.takeIf { it != CellInfo.UNAVAILABLE && it in -45..0 }
                        )
                    }
                    info is CellInfoLte -> {
                        val earfcn = info.cellIdentity.earfcn.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 }
                        NeighborCellInfo(
                            rat = "4G LTE",
                            band = FrequencyBandMapper.mapLteEarfcnToBand(earfcn),
                            pci = info.cellIdentity.pci.takeIf { it != CellInfo.UNAVAILABLE && it >= 0 },
                            arfcn = earfcn,
                            rsrpDbm = info.cellSignalStrength.rsrp.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-30 },
                            rsrqDb = info.cellSignalStrength.rsrq.takeIf { it != CellInfo.UNAVAILABLE && it in -45..0 }
                        )
                    }
                    else -> null
                }
            }
            .sortedByDescending { it.rsrpDbm ?: Int.MIN_VALUE }
            .take(8)
    }

    private fun enrichFromSignalStrength(
        current: ServingCellInfo,
        ss: SignalStrength,
        fallbackRat: String
    ): ServingCellInfo {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return current
        val nr = ss.getCellSignalStrengths(CellSignalStrengthNr::class.java).firstOrNull()
        if (nr != null) {
            return current.copy(
                rat = if (current.rat == "--") "5G NR" else current.rat,
                rsrpDbm = nr.ssRsrp.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-30 } ?: current.rsrpDbm,
                rsrqDb = nr.ssRsrq.takeIf { it != CellInfo.UNAVAILABLE && it in -45..0 } ?: current.rsrqDb,
                sinrDb = nr.ssSinr.takeIf { it != CellInfo.UNAVAILABLE && it in -30..50 } ?: current.sinrDb
            )
        }
        val lte = ss.getCellSignalStrengths(CellSignalStrengthLte::class.java).firstOrNull()
        if (lte != null) {
            return current.copy(
                rat = if (current.rat == "--") fallbackRat else current.rat,
                rsrpDbm = lte.rsrp.takeIf { it != CellInfo.UNAVAILABLE && it in -150..-30 } ?: current.rsrpDbm,
                rsrqDb = lte.rsrq.takeIf { it != CellInfo.UNAVAILABLE && it in -45..0 } ?: current.rsrqDb,
                sinrDb = lte.rssnr.takeIf { it != CellInfo.UNAVAILABLE && it in -30..50 } ?: current.sinrDb,
                cqi = lte.cqi.takeIf { it != CellInfo.UNAVAILABLE && it in 0..15 } ?: current.cqi
            )
        }
        return current
    }
}
