package com.example.data.guide

import android.os.Build

data class OemDialGuide(
    val id: String,
    val brandLabel: String,
    val matchKeywords: List<String>,
    val dialCode: String,
    val menuName: String,
    val qciSupportNote: String,
    val steps: List<String>
)

data class QciStandardEntry(
    val qci: String,
    val fiveQi: String,
    val category: String,
    val priorityLevel: String,
    val typicalUse: String,
    val carrierReference: String
)

data class AdbCommandGuide(
    val title: String,
    val command: String,
    val explanation: String
)

object QciKnowledgeBase {

    val detectedBrandDisplay: String
        get() = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")

    val oemGuides: List<OemDialGuide> = listOf(
        OemDialGuide(
            id = "samsung",
            brandLabel = "三星 (Samsung)",
            matchKeywords = listOf("samsung"),
            dialCode = "*#0011#",
            menuName = "ServiceMode 工程模式",
            qciSupportNote = "支持直接查看部分 4G/5G 承载与频段详情",
            steps = listOf(
                "点击下方按钮跳转拨号盘，输入或自动触发 *#0011#",
                "选择当前使用的 SIM 卡槽（Stack 1 / Stack 2）",
                "查看 LTE/NR 频段、带宽（BW）、MIMO 及承载状态（部分国行/美版固件会在详情页展示 QCI/5QI）"
            )
        ),
        OemDialGuide(
            id = "xiaomi",
            brandLabel = "小米 / Redmi / POCO",
            matchKeywords = listOf("xiaomi", "redmi", "poco"),
            dialCode = "*#*#4636#*#*",
            menuName = "Android 手机信息 / 调制解调器测试",
            qciSupportNote = "可查看 NR/LTE 覆盖、IMS 注册与基站频点",
            steps = listOf(
                "打开拨号盘输入 *#*#4636#*#* 进入「测试」页面",
                "点击「手机信息 1 / 2」查看实时信号强度、网络类型与语音/数据注册状态",
                "如需查看完整基带 QCI，可在开发者选项中抓取 Modem Log 或使用电脑端 ADB 查看"
            )
        ),
        OemDialGuide(
            id = "oppo_oneplus",
            brandLabel = "OPPO / 一加 / 真我 (Realme)",
            matchKeywords = listOf("oppo", "oneplus", "realme"),
            dialCode = "*#*#4636#*#*",
            menuName = "手机信息 / 反馈工具箱 (*#800#)",
            qciSupportNote = "ColorOS/OxygenOS 支持频段状态及基带日志",
            steps = listOf(
                "优先尝试 *#*#4636#*#* 进入系统手机信息查看 LTE/NR 状态",
                "一加/OPPO 也可在拨号盘输入 *#800# 进入工程反馈工具箱查看网络诊断",
                "核对完基站频段与延迟后，可回到本应用「记录」页标注实测结果"
            )
        ),
        OemDialGuide(
            id = "vivo",
            brandLabel = "vivo / iQOO",
            matchKeywords = listOf("vivo", "iqoo"),
            dialCode = "*#*#4838#*#*",
            menuName = "vivo 专属测试菜单",
            qciSupportNote = "vivo 屏蔽了 4636，改用 4838 查看蜂窝信息",
            steps = listOf(
                "在系统拨号盘输入 *#*#4838#*#*（vivo/iQOO 专用代码）",
                "进入「手机信息」查看实时 5G SA/NSA 驻网与 RSRP/SINR 参数",
                "部分机型亦可使用 *#*#7777#*#* 进入开发者网络调试面板"
            )
        ),
        OemDialGuide(
            id = "huawei_honor",
            brandLabel = "华为 / 荣耀 (Huawei / Honor)",
            matchKeywords = listOf("huawei", "honor"),
            dialCode = "*#*#2846579#*#*",
            menuName = "ProjectMenu 工程菜单",
            qciSupportNote = "查看单板与网络驻网信息",
            steps = listOf(
                "拨号盘输入 *#*#2846579#*#* 进入 ProjectMenu",
                "进入「后台设置」或「单板基本信息查询」查看网络状态",
                "注意：新版 HarmonyOS/MagicOS 对第三方与部分工程菜单做了收紧"
            )
        ),
        OemDialGuide(
            id = "google_generic",
            brandLabel = "Pixel / 摩托罗拉 / 通用 Android",
            matchKeywords = listOf("google", "pixel", "motorola", "sony", "nothing", "asus"),
            dialCode = "*#*#4636#*#*",
            menuName = "原生 Android Testing 面板",
            qciSupportNote = "完整展示 NR/LTE 状态、带宽与 IMS 服务",
            steps = listOf(
                "拨号盘输入 *#*#4636#*#* 进入「测试 -> 手机信息」",
                "可查看实时 NR 状态（CONNECTED/NOT_RESTRICTED）、首选网络类型与 IMS 状态",
                "点击右上角「IMS 服务状态」可验证 VoLTE（QCI 1/5）是否生效"
            )
        )
    )

    fun sortedGuidesForCurrentDevice(): Pair<OemDialGuide?, List<OemDialGuide>> {
        val brandLower = "${Build.MANUFACTURER} ${Build.BRAND} ${Build.MODEL}".lowercase()
        val matched = oemGuides.firstOrNull { guide ->
            guide.matchKeywords.any { kw -> brandLower.contains(kw) }
        }
        val sorted = if (matched != null) {
            listOf(matched) + oemGuides.filterNot { it.id == matched.id }
        } else {
            oemGuides
        }
        return matched to sorted
    }

    val adbGuides: List<AdbCommandGuide> = listOf(
        AdbCommandGuide(
            title = "检查系统 Telephony 数据承载与切片状态",
            command = "adb shell dumpsys telephony.registry | grep -E \"mDataConnection|mPreciseDataConnection|Qos|Slice\"",
            explanation = "无需 Root，开启 USB 调试连电脑即可查看当前精准数据连接状态、网络制式及部分机型的 QoS 承载信息。"
        ),
        AdbCommandGuide(
            title = "查看 Connectivity 网络能力与拥塞/切片标记",
            command = "adb shell dumpsys connectivity | grep -E \"CELLULAR|PRIORITIZE|CONGESTED|LinkDown\"",
            explanation = "核对 Android 内核当前分配给蜂窝通道的 PRIORITIZE_LATENCY、PRIORITIZE_BANDWIDTH 与 NOT_CONGESTED 标志。"
        ),
        AdbCommandGuide(
            title = "查看基带小区列表与实时信号原值",
            command = "adb shell dumpsys telephony.registry | grep -E \"CellInfo|SignalStrength\"",
            explanation = "导出完整服务小区与邻区原始参数，便于与本应用「射频」页实时读数交叉核对。"
        )
    )

    val qciReferenceTable: List<QciStandardEntry> = listOf(
        QciStandardEntry(
            qci = "QCI 1",
            fiveQi = "5QI 1",
            category = "GBR 保证带宽",
            priorityLevel = "极高 (P2)",
            typicalUse = "VoLTE / VoNR 高清语音通话承载",
            carrierReference = "三大运营商与海外运营商通用语音专用通道，不用于普通上网"
        ),
        QciStandardEntry(
            qci = "QCI 5",
            fiveQi = "5QI 5",
            category = "Non-GBR 信令",
            priorityLevel = "最高 (P1)",
            typicalUse = "IMS / SIP 语音控制信令通道",
            carrierReference = "保障接通率与通话建立速度，优先级高于所有上网流量"
        ),
        QciStandardEntry(
            qci = "QCI 6",
            fiveQi = "5QI 6",
            category = "Non-GBR 数据",
            priorityLevel = "高优 (P6)",
            typicalUse = "最高级别商用数据优先级 / 政企专享 / 5G 加速包",
            carrierReference = "国内多见于高端政企/白金/5G 极速加速包；海外对应 T-Mobile 主力旗舰 & AT&T FirstNet/Turbo"
        ),
        QciStandardEntry(
            qci = "QCI 7",
            fiveQi = "5QI 7",
            category = "Non-GBR 数据",
            priorityLevel = "较高 (P7)",
            typicalUse = "高优商用数据 / 游戏加速包 / 高档 5G 套餐",
            carrierReference = "国内常见于中高档 5G 套餐或运营商 QoS 提速包（实测依省分策略而异）；海外对应部分主力后付费套餐"
        ),
        QciStandardEntry(
            qci = "QCI 8",
            fiveQi = "5QI 8",
            category = "Non-GBR 数据",
            priorityLevel = "标准 (P8)",
            typicalUse = "主流常规手机卡默认上网承载",
            carrierReference = "国内移动/联通/电信绝大多数标准 4G/5G 套餐默认档位；海外 Verizon/AT&T 主力常规档"
        ),
        QciStandardEntry(
            qci = "QCI 9",
            fiveQi = "5QI 9",
            category = "Non-GBR 数据",
            priorityLevel = "较低 (P9)",
            typicalUse = "基础套餐 / 超量达量降权 / 虚拟运营商 (MVNO)",
            carrierReference = "基站空闲时速度仍可很快，但晚高峰拥塞时排在 QCI 6/7/8 之后调度，易出现延迟飙升"
        )
    )
}
