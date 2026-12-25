package app.kelimekarti

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uygulamayla gelen kelime listesinin biçimini denetler. */
class WordListTest {

    @Test
    fun everyLineIsValidAndUnique() {
        val rows = File("src/main/assets/words.txt").readLines().map { it.split('|') }
        val broken = rows.filter { row ->
            row.size != 4 || Level.entries.none { it.name == row[0] } || row.any { it.isBlank() || it != it.trim() }
        }
        assertTrue("Bozuk satırlar: ${broken.take(5)}", broken.isEmpty())
        assertEquals("Tekrar eden kelime var", rows.size, rows.distinctBy { it[1].lowercase() }.size)
        println("seviyeler: " + rows.groupingBy { it[0] }.eachCount().toSortedMap())
    }
}
