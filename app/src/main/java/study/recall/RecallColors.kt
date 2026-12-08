package study.recall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

internal enum class Accent(val start: Color, val end: Color) {
    VIOLET(Color(0xFF6236D0), Color(0xFFA52577)),
    BLUE(Color(0xFF304AC4), Color(0xFF6434B8)),
    PINK(Color(0xFFA52476), Color(0xFF6D32C0)),
    TEAL(Color(0xFF006B70), Color(0xFF244CA9))
}

internal val LocalAccent=staticCompositionLocalOf { Accent.VIOLET }

internal fun Accent.brush()=Brush.linearGradient(listOf(start,end))

@Composable
internal fun ambientGradient(accent: Accent): Brush {
    val base=palette.background
    val strength=if(base.luminance()<0.3f) 0.19f else 0.11f
    return Brush.verticalGradient(listOf(
        androidx.compose.ui.graphics.lerp(base,accent.start,strength),
        base,
        androidx.compose.ui.graphics.lerp(base,accent.end,strength*0.8f)
    ))
}

@Composable
internal fun GradientPanel(
    modifier: Modifier=Modifier.fillMaxWidth(),
    accent: Accent=LocalAccent.current,
    body: @Composable ColumnScope.()->Unit
) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(accent.brush()).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        CompositionLocalProvider(LocalContentColor provides Color.White) { body() }
    }
}
