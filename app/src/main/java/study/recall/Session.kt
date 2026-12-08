package study.recall

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import java.util.UUID

data class Question(val card: Flashcard, val choices: List<String>)
data class Answer(val question: Question, val supplied: String, val correct: Boolean)
class Session(app: Application) : AndroidViewModel(app) {
    val db = RecallDb.get(app)
    val store = db.store()
    val decks = store.decks()
    var waiting by mutableStateOf<List<Flashcard>>(emptyList())
    val cards = store.cards()
    val attempts = store.attempts()
    var ready by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    var libraryDeck by mutableStateOf<String?>(null)
    var tab by mutableIntStateOf(0)
    var queue by mutableStateOf<List<Flashcard>?>(null)
    var reviewed by mutableIntStateOf(0)
    var revealed by mutableStateOf(false)
    var quiz by mutableStateOf<List<Question>?>(null)
    var answers by mutableStateOf<List<Answer>>(emptyList())
    var revealedQuiz by mutableStateOf(false)
    var typed by mutableStateOf("")
    private var runId = ""
    init { save { db.seed(); ready = true } }
    fun save(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try { action() }
            catch (e: Exception) { error = "Не удалось сохранить данные. " + (e.localizedMessage ?: "") }
            finally { busy = false }
        }
    }
    fun startReview(due: List<Flashcard>) { waiting = emptyList(); queue = due; reviewed = 0; revealed = false }
    fun rate(card: Flashcard, grade: Grade) {
        if (!revealed || queue?.firstOrNull() != card) return
        save {
            if (db.review(card, grade)) {
                reviewed++
                if(grade==Grade.AGAIN) store.card(card.id)?.let { waiting=waiting+it }
            }
            queue = queue?.drop(1)
            revealed = false
        }
    }
    fun returnDue(now: Long) {
        if(queue==null) return
        val due=waiting.filter { it.schedule.due<=now }
        if(due.isEmpty()) return
        queue=queue.orEmpty()+due
        waiting=waiting-due.toSet()
    }
    fun startQuiz(selected: List<Flashcard>, pool: List<Flashcard>) {
        runId = UUID.randomUUID().toString()
        quiz = selected.map { card ->
            val alternatives = pool.filter { it.deck == card.deck && normalized(it.front) != normalized(card.front) }
                .map { it.back }.distinctBy(::normalized).filter { normalized(it) != normalized(card.back) }.shuffled().take(3)
            val flexible = card.deck == Deck.SAT || card.back.any { it in "=√π²/;\n" }
            Question(card, if (!flexible && alternatives.size == 3) (alternatives + card.back).shuffled() else emptyList())
        }
        answers = emptyList(); revealedQuiz = false; typed = ""
    }
    fun answer(q: Question, response: String, correct: Boolean) {
        if (quiz?.getOrNull(answers.size) != q) return
        save {
            store.record(Attempt("$runId/${answers.size}", q.card.id, q.card.deck, q.card.topic,
                System.currentTimeMillis(), true, !correct))
            answers = answers + Answer(q, response, correct)
            typed = ""; revealedQuiz = false
        }
    }
}

