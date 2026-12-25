package app.kelimekarti

import android.view.View
import android.widget.TextView

/** Seviye etiketini yazar; kullanıcının eklediği kelimede etiket görünmez. */
fun TextView.showLevel(word: Word) {
    text = word.level?.name.orEmpty()
    contentDescription = word.level?.let { context.getString(R.string.level_description, it.name) }
    visibility = if (word.level == null) View.GONE else View.VISIBLE
}
