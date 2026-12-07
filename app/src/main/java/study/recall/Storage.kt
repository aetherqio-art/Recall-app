package study.recall

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cards")
data class Flashcard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deck: Deck, val front: String, val back: String, val topic: String = "", val example: String = "",
    @Embedded val schedule: Schedule = Schedule(), val revision: Long = 0
)
@Entity(tableName = "events", indices = [Index("cardId"), Index("time")])
data class Attempt(@PrimaryKey val token: String, val cardId: Long, val deck: Deck, val topic: String,
                   val time: Long, val quiz: Boolean, val weak: Boolean, val grade: Grade? = null)
@Entity data class Setup(@PrimaryKey val id: Int = 1)
class DeckConverter {
    @TypeConverter fun decode(value: String): Deck = Deck(value)
    @TypeConverter fun encode(value: Deck): String = value.name
}
@Dao interface Store {
    @Query("SELECT * FROM decks ORDER BY rowid") fun decks(): Flow<List<Deck>>
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun addDeck(deck: Deck): Long
    @Query("DELETE FROM cards WHERE deck=:deck") suspend fun removeDeckCards(deck: Deck)
    @Query("DELETE FROM events WHERE deck=:deck") suspend fun removeDeckEvents(deck: Deck)
    @Delete suspend fun removeDeck(deck: Deck)

    @Query("SELECT * FROM cards ORDER BY id") fun cards(): Flow<List<Flashcard>>
    @Query("SELECT * FROM events ORDER BY time") fun attempts(): Flow<List<Attempt>>
    @Query("SELECT * FROM cards WHERE id=:id") suspend fun card(id: Long): Flashcard?
    @Insert suspend fun add(cards: List<Flashcard>)
    @Query("UPDATE cards SET deck=:deck, front=:front, back=:back, topic=:topic, example=:example WHERE id=:id")
    suspend fun edit(id: Long, deck: Deck, front: String, back: String, topic: String, example: String)
    @Delete suspend fun remove(card: Flashcard)
    @Update suspend fun update(card: Flashcard)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun record(event: Attempt): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun init(marker: Setup): Long
}
@Database(entities = [Flashcard::class, Attempt::class, Setup::class, Deck::class], version = 2, exportSchema = false)
@TypeConverters(DeckConverter::class)
abstract class RecallDb : RoomDatabase() {
    abstract fun store(): Store
    suspend fun deleteDeck(deck: Deck) = withTransaction {
        store().removeDeckCards(deck); store().removeDeckEvents(deck); store().removeDeck(deck)
    }
    companion object {
        val MIGRATION = object : androidx.room.migration.Migration(1,2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN intervalMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE cards SET intervalMillis = days * 86400000")
                db.execSQL("CREATE TABLE IF NOT EXISTS decks (name TEXT NOT NULL PRIMARY KEY)")
                db.execSQL("INSERT INTO decks(name) VALUES ('IELTS'), ('SAT')")
            }
        }
        @Volatile private var instance: RecallDb? = null
        fun get(ctx: Context): RecallDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, RecallDb::class.java, "recall.db").addMigrations(MIGRATION).build().also { instance = it }
        }
    }
    suspend fun seed(): Unit = withTransaction { if (store().init(Setup()) != -1L) { store().addDeck(Deck.IELTS); store().addDeck(Deck.SAT); store().add(starters()) } }
    suspend fun review(card: Flashcard, grade: Grade): Boolean = withTransaction {
        val latest = store().card(card.id) ?: return@withTransaction false
        if (latest.revision != card.revision) return@withTransaction false
        val now = System.currentTimeMillis()
        store().record(Attempt("r/${card.id}/${card.revision}", card.id, latest.deck, latest.topic, now,
            false, grade == Grade.AGAIN || grade == Grade.HARD, grade))
        store().update(latest.copy(schedule = advance(latest.schedule, grade, now), revision = latest.revision + 1))
        true
    }
}
fun starters() = listOf(
    Flashcard(deck=Deck.IELTS, topic="Environment", front="curb emissions", back="сократить выбросы", example="A cleaner bus fleet could curb emissions near schools."),
    Flashcard(deck=Deck.IELTS, topic="Education", front="bridge a gap", back="устранить разрыв", example="Peer tutoring can bridge a gap in classroom support."),
    Flashcard(deck=Deck.IELTS, topic="Cities", front="within walking distance", back="в пешей доступности", example="The library is within walking distance of our flat."),
    Flashcard(deck=Deck.IELTS, topic="Education", front="hands-on experience", back="практический опыт", example="The workshop gave us hands-on experience with audio equipment."),
    Flashcard(deck=Deck.IELTS, topic="Environment", front="a finite resource", back="ограниченный ресурс", example="Clean groundwater is a finite resource in this valley."),
    Flashcard(deck=Deck.IELTS, topic="Cities", front="ease congestion", back="уменьшить загруженность дорог", example="Later school start times may ease congestion on this street."),
    Flashcard(deck=Deck.SAT, topic="Algebra", front="Как найти наклон прямой по двум точкам?", back="m = (y₂ − y₁)/(x₂ − x₁)", example="Для (2, 3) и (5, 9) наклон равен 6/3 = 2. При x₂ = x₁ наклон не определён."),
    Flashcard(deck=Deck.SAT, topic="Geometry", front="Площадь круга радиуса r", back="S = πr²", example="При r = 3 площадь равна 9π."),
    Flashcard(deck=Deck.SAT, topic="Algebra", front="Разложи x² − a² на множители", back="(x − a)(x + a)", example="При раскрытии скобок смешанные члены сокращаются."),
    Flashcard(deck=Deck.SAT, topic="Geometry", front="Гипотенуза по катетам a и b", back="c = √(a² + b²)", example="При катетах 5 и 12 гипотенуза равна 13."),
    Flashcard(deck=Deck.SAT, topic="Data", front="Среднее арифметическое n чисел", back="Сумма чисел / n", example="У набора 3, 4, 8 среднее равно 15/3 = 5."),
    Flashcard(deck=Deck.SAT, topic="Algebra", front="Как найти x вершины параболы y = ax² + bx + c?", back="x = −b/(2a)", example="Для y = 2x² − 8x + 1 абсцисса вершины равна 2.")
)

