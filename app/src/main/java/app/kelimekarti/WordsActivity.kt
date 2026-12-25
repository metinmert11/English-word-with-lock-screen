package app.kelimekarti

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import java.util.Locale

/** Tüm kelimeler ve durumları. Kendi eklediğin kelimeye dokununca düzenlenir. */
class WordsActivity : Activity() {

    private val store by lazy { WordStore.get(this) }
    private val adapter = WordAdapter()
    private var words: List<Word> = emptyList()
    private lateinit var search: EditText
    private lateinit var levelChips: Map<Level?, CheckBox>
    private lateinit var stageChips: Map<Stage, CheckBox>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_words)
        findViewById<View>(R.id.button_back).setOnClickListener { finish() }
        findViewById<View>(R.id.button_add).setOnClickListener {
            startActivity(Intent(this, EditWordActivity::class.java))
        }
        findViewById<View>(R.id.lock_levels).setOnClickListener { chooseLockLevels() }
        showLockLevels()
        search = findViewById(R.id.search)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = applyFilter()
        })
        levelChips = mapOf(
            Level.A2 to R.id.filter_a2, Level.B1 to R.id.filter_b1, Level.B2 to R.id.filter_b2,
            Level.C1 to R.id.filter_c1, null to R.id.filter_own,
        ).mapValues { findViewById(it.value) }
        stageChips = mapOf(
            Stage.WAITING to R.id.filter_waiting, Stage.LEARNING to R.id.filter_learning,
            Stage.LEARNED to R.id.filter_learned,
        ).mapValues { findViewById(it.value) }
        (levelChips.values + stageChips.values).forEach { chip ->
            chip.setOnClickListener {
                applyFilter()
                findViewById<ListView>(R.id.list).setSelection(0)
            }
        }
        findViewById<ListView>(R.id.list).apply {
            emptyView = this@WordsActivity.findViewById(R.id.no_result)
            adapter = this@WordsActivity.adapter
            setOnItemClickListener { _, _, position, _ ->
                startActivity(
                    Intent(this@WordsActivity, EditWordActivity::class.java)
                        .putExtra(EditWordActivity.EXTRA_ENGLISH, this@WordsActivity.adapter.words[position].english)
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        words = store.all()
        applyFilter()
    }

    private fun showLockLevels() {
        findViewById<TextView>(R.id.lock_levels).text =
            getString(R.string.lock_levels, store.lockLevels.joinToString(", ") { it.name })
    }

    private fun chooseLockLevels() {
        val chosen = store.lockLevels.toMutableSet()
        val levels = Level.entries
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.lock_levels_title)
            .setMultiChoiceItems(
                levels.map { it.name }.toTypedArray(),
                BooleanArray(levels.size) { levels[it] in chosen },
            ) { dialog, index, checked ->
                if (checked) chosen += levels[index] else chosen -= levels[index]
                (dialog as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = chosen.isNotEmpty()
            }
            .setPositiveButton(R.string.save) { _, _ ->
                store.lockLevels = chosen
                showLockLevels()
            }
            .setNegativeButton(R.string.cancel, null)
        dialog.show()
    }

    /** Aynı gruptan seçilenler birlikte, iki grup ve arama ise üst üste uygulanır. */
    private fun applyFilter() {
        val query = search.text.trim().toString()
        val levels = levelChips.filterValues { it.isChecked }.keys
        val stages = stageChips.filterValues { it.isChecked }.keys
        val shown = words.filter { word ->
            (levels.isEmpty() || word.level in levels) &&
                (stages.isEmpty() || store.stage(word) in stages) &&
                (query.isEmpty() || matches(word, query))
        }
        adapter.words = shown
        adapter.notifyDataSetChanged()

        val counts = shown.groupingBy(store::stage).eachCount()
        findViewById<TextView>(R.id.summary).text = getString(
            R.string.words_summary,
            shown.size, counts[Stage.LEARNING] ?: 0, counts[Stage.LEARNED] ?: 0,
        )
    }

    private fun matches(word: Word, query: String) = word.english.contains(query, ignoreCase = true) ||
        word.turkish.lowercase(TURKISH).contains(query.lowercase(TURKISH))

    private companion object {
        val TURKISH: Locale = Locale.forLanguageTag("tr")
    }

    private inner class WordAdapter : BaseAdapter() {
        var words: List<Word> = emptyList()

        override fun getCount() = words.size
        override fun getItem(position: Int) = words[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun areAllItemsEnabled() = false
        override fun isEnabled(position: Int) = words[position].isCustom

        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
            val row = recycled ?: layoutInflater.inflate(R.layout.row_word, parent, false)
            val word = words[position]
            row.findViewById<TextView>(R.id.english).text = word.english
            row.findViewById<TextView>(R.id.turkish).text = word.turkish
            row.findViewById<TextView>(R.id.stage).setText(
                when (store.stage(word)) {
                    Stage.WAITING -> R.string.stage_waiting
                    Stage.LEARNING -> R.string.stage_learning
                    Stage.LEARNED -> R.string.stage_learned
                }
            )
            row.findViewById<TextView>(R.id.level).showLevel(word)
            row.findViewById<View>(R.id.own).visibility = if (word.isCustom) View.VISIBLE else View.GONE
            return row
        }
    }
}
