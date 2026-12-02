package id.byremote.tv.driver.vendor

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext

/**
 * Menjalankan IO soket yang memblokir di Dispatchers.IO dan MENUTUP soket ([onCancel]) bila coroutine dibatalkan atau melewati batas waktu.
 * Tanpa ini, `read` soket tidak bisa diinterupsi: pembatalan hanya "terlihat" setelah read selesai dan soket tetap terbuka (zombie di TV).
 */
internal suspend fun <T> blockingCancellable(onCancel: () -> Unit, block: () -> T): T = withContext(Dispatchers.IO) {
    val job = coroutineContext[Job]
    val handle = job?.invokeOnCompletion { cause -> if (cause is CancellationException) onCancel() }
    try { block() } finally { handle?.dispose() }
}
