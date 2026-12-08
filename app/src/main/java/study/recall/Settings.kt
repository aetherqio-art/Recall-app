package study.recall

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Modifier

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun Settings(dark: Boolean, language: String, changeMode: (Boolean)->Unit,
             changeLanguage: (String)->Unit, close: ()->Unit) {
    val modeLabel = labelResource(R.string.night_mode)
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surface) {
            Column(Modifier.background(ambientGradient(Accent.PINK)).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement=Arrangement.spacedBy(18.dp)) {
                GradientPanel(accent=Accent.PINK) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
                        verticalAlignment=Alignment.CenterVertically) {
                        Text(labelResource(R.string.settings),style=MaterialTheme.typography.headlineSmall)
                        TextButton(close,colors=ButtonDefaults.textButtonColors(contentColor=Color.White)) { Text(labelResource(R.string.done)) }
                    }
                }
                Panel(palette.surfaceContainer) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.SpaceBetween) {
                        Sub(labelResource(R.string.night_mode))
                        Switch(dark,changeMode,modifier=Modifier.semantics { contentDescription = modeLabel })
                    }
                    HorizontalDivider()
                    Sub(labelResource(R.string.app_language))
                    Choices(listOf(labelResource(R.string.russian),"English"),if(language=="ru") 0 else 1) {
                        changeLanguage(if(it==0) "ru" else "en")
                    }
                    HorizontalDivider()
                    Sub(labelResource(R.string.author))
                    Text("@bezostanovvk")
                }
            }
        }
    }
}
