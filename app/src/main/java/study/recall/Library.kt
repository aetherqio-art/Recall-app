package study.recall



import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier

@Composable fun Field(label: String, value: String, update: (String) -> Unit, lines: Int = 1) {
    OutlinedTextField(value, update, Modifier.fillMaxWidth(), label={ Text(label) }, minLines=lines)
}
@Composable fun Library(vm: Session, cards: List<Flashcard>) {
    val decks=LocalDecks.current
    val filter=vm.libraryDeck
    var search by rememberSaveable { mutableStateOf("") }
    var screen by rememberSaveable { mutableStateOf("list") }
    var editId by rememberSaveable { mutableLongStateOf(0L) }
    var remove by remember { mutableStateOf<Flashcard?>(null) }
    BackHandler(screen != "list" && !vm.busy) { screen = "list" }
    if (screen != "list" && decks.isNotEmpty()) {
        val original = cards.find { it.id == editId }
        var deck by rememberSaveable { mutableStateOf(original?.deck ?: decks.find { it.name==filter } ?: decks.firstOrNull() ?: Deck.IELTS) }
        Head(if(screen=="batch") labelResource(R.string.bulk_import) else if(original == null) labelResource(R.string.new_card) else labelResource(R.string.edit_card))
        DeckPick(deck) { deck = it }
        if (screen=="batch") {
            var raw by rememberSaveable { mutableStateOf("") }
            Text(labelResource(R.string.one_card_per_line_question_answer_topic_example_the_last_two_fields_are_optional_type_n_for_a_line_break_in_the_example))
            Field(labelResource(R.string.card_list),raw,{raw=it},4)
            val rows = remember(raw,deck,cards) { parseBatch(raw,cards.filter { it.deck==deck }.map { it.front }) }
            if(rows.isNotEmpty()) Sub(labelResource(R.string.preview))
            rows.forEach { r -> Panel {
                Sub(labelResource(R.string.line, r.line, r.front))
                if(r.error!=null) Text(labelResource(if(r.error=="Нужно от 2 до 4 полей") R.string.field_count else R.string.missing_answer),color=MaterialTheme.colorScheme.error)
                else { Text(r.back); if(r.topic.isNotEmpty()) Text(r.topic); if(r.example.isNotEmpty()) Text(r.example) }
                if(r.duplicate) Text(labelResource(R.string.duplicate_will_be_skipped))
            } }
            val valid=rows.filter { it.error==null && !it.duplicate }
            Action(labelResource(R.string.save_count, valid.size),!vm.busy && valid.isNotEmpty() && rows.none { it.error!=null }) {
                vm.save { vm.store.add(valid.map { Flashcard(deck=deck,front=it.front,back=it.back,topic=it.topic,example=it.example) }); screen="list" }
            }
        } else {
            var front by rememberSaveable { mutableStateOf(original?.front.orEmpty()) }
            var back by rememberSaveable { mutableStateOf(original?.back.orEmpty()) }
            var topic by rememberSaveable { mutableStateOf(original?.topic.orEmpty()) }
            var example by rememberSaveable { mutableStateOf(original?.example.orEmpty()) }
            Field(labelResource(R.string.topic),topic,{topic=it}); Field(labelResource(R.string.question_or_word),front,{front=it})
            Field(labelResource(R.string.answer),back,{back=it}); Field(labelResource(R.string.example_or_explanation),example,{example=it},2)
            Action(labelResource(R.string.save),!vm.busy && front.isNotBlank() && back.isNotBlank()) {
                vm.save {
                    if(original==null) vm.store.add(listOf(Flashcard(deck=deck,front=front.trim(),back=back.trim(),topic=topic.trim(),example=example.trim())))
                    else vm.store.edit(original.id,deck,front.trim(),back.trim(),topic.trim(),example.trim())
                    screen="list"
                }
            }
        }
        TextButton({screen="list"},enabled=!vm.busy) { Text(labelResource(R.string.cancel)) }
        return
    }
    var expanded by rememberSaveable { mutableLongStateOf(-1L) }
    var addMenu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
        OutlinedTextField(search,{search=it},Modifier.weight(1f),placeholder={Text(labelResource(R.string.search_cards))},
            leadingIcon={Icon(Icons.Default.Search,null)},
            trailingIcon={if(search.isNotEmpty()) IconButton({search=""}) { Icon(Icons.Default.Close,labelResource(R.string.clear_search)) }},singleLine=true,
            shape=androidx.compose.foundation.shape.RoundedCornerShape(16.dp))

        Box {
            Button({addMenu=true},colors=ButtonDefaults.buttonColors(containerColor=Accent.BLUE.start,contentColor=androidx.compose.ui.graphics.Color.White)) { Text(labelResource(R.string.add)) }
            DropdownMenu(addMenu,{addMenu=false}) {
                DropdownMenuItem(text={Text(labelResource(R.string.one_card))},enabled=decks.isNotEmpty(),onClick={addMenu=false; editId=0; screen="edit"})
                DropdownMenuItem(text={Text(labelResource(R.string.paste_a_list))},onClick={addMenu=false; editId=0; screen="batch"})
            }
        }
    }
    Choices(listOf(labelResource(R.string.all))+decks.map { it.title },decks.indexOfFirst { it.name==filter }+1){vm.libraryDeck=decks.getOrNull(it-1)?.name}
    ManageLists(vm,decks,filter) { vm.libraryDeck=it }

    val shown=cards.filter { (filter==null || it.deck.name==filter) && listOf(it.front,it.back,it.topic,it.example).any { s->s.contains(search.trim(),true) } }
    if(shown.isNotEmpty()) Text(labelResource(R.string.library_count,shown.size),
        style=MaterialTheme.typography.labelLarge,color=palette.onBackground)
    if(shown.isEmpty()) Text(if(cards.isEmpty()) labelResource(R.string.no_cards_yet) else labelResource(R.string.no_matching_cards))
    shown.forEach { c -> Panel {
        Row(Modifier.fillMaxWidth().clickable(onClickLabel=if(expanded==c.id) labelResource(R.string.collapse) else labelResource(R.string.open_card)) {
            expanded=if(expanded==c.id) -1L else c.id
        }.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val tag=if(filter==null) listOf(c.deck.title,c.topic).filter { it.isNotBlank() }.joinToString(" · ") else c.topic
                if(tag.isNotBlank()) Text(tag,
                    modifier=Modifier.padding(bottom=4.dp).background(palette.secondaryContainer,RoundedCornerShape(6.dp))
                        .padding(horizontal=7.dp,vertical=3.dp),
                    style=MaterialTheme.typography.labelMedium,color=palette.onSecondaryContainer)
                Sub(c.front)
            }
            Icon(if(expanded==c.id) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,null,tint=ink)
        }
        AnimatedVisibility(expanded==c.id,enter=fadeIn(tween(180)),exit=fadeOut(tween(100))) {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                HorizontalDivider()
                Sub(c.back)
                if(c.example.isNotEmpty()) Text(c.example,color=palette.onSurfaceVariant)
                Row {
                    TextButton({editId=c.id; screen="edit"}) { Text(labelResource(R.string.edit)) }
                    TextButton({remove=c},colors=ButtonDefaults.textButtonColors(contentColor=palette.error)) {
                        Text(labelResource(R.string.delete))
                    }
                }
            }
        }
    } }
    remove?.let { c->AlertDialog(onDismissRequest={remove=null},title={Text(labelResource(R.string.delete_card))},text={Text(c.front)},
        confirmButton={TextButton({vm.save { vm.store.remove(c); remove=null }}, enabled=!vm.busy){Text(labelResource(R.string.delete))}},
        dismissButton={TextButton({remove=null}){Text(labelResource(R.string.cancel))}}) }
}

