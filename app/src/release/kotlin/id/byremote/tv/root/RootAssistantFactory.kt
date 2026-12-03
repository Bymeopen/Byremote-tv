package id.byremote.tv.root

import id.byremote.tv.controller.DiagLog

/** Build rilis: tidak ada kode root. */
object RootAssistantFactory {
    @Suppress("UNUSED_PARAMETER")
    fun create(log: DiagLog): RootAssistant = object : RootAssistant {
        override val supported = false
        private val none = RootResult(false, emptyList())
        override suspend fun check() = none
        override suspend fun diagnose() = none
        override suspend fun enableHidDevice() = none
        override suspend fun restoreHidDevice() = none
    }
}
