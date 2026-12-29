package com.example.data.rf

object FrequencyBandMapper {

    fun mapLteEarfcnToBand(earfcn: Int?): String {
        if (earfcn == null || earfcn < 0) return "--"
        return when (earfcn) {
            in 0..599 -> "B1 (2100 MHz)"
            in 600..1199 -> "B2 (1900 MHz)"
            in 1200..1949 -> "B3 (1800 MHz)"
            in 1950..2399 -> "B4 (AWS)"
            in 2400..2649 -> "B5 (850 MHz)"
            in 2750..3449 -> "B7 (2600 MHz)"
            in 3450..3799 -> "B8 (900 MHz)"
            in 5010..5179 -> "B12 (700 MHz)"
            in 5180..5279 -> "B13 (700 MHz)"
            in 6150..6449 -> "B20 (800 MHz)"
            in 9210..9659 -> "B28 (700 MHz)"
            in 36200..36349 -> "B34 (TDD 2000)"
            in 37750..38249 -> "B38 (TDD 2600)"
            in 38250..38649 -> "B39 (TDD 1900)"
            in 38650..39649 -> "B40 (TDD 2300)"
            in 39650..41589 -> "B41 (TDD 2500)"
            in 41590..43589 -> "B42 (TDD 3500)"
            in 66436..67335 -> "B66 (AWS-3)"
            in 68586..68935 -> "B71 (600 MHz)"
            else -> "EARFCN $earfcn"
        }
    }

    fun mapNrArfcnToBand(nrarfcn: Int?): String {
        if (nrarfcn == null || nrarfcn < 0) return "--"
        return when (nrarfcn) {
            in 151600..160600 -> "n28 (700 MHz)"
            in 173800..178800 -> "n5 (850 MHz)"
            in 185000..192000 -> "n8 (900 MHz)"
            in 361000..376000 -> "n3 (1800 MHz)"
            in 422000..434000 -> "n1 (2100 MHz)"
            in 499200..537999 -> "n41 (2.6 GHz)"
            in 620000..653333 -> "n78 (3.5 GHz)"
            in 653334..680000 -> "n77 (3.8 GHz)"
            in 693334..733333 -> "n79 (4.9 GHz)"
            in 2054166..2104165 -> "n257 (mmWave)"
            in 2016667..2070832 -> "n258 (mmWave)"
            else -> "NR $nrarfcn"
        }
    }

    fun resolveCarrierDisplayName(operatorName: String?, mccMnc: String): String {
        val cleaned = operatorName?.trim().orEmpty()
        val mapped = when (mccMnc) {
            "46000", "46002", "46004", "46007", "46008" -> "中国移动 (CMCC)"
            "46001", "46006", "46009" -> "中国联通 (CUCC)"
            "46003", "46005", "46011" -> "中国电信 (CTCC)"
            "46015" -> "中国广电 (CBN)"
            "45400", "45402", "45410", "45418" -> "CSL / 香港移动"
            "45412", "45413" -> "中国移动香港 (CMHK)"
            "310260", "310240", "310160" -> "T-Mobile US"
            "310410", "310280", "310150" -> "AT&T"
            "311480", "310012" -> "Verizon"
            "3102600" -> "T-Mobile"
            else -> ""
        }
        return when {
            mapped.isNotEmpty() -> mapped
            cleaned.isNotEmpty() -> cleaned
            mccMnc.isNotEmpty() -> "运营商 $mccMnc"
            else -> "未检测到 SIM 运营商"
        }
    }
}
