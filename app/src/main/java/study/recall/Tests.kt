package study.recall



import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role

@Composable fun WeakTopics(events: List<Attempt>) {
    Sub(labelResource(R.string.weak_topics))
    val topics = events.groupBy { it.deck to it.topic }.entries.filter { e->e.value.any { it.weak } }
        .sortedByDescending { e->e.value.count { it.weak }.toDouble()/e.value.size }
    if(topics.isEmpty()) Text(if(events.isEmpty()) labelResource(R.string.results_will_appear_after_your_first_answers) else labelResource(R.string.no_difficult_topics_yet))
    topics.forEach { (key,values)-> Panel {
        Sub(key.second.ifBlank { labelResource(R.string.no_topic) }); Text(labelResource(R.string.difficult_answers_of, key.first.title, values.count { it.weak }, values.size))
    } }
}
@Composable fun Tests(vm: Session,cards: List<Flashcard>,history: List<Attempt>,now: Long) {
    val decks=LocalDecks.current
    var deck by rememberSaveable { mutableStateOf(decks.firstOrNull() ?: Deck.IELTS) }
    LaunchedEffect(decks) { if(deck !in decks && decks.isNotEmpty()) deck=decks.first() }
    var size by rememberSaveable { mutableIntStateOf(5) }
    var self by rememberSaveable { mutableStateOf(false) }
    val pool=cards.filter { it.deck==deck }
    val quiz=vm.quiz
    BackHandler(quiz!=null && !vm.busy) { vm.quiz=null }
    if(quiz==null) {
        var settings by rememberSaveable { mutableStateOf(false) }
        var weaknesses by rememberSaveable { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth().selectableGroup(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            decks.forEach { option ->
                Surface(color=if(option==deck) palette.secondaryContainer else palette.surface,
                    contentColor=if(option==deck) palette.onSecondaryContainer else palette.onSurface,
                    shape=RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().selectable(option==deck,role=Role.RadioButton) { deck=option }
                        .heightIn(min=48.dp).padding(horizontal=12.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        RadioButton(selected=option==deck,onClick=null)
                        Text(option.title,style=MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        val unique=pool.distinctBy { normalized(it.front) }
        val sizes=listOf(5,10,15).map { minOf(it,unique.size) }.distinct().filter { it>0 }
        if(sizes.isEmpty()) { Text(labelResource(R.string.add_cards_to_this_deck)); return }
        val count=sizes.minBy { kotlin.math.abs(it-size) }
        Panel {
        Action(labelResource(R.string.start_quiz, count)) {
            val weights=priorities(history.map { Signal(it.cardId,it.time,it.weak) },now)
            val picked=sample(unique,count){weights[it.id] ?: 1.0}
            vm.startQuiz(picked,if(self) emptyList() else pool)
        }
        }
        TextButton({settings=!settings}) { Text(if(settings) labelResource(R.string.hide_settings) else labelResource(R.string.quiz_settings)) }
        if(settings) {
            Sub(labelResource(R.string.number_of_questions))
            Choices(sizes.map { it.toString() },sizes.indexOf(count)){size=sizes[it]}
            Sub(labelResource(R.string.format))
            Choices(listOf(labelResource(R.string.automatic),labelResource(R.string.self_check)),if(self) 1 else 0){self=it==1}
        }
        if(history.any { it.deck==deck }) {
            TextButton({weaknesses=!weaknesses}) { Text(if(weaknesses) labelResource(R.string.hide_weak_topics) else labelResource(R.string.view_weak_topics)) }
            if(weaknesses) WeakTopics(history.filter { it.deck==deck })
        }
        return
    }
    val index=vm.answers.size
    if(index==quiz.size) {
        Head(labelResource(R.string.quiz_result))
        val missed=vm.answers.filter { !it.correct }
        Panel { Sub(labelResource(R.string.correct_of, index-missed.size, index)) }
        if(missed.isEmpty()) Text(labelResource(R.string.all_answers_correct)) else {
            Sub(labelResource(R.string.mistakes))
            missed.forEach { a->Panel { Sub(a.question.card.front)
                if(a.supplied.isNotBlank()) Text(labelResource(R.string.your_answer, a.supplied))
                Text(labelResource(R.string.correct_answer, a.question.card.back))
                if(a.question.card.example.isNotBlank()) Text(a.question.card.example)
            } }
            Action(labelResource(R.string.retry_mistakes)){vm.startQuiz(missed.map { it.question.card }, if(self) emptyList() else cards)}
        }
        OutlinedButton({vm.quiz=null},Modifier.fillMaxWidth()){Text(labelResource(R.string.new_quiz))}
        return
    }
    val q=quiz[index]
    Head(labelResource(R.string.question_of, index+1, quiz.size))
    GradientPanel(accent=Accent.PINK) {
        Text(q.card.topic.ifBlank { q.card.deck.title },style=MaterialTheme.typography.labelMedium)
        Text(q.card.front,style=MaterialTheme.typography.headlineMedium)
    }
    if(q.choices.isNotEmpty()) q.choices.forEach { option->
        OutlinedButton({vm.answer(q,option,option==q.card.back)},Modifier.fillMaxWidth(),enabled=!vm.busy){Text(option)}
    } else {
        if(!vm.revealedQuiz) {
            Field(labelResource(R.string.your_answer_optional),vm.typed,{vm.typed=it})
            Action(labelResource(R.string.show_answer)){vm.revealedQuiz=true}
        } else {
            Panel { Sub(q.card.back); if(q.card.example.isNotBlank()) Text(q.card.example)
                if(vm.typed.isNotBlank()) Text(labelResource(R.string.typed_answer, vm.typed)) }
            Action(labelResource(R.string.i_was_right),!vm.busy){vm.answer(q,vm.typed,true)}
            OutlinedButton({vm.answer(q,vm.typed,false)},Modifier.fillMaxWidth(),enabled=!vm.busy){Text(labelResource(R.string.i_was_wrong))}
        }
    }
    TextButton({vm.quiz=null},enabled=!vm.busy){Text(labelResource(R.string.exit_quiz))}
}

