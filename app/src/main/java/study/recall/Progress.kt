package study.recall

import androidx.compose.foundation.background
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
    Choices(listOf(labelResource(R.string.seven_days),labelResource(R.string.days)),period) { period=it }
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
        Panel(palette.secondaryContainer) { Sub(labelResource(R.string.progress_empty_title))
            Text(labelResource(R.string.progress_empty_body)) }
        return
    }
    val reviewCount=events.count { !it.quiz }
    val quizAnswers=events.filter { it.quiz }
    val accuracy=quizAnswers.accuracy()
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        ProgressMetric(Modifier.weight(1f),labelResource(R.string.total_reviews),reviewCount.toString())
        ProgressMetric(Modifier.weight(1f),labelResource(R.string.quiz_accuracy),
            accuracy?.let { "$it%" } ?: "—")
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
private fun ProgressMetric(modifier: Modifier,title: String,value: String) {
    Surface(modifier,shape=RoundedCornerShape(16.dp),color=palette.secondaryContainer,
        contentColor=palette.onSecondaryContainer) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(value,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
            Text(title,style=MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ProgressChart(title: String,dates: List<LocalDate>,values: List<Int?>,
                          percent: Boolean,summary: String?=null) {
    var expanded by rememberSaveable { mutableStateOf(false) }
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
                        .background(ink,RoundedCornerShape(5.dp)))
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
        TextButton({expanded=!expanded}) { Text(labelResource(if(expanded) R.string.hide_daily_results else R.string.daily_results)) }
        if(expanded) dates.indices.reversed().forEach { index->
            val value=values[index]
            HorizontalDivider(color=palette.outlineVariant.copy(alpha=0.45f))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                Text(dates[index].format(chartDate))
                Text(if(value==null) labelResource(R.string.no_data) else if(percent) "$value%" else value.toString())
            }
        }
    }
}
