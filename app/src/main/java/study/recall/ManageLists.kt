package study.recall
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
@Composable fun ManageLists(vm: Session,decks: List<Deck>,selected: String?,select: (String?)->Unit) {
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Deck?>(null) }
    var name by remember { mutableStateOf("") }
    Row {
        TextButton({name="";adding=true}) { Text(labelResource(R.string.new_list)) }
        decks.find { it.name==selected }?.let { deck ->
            TextButton({deleting=deck}) { Text(labelResource(R.string.delete_list)) }
        }
    }
    if(adding) AlertDialog(onDismissRequest={adding=false},title={Text(labelResource(R.string.new_list))},
        text={Field(labelResource(R.string.list_name),name,{name=it})},
        confirmButton={TextButton({
            vm.save { val deck=Deck(name.trim()); vm.store.addDeck(deck); select(deck.name); adding=false }
        },enabled=!vm.busy && name.isNotBlank() && decks.none { normalized(it.title)==normalized(name) || normalized(it.name)==normalized(name) }) {Text(labelResource(R.string.save))}},
        dismissButton={TextButton({adding=false}) {Text(labelResource(R.string.cancel))}})
    deleting?.let { deck -> AlertDialog(onDismissRequest={deleting=null},title={Text(labelResource(R.string.delete_list))},
        text={Text(labelResource(R.string.delete_list_warning,deck.title))},
        confirmButton={TextButton({vm.save {vm.db.deleteDeck(deck);select(null);deleting=null}},enabled=!vm.busy){Text(labelResource(R.string.delete))}},
        dismissButton={TextButton({deleting=null}){Text(labelResource(R.string.cancel))}}) }
}
