package study.recall

import android.os.Bundle
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import java.util.Locale

import androidx.activity.SystemBarStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter

val LocalDecks = staticCompositionLocalOf<List<Deck>> { emptyList() }
private val LocalLabels = staticCompositionLocalOf<android.content.res.Resources> { error("Missing localized resources") }
@Composable fun labelResource(id: Int, vararg args: Any): String =
    if(args.isEmpty()) LocalLabels.current.getString(id) else LocalLabels.current.getString(id,*args)

private fun fallback(dark: Boolean) = if (dark) darkColorScheme(
    primary=Color(0xFFA5A6FF), onPrimary=Color(0xFF102C51),
    background=Color(0xFF14141D), surface=Color(0xFF1D1D29),
    onSurface=Color(0xFFECF1FA), onBackground=Color(0xFFECF1FA),
    secondaryContainer=Color(0xFF302F56), onSecondaryContainer=Color(0xFFE5E3FF)
) else lightColorScheme(
    primary=Color(0xFF6366F1), onPrimary=Color(0xFF101034), background=Color(0xFFF6F6FB),
    surface=Color.White, onSurface=Color(0xFF181923), onBackground=Color(0xFF172944),
    secondaryContainer=Color(0xFFE9E8FF), onSecondaryContainer=Color(0xFF363399)
)
val palette: ColorScheme @Composable get() = MaterialTheme.colorScheme
val ink: Color @Composable get() = palette.primary
val mist: Color @Composable get() = palette.background
val sections: List<String> @Composable get() = listOf(labelResource(R.string.today),labelResource(R.string.cards),labelResource(R.string.quizzes),labelResource(R.string.progress))
class MainActivity : ComponentActivity() {
    private val vm: Session by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("appearance", MODE_PRIVATE)
        setContent {
            val systemDark = isSystemInDarkTheme()
            var dark by remember { mutableStateOf(prefs.getBoolean("night",systemDark)) }
            var language by remember { mutableStateOf(prefs.getString("language","ru") ?: "ru") }
            var settings by rememberSaveable { mutableStateOf(false) }
            val config = Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag(language)) }
            val localized = remember(config) { createConfigurationContext(config) }
            val colors = fallback(dark)
            SideEffect {
                val bars = if(dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT,android.graphics.Color.DKGRAY)
                enableEdgeToEdge(statusBarStyle=bars,navigationBarStyle=bars)
            }
            CompositionLocalProvider(LocalLabels provides localized.resources) {
                MaterialTheme(colorScheme=colors) {
                    Home(vm) { settings=true }
                    if(settings) Settings(dark,language,{ value ->
                        dark=value; prefs.edit().putBoolean("night",value).apply()
                    },{ value ->
                        language=value; prefs.edit().putString("language",value).apply()
                    },{settings=false})
                }
            }
        }
    }
}
@Composable fun Head(title: String) = Text(title, style=MaterialTheme.typography.headlineMedium, fontWeight=FontWeight.Bold, color=palette.onSurface)
@Composable fun Sub(title: String) = Text(title, style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.SemiBold)
@Composable fun Panel(color: Color = palette.surface, body: @Composable ColumnScope.() -> Unit) {
    Surface(modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(16.dp), color=color, contentColor=palette.onSurface, border=BorderStroke(1.dp,palette.outlineVariant.copy(alpha=0.5f))) {
        Column(Modifier.padding(18.dp), verticalArrangement=Arrangement.spacedBy(10.dp), content=body)
    }
}
@Composable fun Action(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min=52.dp), enabled=enabled, shape=RoundedCornerShape(16.dp)) { Text(label) }
}
@Composable fun Choices(labels: List<String>, selected: Int, select: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, s -> FilterChip(selected == i, { select(i) }, { Text(s) }) }
    }
}
@Composable fun DeckPick(deck: Deck, change: (Deck) -> Unit) {
    val decks=LocalDecks.current
    Choices(decks.map { it.title },decks.indexOf(deck)) { change(decks[it]) }
}
@Composable fun tint(deck: Deck) = if(deck==Deck.IELTS) palette.secondaryContainer else palette.tertiaryContainer
@Composable fun nextLabel(time: Long?, now: Long): String {
    if (time == null) return labelResource(R.string.no_cards_scheduled)
    if (time <= now) return labelResource(R.string.due_now)
    return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
}
@Composable fun Home(vm: Session, openSettings: () -> Unit) {
    val decks by vm.decks.collectAsState(emptyList())
    CompositionLocalProvider(LocalDecks provides decks) {
    val cards by vm.cards.collectAsState(emptyList())
    val history by vm.attempts.collectAsState(emptyList())
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); vm.returnDue(now); delay(1000) } }
    val browsing = vm.queue == null && vm.quiz == null
    Scaffold(containerColor=mist, contentWindowInsets=WindowInsets.safeDrawing, topBar={
        if (browsing) Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start=20.dp, end=12.dp, top=8.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.SpaceBetween
        ) {
            Head(if(vm.tab==2) labelResource(R.string.mini_quizzes) else sections[vm.tab])
            FilledTonalIconButton(openSettings) {
                Icon(Icons.Default.Settings,labelResource(R.string.settings))
            }
        }
    }, bottomBar={
        if (browsing) Surface(color=palette.surface) {
            Column(Modifier.navigationBarsPadding()) {
                HorizontalDivider(color=palette.outlineVariant.copy(alpha=0.45f))
                Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal=8.dp,vertical=6.dp)) {
                    sections.forEachIndexed { i,label ->
                        val selected = vm.tab==i
                        Column(
                            Modifier.weight(1f).selectable(selected,role=Role.Tab,onClick={vm.tab=i})
                                .heightIn(min=56.dp).padding(vertical=4.dp),
                            horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(shape=RoundedCornerShape(12.dp),
                                color=if(selected) palette.secondaryContainer else Color.Transparent,
                                contentColor=if(selected) palette.onSecondaryContainer else palette.onSurfaceVariant) {
                                Box(Modifier.size(46.dp,28.dp),contentAlignment=Alignment.Center) {
                                    when(i) {
                                        0 -> Icon(Icons.Default.Home,null,Modifier.size(19.dp))
                                        1 -> Icon(Icons.Default.List,null,Modifier.size(19.dp))
                                        2 -> Icon(Icons.Default.CheckCircle,null,Modifier.size(19.dp))
                                        else -> Icon(painterResource(R.drawable.chart),null,Modifier.size(19.dp))
                                    }
                                }
                            }
                            Text(label, style=MaterialTheme.typography.labelSmall, textAlign=TextAlign.Center,
                                fontWeight=if(selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }) { pad ->
        val activeCard=vm.queue?.firstOrNull()
        if(vm.tab==0 && activeCard!=null) {
            BackHandler(!vm.busy) { vm.queue=null }
            ReviewCard(vm,activeCard,now,Modifier.padding(pad))
            return@Scaffold
        }
        key(vm.tab) {
            val scroll=rememberScrollState()
            LaunchedEffect(vm.queue?.firstOrNull()?.id,vm.queue!=null,vm.quiz!=null,vm.answers.size) { scroll.scrollTo(0) }
            Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(scroll).padding(16.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if (!vm.ready) CircularProgressIndicator() else when (vm.tab) {
                    0 -> Today(vm,cards,now)
                    1 -> Library(vm,cards)
                    2 -> Tests(vm,cards,history,now)
                    else -> Progress(history,now)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    }
    if (vm.error.isNotEmpty()) AlertDialog(onDismissRequest={ vm.error="" }, title={ Text(labelResource(R.string.error)) },
        text={ Text(labelResource(R.string.save_error) + vm.error.removePrefix("Не удалось сохранить данные. ")) }, confirmButton={ TextButton({ vm.error="" }) { Text(labelResource(R.string.close)) } })
}
@Composable fun Today(vm: Session, cards: List<Flashcard>, now: Long) {
    val due = cards.filter { it.schedule.due <= now }.sortedBy { it.schedule.due }
    val queue = vm.queue
    BackHandler(queue != null && !vm.busy) { vm.queue = null }
    if (queue == null) {
        Panel(palette.secondaryContainer) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                Text("${due.size}",style=MaterialTheme.typography.displayLarge,fontWeight=FontWeight.Bold,
                    color=palette.onSecondaryContainer)
                Text(labelResource(R.string.cards_due),style=MaterialTheme.typography.titleMedium,
                    color=palette.onSecondaryContainer)
            }
            if(cards.isNotEmpty()) LinearProgressIndicator(
                progress={ (cards.size-due.size).toFloat()/cards.size },
                modifier=Modifier.fillMaxWidth(),color=ink,trackColor=palette.surfaceVariant)
            if (due.isNotEmpty()) Action(labelResource(R.string.start_review)) { vm.startReview(due) }
        }
        Sub(labelResource(R.string.by_deck))
        LocalDecks.current.forEach { deck ->
            Panel {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text(deck.title,Modifier.weight(1f)); Text("${due.count { it.deck == deck }}",fontSize=28.sp,fontWeight=FontWeight.Bold)
                }
            }
        }
        if (cards.isEmpty()) Text(labelResource(R.string.add_your_first_card_in_the_cards_tab))
        else if (due.isEmpty()) Text(labelResource(R.string.next_review) + nextLabel(cards.minOf { it.schedule.due },now))
    } else if (queue.isEmpty() && vm.waiting.isNotEmpty()) {
        Head(labelResource(R.string.waiting))
        Panel { Text(labelResource(R.string.next_review)+nextLabel(vm.waiting.minOf { it.schedule.due },now)) }
        Action(labelResource(R.string.finish_session)) { vm.waiting=emptyList(); vm.queue=emptyList() }
    } else if (queue.isEmpty()) {
        Head(labelResource(R.string.session_complete))
        Panel { Sub(labelResource(R.string.reviewed, vm.reviewed)); Text(labelResource(R.string.next_review) + nextLabel(cards.minOfOrNull { it.schedule.due },now)) }
        Action(labelResource(R.string.back_to_today)) { vm.queue = null }
    }
}

@Composable
private fun ReviewCard(vm: Session, card: Flashcard, now: Long, modifier: Modifier) {
    val revealed=vm.revealed
    val background by animateColorAsState(
        if(revealed) palette.secondaryContainer else palette.surface,
        animationSpec=tween(200),label="review surface")
    BoxWithConstraints(modifier.fillMaxSize()) {
        val availableHeight=maxHeight
        key(card.id, card.revision) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min=availableHeight).padding(horizontal=20.dp,vertical=12.dp),
                horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.SpaceBetween) {
                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    val pending=vm.queue.orEmpty().size
                    Text(labelResource(R.string.card_of,vm.reviewed+1,vm.reviewed+pending),
                        style=MaterialTheme.typography.labelLarge,color=palette.onSurfaceVariant)
                    LinearProgressIndicator(progress={vm.reviewed.toFloat()/(vm.reviewed+pending)},
                        modifier=Modifier.fillMaxWidth(),color=ink,trackColor=palette.surfaceVariant)
                }
                Column(Modifier.fillMaxWidth().padding(vertical=20.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    run {
                        val tapLabel=labelResource(if(revealed) R.string.hide_card_answer else R.string.tap_card)
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape=RoundedCornerShape(16.dp),color=background,contentColor=palette.onSurface,
                            border=BorderStroke(1.dp,palette.outlineVariant.copy(alpha=0.55f))
                        ) {
                            Column(Modifier.fillMaxWidth().heightIn(min=220.dp)
                                .clickable(enabled=!vm.busy,onClickLabel=tapLabel,role=Role.Button) {
                                    vm.revealed=!vm.revealed
                                }.padding(22.dp),
                                horizontalAlignment=Alignment.CenterHorizontally,
                                verticalArrangement=Arrangement.spacedBy(12.dp,Alignment.CenterVertically)) {
                                Text(listOf(card.deck.title,card.topic).filter { it.isNotBlank() }.joinToString(" · "),
                                    style=MaterialTheme.typography.labelMedium,color=palette.onSurfaceVariant,
                                    textAlign=TextAlign.Center)
                                Text(card.front,style=MaterialTheme.typography.headlineMedium,textAlign=TextAlign.Center)
                                AnimatedVisibility(revealed,enter=fadeIn(tween(200)),exit=fadeOut(tween(120))) {
                                    Column(horizontalAlignment=Alignment.CenterHorizontally,
                                        verticalArrangement=Arrangement.spacedBy(10.dp)) {
                                        HorizontalDivider()
                                        Text(card.back,style=MaterialTheme.typography.titleLarge,textAlign=TextAlign.Center)
                                        if(card.example.isNotBlank()) Text(card.example,textAlign=TextAlign.Center)
                                    }
                                }
                                if(!revealed) Text(tapLabel,style=MaterialTheme.typography.labelMedium,
                                    color=palette.onSurfaceVariant,textAlign=TextAlign.Center)
                            }
                        }
                    }
                    AnimatedVisibility(revealed,enter=fadeIn(tween(200)),exit=fadeOut(tween(120))) {
                        Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text(labelResource(R.string.how_easily_did_you_recall_it),style=MaterialTheme.typography.labelLarge)
                            Grade.values().toList().chunked(4).forEach { pair ->
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                    pair.forEach { grade ->
                                        val plan = advance(card.schedule,grade,now)
                                        OutlinedButton({vm.rate(card,grade)},Modifier.weight(1f).heightIn(min=68.dp),
                                            contentPadding=PaddingValues(horizontal=2.dp,vertical=12.dp),shape=RoundedCornerShape(16.dp),enabled=!vm.busy) {
                                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                                Text(labelResource(when(grade) {
                                                    Grade.AGAIN -> R.string.again
                                                    Grade.HARD -> R.string.hard
                                                    Grade.GOOD -> R.string.good
                                                    Grade.EASY -> R.string.easy
                                                }),fontSize=12.sp)
                                                Text(intervalLabel(plan.due-now,LocalLabels.current.configuration.locales[0].language=="en"),style=MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                TextButton({ vm.waiting=emptyList(); vm.queue=emptyList() },enabled=!vm.busy) {
                    Text(labelResource(R.string.finish_session))
                }
            }
        }
    }
}
