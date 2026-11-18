package id.byremote.tv

import id.byremote.tv.controller.Command
import id.byremote.tv.controller.Dispatch
import id.byremote.tv.controller.DriverFlags
import id.byremote.tv.controller.RemoteController
import id.byremote.tv.controller.RemoteKey
import id.byremote.tv.data.TvEntity
import id.byremote.tv.driver.atv.Attempt
import id.byremote.tv.driver.atv.AtvTvDriver
import id.byremote.tv.driver.atv.CloseCause
import id.byremote.tv.driver.atv.ControlSession
import id.byremote.tv.driver.atv.LinkState
import id.byremote.tv.driver.atv.Reconnector
import id.byremote.tv.driver.bthid.HidTvDriver
import id.byremote.tv.driver.ir.FlipperIrParser
import id.byremote.tv.driver.ir.IrKeyNames
import id.byremote.tv.driver.ir.IrTvDriver
import id.byremote.tv.protocol.TvPorts
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Mengaktifkan satu TV: membangun driver, orkestrator, dan loop reconnect Remote v2 (FR-NET-006: IP terakhir dulu,
 * lalu discovery untuk memperbarui IP). Instance orkestrator baru dibuat per TV karena kode IR berbeda tiap TV.
 */
class TvSessionManager(private val c: AppContainer) {
    private val mutableController = MutableStateFlow<RemoteController?>(null)
    val controller: StateFlow<RemoteController?> get() = mutableController
    private val mutableAtv = MutableStateFlow<AtvTvDriver?>(null)
    val atvDriver: StateFlow<AtvTvDriver?> get() = mutableAtv
    @Volatile var flags: DriverFlags = DriverFlags.STABLE
    private var loop: Job? = null
    @Volatile private var currentSession: ControlSession? = null
    @Volatile var activeTvId: Long? = null
        private set

    /** Sesi Remote v2 aktif (untuk suara push-to-talk); null bila belum terhubung. */
    val session: ControlSession? get() = currentSession

    fun activate(tv: TvEntity, irAssetPath: String?) {
        deactivate()
        activeTvId = tv.id
        val atv = AtvTvDriver(c.scope)
        val hid = HidTvDriver(c.hidManager, c.hidInput, c.scope)
        val ir = irAssetPath?.let(::loadIr)
        val drivers = listOfNotNull(atv, hid, ir)
        mutableAtv.value = atv
        mutableController.value = RemoteController(drivers, c.log, { flags }, clock = System::currentTimeMillis)
        if (tv.certFingerprint != null) loop = c.scope.launch { Reconnector().run { attempt(tv, atv) } }
    }

    fun deactivate() {
        loop?.cancel(); loop = null
        currentSession?.close()
        currentSession = null
        activeTvId = null
        mutableAtv.value = null
        mutableController.value = null
    }

    suspend fun send(command: Command): Dispatch? = controller.value?.send(command)
    suspend fun press(key: RemoteKey): Dispatch? = send(key.command())

    private fun loadIr(assetPath: String): IrTvDriver? {
        val text = c.context.assets.open(assetPath).bufferedReader().use { it.readText() }
        val codes = IrKeyNames.mapSignals(FlipperIrParser.parse(text).signals)
        return IrTvDriver(c.irSender, { c.irTransmitter.hasEmitter }, codes)
    }

    private suspend fun attempt(tv: TvEntity, driver: AtvTvDriver): Attempt {
        val identity = c.credentials.identityFor(tv.id)
        val pin = checkNotNull(tv.certFingerprint)
        var host = tv.lastIp
        var state: LinkState = LinkState.Closed(CloseCause.IO_ERROR)
        var session = ControlSession(c.scope)
        if (host != null) {
            driver.attach(session); currentSession = session
            state = session.open(host, identity, pin, TvPorts.CONTROL)
        }
        if (state !is LinkState.Ready && !(state is LinkState.Closed && state.cause == CloseCause.IDENTITY_CHANGED)) {
            // IP lama gagal: cari ulang lewat mDNS dan perbarui IP.
            val found = withTimeoutOrNull(DISCOVERY_WAIT_MS) { c.discovery.discover().first { it.instanceName == tv.mdnsId } }
            if (found != null) {
                host = found.host
                c.database.tvs().updateIp(tv.id, found.host)
                session = ControlSession(c.scope)
                driver.attach(session); currentSession = session
                state = session.open(found.host, identity, pin, found.port)
            }
        }
        return when (state) {
            LinkState.Ready -> Attempt.Connected { (session.link.first { it is LinkState.Closed } as LinkState.Closed).cause }
            is LinkState.Closed -> Attempt.Failed(state.cause)
            else -> Attempt.Failed(CloseCause.IO_ERROR)
        }
    }

    private companion object {
        const val DISCOVERY_WAIT_MS = 5_000L
    }
}
