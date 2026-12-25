package app.kelimekarti

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Kilit ekranındaki kart. Duvar kâğıdı ne olursa olsun okunsun diye hep koyu renktir. */
class LockCardView(context: Context, word: Word) : LinearLayout(context) {

    /** Türkçesi açıkken karta yeniden dokununca çağrılır. */
    var onDismiss: (() -> Unit)? = null

    private val answer: View
    private val hint: View

    init {
        orientation = VERTICAL
        setBackgroundResource(R.drawable.bg_lock_card)
        val padding = resources.getDimensionPixelSize(R.dimen.lock_card_padding)
        setPadding(padding, padding, padding, padding)
        inflate(context, R.layout.lock_card, this)

        answer = findViewById(R.id.answer)
        hint = findViewById(R.id.hint)
        findViewById<TextView>(R.id.english).text = word.english
        findViewById<TextView>(R.id.level).showLevel(word)
        findViewById<TextView>(R.id.turkish).text = word.turkish
        findViewById<TextView>(R.id.example).apply {
            text = word.example
            visibility = if (word.example.isEmpty()) View.GONE else View.VISIBLE
        }
        setRevealed(false)
        setOnClickListener { if (answer.visibility == View.VISIBLE) onDismiss?.invoke() else setRevealed(true) }

        alpha = 0f
        animate().alpha(1f).setDuration(180)
    }

    private fun setRevealed(revealed: Boolean) {
        answer.visibility = if (revealed) View.VISIBLE else View.GONE
        hint.visibility = if (revealed) View.GONE else View.VISIBLE
    }
}
