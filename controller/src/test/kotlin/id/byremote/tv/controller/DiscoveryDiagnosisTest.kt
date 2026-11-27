package id.byremote.tv.controller

import kotlin.test.Test
import kotlin.test.assertEquals

class DiscoveryDiagnosisTest {
    private fun v(failed: Boolean = false, found: Int = 0, resolved: Int = 0, probe: Int = 0, ms: Long = 30_000) =
        DiscoveryDiagnosis.verdict(failed, found, resolved, probe, ms)

    @Test fun startFailureWins() = assertEquals(DiscoveryDiagnosis.Verdict.STARTED_FAILED, v(failed = true, resolved = 1))
    @Test fun resolvedTargetIsFound() = assertEquals(DiscoveryDiagnosis.Verdict.FOUND, v(found = 1, resolved = 1, ms = 500))
    @Test fun seenButNotResolvedIsAResolveProblem() = assertEquals(DiscoveryDiagnosis.Verdict.RESOLVE_PROBLEM, v(found = 2))
    // Regresi review: keluar layar saat resolve masih berjalan tidak boleh dituduh masalah resolve.
    @Test fun shortSearchWithUnresolvedServiceIsInconclusive() = assertEquals(DiscoveryDiagnosis.Verdict.TOO_SHORT, v(found = 1, ms = 500))
    @Test fun priorityStartFailureOverEverything() = assertEquals(DiscoveryDiagnosis.Verdict.STARTED_FAILED, DiscoveryDiagnosis.verdict(true, 3, 2, 5, 100, probeUsable = false))
    @Test fun unusableProbeBeatsProbeCountWhenLong() = assertEquals(DiscoveryDiagnosis.Verdict.TARGET_MISSING_NO_PROBE, DiscoveryDiagnosis.verdict(false, 0, 0, 3, 30_000, probeUsable = false))
    @Test fun resolvedWinsEvenWhenShort() = assertEquals(DiscoveryDiagnosis.Verdict.FOUND, v(found = 1, resolved = 1, ms = 100))
    @Test fun leavingEarlyIsInconclusive() = assertEquals(DiscoveryDiagnosis.Verdict.TOO_SHORT, v(probe = 3, ms = 900))
    @Test fun probeSeenButTargetMissingMeansTvServiceOff() = assertEquals(DiscoveryDiagnosis.Verdict.TARGET_MISSING, v(probe = 1))
    @Test fun nothingAtAllMeansMdnsBlockedOrNoTv() = assertEquals(DiscoveryDiagnosis.Verdict.NO_MDNS, v())
    @Test fun probeUnavailableCannotConcludeBlockedMdns() = assertEquals(DiscoveryDiagnosis.Verdict.TARGET_MISSING_NO_PROBE, DiscoveryDiagnosis.verdict(false, 0, 0, 0, 30_000, probeUsable = false))
    @Test fun boundaryIsConclusive() = assertEquals(DiscoveryDiagnosis.Verdict.NO_MDNS, v(ms = DiscoveryDiagnosis.MIN_CONCLUSIVE_MS))
    @Test fun labelsAreValidLogValues() = DiscoveryDiagnosis.Verdict.entries.forEach { assert(Regex("[a-z][a-z0-9_]*").matches(it.label)) }
}
