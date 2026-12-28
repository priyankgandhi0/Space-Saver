package com.app.spacesaver.ads

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterstitialSlotTest {
    private class FakeAd(private val outcome: Outcome = Outcome.Shown) : ShowableAd<Unit> {
        enum class Outcome { Shown, FailsToShow }

        var shows = 0
        override fun show(host: Unit, onShown: () -> Unit, onFinished: () -> Unit) {
            shows++
            if (outcome == Outcome.Shown) onShown()
            onFinished()
        }
    }

    private var now = 0L
    private var allowed = true
    private var recorded = 0

    // Unconfined runs the launched blocks at once, so the fakes need no test dispatcher.
    private val slot = InterstitialSlot<Unit>(
        elapsedMs = { now },
        scope = CoroutineScope(Dispatchers.Unconfined),
        mayShow = { allowed },
        recordShown = { recorded++ },
    )

    private fun done(): () -> Unit {
        continues = 0
        return { continues++ }
    }

    private var continues = 0

    @Test
    fun noAdContinuesAtOnce() {
        slot.showThen(Unit, done())
        assertEquals(1, continues)
        assertEquals(0, recorded)
    }

    @Test
    fun allowedAdShowsIsCountedOnceAndContinuesOnce() {
        val ad = FakeAd().also { slot.offer(it) }
        slot.showThen(Unit, done())
        assertEquals(1, ad.shows)
        assertEquals(1, recorded)
        assertEquals(1, continues)
        assertFalse(slot.hasAd)
    }

    @Test
    fun secondTapOnDoneNeverShowsOrCountsTheSameAdAgain() {
        val ad = FakeAd().also { slot.offer(it) }
        slot.showThen(Unit, done())
        slot.showThen(Unit, done())
        assertEquals(1, ad.shows)
        assertEquals(1, recorded)
    }

    @Test
    fun rulesSayNotNowKeepsTheAdAndStillContinues() {
        allowed = false
        val ad = FakeAd().also { slot.offer(it) }
        slot.showThen(Unit, done())
        assertEquals(0, ad.shows)
        assertEquals(0, recorded)
        assertEquals(1, continues)
        assertTrue(slot.hasAd)
        // A later Done, when the rules allow it, shows the kept ad.
        allowed = true
        slot.showThen(Unit, done())
        assertEquals(1, ad.shows)
        assertEquals(1, recorded)
    }

    @Test
    fun anExpiredAdIsDroppedAndNeverShownOrCounted() {
        val ad = FakeAd().also { slot.offer(it) }
        now += AdsPolicy.INTERSTITIAL_MAX_AGE_MS
        slot.showThen(Unit, done())
        assertEquals(0, ad.shows)
        assertEquals(0, recorded)
        assertEquals(1, continues)
        assertFalse(slot.hasAd)
    }

    @Test
    fun dropIfExpiredKeepsAFreshAdAndDropsAnOldOne() {
        slot.offer(FakeAd())
        now += AdsPolicy.INTERSTITIAL_MAX_AGE_MS - 1
        slot.dropIfExpired()
        assertTrue(slot.hasAd)
        now += 1
        slot.dropIfExpired()
        assertFalse(slot.hasAd)
    }

    @Test
    fun aShowThatFailsUsesUpNothingButStillContinues() {
        val ad = FakeAd(FakeAd.Outcome.FailsToShow).also { slot.offer(it) }
        slot.showThen(Unit, done())
        assertEquals(1, ad.shows)
        assertEquals(0, recorded)
        assertEquals(1, continues)
    }

    @Test
    fun continueRunsOnlyOnceEvenIfTheAdReportsFinishedTwice() {
        val twice = object : ShowableAd<Unit> {
            override fun show(host: Unit, onShown: () -> Unit, onFinished: () -> Unit) {
                onFinished(); onFinished()
            }
        }
        slot.offer(twice)
        slot.showThen(Unit, done())
        assertEquals(1, continues)
    }

    @Test
    fun aNewerAdLoadedWhileWaitingIsNotReplacedByTheKeptOne() {
        val kept = FakeAd()
        val newer = FakeAd()
        lateinit var s: InterstitialSlot<Unit>
        // While the rules are checked the kept ad is out of the slot, so a new load can land.
        s = InterstitialSlot(
            elapsedMs = { now },
            scope = CoroutineScope(Dispatchers.Unconfined),
            mayShow = { s.offer(newer); false },
            recordShown = { },
        )
        s.offer(kept)
        s.showThen(Unit) { }
        // The newer ad stays; the kept one is not put back over it.
        s.showThen(Unit) { }
        assertEquals(0, kept.shows)
        assertEquals(0, newer.shows)
        assertTrue(s.hasAd)
    }
}
