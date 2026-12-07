package study.recall

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class CoreTest {
    @Test fun firstAndSecondIntervals() {
        val first=advance(Schedule(),Grade.GOOD,1234)
        assertEquals(1,first.days); assertEquals(1234+DAY,first.due)
        val second=advance(first,Grade.GOOD,first.due)
        assertEquals(3,second.days); assertEquals(2,second.streak)
        assertEquals((7.5*DAY).toLong(),advance(second,Grade.GOOD,second.due).intervalMillis)
    }
    @Test fun firstReviewShowsFourDifferentDueTimes() {
        val delays = Grade.values().map { advance(Schedule(), it, 50L).due - 50L }
        assertEquals(listOf(600000L, DAY/2, DAY, 4*DAY), delays)
    }
    @Test fun orderAndEaseFloor() {
        for (days in listOf(0,1,6,15,365)) for (n in 0..8) for(e in listOf(1.3,2.5,3.1)) {
            val s=Schedule(days,e,n)
            val graded=listOf(Grade.HARD,Grade.GOOD,Grade.EASY).map { advance(s,it,0) }
            assertTrue(graded.zipWithNext().all { (a,b)->a.due<b.due })
            assertTrue(graded.all { it.ease>=1.3 })
        }
    }
    @Test fun forgotThenRelearn() {
        val failed=advance(Schedule(15,1.3,3),Grade.AGAIN,75)
        assertEquals(600075L,failed.due); assertEquals(0,failed.streak)
        assertEquals(1.3,failed.ease,0.000001)
        assertEquals(DAY/2,advance(failed,Grade.HARD,failed.due).intervalMillis)
    }
    @Test fun selectionFavoursRecentMistakesWithoutRepeats() {
        val now=100*DAY
        val weights=priorities(listOf(Signal(1,now,true),Signal(2,now-60*DAY,true),Signal(3,now,false)),now)
        assertTrue(weights.getValue(1)>weights.getValue(2))
        val rng=Random(123); val ids=listOf(1L,2L,3L)
        val draws=(1..2000).map { sample(ids,1,rng){weights.getValue(it)}.single() }
        assertTrue(draws.count { it==1L }>draws.count { it==3L }*3)
        assertEquals(3,sample(ids,15,rng){1.0}.distinct().size)
    }
    @Test fun matureIntervalsAndEaseAdapt() {
        val old=Schedule(10,2.5,4,0,10*DAY)
        assertEquals(12*DAY,advance(old,Grade.HARD,0).due)
        assertEquals(25*DAY,advance(old,Grade.GOOD,0).due)
        assertEquals((32.5*DAY).toLong(),advance(old,Grade.EASY,0).due)
        assertTrue(advance(old,Grade.HARD,0).ease<old.ease)
        assertTrue(advance(old,Grade.EASY,0).ease>old.ease)
        assertEquals("12 ч",intervalLabel(DAY/2,false))
        assertEquals("4 d",intervalLabel(4*DAY,true))
    }
    @Test fun batchUnicodeAndValidation() {
        val rows=parseBatch("x² | π√2 | Геометрия | шаг 1\\nшаг 2\r\n\r\nHELLO | мир\nhello | ещё\nнет разделителя\n | answer\na|b|c|d|e",listOf(" x² "))
        assertTrue(rows.first().duplicate); assertEquals("π√2",rows.first().back)
        assertEquals("шаг 1\nшаг 2",rows.first().example)
        assertEquals(3,rows[1].line); assertFalse(rows[1].duplicate); assertTrue(rows[2].duplicate)
        assertEquals(listOf(5,6,7),rows.filter { it.error!=null }.map { it.line })
    }
}
