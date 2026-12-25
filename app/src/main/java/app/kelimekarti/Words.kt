package app.kelimekarti

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.ZoneId

/** [lockWeight]: kilit ekranına yeni kelime seçilirken seviyenin payı. */
enum class Level(val lockWeight: Int) { A2(20), B1(35), B2(35), C1(10) }

data class Word(
    val english: String,
    val turkish: String,
    val example: String,
    /** Kullanıcının eklediği kelimelerde boştur. */
    val level: Level? = null,
) {
    val isCustom get() = level == null
}

enum class Stage { WAITING, LEARNING, LEARNED }

/** Kelimeler ve öğrenme takibi. Her şey telefonda durur; yalnızca ana iş parçacığından kullanılır. */
class WordStore private constructor(private val context: Context) : ProgressBook {

    private val progress = prefs("progress")
    private val custom = prefs("custom")
    private val settings = prefs("settings")
    private val lockDeck = LockDeck(this)

    private val builtIn: List<Word> = context.assets.open("words.txt").bufferedReader().useLines { lines ->
        lines.filter { it.isNotBlank() }.map { line ->
            val (level, english, turkish, example) = line.split('|')
            Word(english, turkish, example, Level.valueOf(level))
        }.toList()
    }

    /** Kullanıcının kelimeleri önce, sonra hazır liste. */
    fun all(): List<Word> {
        val own = custom.all.map { (english, value) ->
            val parts = (value as String).split('\n')
            Word(english, parts[0], parts.getOrElse(1) { "" })
        }.sortedBy { it.english.lowercase() }
        return own + builtIn
    }

    fun find(english: String): Word? = all().find { it.english.equals(english.trim(), ignoreCase = true) }

    fun stage(word: Word): Stage {
        val p = load(word) ?: return Stage.WAITING
        return when {
            p.box >= LEARNED_BOX -> Stage.LEARNED
            met(word, p) -> Stage.LEARNING
            else -> Stage.WAITING
        }
    }

    /** Kilit ekranında çıkacak seviyeler; hiç boş olmaz. Kullanıcının eklediği kelimeler her zaman çıkar. */
    var lockLevels: Set<Level>
        get() {
            val names = settings.getStringSet(LOCK_LEVELS, null).orEmpty()
            return Level.entries.filter { it.name in names }.ifEmpty { Level.entries }.toSet()
        }
        set(value) = settings.edit().putStringSet(LOCK_LEVELS, value.map { it.name }.toSet()).apply()

    fun nextForLock(): Word {
        val levels = lockLevels
        return lockDeck.next(all().filter { it.isCustom || it.level in levels }, System.currentTimeMillis())
    }

    /** Kilit ekranında görülmüş, zamanı gelmiş kelimelerden rastgele bir tur; yeni eklediklerin önce. */
    fun dueForPractice(): List<Word> {
        val now = System.currentTimeMillis()
        return started().filter { (word, p) -> met(word, p) && p.dueAt <= now }
            .shuffled()
            .sortedByDescending { (word, p) -> word.isCustom && p.practicedAt == 0L }
            .take(ROUND_CARDS).map { it.first }
    }

    fun extraPractice(): List<Word> =
        started().ifEmpty { all().map { it to Progress() } }.shuffled().take(ROUND_CARDS).map { it.first }

    fun answer(word: Word, known: Boolean) {
        val now = System.currentTimeMillis()
        val p = load(word) ?: Progress()
        val updated = when {
            // Bilinmeyen kelime kilit ekranına yeniden girer.
            !known -> p.copy(box = 0, seen = 0, dueAt = now)
            // Zamanı gelmeden yapılan ek çalışma kelimeyi ileri atlatmaz.
            p.dueAt > now -> p
            else -> {
                val box = minOf(p.box + 1, INTERVAL_DAYS.lastIndex)
                p.copy(box = box, dueAt = startOfDay(INTERVAL_DAYS[box]))
            }
        }
        save(word, updated.copy(practicedAt = now))
    }

    /** Kendi kelimeni ekler veya günceller; eklenen kelime hemen sıraya girer. */
    fun saveCustom(english: String, turkish: String, example: String) {
        val key = english.trim()
        custom.edit().putString(key, "${oneLine(turkish)}\n${oneLine(example)}").apply()
        val word = Word(key, turkish, example)
        if (load(word) == null) save(word, Progress())
    }

    fun deleteCustom(word: Word) {
        custom.edit().remove(word.english).apply()
        progress.edit().remove(word.english).apply()
    }

    override fun load(word: Word): Progress? = progress.getString(word.english, null)?.let(Progress::decode)

    override fun save(word: Word, value: Progress) =
        progress.edit().putString(word.english, value.encode()).apply()

    private fun started(): List<Pair<Word, Progress>> =
        all().mapNotNull { word -> load(word)?.let { word to it } }

    /** Kullanıcı kelimeyle karşılaştı mı? Havuza girip henüz gösterilmemiş kelimeler sayılmaz. */
    private fun met(word: Word, p: Progress) = word.isCustom || p.seen > 0 || p.practicedAt > 0

    private fun prefs(name: String): SharedPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    private fun oneLine(text: String) = text.trim().replace('\n', ' ')

    private fun startOfDay(daysFromNow: Long) =
        LocalDate.now().plusDays(daysFromNow).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    companion object {
        private const val LOCK_LEVELS = "lock_levels"
        private const val LEARNED_BOX = 3
        private const val ROUND_CARDS = 20
        private val INTERVAL_DAYS = longArrayOf(0, 1, 3, 7, 14, 30)

        private var instance: WordStore? = null

        fun get(context: Context): WordStore =
            instance ?: WordStore(context.applicationContext).also { instance = it }
    }
}
