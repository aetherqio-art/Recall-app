package study.recall

import android.os.Bundle
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DateRange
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

@Composable internal fun appLocale(): Locale = LocalLabels.current.configuration.locales[0]

private fun fallback(dark: Boolean) = if (dark) darkColorScheme(
    primary=Color(0xFFD7BAFF), onPrimary=Color(0xFF102C51),
    background=Color(0xFF1D1427), surface=Color(0xFF241A31),
    onSurface=Color(0xFFECF1FA), onBackground=Color(0xFFECF1FA),
    secondaryContainer=Color(0xFF302F56), onSecondaryContainer=Color(0xFFE5E3FF)
) else lightColorScheme(
    primary=Color(0xFF6236D0), onPrimary=Color.White, background=Color(0xFFFAF4FF),
    surface=Color.White, onSurface=Color(0xFF181923), onBackground=Color(0xFF172944),
    secondaryContainer=Color(0xFFF1DEFF), onSecondaryContainer=Color(0xFF363399)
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
        val fill=Brush.linearGradient(listOf(
            androidx.compose.ui.graphics.lerp(color,LocalAccent.current.start,0.08f),
            androidx.compose.ui.graphics.lerp(color,LocalAccent.current.end,0.045f)))
        Column(Modifier.fillMaxWidth().background(fill).padding(18.dp), verticalArrangement=Arrangement.spacedBy(10.dp), content=body)
    }
}
@Composable fun Action(label: String, enabled: Boolean = true, onGradient: Boolean = false, onClick: () -> Unit) {
    val shape=RoundedCornerShape(16.dp)
    val fill=if(enabled && !onGradient) Modifier.background(LocalAccent.current.brush()) else Modifier
    Button(onClick,Modifier.fillMaxWidth().heightIn(min=52.dp).clip(shape).then(fill),
        enabled=enabled,shape=shape,colors=ButtonDefaults.buttonColors(
            containerColor=if(onGradient) Color(0xFFFFE6F4) else Color.Transparent,
            contentColor=if(onGradient) Color(0xFF481450) else Color.White,
            disabledContainerColor=palette.surfaceVariant)) {
        Text(label,fontWeight=FontWeight.SemiBold)
    }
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
    val accent=Accent.values()[vm.tab]
    CompositionLocalProvider(LocalAccent provides accent) {
    val headerOnGradient=vm.tab==2
    Scaffold(modifier=Modifier.background(ambientGradient(accent)),containerColor=Color.Transparent,
        contentColor=palette.onBackground, contentWindowInsets=WindowInsets.safeDrawing, topBar={
        if (browsing) Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal=14.dp,vertical=6.dp)
                .clip(RoundedCornerShape(18.dp))
                .then(if(headerOnGradient) Modifier.background(accent.brush()) else Modifier)
                .padding(start=14.dp,end=6.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.SpaceBetween
        ) {
            Text(if(vm.tab==2) labelResource(R.string.mini_quizzes) else sections[vm.tab],
                Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,
                color=if(headerOnGradient) Color.White else palette.onBackground)
            FilledTonalIconButton(openSettings,colors=IconButtonDefaults.filledTonalIconButtonColors(
                containerColor=if(headerOnGradient) Color.White.copy(alpha=0.17f) else palette.secondaryContainer,
                contentColor=if(headerOnGradient) Color.White else palette.onSecondaryContainer)) {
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
                            val indicator by animateColorAsState(
                                if(selected) palette.secondaryContainer else Color.Transparent,
                                tween(180),label="selected tab")
                            Surface(shape=RoundedCornerShape(12.dp),
                                color=if(selected) Color.Transparent else indicator,
                                contentColor=if(selected) Color.White else palette.onSurfaceVariant) {
                                Box(Modifier.size(46.dp,28.dp).then(if(selected)
                                    Modifier.background(Accent.values()[i].brush()) else Modifier),contentAlignment=Alignment.Center) {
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
        AnimatedContent(vm.tab,transitionSpec={ fadeIn(tween(160)) togetherWith fadeOut(tween(90)) },
            label="section") { section ->
            val scroll=rememberScrollState()
            LaunchedEffect(vm.queue?.firstOrNull()?.id,vm.queue!=null,vm.quiz!=null,vm.answers.size) { scroll.scrollTo(0) }
            Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(scroll).padding(16.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if (!vm.ready) CircularProgressIndicator() else when (section) {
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
    }
    if (vm.error.isNotEmpty()) AlertDialog(onDismissRequest={ vm.error="" }, title={ Text(labelResource(R.string.error)) },
        text={ Text(labelResource(R.string.save_error) + vm.error.removePrefix("Не удалось сохранить данные. ")) }, confirmButton={ TextButton({ vm.error="" }) { Text(labelResource(R.string.close)) } })
}
@Composable fun Today(vm: Session, cards: List<Flashcard>, now: Long) {
    val due = cards.filter { it.schedule.due <= now }.sortedBy { it.schedule.due }
    val queue = vm.queue
    BackHandler(queue != null && !vm.busy) { vm.queue = null }
    if (queue == null) {
        val dueByDeck=remember(due) { due.groupingBy { it.deck }.eachCount() }
        GradientPanel(accent=Accent.VIOLET) {
            Text(labelResource(R.string.cards_due),style=MaterialTheme.typography.titleMedium,color=Color.White)
            Text(due.size.toString(),style=MaterialTheme.typography.displayLarge,color=Color.White,fontWeight=FontWeight.Bold)
            if(due.isNotEmpty()) Action(labelResource(R.string.start_review),onGradient=true) { vm.startReview(due) }
        }
        if(LocalDecks.current.isNotEmpty()) Text(labelResource(R.string.by_deck),
            style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,color=palette.onBackground,
            modifier=Modifier.padding(top=6.dp))
        LocalDecks.current.forEach { deck ->
            Surface(onClick={vm.libraryDeck=deck.name;vm.tab=1},modifier=Modifier.fillMaxWidth(),
                shape=RoundedCornerShape(16.dp),color=palette.surface,
                border=BorderStroke(1.dp,palette.outlineVariant.copy(alpha=0.5f))) {
                Row(Modifier.fillMaxWidth().heightIn(min=64.dp).padding(horizontal=14.dp,vertical=8.dp),
                    horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    Surface(color=palette.secondaryContainer,shape=RoundedCornerShape(10.dp)) {
                        Box(Modifier.size(34.dp),contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.List,null,tint=palette.onSecondaryContainer,modifier=Modifier.size(18.dp))
                        }
                    }
                    Text(deck.title,Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                    Text((dueByDeck[deck] ?: 0).toString(),style=MaterialTheme.typography.titleMedium)
                    Icon(Icons.Default.KeyboardArrowRight,null,tint=palette.onSurfaceVariant)
                }
            }
        }
        if (cards.isEmpty()) Text(labelResource(R.string.add_your_first_card_in_the_cards_tab))
        val nextScheduled=cards.asSequence().map { it.schedule.due }.filter { it>now }.minOrNull()
        if(nextScheduled!=null) NextReview(nextScheduled,now)
    } else if (queue.isEmpty() && vm.waiting.isNotEmpty()) {
        Head(labelResource(R.string.waiting))
        NextReview(vm.waiting.minOf { it.schedule.due },now)
        Action(labelResource(R.string.finish_session)) { vm.waiting=emptyList(); vm.queue=emptyList() }
    } else if (queue.isEmpty()) {
        Head(labelResource(R.string.session_complete))
        Panel { Sub(labelResource(R.string.reviewed, vm.reviewed)) }
        NextReview(cards.minOfOrNull { it.schedule.due },now)
        Action(labelResource(R.string.back_to_today)) { vm.queue = null }
    }
}

@Composable
private fun NextReview(due: Long?,now: Long) {
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Surface(color=palette.secondaryContainer,shape=RoundedCornerShape(12.dp)) {
                Box(Modifier.size(40.dp),contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.DateRange,null,tint=palette.onSecondaryContainer)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(labelResource(R.string.next_review_title),color=palette.onSurfaceVariant,
                    style=MaterialTheme.typography.labelLarge)
                Text(nextLabel(due,now),color=palette.onSurface,style=MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private data class ReviewFace(val card: Flashcard,val revealed: Boolean)

@Composable
private fun ReviewCard(vm: Session, card: Flashcard, now: Long, modifier: Modifier) {
    val revealed=vm.revealed
    BoxWithConstraints(modifier.fillMaxSize()) {
        val availableHeight=maxHeight
        val scroll=rememberScrollState()
        LaunchedEffect(card.id,card.revision) { scroll.scrollTo(0) }
        Column {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll)
                .heightIn(min=availableHeight).padding(horizontal=20.dp,vertical=12.dp),
                horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.SpaceBetween) {
                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    val pending=vm.queue.orEmpty().size
                    Text(labelResource(R.string.card_of,vm.reviewed+1,vm.reviewed+pending),
                        style=MaterialTheme.typography.labelLarge,color=palette.onSurfaceVariant)
                    val reviewProgress by animateFloatAsState(
                        vm.reviewed.toFloat()/(vm.reviewed+pending),tween(240),label="review progress")
                    LinearProgressIndicator(progress={reviewProgress},
                        modifier=Modifier.fillMaxWidth(),color=ink,trackColor=palette.surfaceVariant)
                }
                Column(Modifier.fillMaxWidth().padding(vertical=20.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    AnimatedContent(
                        targetState=ReviewFace(card,revealed),
                        contentKey={ it.card.id to it.card.revision },
                        transitionSpec={
                            (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it/14 })
                                .togetherWith(fadeOut(tween(130)) + slideOutHorizontally(tween(130)) { -it/18 })
                                .using(SizeTransform(clip=false))
                        },label="next flashcard"
                    ) { face ->
                        val background by animateColorAsState(
                            if(face.revealed) Accent.PINK.start else Accent.VIOLET.start,
                            tween(200),label="review surface")
                        val tapLabel=labelResource(if(face.revealed) R.string.hide_card_answer else R.string.tap_card)
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape=RoundedCornerShape(24.dp),color=Color.Transparent,contentColor=Color.White,
                            border=BorderStroke(1.dp,palette.outlineVariant.copy(alpha=0.55f))
                        ) {
                            Column(Modifier.fillMaxWidth().heightIn(min=220.dp)
                                .background(Brush.linearGradient(listOf(background,Accent.BLUE.end)))
                                .clickable(enabled=!vm.busy && face.card==card,onClickLabel=tapLabel,role=Role.Button) {
                                    vm.revealed=!vm.revealed
                                }.padding(22.dp),
                                horizontalAlignment=Alignment.CenterHorizontally,
                                verticalArrangement=Arrangement.spacedBy(12.dp,Alignment.CenterVertically)) {
                                Text(listOf(face.card.deck.title,face.card.topic).filter { it.isNotBlank() }.joinToString(" · "),
                                    style=MaterialTheme.typography.labelMedium,color=Color.White,
                                    textAlign=TextAlign.Center)
                                Text(face.card.front,style=MaterialTheme.typography.headlineMedium,textAlign=TextAlign.Center)
                                AnimatedVisibility(face.revealed,enter=fadeIn(tween(200)),exit=fadeOut(tween(120))) {
                                    Column(horizontalAlignment=Alignment.CenterHorizontally,
                                        verticalArrangement=Arrangement.spacedBy(10.dp)) {
                                        HorizontalDivider(color=Color.White.copy(alpha=0.33f))
                                        Text(face.card.back,style=MaterialTheme.typography.titleLarge,textAlign=TextAlign.Center)
                                        if(face.card.example.isNotBlank()) Text(face.card.example,textAlign=TextAlign.Center)
                                    }
                                }
                                if(!face.revealed) Text(tapLabel,style=MaterialTheme.typography.labelMedium,
                                    color=Color.White,textAlign=TextAlign.Center)
                            }
                        }
                    }
                    AnimatedVisibility(revealed,enter=fadeIn(tween(200)) + expandVertically(tween(200)),exit=fadeOut(tween(100))) {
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
                                                Text(intervalLabel(plan.due-now,appLocale().language=="en"),style=MaterialTheme.typography.bodySmall)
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
