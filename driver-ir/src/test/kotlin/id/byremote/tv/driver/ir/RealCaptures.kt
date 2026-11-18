package id.byremote.tv.driver.ir

/**
 * Tangkapan raw nyata dari flipperdevices/IRDB (MIT, Copyright (c) Flipper Zero), commit f7b15366521cc81ba11b341538f0097bddbb748b.
 * Tiap entri sudah didecode independen (skrip riset, bukan kode produksi) ke alamat/perintah yang sama dengan
 * sinyal 'parsed' di berkas lain pada basis data itu; dipakai untuk mencocokkan keluaran encoder dengan data nyata.
 */
class RealCapture(val protocol: String, val file: String, val button: String, val frequencyHz: Int, val address: Int, val command: Int, val raw: IntArray)

val REAL_CAPTURES: List<RealCapture> = listOf(
    RealCapture(protocol = "Samsung32", file = "Changhong_169_xm_1_184.ir", button = "nicam", frequencyHz = 37500, address = 24, command = 26,
        raw = intArrayOf(4581, 4519, 634, 571, 555, 634, 608, 578, 608, 1684, 629, 1662, 631, 588, 608, 567, 608, 586, 607, 596, 608, 565, 608, 585, 608, 1703, 629, 1663, 632, 574, 608, 565, 608, 595, 581, 590, 608, 1686, 633, 572, 608, 1687, 631, 1710, 608, 582, 608, 579, 608, 676, 528, 1682, 632, 560, 608, 1685, 629, 573, 608, 578, 608, 1686, 631, 1679, 632, 1678, 633)),
    RealCapture(protocol = "Samsung32", file = "Changhong_169_xm_1_184.ir", button = "exit", frequencyHz = 37500, address = 24, command = 38,
        raw = intArrayOf(4526, 4474, 579, 526, 579, 526, 579, 526, 579, 1632, 579, 1658, 579, 526, 579, 526, 579, 526, 579, 500, 579, 526, 579, 526, 579, 1658, 579, 1632, 579, 500, 579, 526, 579, 526, 579, 447, 658, 1658, 579, 1632, 579, 526, 579, 526, 579, 1658, 579, 526, 579, 447, 632, 1632, 579, 526, 579, 526, 579, 1658, 579, 1632, 579, 421, 684, 1658, 579, 1632, 579)),
    RealCapture(protocol = "NEC", file = "Hisense_75_xm_1_3768.ir", button = "aspect", frequencyHz = 38340, address = 4, command = 7,
        raw = intArrayOf(9022, 4446, 650, 468, 650, 468, 650, 1586, 650, 468, 650, 468, 650, 468, 650, 468, 650, 468, 650, 1586, 650, 1586, 650, 468, 650, 1586, 650, 1586, 676, 1534, 650, 1586, 650, 1586, 650, 1586, 650, 1560, 650, 1586, 650, 520, 598, 468, 650, 468, 650, 468, 702, 442, 624, 494, 624, 494, 650, 520, 598, 1586, 624, 1586, 650, 1586, 650, 1586, 650, 1586, 624)),
    RealCapture(protocol = "NEC", file = "Hisense_75_xm_1_3768.ir", button = "--", frequencyHz = 38340, address = 4, command = 10,
        raw = intArrayOf(8996, 4472, 650, 494, 624, 468, 650, 1586, 650, 468, 650, 468, 650, 468, 650, 468, 650, 468, 650, 1586, 650, 1586, 650, 468, 650, 1586, 650, 1586, 624, 1586, 676, 1560, 650, 1586, 676, 442, 650, 1586, 650, 468, 650, 1586, 624, 494, 624, 494, 650, 468, 650, 468, 650, 1586, 676, 442, 650, 1560, 650, 494, 650, 1560, 650, 1586, 650, 1586, 650, 1586, 624)),
    RealCapture(protocol = "SIRC", file = "Sony_RMT_TX200U.ir", button = "Center", frequencyHz = 38000, address = 1, command = 101,
        raw = intArrayOf(2549, 455, 1349, 455, 744, 458, 1348, 455, 745, 457, 746, 456, 1349, 455, 1295, 508, 1350, 454, 745, 457, 744, 458, 692, 510, 745, 25084)),
)
