package com.depthclock.wallpaper.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.depthclock.wallpaper.data.local.AppSettings
import com.depthclock.wallpaper.data.weather.CitySearchResult
import com.depthclock.wallpaper.data.weather.OpenMeteoClient
import com.depthclock.wallpaper.domain.model.FpsMode
import com.depthclock.wallpaper.ui.theme.AccentCyan
import com.depthclock.wallpaper.ui.theme.GlassToggleRow
import com.depthclock.wallpaper.ui.theme.ObsidianSurface
import com.depthclock.wallpaper.ui.theme.SectionTitle
import com.depthclock.wallpaper.ui.theme.TextPrimary
import com.depthclock.wallpaper.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    weatherClient: OpenMeteoClient,
    onDismiss: () -> Unit,
    onSelectFpsMode: (FpsMode) -> Unit,
    onSelectWeatherCity: (CitySearchResult) -> Unit,
    onToggleFahrenheit: (Boolean) -> Unit,
    onToggleFollowSystemTheme: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var cityQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<CitySearchResult>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Engine & Global Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            SectionTitle("Battery & Frame Rate")
            FpsMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFpsMode(mode) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = settings.fpsMode == mode,
                        onClick = { onSelectFpsMode(mode) },
                        colors = RadioButtonDefaults.colors(selectedColor = AccentCyan)
                    )
                    Column(modifier = Modifier.padding(start = 6.dp)) {
                        Text(mode.displayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(mode.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0x22FFFFFF))

            SectionTitle("Weather Complication (Open-Meteo Keyless)")
            Text(
                "Current city: ${settings.weatherCity}",
                style = MaterialTheme.typography.bodySmall,
                color = AccentCyan
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = cityQuery,
                    onValueChange = { cityQuery = it },
                    placeholder = { Text("Search city (e.g. Tokyo, London)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        scope.launch {
                            searching = true
                            searchResults = weatherClient.searchCities(cityQuery)
                            searching = false
                        }
                    },
                    enabled = !searching && cityQuery.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color(0xFF031522))
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search")
                }
            }

            if (searchResults.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                searchResults.forEach { result ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectWeatherCity(result)
                                searchResults = emptyList()
                                cityQuery = ""
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(result.displayLabel, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text("Select", style = MaterialTheme.typography.labelMedium, color = AccentCyan)
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            GlassToggleRow(
                label = "Use Fahrenheit (°F)",
                subtitle = "Switch between Celsius and Fahrenheit for weather",
                checked = settings.weatherUseFahrenheit,
                onCheckedChange = onToggleFahrenheit
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = Color(0x22FFFFFF))

            SectionTitle("App Appearance")
            GlassToggleRow(
                label = "Follow System Theme",
                subtitle = "Default is sleek dark-first glassmorphic UI",
                checked = settings.followSystemTheme,
                onCheckedChange = onToggleFollowSystemTheme
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
