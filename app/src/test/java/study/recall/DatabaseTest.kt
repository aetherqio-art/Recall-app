package study.recall
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class DatabaseTest {
    @Test fun forgottenCardReturnsWhenTenMinutesPass() {
        val app=ApplicationProvider.getApplicationContext<android.app.Application>()
        val session=Session(app)
        val owner=androidx.lifecycle.ViewModelStore()
        owner.put("test",session)
        val card=Flashcard(id=30,deck=Deck.IELTS,front="word",back="answer",
            schedule=advance(Schedule(),Grade.AGAIN,1000))
        session.queue=emptyList()
        session.waiting=listOf(card)
        session.returnDue(600999)
        assertTrue(session.queue!!.isEmpty())
        session.returnDue(601000)
        assertEquals(listOf(card),session.queue)
        session.returnDue(601001)
        assertEquals(1,session.queue!!.size)
        assertTrue(session.waiting.isEmpty())
        owner.clear()
        session.db.close()
        val field=RecallDb::class.java.getDeclaredField("instance")
        field.isAccessible=true
        field.set(null,null)
    }
    @Test fun migrationPreservesCardsAndCustomListsDeleteAtomically() = runBlocking {
        val ctx=ApplicationProvider.getApplicationContext<Context>()
        val file=ctx.getDatabasePath("migration-test")
        file.parentFile?.mkdirs()
        val old=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file,null)
        old.execSQL("CREATE TABLE cards (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,deck TEXT NOT NULL,front TEXT NOT NULL,back TEXT NOT NULL,topic TEXT NOT NULL,example TEXT NOT NULL,days INTEGER NOT NULL,ease REAL NOT NULL,streak INTEGER NOT NULL,due INTEGER NOT NULL,revision INTEGER NOT NULL)")
        old.execSQL("CREATE TABLE events (token TEXT NOT NULL PRIMARY KEY,cardId INTEGER NOT NULL,deck TEXT NOT NULL,topic TEXT NOT NULL,time INTEGER NOT NULL,quiz INTEGER NOT NULL,weak INTEGER NOT NULL,grade TEXT)")
        old.execSQL("CREATE INDEX index_events_cardId ON events(cardId)")
        old.execSQL("CREATE INDEX index_events_time ON events(time)")
        old.execSQL("CREATE TABLE Setup(id INTEGER NOT NULL PRIMARY KEY)")
        old.execSQL("INSERT INTO Setup VALUES(1)")
        old.execSQL("INSERT INTO cards VALUES(1,'IELTS','old word','старое слово','Topic','',6,2.5,2,123456,4)")
        old.version=1; old.close()
        val db=Room.databaseBuilder(ctx,RecallDb::class.java,"migration-test").addMigrations(RecallDb.MIGRATION).build()
        val store=db.store()
        assertEquals(6*DAY,store.card(1)!!.schedule.intervalMillis)
        assertEquals(123456L,store.card(1)!!.schedule.due)
        val custom=Deck("My vocabulary")
        store.addDeck(custom)
        store.add(listOf(Flashcard(deck=custom,front="test",back="answer")))
        val c=store.cards().first().last()
        assertTrue(db.review(c,Grade.AGAIN))
        assertFalse(db.review(c,Grade.AGAIN))
        assertEquals(0,store.card(c.id)!!.schedule.streak)
        db.deleteDeck(custom)
        assertNull(store.card(c.id))
        assertEquals(1,store.cards().first().size)
        assertTrue(store.attempts().first().isEmpty())
        db.close()
    }
}
