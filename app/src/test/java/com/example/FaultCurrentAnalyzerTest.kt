package com.example

import com.example.data.SartodiSeedData
import com.example.domain.FaultCurrentAnalyzer
import com.example.domain.FaultPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaultCurrentAnalyzerTest {

    private val defaultFeeders = SartodiSeedData.defaultFeeders("test_uid").map { it.second }
    private val bay204Dfccil = defaultFeeders.first { it.code == "204" }
    private val bay203Navghar = defaultFeeders.first { it.code == "203" }

    @Test
    fun `detects 3-phase bolted fault near substation in section 1`() {
        val result = FaultCurrentAnalyzer.analyzeFaultCurrent(
            feeder = bay203Navghar,
            irAmps = 2200.0,
            iyAmps = 2160.0,
            ibAmps = 2220.0,
            inAmps = 20.0,
            faultResistanceOhms = 0.0,
            busCouplerClosed = false
        )
        assertEquals(FaultPattern.LLL, result.detectedPattern)
        assertEquals(0, result.predictedSectionIndex)
        assertTrue(result.estimatedDistanceKm < 2.5)
        assertEquals(2220.0 / 40.0, result.ctSecondaryAmps, 0.05)
    }

    @Test
    fun `detects mid-feeder single-phase earth fault and proposes fast restoration`() {
        val result = FaultCurrentAnalyzer.analyzeFaultCurrent(
            feeder = bay203Navghar,
            irAmps = 820.0,
            iyAmps = 45.0,
            ibAmps = 40.0,
            inAmps = 780.0,
            faultResistanceOhms = 2.0,
            busCouplerClosed = false
        )
        assertEquals(FaultPattern.SLG, result.detectedPattern)
        assertTrue(result.predictedSectionIndex in 1..2)
        assertTrue(result.restorablePercent > 0)
        assertTrue(result.fastRestorationSteps.isNotEmpty())
    }

    @Test
    fun `detects 2-phase short circuit with low neutral current`() {
        val result = FaultCurrentAnalyzer.analyzeFaultCurrent(
            feeder = bay203Navghar,
            irAmps = 620.0,
            iyAmps = 610.0,
            ibAmps = 45.0,
            inAmps = 15.0,
            faultResistanceOhms = 0.5,
            busCouplerClosed = false
        )
        assertEquals(FaultPattern.LL, result.detectedPattern)
        assertTrue(result.estimatedDistanceKm > 4.0)
    }

    @Test
    fun `detects high impedance tree earth fault on 4-section Navghar feeder`() {
        val result = FaultCurrentAnalyzer.analyzeFaultCurrent(
            feeder = bay203Navghar,
            irAmps = 260.0,
            iyAmps = 48.0,
            ibAmps = 44.0,
            inAmps = 240.0,
            faultResistanceOhms = 6.0,
            busCouplerClosed = false
        )
        assertEquals(FaultPattern.HIGH_Z_EF, result.detectedPattern)
        assertEquals(4, result.sectionZones.size)
    }

    @Test
    fun `closing 11kV bus coupler increases near-end fault current due to parallel 2x5 MVA PTRs`() {
        val spec = FaultCurrentAnalyzer.conductorSpecFor(bay203Navghar.conductor)
        val singlePtrBusAmps = FaultCurrentAnalyzer.expectedFaultCurrentAmps(
            spec = spec,
            distanceKm = 0.5,
            pattern = FaultPattern.LLL,
            rfOhms = 0.0,
            busCouplerClosed = false
        )
        val parallelPtrBusAmps = FaultCurrentAnalyzer.expectedFaultCurrentAmps(
            spec = spec,
            distanceKm = 0.5,
            pattern = FaultPattern.LLL,
            rfOhms = 0.0,
            busCouplerClosed = true
        )
        assertTrue(
            "Expected parallel 2x5 MVA fault current ($parallelPtrBusAmps A) > single 5 MVA ($singlePtrBusAmps A)",
            parallelPtrBusAmps > singlePtrBusAmps * 1.3
        )
    }

    @Test
    fun `bay 204 DFCCIL near-end fault warns about 11kV UG cable and Cable Isolator`() {
        val result = FaultCurrentAnalyzer.analyzeFaultCurrent(
            feeder = bay204Dfccil,
            irAmps = 2650.0,
            iyAmps = 2620.0,
            ibAmps = 2660.0,
            inAmps = 25.0,
            faultResistanceOhms = 0.0,
            busCouplerClosed = false
        )
        assertEquals(0, result.predictedSectionIndex)
        assertTrue(result.fastRestorationSteps.any { it.contains("UG Cable") || it.contains("Cable Isolator") })
    }
}
