package com.example.snowmap.ui.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.snowmap.data.model.MapBounds
import com.example.snowmap.data.model.MapLayer
import com.example.snowmap.data.model.MapRequest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM d, yyyy")

/** Everything that is not needed at a glance: area, day, units and the other maps. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsSheet(
    request: MapRequest,
    onArea: (MapBounds) -> Unit,
    onDate: (LocalDate) -> Unit,
    onMetric: (Boolean) -> Unit,
    onLayer: (MapLayer) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        OptionsContent(request, onArea, onDate, onMetric, onLayer)
    }
}

@Composable
fun OptionsContent(
    request: MapRequest,
    onArea: (MapBounds) -> Unit,
    onDate: (LocalDate) -> Unit,
    onMetric: (Boolean) -> Unit,
    onLayer: (MapLayer) -> Unit
) {
    var pickingDate by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val date = request.validTime?.toLocalDate()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp)
    ) {
        ChipSection("Go to") {
            FilterChip(false, { onArea(MapBounds.NORTHEAST) }, { Text("Northeast") })
            FilterChip(false, { onArea(MapBounds.CONUS_DEFAULT) }, { Text("Whole US") })
        }
        ChipSection("Day") {
            FilterChip(date == null, { onDate(today) }, { Text("Now") })
            FilterChip(
                date == today.minusDays(1),
                { onDate(today.minusDays(1)) },
                { Text("Yesterday") }
            )
            val other = date?.takeIf { it != today.minusDays(1) }
            FilterChip(
                other != null,
                { pickingDate = true },
                { Text(other?.format(DATE_FORMATTER) ?: "Pick a day") }
            )
        }
        ChipSection("Units") {
            FilterChip(!request.metric, { onMetric(false) }, { Text("Inches") })
            FilterChip(request.metric, { onMetric(true) }, { Text("Centimeters") })
        }
        ChipSection("Map") {
            MapLayer.entries.forEach { layer ->
                FilterChip(
                    layer == request.layer,
                    { onLayer(layer) },
                    { Text(layer.displayName) }
                )
            }
        }
    }

    if (pickingDate) {
        DayPicker(date ?: today, today, onDate) { pickingDate = false }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.ChipSection(title: String, chips: @Composable () -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 12.dp)
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(
    initial: LocalDate,
    today: LocalDate,
    onDate: (LocalDate) -> Unit,
    onClose: () -> Unit
) {
    // The picker counts days in UTC whatever the phone's time zone
    fun toMillis(day: LocalDate) = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    val state = rememberDatePickerState(
        initialSelectedDateMillis = toMillis(initial),
        yearRange = MapRequest.EARLIEST_DATE.year..today.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                utcTimeMillis in toMillis(MapRequest.EARLIEST_DATE)..toMillis(today)
        }
    )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let {
                    onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
                onClose()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    ) {
        DatePicker(state = state)
    }
}
