package id.byremote.tv.controller.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class ConnectionDiagnosisTest {
    private fun ok(ms: Long) = ProbeSample(true, ms)
    private fun fail(e: String) = ProbeSample(false, 2300, e)
    private fun v(s: List<ProbeSample>, mdns: Boolean? = true, subnet: Boolean? = true) = ConnectionDiagnosis.analyze(s, mdns, subnet).verdict

    @Test fun fastAndCompleteIsHealthy() = assertEquals(ConnVerdict.HEALTHY, v(List(8) { ok(6) }))

    @Test fun occasionalLatencySpikesAreSlow() = assertEquals(ConnVerdict.SLOW, v(List(7) { ok(8) } + ok(230)))

    @Test fun someFailuresAreIntermittent() = assertEquals(ConnVerdict.INTERMITTENT, v(List(4) { ok(6) } + List(4) { fail("EHOSTUNREACH") }))

    @Test fun allHostUnreachableButTvSeenByMdnsMeansTvSilent() = assertEquals(ConnVerdict.TV_SILENT, v(List(5) { fail("EHOSTUNREACH") }, mdns = true))

    @Test fun allRefusedMeansTheRemoteServiceIsDown() = assertEquals(ConnVerdict.SERVICE_DOWN, v(List(5) { fail("ECONNREFUSED") }))

    @Test fun nothingAnsweringAndNotSeenByMdnsMeansTvNotFound() = assertEquals(ConnVerdict.TV_NOT_FOUND, v(List(5) { fail("EHOSTUNREACH") }, mdns = false))

    @Test fun differentSubnetWinsOverTheOtherFailureKinds() = assertEquals(ConnVerdict.DIFFERENT_SUBNET, v(List(5) { fail("EHOSTUNREACH") }, subnet = false))

    @Test fun emptyInputHasNoData() = assertEquals(ConnVerdict.NO_DATA, v(emptyList()))

    @Test fun statsAndTopErrorAreReported() {
        val d = ConnectionDiagnosis.analyze(listOf(ok(10), ok(30), ok(20), fail("TIMEOUT"), fail("EHOSTUNREACH"), fail("EHOSTUNREACH")), true, true)
        assertEquals(3, d.ok); assertEquals(6, d.total); assertEquals(10, d.minMs); assertEquals(20, d.medianMs); assertEquals(30, d.maxMs); assertEquals("EHOSTUNREACH", d.topError)
    }
}
