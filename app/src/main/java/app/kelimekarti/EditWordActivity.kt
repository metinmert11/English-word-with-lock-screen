package app.kelimekarti

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast

/** Kelime ekleme/düzenleme penceresi. Başka uygulamalardaki metin seçme menüsünden de açılır. */
class EditWordActivity : Activity() {

    private val store by lazy { WordStore.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_word)

        val english = findViewById<EditText>(R.id.input_english)
        val turkish = findViewById<EditText>(R.id.input_turkish)
        val example = findViewById<EditText>(R.id.input_example)
        val delete = findViewById<View>(R.id.button_delete)

        val editing = intent.getStringExtra(EXTRA_ENGLISH)?.let(store::find)?.takeIf { it.isCustom }
        if (editing != null) {
            findViewById<TextView>(R.id.title).setText(R.string.edit_word)
            english.isEnabled = false
            delete.visibility = View.VISIBLE
            delete.setOnClickListener {
                store.deleteCustom(editing)
                finish()
            }
        }
        if (savedInstanceState == null) {
            if (editing != null) {
                english.setText(editing.english)
                turkish.setText(editing.turkish)
                example.setText(editing.example)
            } else {
                val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
                english.setText(selected?.toString()?.trim()?.replace(Regex("\\s+"), " ").orEmpty())
            }
            (if (english.text.isEmpty()) english else turkish).requestFocus()
        }

        findViewById<View>(R.id.button_cancel).setOnClickListener { finish() }
        findViewById<View>(R.id.button_save).setOnClickListener {
            when {
                english.text.isBlank() -> english.showError(R.string.error_english)
                turkish.text.isBlank() -> turkish.showError(R.string.error_turkish)
                editing == null && store.find(english.text.toString()) != null ->
                    english.showError(R.string.error_exists)
                else -> {
                    store.saveCustom(english.text.toString(), turkish.text.toString(), example.text.toString())
                    Toast.makeText(this, R.string.word_saved, Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
    }

    private fun EditText.showError(message: Int) {
        error = getString(message)
        requestFocus()
    }

    companion object {
        const val EXTRA_ENGLISH = "english"
    }
}
