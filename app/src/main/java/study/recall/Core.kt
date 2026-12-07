package study.recall

import kotlin.math.*
import kotlin.random.Random

const val DAY = 86_400_000L
@androidx.room.Entity(tableName="decks")
data class Deck(@androidx.room.PrimaryKey val name: String) : java.io.Serializable {
    val title: String get() = when(name) { "IELTS" -> "IELTS Vocabulary"; "SAT" -> "SAT Math"; else -> name }
    companion object {
        val IELTS = Deck("IELTS")
        val SAT = Deck("SAT")
    }
}
enum class Grade(val title: String, val quality: Int) {
    AGAIN("Снова", 0), HARD("Трудно", 3), GOOD("Хорошо", 4), EASY("Легко", 5)
}
data class Schedule(val days: Int = 0, val ease: Double = 2.5, val streak: Int = 0, val due: Long = 0, @androidx.room.ColumnInfo(defaultValue="0") val intervalMillis: Long = 0)
fun advance(old: Schedule, grade: Grade, now: Long): Schedule {
    val ease = (old.ease + when(grade) {
        Grade.AGAIN -> -0.2
        Grade.HARD -> -0.15
        Grade.GOOD -> 0.0
        Grade.EASY -> 0.15
    }).coerceAtLeast(1.3)
    if(grade==Grade.AGAIN) return Schedule(0,ease,0,now+600_000,0)
    val previous = if(old.intervalMillis>0) old.intervalMillis else old.days*DAY
    val hard = if(old.streak==0) DAY/2 else (previous*1.2).toLong().coerceAtLeast(DAY/2)
    val baseGood = when(old.streak) { 0 -> DAY; 1 -> 3*DAY; else -> (previous*old.ease).toLong() }
    // Preserve increasing answer intervals even after an earlier Easy graduation.
    val good = maxOf(baseGood,hard+60_000)
    val easy = if(old.streak==0) 4*DAY else maxOf((previous*old.ease*1.3).toLong(),good+60_000)
    val interval = when(grade) { Grade.HARD -> hard; Grade.GOOD -> good; Grade.EASY -> easy; else -> error("Again handled") }
    return Schedule((interval/DAY).toInt(),ease,old.streak+1,now+interval,interval)
}

fun intervalLabel(milliseconds: Long, english: Boolean): String {
    val minutes = (milliseconds/60000).coerceAtLeast(1)
    val amount = when { minutes<60 -> minutes.toDouble(); minutes<1440 -> minutes/60.0; else -> minutes/1440.0 }
    val number = java.text.DecimalFormat("0.#",java.text.DecimalFormatSymbols(java.util.Locale.US)).format(amount)
    val unit = when { minutes<60 -> if(english) "min" else "мин"; minutes<1440 -> if(english) "h" else "ч"; else -> if(english) "d" else "дн" }
    return "$number $unit"
}

fun normalized(value: String) = value.trim().lowercase().replace(Regex("\\s+"), " ")
data class ImportRow(val line: Int, val front: String, val back: String, val topic: String,
                     val example: String, val error: String?, val duplicate: Boolean)
fun parseBatch(raw: String, existing: Collection<String>): List<ImportRow> {
    val seen = existing.mapTo(mutableSetOf(), ::normalized)
    return raw.lineSequence().mapIndexedNotNull { index, line ->
        if (line.isBlank()) return@mapIndexedNotNull null
        val parts = line.split('|').map { it.trim() }
        val front = parts.getOrElse(0) { "" }
        val back = parts.getOrElse(1) { "" }
        val error = when {
            parts.size !in 2..4 -> "Нужно от 2 до 4 полей"
            front.isBlank() || back.isBlank() -> "Укажите вопрос и ответ"
            else -> null
        }
        ImportRow(index + 1, front, back, parts.getOrElse(2) { "" },
            parts.getOrElse(3) { "" }.replace("\\n", "\n"), error,
            error == null && !seen.add(normalized(front)))
    }.toList()
}

data class Signal(val card: Long, val time: Long, val weak: Boolean)
fun priorities(history: List<Signal>, now: Long): Map<Long, Double> =
    history.groupBy { it.card }.mapValues { (_, events) ->
        var failures = 0.0
        var success = 0.0
        events.forEach {
            val recency = exp(-max(0L, now - it.time).toDouble() / (14 * DAY))
            if (it.weak) failures += recency else success += recency
        }
        1.0 + 5.0 * failures / (1.0 + success)
    }
fun <T> sample(items: List<T>, count: Int, random: Random = Random.Default, weight: (T) -> Double): List<T> =
    items.map { it to -ln(1.0 - random.nextDouble()) / weight(it) }
        .sortedBy { it.second }.take(count).map { it.first }

