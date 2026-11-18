package id.byremote.tv.controller

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ForgetTvTest {
    private class Creds(val deletes: Boolean = true) : CredentialStore {
        val held = mutableSetOf(1L, 2L)
        val order = ArrayList<String>()
        override fun deleteAll(tvId: Long) { order += "creds"; if (deletes) held -= tvId }
        override fun hasAny(tvId: Long) = tvId in held
    }

    private class Tvs(private val order: ArrayList<String>) : TvStore {
        val deleted = mutableListOf<Long>()
        override suspend fun delete(tvId: Long) { order += "tv"; deleted += tvId }
    }

    // FR-SET-004
    @Test fun forgettingRemovesKeyAndPinThenTheTvRecord() = kotlinx.coroutines.runBlocking {
        val c = Creds(); val t = Tvs(c.order); val log = DiagLog { 0 }
        ForgetTv(c, t, log).forget(1)
        assertFalse(c.hasAny(1))
        assertTrue(c.hasAny(2))
        assertEquals(listOf(1L), t.deleted)
        assertEquals(listOf("creds", "tv"), c.order)
        assertTrue(log.export().contains("tv_forgotten"))
    }

    @Test fun ifCredentialsSurviveTheTvRecordIsKeptAndAnErrorIsRaised() = kotlinx.coroutines.runBlocking<Unit> {
        val c = Creds(deletes = false); val t = Tvs(c.order)
        assertFailsWith<IllegalStateException> { ForgetTv(c, t, DiagLog { 0 }).forget(1) }
        assertTrue(t.deleted.isEmpty())
    }
}
