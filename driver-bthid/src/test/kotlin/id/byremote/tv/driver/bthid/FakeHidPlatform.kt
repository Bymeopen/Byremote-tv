package id.byremote.tv.driver.bthid

/** Platform palsu: mencatat panggilan; hasilnya hanya lewat callback yang dipicu tes. */
class FakeHidPlatform : HidPlatform {
    val calls = ArrayList<String>()
    val reports = ArrayList<Triple<String, Int, List<Int>>>()
    override var peerAddressStable = true
    var connectResult = true
    var sendResult = true
    var bindGeneration = 0L
    var registerGeneration = 0L
    var lastDescriptor: ByteArray? = null
    override var registerAttempt: Int = 0
    val attempts = ArrayList<Int>()
    var onSendReport: (reportId: Int, data: ByteArray) -> Unit = { _, _ -> }

    override fun bindProfile(generation: Long) { calls += "bind"; bindGeneration = generation }
    override fun register(generation: Long, descriptor: ByteArray) { calls += "register"; attempts += registerAttempt; registerGeneration = generation; lastDescriptor = descriptor }
    override fun unregister() { calls += "unregister" }
    override fun connect(address: String): Boolean { calls += "connect:$address"; return connectResult }
    override fun disconnect(address: String): Boolean { calls += "disconnect:$address"; return true }
    override fun sendReport(address: String, reportId: Int, data: ByteArray): Boolean {
        reports += Triple(address, reportId, data.map { it.toInt() and 0xFF })
        onSendReport(reportId, data)
        return sendResult
    }
    override fun release() { calls += "release" }
    fun count(prefix: String) = calls.count { it.startsWith(prefix) }
}
