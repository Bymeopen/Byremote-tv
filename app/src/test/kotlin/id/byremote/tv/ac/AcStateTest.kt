package id.byremote.tv.ac

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AcStateTest {
    private val m = AcModel("x", JSONObject("""{"minTemperature":16,"maxTemperature":30,"commands":{"off":"OFF",
        "cool":{"auto":{"18":"CA18","20":"CA20","24":"CA24"},"high":{"20":"CH20","22":"CH22"}},"heat":{"auto":{"22":"HA22","24":"HA24"}},"fan_only":{"low":"FL","high":"FH"}}}"""))

    @Test fun initialIsCoolAutoNear24() { assertEquals(AcState("cool", "auto", 24), AcState.initial(m)) }
    @Test fun changingFanKeepsTheNearestValidTemperature() {
        assertEquals(AcState("cool", "high", 22), AcState("cool", "auto", 24).withFan(m, "high")) // 24 tidak ada di high → 22 (terdekat)
    }
    @Test fun changingModeNormalizesFanAndTemp() {
        assertEquals(AcState("heat", "auto", 24), AcState("cool", "auto", 24).withMode(m, "heat"))
        val fan = AcState("cool", "auto", 24).withMode(m, "fan_only")
        assertEquals("low", fan.fan); assertNull(fan.temp) // fan_only: tanpa suhu; "auto" tidak ada → kipas pertama
    }
    @Test fun tempStepsStayInsideTheAvailableValues() {
        val s = AcState("cool", "auto", 20)
        assertEquals(24, s.stepTemp(m, true).temp); assertEquals(18, s.stepTemp(m, false).temp)
        assertEquals(24, AcState("cool", "auto", 24).stepTemp(m, true).temp); assertEquals(18, AcState("cool", "auto", 18).stepTemp(m, false).temp)
    }
    @Test fun commandFollowsTheState() {
        assertEquals("CH22", AcState("cool", "high", 22).command(m)); assertEquals("FL", AcState("fan_only", "low", null).command(m))
    }
    @Test fun unknownValuesFallBack() { assertEquals(AcState("cool", "auto", 24), AcState("zzz", "nope", 99).normalize(m)) }
}
