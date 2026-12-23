package id.byremote.tv.driver.vendor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MiniJsonTest {
    private fun field(raw: String) = MiniJson.field("""{"v":$raw}""", "v")

    @Test fun membongkarEscapeGarisMiring() = assertEquals("wss://10.0.0.2:3001/a", field(""""wss:\/\/10.0.0.2:3001\/a""""))

    @Test fun urutanGarisMiringTerbalikBenar() = assertEquals("a\\\"b", field(""""a\\\"b""""))

    @Test fun membongkarBarisBaruDanUnicode() = assertEquals("x\nyé", field(""""x\ny\u00e9""""))

    @Test fun nullBukanTeks() = assertNull(field("null"))

    @Test fun teksNullTetapTeks() = assertEquals("null", field(""""null""""))
}
