package study.recall

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val chartDate=DateTimeFormatter.ofPattern("dd.MM")

@Composable
fun Progress(history: List<Attempt>,now: Long) {
    val decks=LocalDecks.current
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var period by rememberSaveable { mutableIntStateOf(0) }
    Surface(color=palette.surface,shape=RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().selectableGroup().padding(4.dp),
            horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            listOf(labelResource(R.string.seven_days),labelResource(R.string.days)).forEachIndexed { index,label ->
                val selected=index==period
                Surface(Modifier.weight(1f),color=if(selected) palette.secondaryContainer else palette.surface,
                    contentColor=if(selected) palette.onSecondaryContainer else palette.onSurfaceVariant,
                    shape=RoundedCornerShape(12.dp)) {
                    Box(Modifier.selectable(selected,role=Role.Tab) { period=index }.heightIn(min=48.dp),
                        contentAlignment=Alignment.Center) { Text(label,style=MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }
    if(decks.isNotEmpty()) {
        Choices(listOf(labelResource(R.string.all))+decks.map { it.title },
            decks.indexOfFirst { it.name==filter }+1) { filter=decks.getOrNull(it-1)?.name }
    }
    val zone=ZoneId.systemDefault()
    val today=Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val days=if(period==0) 7 else 30
    val dates=remember(today,days) { (days-1 downTo 0).map { today.minusDays(it.toLong()) } }
    val byDay=remember(history,filter,dates,zone) {
        history.filter { filter==null || it.deck.name==filter }
            .groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
            .filterKeys { it in dates }
    }
    val events=byDay.values.flatten()
    if(events.isEmpty()) {
        GradientPanel(accent=Accent.TEAL) { Sub(labelResource(R.string.progress_empty_title))
            Text(labelResource(R.string.progress_empty_body)) }
        return
    }
    val reviewCount=events.count { !it.quiz }
    val quizAnswers=events.filter { it.quiz }
    val accuracy=quizAnswers.accuracy()
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        ProgressMetric(Modifier.weight(1f),labelResource(R.string.total_reviews),reviewCount.toString(),Accent.TEAL)
        ProgressMetric(Modifier.weight(1f),labelResource(R.string.quiz_accuracy),
            accuracy?.let { "$it%" } ?: "—",Accent.BLUE)
    }
    if(reviewCount>0) ProgressChart(labelResource(R.string.reviews_per_day),dates,
        dates.map { byDay[it].orEmpty().count { event->!event.quiz } },false)
    if(quizAnswers.isNotEmpty()) ProgressChart(labelResource(R.string.quiz_accuracy),dates,
        dates.map { byDay[it].orEmpty().filter { event->event.quiz }.accuracy() },true,
        labelResource(R.string.correct_of,quizAnswers.count { !it.weak },quizAnswers.size))
    WeakTopics(events)
}

private fun List<Attempt>.accuracy(): Int? =
    if(isEmpty()) null else (100.0*count { !it.weak }/size).roundToInt()

@Composable
private fun ProgressMetric(modifier: Modifier,title: String,value: String,accent: Accent) {
    Surface(modifier,shape=RoundedCornerShape(16.dp),color=palette.surface,contentColor=palette.onSurface) {
        Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Box(Modifier.fillMaxWidth().height(5.dp).background(accent.brush()))
            Column(Modifier.padding(horizontal=14.dp,vertical=10.dp)) {
                Text(value,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                Text(title,style=MaterialTheme.typography.labelLarge,color=palette.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ProgressChart(title: String,dates: List<LocalDate>,values: List<Int?>,
                          percent: Boolean,summary: String?=null) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val accent=if(percent) Accent.BLUE else Accent.TEAL
    val maximum=if(percent) 100 else (values.filterNotNull().maxOrNull() ?: 1).coerceAtLeast(1)
    Panel {
        Sub(title)
        if(summary!=null) Text(summary,style=MaterialTheme.typography.bodySmall,color=palette.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().height(76.dp),horizontalArrangement=Arrangement.spacedBy(if(dates.size==7) 8.dp else 2.dp)) {
            dates.forEachIndexed { index,date->
                val value=values[index]
                val description="${date.format(chartDate)} · "+when {
                    value==null -> labelResource(R.string.no_data)
                    percent -> "$value%"
                    else -> value.toString()
                }
                Box(Modifier.weight(1f).fillMaxHeight()
                    .background(palette.surfaceVariant.copy(alpha=0.55f),RoundedCornerShape(5.dp))
                    .semantics { contentDescription=description },contentAlignment=Alignment.BottomCenter) {
                    if(value!=null) Box(Modifier.fillMaxWidth()
                        .height(if(value==0) 2.dp else (76f*value/maximum).dp.coerceAtLeast(2.dp))
                        .background(accent.brush(),RoundedCornerShape(5.dp)))
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            listOf(dates.first(),dates[dates.lastIndex/2],dates.last()).forEach { date->
                Text(date.format(chartDate),style=MaterialTheme.typography.labelSmall,color=palette.onSurfaceVariant)
            }
        }
        if(percent && values.any { it==null }) Text(labelResource(R.string.no_answers_that_day),
            style=MaterialTheme.typography.bodySmall,color=palette.onSurfaceVariant)
        val arrowRotation by animateFloatAsState(if(expanded) 180f else 0f,tween(180),label="daily chevron")
        OutlinedButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth(),
            shape=RoundedCornerShape(12.dp)) {
            Text(labelResource(if(expanded) R.string.hide_daily_results else R.string.daily_results),
                Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
            Icon(Icons.Default.KeyboardArrowDown,null,Modifier.rotate(arrowRotation))
        }
        AnimatedVisibility(
            visible=expanded,
            enter=expandVertically(tween(220)) + fadeIn(tween(180)),
            exit=shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                val activeDays=values.count { if(percent) it!=null else (it ?: 0)>0 }
                Text(labelResource(R.string.active_days,activeDays,dates.size),
                    style=MaterialTheme.typography.labelLarge,color=palette.onSurfaceVariant,
                    modifier=Modifier.padding(top=4.dp,bottom=2.dp))
                val locale=appLocale()
                val weekdayFormat=remember(locale) { DateTimeFormatter.ofPattern("EEE, dd.MM",locale) }
                dates.indices.reversed().forEach { index ->
                    val date=dates[index]
                    DailyResult(
                        if(index==dates.lastIndex) labelResource(R.string.today_with_date,date.format(chartDate))
                        else date.format(weekdayFormat),
                        values[index],maximum,percent,accent,highlight=index==dates.lastIndex
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyResult(date: String,value: Int?,maximum: Int,percent: Boolean,accent: Accent,highlight: Boolean) {
    val hasActivity=if(percent) value!=null else (value ?: 0)>0
    val number=when {
        value==null -> labelResource(R.string.no_data)
        percent -> "$value%"
        else -> value.toString()
    }
    val trackShape=RoundedCornerShape(8.dp)
    Surface(
        modifier=Modifier.fillMaxWidth(),
        color=if(highlight) palette.secondaryContainer else palette.surfaceVariant.copy(alpha=0.44f),
        contentColor=if(highlight) palette.onSecondaryContainer else palette.onSurface,
        shape=RoundedCornerShape(12.dp)
    ) {
        Row(Modifier.padding(horizontal=12.dp,vertical=9.dp),
            horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(date,style=MaterialTheme.typography.labelLarge)
                Box(Modifier.fillMaxWidth().height(5.dp).background(
                    palette.outlineVariant.copy(alpha=0.5f),trackShape).clearAndSetSemantics {}) {
                    if(value!=null && value>0) {
                        Box(Modifier.fillMaxWidth((value.toFloat()/maximum).coerceIn(0f,1f))
                            .fillMaxHeight().background(accent.brush(),trackShape))
                    }
                }
            }
            Surface(shape=RoundedCornerShape(8.dp),
                color=if(hasActivity) palette.surface else androidx.compose.ui.graphics.Color.Transparent,
                contentColor=if(hasActivity) palette.onSurface else palette.onSurfaceVariant) {
                Text(number,modifier=Modifier.padding(horizontal=8.dp,vertical=4.dp),
                    style=if(hasActivity) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                    fontWeight=if(hasActivity) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
