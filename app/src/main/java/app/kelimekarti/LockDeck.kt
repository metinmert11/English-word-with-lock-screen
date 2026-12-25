package app.kelimekarti

import kotlin.random.Random

/** Bir kelimenin durumu. Kaydı olmayan kelime henüz sıraya girmemiştir. */
data class Progress(
    /** Egzersizde üst üste kaç kez bilindi; 0 = henüz bilinmiyor. */
    val box: Int = 0,
    /** Kilit ekranında kaç kez gösterildi. */
    val seen: Int = 0,
    val shownAt: Long = 0,
    val practicedAt: Long = 0,
    val dueAt: Long = 0,
) {
    fun encode() = "$box,$seen,$shownAt,$practicedAt,$dueAt"

    companion object {
        fun decode(text: String): Progress {
            val p = text.split(',')
            return Progress(p[0].toInt(), p[1].toInt(), p[2].toLong(), p[3].toLong(), p[4].toLong())
        }
    }
}

interface ProgressBook {
    fun load(word: Word): Progress?
    fun save(word: Word, value: Progress)
}

/**
 * Kilit ekranında hangi kelimenin çıkacağını seçer.
 *
 * Tüm listeden rastgele seçilen [POOL_SIZE] kelimelik bir havuz döner. Bir kelime [MAX_VIEWS] kez
 * gösterilince ya da egzersizde bilinince havuzdan çıkar, yerine hiç gösterilmemiş rastgele bir
 * kelime girer. Yeni kelimenin seviyesi [Level.lockWeight] oranında çekilir; biten seviyenin payı
 * kalanlara dağılır. Havuz küçük olduğu için bir kelimenin gösterimleri aylara değil günlere yayılır.
 */
class LockDeck(private val book: ProgressBook, private val random: Random = Random.Default) {

    fun next(words: List<Word>, now: Long): Word {
        val pool = pool(words)
        if (pool.isEmpty()) return repeatRound(words, now)

        // Son gösterilenler hemen tekrar çıkmasın.
        val rest = minOf(REST_COUNT, pool.size / 2)
        val resting = pool.filter { (_, p) -> p.shownAt > 0 }
            .sortedByDescending { (_, p) -> p.shownAt }
            .take(rest).map { it.first }.toSet()
        val (word, p) = pool.filter { it.first !in resting }.random(random)
        return show(word, p, now)
    }

    private fun pool(words: List<Word>): List<Pair<Word, Progress>> {
        val pool = mutableListOf<Pair<Word, Progress>>()
        val waiting = HashMap<Level?, MutableList<Word>>()
        for (word in words) {
            val p = book.load(word)
            when {
                p == null -> waiting.getOrPut(word.level) { mutableListOf() } += word
                p.box == 0 && p.seen < MAX_VIEWS -> pool += word to p
            }
        }
        while (pool.size < POOL_SIZE && waiting.isNotEmpty()) {
            val level = drawLevel(waiting.keys)
            val group = waiting.getValue(level)
            val word = group.removeAt(random.nextInt(group.size))
            if (group.isEmpty()) waiting.remove(level)
            val p = Progress()
            book.save(word, p)
            pool += word to p
        }
        return pool
    }

    private fun drawLevel(levels: Set<Level?>): Level? {
        // Sıra sabit olsun ki aynı rastgele tohum aynı sonucu versin.
        val sorted = levels.sortedBy { it?.ordinal ?: -1 }
        var ticket = random.nextInt(sorted.sumOf(::weight))
        return sorted.first { level ->
            ticket -= weight(level)
            ticket < 0
        }
    }

    private fun weight(level: Level?) = level?.lockWeight ?: Level.B1.lockWeight

    /** Liste tümüyle bittiyse: önce bilinmeyenlerden, en uzun süredir görünmeyenlerle devam eder. */
    private fun repeatRound(words: List<Word>, now: Long): Word {
        val all = words.map { it to (book.load(it) ?: Progress()) }
        val unknown = all.filter { (_, p) -> p.box == 0 }.ifEmpty { all }
        val (word, p) = unknown.sortedBy { (_, p) -> p.shownAt }.take(POOL_SIZE).random(random)
        return show(word, p, now)
    }

    private fun show(word: Word, p: Progress, now: Long): Word {
        book.save(word, p.copy(seen = p.seen + 1, shownAt = now))
        return word
    }

    companion object {
        const val MAX_VIEWS = 3
        const val POOL_SIZE = 40
        const val REST_COUNT = 15
    }
}
