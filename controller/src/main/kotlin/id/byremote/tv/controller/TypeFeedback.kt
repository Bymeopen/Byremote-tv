package id.byremote.tv.controller

/** Alasan gagal yang dikirim driver HID; satu sumber supaya UI bisa membedakan "terputus" dari "report ditolak". */
object FailReasons {
    const val NOT_CONNECTED = "tidak terhubung"
    const val REPORT_REJECTED = "kirim report gagal"
}

/** Jenis hasil perintah ketik untuk umpan balik ke pengguna. */
enum class TypeOutcome { OK, NO_CONTROLLER, NOT_CONNECTED, REPORT_REJECTED, TIMEOUT, UNSUPPORTED, OTHER_FAILURE }

object TypeFeedback {
    /** [result] null = tidak ada controller/saluran yang menjawab. */
    fun classify(result: CommandResult?): TypeOutcome = when (result) {
        null -> TypeOutcome.NO_CONTROLLER
        CommandResult.Ok -> TypeOutcome.OK
        CommandResult.Timeout -> TypeOutcome.TIMEOUT
        CommandResult.Unsupported -> TypeOutcome.UNSUPPORTED
        is CommandResult.Failed -> when (result.reason) {
            FailReasons.NOT_CONNECTED -> TypeOutcome.NOT_CONNECTED
            FailReasons.REPORT_REJECTED -> TypeOutcome.REPORT_REJECTED
            else -> TypeOutcome.OTHER_FAILURE
        }
    }
}
