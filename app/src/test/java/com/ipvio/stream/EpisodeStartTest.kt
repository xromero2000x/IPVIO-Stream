package com.ipvio.stream

import org.junit.Assert.assertEquals
import org.junit.Test

/** T-735: an episode picked from a list goes on at its stored place. */
class EpisodeStartTest {
    private fun at(pos: Int, dur: Int = 2_700) = ResumeLogic.startAt(ResumeLogic.EpPos(pos, dur))

    @Test fun aHalfWatchedEpisodeGoesOn() {
        assertEquals(1_800_000L, at(1_800))
        assertEquals(30_000L, at(30))
    }

    @Test fun aNewOrBarelyStartedEpisodeStartsAtTheBeginning() {
        assertEquals(0L, ResumeLogic.startAt(null))
        assertEquals(0L, at(0))
        assertEquals(0L, at(29))
    }

    @Test fun aFinishedEpisodeStartsAtTheBeginning() {
        assertEquals(0L, at(2_700))
        assertEquals(0L, at(2_620))
        // marked as watched by hand or by Trakt
        assertEquals(0L, at(60, 60))
    }

    @Test fun itIsThePlaceOfThisEpisodeAlsoAfterTheStore() {
        val stored = ResumeLogic.decode(ResumeLogic.encode(mapOf(ResumeLogic.key(1, 3) to ResumeLogic.EpPos(1_800, 2_700), ResumeLogic.key(2, 3) to ResumeLogic.EpPos(600, 2_700))))
        assertEquals(1_800_000L, ResumeLogic.startAt(stored[ResumeLogic.key(1, 3)]))
        assertEquals(600_000L, ResumeLogic.startAt(stored[ResumeLogic.key(2, 3)]))
        assertEquals(0L, ResumeLogic.startAt(stored[ResumeLogic.key(1, 4)]))
    }
}
