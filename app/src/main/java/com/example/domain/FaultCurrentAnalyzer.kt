package com.example.domain

import com.example.data.FeederConfig
import com.example.data.FeederSection
import com.example.data.RelayFlag
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class FaultPattern(
    val code: String,
    val marathiTitle: String,
    val howItHappened: String,
    val probableCauses: String,
    val relayFlag: RelayFlag
) {
    SLG(
        code = "L-G (1-Ph Earth)",
        marathiTitle = "एक फेज अर्थ फॉल्ट (L-G)",
        howItHappened = "एका फेजमधील करंट अचानक वाढला व न्यूट्रल/अर्थ करंट (In) मोठा आला आहे.",
        probableCauses = "पिन इन्सुलेटर पंक्चर, झाडाची फांदी स्पर्श, पक्षी स्पर्श, LA फेल्युअर किंवा एक वायर अर्थ होणे.",
        relayFlag = RelayFlag.EF
    ),
    LL(
        code = "L-L (2-Ph Short)",
        marathiTitle = "दोन फेज शॉर्ट सर्किट (L-L)",
        howItHappened = "दोन फेजमध्ये जवळपास सारखाच उच्च करंट वाहिला आहे पण अर्थ करंट (In) शून्य/नगण्य आहे.",
        probableCauses = "जोरदार वाऱ्याने दोन कंडक्टर एकत्र येणे, सैल जंपर स्पर्श किंवा दोन फेजमधील स्लॅक स्पॅन शॉर्ट.",
        relayFlag = RelayFlag.OC
    ),
    LLG(
        code = "L-L-G (2-Ph Earth)",
        marathiTitle = "दोन फेज + अर्थ फॉल्ट (L-L-G)",
        howItHappened = "दोन फेजसोबतच अर्थ करंट (In) सुद्धा खूप जास्त आला आहे — गंभीर फॉल्ट संकेत.",
        probableCauses = "कंडक्टर तुटून क्रॉस-आर्म किंवा गार्डिंगवर पडणे, डिस्क इन्सुलेटर फ्लॅशओव्हर किंवा खांब झुकणे.",
        relayFlag = RelayFlag.OC_EF
    ),
    LLL(
        code = "L-L-L (3-Ph Short)",
        marathiTitle = "तीन फेज शॉर्ट सर्किट (3-Ph)",
        howItHappened = "तिन्ही फेजमध्ये (Ir, Iy, Ib) अत्यंत तीव्र व समतोल शॉर्ट-सर्किट करंट वाहिला आहे.",
        probableCauses = "DTC हाय-टेन्शन बुशिंग/वाइंडिंग शॉर्ट, तिन्ही जंपर एकत्र येणे किंवा UG केबल थेट शॉर्ट.",
        relayFlag = RelayFlag.INST
    ),
    HIGH_Z_EF(
        code = "High-Z E/F",
        marathiTitle = "उच्च रोध अर्थ फॉल्ट (High-Z E/F)",
        howItHappened = "अर्थ करंट मर्यादित (80–320 A) असल्याने झाडाची ओली फांदी किंवा सुक्या जमिनीवर स्पर्श होण्याची शक्यता.",
        probableCauses = "झाडाच्या फांद्यांचा स्पर्श, क्रॅक पिन इन्सुलेटर, खारे वारे/ओलावा किंवा कमकुवत अर्थिंग.",
        relayFlag = RelayFlag.EF
    )
}

data class ConductorSpec(
    val name: String,
    val r1OhmPerKm: Double,
    val x1OhmPerKm: Double,
    val r0OhmPerKm: Double,
    val x0OhmPerKm: Double
)

data class SectionCurrentZone(
    val sectionIndex: Int,
    val section: FeederSection,
    val startKm: Double,
    val endKm: Double,
    val startPole: Int,
    val endPole: Int,
    val minThreePhaseAmps: Int,
    val maxThreePhaseAmps: Int,
    val minEarthFaultAmps: Int,
    val maxEarthFaultAmps: Int
)

data class FaultCurrentAnalysisResult(
    val feederCode: String,
    val feederName: String,
    val conductorSpec: ConductorSpec,
    val busCouplerClosed: Boolean,
    val detectedPattern: FaultPattern,
    val peakFaultAmps: Int,
    val ctSecondaryAmps: Double,
    val neutralCurrentAmps: Int,
    val faultResistanceOhms: Double,
    val estimatedDistanceKm: Double,
    val minDistanceKm: Double,
    val maxDistanceKm: Double,
    val estimatedPoleFrom: Int,
    val estimatedPoleTo: Int,
    val predictedSectionIndex: Int,
    val predictedSection: FeederSection?,
    val confidencePercent: Int,
    val isolatingSwitchName: String,
    val restorableSectionsCount: Int,
    val restorableDtcCount: Long,
    val restorablePercent: Int,
    val fastRestorationSteps: List<String>,
    val sectionZones: List<SectionCurrentZone>
)

/**
 * Impedance-based 11 kV Feeder Fault Distance & Area Locator calibrated to
 * 33/11 kV Sartodi Substation (CODE: 284619 — Saphale Sub-Division, Palghar):
 * - Two 5 MVA Power Transformers (T/F-1 on Bus-1 for 205/204; T/F-2 on Bus-2 for 203/201)
 * - 11 kV G.O. Bus Coupler (OPEN = single 5 MVA PTR, CLOSED = parallel 2x5 MVA PTRs)
 * - Feeder CT Ratio: 200/5 (MF = 40) on all 4 active bays
 * - Bay 204 (DFCCIL Express) includes 11 kV UG Cable + Metering Cubicle
 */
object FaultCurrentAnalyzer {

    private const val V_PHASE_VOLTS = 6350.85
    const val FEEDER_CT_RATIO_FACTOR = 40.0 // 200/5 CT from Sartodi SLD

    // Single 5 MVA PTR (Z ≈ 7.15%) + 33 kV Saphale Main Incomer impedance referred to 11 kV
    private const val R_GRID_33KV = 0.15
    private const val X_GRID_33KV = 0.55
    private const val R_PTR_5MVA = 0.17
    private const val X_PTR_5MVA = 1.72
    private const val R_PTR_ZERO = 0.16
    private const val X_PTR_ZERO = 1.65

    private fun sourceImpedance(busCouplerClosed: Boolean): QuadImpedance {
        val ptrDivisor = if (busCouplerClosed) 2.0 else 1.0
        return QuadImpedance(
            r1 = R_GRID_33KV + R_PTR_5MVA / ptrDivisor,
            x1 = X_GRID_33KV + X_PTR_5MVA / ptrDivisor,
            r0 = 0.12 + R_PTR_ZERO / ptrDivisor,
            x0 = 0.30 + X_PTR_ZERO / ptrDivisor
        )
    }

    private data class QuadImpedance(val r1: Double, val x1: Double, val r0: Double, val x0: Double)

    fun conductorSpecFor(conductorLabel: String): ConductorSpec {
        val lower = conductorLabel.lowercase()
        return when {
            "ug cable" in lower && "dog" in lower -> ConductorSpec(
                name = "11kV UG Cable + ACSR Dog",
                r1OhmPerKm = 0.24,
                x1OhmPerKm = 0.27,
                r0OhmPerKm = 0.48,
                x0OhmPerKm = 1.10
            )
            "ug cable" in lower || "xlpe" in lower -> ConductorSpec(
                name = "11kV XLPE UG Cable",
                r1OhmPerKm = 0.16,
                x1OhmPerKm = 0.11,
                r0OhmPerKm = 0.55,
                x0OhmPerKm = 0.35
            )
            "weasel" in lower -> ConductorSpec(
                name = "ACSR Weasel (30 mm²)",
                r1OhmPerKm = 0.91,
                x1OhmPerKm = 0.37,
                r0OhmPerKm = 1.06,
                x0OhmPerKm = 1.52
            )
            "rabbit" in lower -> ConductorSpec(
                name = "ACSR Rabbit (50 mm²)",
                r1OhmPerKm = 0.54,
                x1OhmPerKm = 0.35,
                r0OhmPerKm = 0.69,
                x0OhmPerKm = 1.48
            )
            "dog" in lower -> ConductorSpec(
                name = "ACSR Dog (100 mm²)",
                r1OhmPerKm = 0.27,
                x1OhmPerKm = 0.33,
                r0OhmPerKm = 0.42,
                x0OhmPerKm = 1.42
            )
            else -> ConductorSpec(
                name = conductorLabel.ifBlank { "ACSR Weasel" },
                r1OhmPerKm = 0.65,
                x1OhmPerKm = 0.36,
                r0OhmPerKm = 0.80,
                x0OhmPerKm = 1.49
            )
        }
    }

    fun expectedFaultCurrentAmps(
        spec: ConductorSpec,
        distanceKm: Double,
        pattern: FaultPattern,
        rfOhms: Double = 0.0,
        busCouplerClosed: Boolean = false
    ): Double {
        val d = distanceKm.coerceAtLeast(0.0)
        val src = sourceImpedance(busCouplerClosed)
        val r1 = src.r1 + d * spec.r1OhmPerKm
        val x1 = src.x1 + d * spec.x1OhmPerKm

        return when (pattern) {
            FaultPattern.LLL -> {
                val zMag = hypot(r1 + rfOhms, x1)
                V_PHASE_VOLTS / zMag
            }
            FaultPattern.LL -> {
                val zMag = hypot(2.0 * r1 + rfOhms, 2.0 * x1)
                (sqrt(3.0) * V_PHASE_VOLTS) / zMag
            }
            FaultPattern.LLG -> {
                val zMag = hypot(r1 + rfOhms * 0.8, x1)
                (0.92 * V_PHASE_VOLTS) / zMag
            }
            FaultPattern.SLG, FaultPattern.HIGH_Z_EF -> {
                val r0 = src.r0 + d * spec.r0OhmPerKm
                val x0 = src.x0 + d * spec.x0OhmPerKm
                val rTotal = 2.0 * r1 + r0 + 3.0 * rfOhms
                val xTotal = 2.0 * x1 + x0
                val zSeqMag = hypot(rTotal, xTotal)
                (3.0 * V_PHASE_VOLTS) / max(zSeqMag, 0.5)
            }
        }
    }

    fun detectFaultPattern(
        irAmps: Double,
        iyAmps: Double,
        ibAmps: Double,
        inAmps: Double,
        normalLoadAmps: Long
    ): FaultPattern {
        val phases = listOf(irAmps, iyAmps, ibAmps).map { it.coerceAtLeast(0.0) }
        val peak = phases.maxOrNull() ?: 0.0
        val neutral = inAmps.coerceAtLeast(0.0)
        val faultThreshold = max(normalLoadAmps * 1.8, 160.0)
        val highPhases = phases.count { it >= max(faultThreshold, peak * 0.62) }

        return when {
            highPhases >= 3 && neutral < peak * 0.25 -> FaultPattern.LLL
            highPhases == 2 && neutral >= max(120.0, peak * 0.22) -> FaultPattern.LLG
            highPhases == 2 -> FaultPattern.LL
            neutral >= 80.0 && peak <= 340.0 -> FaultPattern.HIGH_Z_EF
            neutral >= 80.0 || highPhases == 1 -> FaultPattern.SLG
            else -> FaultPattern.SLG
        }
    }

    fun computeSectionZones(
        feeder: FeederConfig,
        rfEarthOhms: Double = 2.0,
        busCouplerClosed: Boolean = false
    ): List<SectionCurrentZone> {
        val spec = conductorSpecFor(feeder.conductor)
        val sections = feeder.sections
        if (sections.isEmpty()) return emptyList()

        val totalPoles = sections.sumOf { it.poles }.coerceAtLeast(1L).toDouble()
        val totalKm = feeder.lengthKm.coerceAtLeast(0.5)

        var cumKm = 0.0
        var cumPoles = 0
        return sections.mapIndexed { idx, sec ->
            val fraction = sec.poles.coerceAtLeast(1L).toDouble() / totalPoles
            val secKm = totalKm * fraction
            val startKm = cumKm
            val endKm = (cumKm + secKm).coerceAtMost(totalKm)
            val startPole = cumPoles + 1
            val endPole = cumPoles + sec.poles.toInt().coerceAtLeast(1)
            cumKm = endKm
            cumPoles = endPole

            val max3Ph = expectedFaultCurrentAmps(spec, startKm, FaultPattern.LLL, 0.0, busCouplerClosed).roundToInt()
            val min3Ph = expectedFaultCurrentAmps(spec, endKm, FaultPattern.LLL, 0.0, busCouplerClosed).roundToInt()
            val maxEf = expectedFaultCurrentAmps(spec, startKm, FaultPattern.SLG, rfEarthOhms, busCouplerClosed).roundToInt()
            val minEf = expectedFaultCurrentAmps(spec, endKm, FaultPattern.SLG, rfEarthOhms, busCouplerClosed).roundToInt()

            SectionCurrentZone(
                sectionIndex = idx,
                section = sec,
                startKm = startKm,
                endKm = endKm,
                startPole = startPole,
                endPole = endPole,
                minThreePhaseAmps = min3Ph,
                maxThreePhaseAmps = max3Ph,
                minEarthFaultAmps = minEf,
                maxEarthFaultAmps = maxEf
            )
        }
    }

    fun analyzeFaultCurrent(
        feeder: FeederConfig,
        irAmps: Double,
        iyAmps: Double,
        ibAmps: Double,
        inAmps: Double,
        faultResistanceOhms: Double = 2.0,
        busCouplerClosed: Boolean = false
    ): FaultCurrentAnalysisResult {
        val spec = conductorSpecFor(feeder.conductor)
        val pattern = detectFaultPattern(irAmps, iyAmps, ibAmps, inAmps, feeder.loadAmps)
        val peakPhase = maxOf(irAmps, iyAmps, ibAmps, 0.0)
        val effectiveFaultCurrent = when (pattern) {
            FaultPattern.SLG, FaultPattern.HIGH_Z_EF -> max(peakPhase, inAmps)
            else -> peakPhase
        }.coerceAtLeast(50.0)

        val effectiveRf = when (pattern) {
            FaultPattern.LLL, FaultPattern.LL -> faultResistanceOhms.coerceAtMost(2.0)
            FaultPattern.HIGH_Z_EF -> max(faultResistanceOhms, 6.0)
            else -> faultResistanceOhms
        }

        val totalKm = feeder.lengthKm.coerceAtLeast(0.5)
        val estKm = solveDistanceForCurrent(spec, effectiveFaultCurrent, pattern, effectiveRf, totalKm, busCouplerClosed)
        val lowRfKm = solveDistanceForCurrent(spec, effectiveFaultCurrent, pattern, max(0.0, effectiveRf - 1.5), totalKm, busCouplerClosed)
        val highRfKm = solveDistanceForCurrent(spec, effectiveFaultCurrent, pattern, effectiveRf + 2.0, totalKm, busCouplerClosed)

        val minKm = min(estKm, min(lowRfKm, highRfKm)).coerceIn(0.0, totalKm)
        val maxKm = max(estKm, max(lowRfKm, highRfKm)).coerceIn(0.0, totalKm)

        val zones = computeSectionZones(feeder, rfEarthOhms = effectiveRf, busCouplerClosed = busCouplerClosed)
        val predictedZone = zones.firstOrNull { estKm <= it.endKm + 0.001 } ?: zones.lastOrNull()
        val predictedIdx = predictedZone?.sectionIndex ?: 0

        val totalPoles = feeder.totalPoles.coerceAtLeast(1L).toDouble()
        val poleFrom = ((minKm / totalKm) * totalPoles).roundToInt().coerceIn(1, totalPoles.toInt())
        val poleTo = ((maxKm / totalKm) * totalPoles).roundToInt().coerceIn(poleFrom, totalPoles.toInt())

        val confidence = when {
            pattern == FaultPattern.HIGH_Z_EF -> 62
            effectiveRf >= 5.0 -> 72
            pattern == FaultPattern.LLL || pattern == FaultPattern.LL -> 92
            else -> 85
        }

        val predictedSec = predictedZone?.section
        val isolatingSwitch = predictedSec?.switchName ?: "AB-${feeder.code}"
        val upstreamSections = feeder.sections.take(predictedIdx)
        val restorableDtc = upstreamSections.sumOf { it.dtcCount }
        val totalDtc = feeder.totalDtcCount.coerceAtLeast(1L)
        val restorablePct = if (predictedIdx == 0) {
            0
        } else {
            ((restorableDtc.toDouble() / totalDtc.toDouble()) * 100.0).roundToInt().coerceIn(1, 95)
        }

        val steps = buildFastRestorationPlan(
            feeder = feeder,
            predictedIdx = predictedIdx,
            predictedSection = predictedSec,
            isolatingSwitch = isolatingSwitch,
            pattern = pattern,
            poleFrom = poleFrom,
            poleTo = poleTo,
            restorablePct = restorablePct,
            restorableDtc = restorableDtc
        )

        return FaultCurrentAnalysisResult(
            feederCode = feeder.code,
            feederName = feeder.name,
            conductorSpec = spec,
            busCouplerClosed = busCouplerClosed,
            detectedPattern = pattern,
            peakFaultAmps = effectiveFaultCurrent.roundToInt(),
            ctSecondaryAmps = effectiveFaultCurrent / FEEDER_CT_RATIO_FACTOR,
            neutralCurrentAmps = inAmps.roundToInt().coerceAtLeast(0),
            faultResistanceOhms = effectiveRf,
            estimatedDistanceKm = estKm,
            minDistanceKm = minKm,
            maxDistanceKm = maxKm,
            estimatedPoleFrom = poleFrom,
            estimatedPoleTo = poleTo,
            predictedSectionIndex = predictedIdx,
            predictedSection = predictedSec,
            confidencePercent = confidence,
            isolatingSwitchName = isolatingSwitch,
            restorableSectionsCount = upstreamSections.size,
            restorableDtcCount = restorableDtc,
            restorablePercent = restorablePct,
            fastRestorationSteps = steps,
            sectionZones = zones
        )
    }

    private fun solveDistanceForCurrent(
        spec: ConductorSpec,
        measuredAmps: Double,
        pattern: FaultPattern,
        rfOhms: Double,
        maxKm: Double,
        busCouplerClosed: Boolean
    ): Double {
        val busAmps = expectedFaultCurrentAmps(spec, 0.0, pattern, rfOhms, busCouplerClosed)
        if (measuredAmps >= busAmps) return 0.1
        val tailAmps = expectedFaultCurrentAmps(spec, maxKm, pattern, rfOhms, busCouplerClosed)
        if (measuredAmps <= tailAmps) return maxKm

        var lo = 0.0
        var hi = maxKm
        repeat(28) {
            val mid = (lo + hi) / 2.0
            val iMid = expectedFaultCurrentAmps(spec, mid, pattern, rfOhms, busCouplerClosed)
            if (iMid > measuredAmps) lo = mid else hi = mid
        }
        return (lo + hi) / 2.0
    }

    private fun buildFastRestorationPlan(
        feeder: FeederConfig,
        predictedIdx: Int,
        predictedSection: FeederSection?,
        isolatingSwitch: String,
        pattern: FaultPattern,
        poleFrom: Int,
        poleTo: Int,
        restorablePct: Int,
        restorableDtc: Long
    ): List<String> {
        val nextSec = feeder.sections.getOrNull(predictedIdx + 1)
        val areaName = predictedSection?.name ?: "विभाग ${predictedIdx + 1}"
        val spurNote = predictedSection?.spurName?.takeIf { it.isNotBlank() }

        return buildList {
            if (feeder.code == "204" && predictedIdx == 0) {
                add("204 DFCCIL वर फॉल्ट उपकेंद्रातील 11 kV UG Cable / Metering Cubicle जवळ आहे — ट्रायल चार्ज घेऊ नका!")
                add("प्रथम Cable Isolator उघडून 5 kV मेगरने UG केबलची IR चाचणी घ्या.")
            } else if (predictedIdx == 0) {
                add("फॉल्ट उपकेंद्राजवळच ($areaName, खांब $poleFrom–$poleTo) आहे; ट्रायल चार्ज घेऊ नका.")
                if (nextSec != null) {
                    add("प्रथम ${nextSec.switchName} स्विच उघडा व विभाग १ मधील खांब $poleFrom ते $poleTo तपासा.")
                } else {
                    add("विभाग १ मधील खांब $poleFrom ते $poleTo तात्काळ पेट्रोलिंग करा.")
                }
            } else {
                add("लाइनमनला थेट $isolatingSwitch स्विच उघडण्यास (OPEN) सांगा — संभाव्य फॉल्ट एरिया ($areaName) त्वरित विलग होईल.")
                add("उपकेंद्रातील Bay ${feeder.code} VCB चालू करा: मागील $predictedIdx विभाग ($restorableDtc DTC / ~$restorablePct% भार) ५ मिनिटांत रिस्टोअर होईल!")
                if (nextSec != null) {
                    add("पुढील ${nextSec.switchName} स्विच उघडून फक्त $areaName (खांब $poleFrom ते $poleTo) मध्येच गस्त घाला.")
                } else {
                    add("फक्त $areaName (खांब $poleFrom ते $poleTo) मध्ये लक्षित पेट्रोलिंग करा.")
                }
            }
            if (spurNote != null) {
                add("विशेष तपासणी: '$spurNote' टॅपिंगचे जंपर/DO फ्यूज वेगळे करून तपासा (${pattern.marathiTitle}).")
            }
            if (predictedSection?.fpiInstalled == true) {
                add("या विभागात FPI बसवलेले आहे — लाल LED चमकल्याची खात्री करूनच पुढे जा.")
            }
        }
    }
}
