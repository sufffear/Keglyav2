package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalVelarisPalette
import com.example.ui.theme.VelarisPalette
import com.example.ui.theme.VelarisThemeId
import com.example.ui.theme.paletteForTheme

@Composable
internal fun AppearanceSettingsScreen(
    selectedTheme: VelarisThemeId,
    onThemeChange: (VelarisThemeId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("appearance_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Оформление",
            onBack = onBack,
        )
        SettingsGroup(title = "Цветовая тема") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val columns = if (isCompactSettingsLayout()) 1 else 2
                VelarisThemeId.entries.chunked(columns).forEach { rowThemes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowThemes.forEach { theme ->
                            ThemeOptionCard(
                                theme = theme,
                                selected = theme == selectedTheme,
                                onClick = { onThemeChange(theme) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowThemes.size < columns) {
                            repeat(columns - rowThemes.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        SettingsNote(
            text = "Тема применяется сразу и сохраняется на устройстве.",
        )
    }
}

@Composable
private fun ThemeOptionCard(
    theme: VelarisThemeId,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val previewPalette = remember(theme) { paletteForTheme(theme) }
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("theme_option_${theme.id}"),
        shape = shape,
        color = if (selected) palette.selectedContainer else palette.surfaceElevated,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) palette.selectedBorder else palette.outline.copy(alpha = 0.26f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ThemeMiniPreview(
                preview = previewPalette,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_preview_${theme.id}"),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = palette.primaryAccent,
                        unselectedColor = palette.textSecondary,
                    ),
                    modifier = Modifier.size(28.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = theme.titleRu.substringBefore(" ("),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ThemeMiniPreview(
    preview: VelarisPalette,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(86.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                Brush.verticalGradient(
                    listOf(preview.backgroundTop, preview.backgroundBottom),
                ),
            )
            .padding(9.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(30.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(preview.textPrimary.copy(alpha = 0.78f)),
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(preview.primaryAccent),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .border(4.dp, preview.primaryAccent, CircleShape),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(preview.textSecondary.copy(alpha = 0.65f)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(preview.textSecondary.copy(alpha = 0.42f)),
                    )
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(preview.buttonGradientStart),
                    )
                }
            }
        }
    }
}
