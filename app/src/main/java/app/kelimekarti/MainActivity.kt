package app.kelimekarti

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView

/** Kaydırmalı egzersiz: sağa = biliyorum, sola = tekrar, dokun = Türkçesi. */
class MainActivity : Activity() {

    private val store by lazy { WordStore.get(this) }
    private val queue = ArrayDeque<Word>()

    private lateinit var card: SwipeCard
    private lateinit var english: TextView
    private lateinit var turkish: TextView
    private lateinit var example: TextView
    private lateinit var hint: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        card = findViewById(R.id.card)
        english = findViewById(R.id.english)
        turkish = findViewById(R.id.turkish)
        example = findViewById(R.id.example)
        hint = findViewById(R.id.hint)
        val knowLabel = findViewById<View>(R.id.label_know)
        val againLabel = findViewById<View>(R.id.label_again)

        card.setOnClickListener { setRevealed(turkish.visibility != View.VISIBLE) }
        card.onDrag = { amount ->
            knowLabel.alpha = amount.coerceAtLeast(0f)
            againLabel.alpha = (-amount).coerceAtLeast(0f)
        }
        card.onSwiped = ::answer

        findViewById<View>(R.id.button_know).setOnClickListener { card.swipe(right = true) }
        findViewById<View>(R.id.button_again).setOnClickListener { card.swipe(right = false) }
        findViewById<View>(R.id.button_extra).setOnClickListener {
            queue.addAll(store.dueForPractice().ifEmpty { store.extraPractice() })
            showCurrent()
        }
        findViewById<View>(R.id.button_words).setOnClickListener {
            startActivity(Intent(this, WordsActivity::class.java))
        }
        findViewById<View>(R.id.button_add).setOnClickListener {
            startActivity(Intent(this, EditWordActivity::class.java))
        }
        findViewById<View>(R.id.lock_banner).setOnClickListener { explainPermission() }
    }

    override fun onResume() {
        super.onResume()
        findViewById<View>(R.id.lock_banner).visibility = if (isServiceEnabled()) View.GONE else View.VISIBLE
        refreshQueue()
    }

    /** Süren tur korunur; başka ekranda silinen ya da düzenlenen kelimeler yenilenir. */
    private fun refreshQueue() {
        val current = queue.firstOrNull()
        val kept = queue.mapNotNull { store.find(it.english) }.ifEmpty { store.dueForPractice() }
        queue.clear()
        queue.addAll(kept)
        if (current == null || queue.firstOrNull() != current) showCurrent() else updateCount()
    }

    private fun answer(known: Boolean) {
        val word = queue.removeFirstOrNull() ?: return
        store.answer(word, known)
        if (!known) queue.addLast(word)
        showCurrent()
    }

    private fun showCurrent() {
        val word = queue.firstOrNull()
        findViewById<View>(R.id.practice).visibility = if (word != null) View.VISIBLE else View.GONE
        findViewById<View>(R.id.done).visibility = if (word == null) View.VISIBLE else View.GONE
        updateCount()
        if (word == null) return
        english.text = word.english
        findViewById<TextView>(R.id.level).showLevel(word)
        turkish.text = word.turkish
        example.text = word.example
        setRevealed(false)
    }

    private fun updateCount() {
        findViewById<View>(R.id.card_back).visibility = if (queue.size > 1) View.VISIBLE else View.INVISIBLE
        findViewById<TextView>(R.id.count).text =
            if (queue.isEmpty()) "" else getString(R.string.cards_left, queue.size)
    }

    // INVISIBLE: Türkçesi açılınca İngilizce kelime yerinden oynamasın.
    private fun setRevealed(revealed: Boolean) {
        val answer = if (revealed) View.VISIBLE else View.INVISIBLE
        turkish.visibility = answer
        example.visibility = answer
        hint.visibility = if (revealed) View.INVISIBLE else View.VISIBLE
    }

    private fun explainPermission() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_title)
            .setMessage(R.string.permission_message)
            .setPositiveButton(R.string.open_accessibility) { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNeutralButton(R.string.open_app_info) { _, _ ->
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                )
            }
            .show()
    }

    private fun isServiceEnabled(): Boolean {
        val own = ComponentName(this, LockCardService::class.java)
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == own }
    }
}
