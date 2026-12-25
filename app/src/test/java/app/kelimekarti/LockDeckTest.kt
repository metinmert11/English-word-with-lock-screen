package app.kelimekarti

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Binlerce ekran açılışını taklit edip kilit ekranı gösterim kurallarını sınar. */
class LockDeckTest {

    private val words = List(6500) { Word("w$it", "", "", Level.entries[it % 4]) }

    private class Run(seed: Int, var words: List<Word>) {
        val state = HashMap<String, Progress>()
        private val deck = LockDeck(object : ProgressBook {
            override fun load(word: Word) = state[word.english]
            override fun save(word: Word, value: Progress) { state[word.english] = value }
        }, Random(seed))
        private var clock = 0L

        fun shows(count: Int): List<String> = List(count) { deck.next(words, ++clock).english }
    }

    @Test
    fun everyWordIsShownExactlyThreeTimesBeforeListEnds() {
        val total = words.size * LockDeck.MAX_VIEWS
        val positions = Run(1, words).shows(total).withIndex().groupBy({ it.value }, { it.index })
        assertEquals(words.size, positions.size)
        assertTrue(positions.values.all { it.size == LockDeck.MAX_VIEWS })

        val gaps = positions.values.flatMap { p -> p.zipWithNext { a, b -> b - a } }.sorted()
        val spans = positions.values.map { it.last() - it.first() }.sorted()
        println("iki gösterim arası: en az ${gaps.first()}, ortanca ${gaps[gaps.size / 2]}, en çok ${gaps.last()}")
        println("ilk-son gösterim arası: ortanca ${spans[spans.size / 2]}, yüzde 95 ${spans[spans.size * 95 / 100]}")
        // Liste biterken havuz küçülür; ondan önce aynı kelime en az REST_COUNT açılış dinlenir.
        val body = positions.values.filter { it.last() < total - 500 }
        assertTrue(body.all { p -> p.zipWithNext { a, b -> b - a }.all { it > LockDeck.REST_COUNT } })
    }

    @Test
    fun selectionIsNotBiasedAndDiffersBetweenPhones() {
        val means = (1..100).map { seed ->
            Run(seed, words).shows(300).distinct().map { it.drop(1).toInt() }.average()
        }
        println("ilk 300 açılıştaki kelimelerin listedeki ortalama yeri: ${means.average().toInt()} / ${words.size}")
        assertTrue(abs(means.average() - words.size / 2) < words.size * 0.03)
        assertNotEquals(Run(1, words).shows(100), Run(2, words).shows(100))
    }

    @Test
    fun levelsFollowTheirWeights() {
        val level = words.associate { it.english to it.level }
        val shown = (1..60).flatMap { seed -> Run(seed, words).shows(300).distinct() }
        val share = shown.groupingBy { level[it]!! }.eachCount().mapValues { it.value * 100.0 / shown.size }
        println("ilk 300 açılışta seviye payları: " + share.toSortedMap().map { "${it.key} %${it.value.toInt()}" })
        for (l in Level.entries) assertEquals(l.lockWeight.toDouble(), share.getValue(l), 3.0)
    }

    @Test
    fun changingLevelsMidwayTakesEffectAtOnce() {
        val run = Run(5, words)
        val first = run.shows(100)
        run.words = words.filter { it.level == Level.B1 }
        val onlyB1 = run.shows(400)
        val b1 = run.words.map { it.english }.toSet()
        assertTrue(onlyB1.all { it in b1 })
        run.words = words
        val views = (first + onlyB1 + run.shows(400)).groupingBy { it }.eachCount()
        assertTrue(views.values.all { it <= LockDeck.MAX_VIEWS })
    }

    @Test
    fun knownWordLeavesThePool() {
        val run = Run(3, words)
        val known = run.shows(1).first()
        run.state[known] = run.state.getValue(known).copy(box = 1)
        assertFalse(known in run.shows(2000))
    }

    @Test
    fun keepsWorkingAfterListEnds() {
        val few = words.take(50)
        assertEquals(1000, Run(4, few).shows(1000).size)
    }
}
