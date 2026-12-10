package org.openreader.feature.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.openreader.core.model.FontFamilyType
import org.openreader.core.model.ReaderTheme
import org.openreader.core.model.ThemeType
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeSettingsPanel(
    theme: ReaderTheme,
    expandedLayout: Boolean,
    brightness: Float,
    onChange: (ReaderTheme) -> Unit,
    onBrightnessPreview: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Tema", style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeType.entries.forEach { type ->
                FilterChip(
                    selected = theme.type == type,
                    onClick = { onChange(theme.copy(type = type)) },
                    label = {
                        Text(
                            when (type) {
                                ThemeType.LIGHT -> "Claro"
                                ThemeType.SEPIA -> "Sepia"
                                ThemeType.NIGHT -> "Noche"
                            }
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Tipografía", style = MaterialTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FontFamilyType.entries.forEach { font ->
                FilterChip(
                    selected = theme.fontFamily == font,
                    onClick = { onChange(theme.copy(fontFamily = font)) },
                    label = {
                        Text(
                            when (font) {
                                FontFamilyType.SERIF -> "Serif"
                                FontFamilyType.SANS_SERIF -> "Sans"
                                FontFamilyType.MONOSPACE -> "Mono"
                                FontFamilyType.OPENDYSLEXIC -> "OpenDyslexic"
                            }
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Tamaño del texto", style = MaterialTheme.typography.titleSmall)
        Text("${theme.fontSizeSp} sp", style = MaterialTheme.typography.bodySmall)
        Slider(
            value = theme.fontSizeSp.toFloat(),
            onValueChange = { onChange(theme.copy(fontSizeSp = it.roundToInt())) },
            valueRange = ReaderTheme.MIN_FONT_SIZE_SP.toFloat()..ReaderTheme.MAX_FONT_SIZE_SP.toFloat()
        )
        Text("Interlineado", style = MaterialTheme.typography.titleSmall)
        Text("${"%.1f".format(theme.lineHeightMultiplier)}×", style = MaterialTheme.typography.bodySmall)
        Slider(
            value = theme.lineHeightMultiplier,
            onValueChange = { onChange(theme.copy(lineHeightMultiplier = it)) },
            valueRange = ReaderTheme.MIN_LINE_HEIGHT..ReaderTheme.MAX_LINE_HEIGHT
        )
        if (expandedLayout) {
            Text("Ancho de lectura", style = MaterialTheme.typography.titleSmall)
            Text("${theme.maxContainerWidthRem} rem", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = theme.maxContainerWidthRem.toFloat(),
                onValueChange = { onChange(theme.copy(maxContainerWidthRem = it.roundToInt())) },
                valueRange = ReaderTheme.MIN_WIDTH_REM.toFloat()..ReaderTheme.MAX_WIDTH_REM.toFloat()
            )
        }
        Text("Brillo", style = MaterialTheme.typography.titleSmall)
        val visibleBrightness = if (brightness < 0f) 0.6f else brightness
        Text(
            "${(visibleBrightness * 100).roundToInt()}%",
            style = MaterialTheme.typography.bodySmall
        )
        Slider(
            value = visibleBrightness,
            onValueChange = onBrightnessPreview,
            onValueChangeFinished = { onBrightnessChange(visibleBrightness) },
            valueRange = 0.05f..1f,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
    }
}
