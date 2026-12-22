package com.drivepulse.app.ui.dashboard

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivepulse.app.data.local.DriveEvent
import com.drivepulse.app.data.local.DriveSession
import com.drivepulse.app.domain.RouteComparison
import com.drivepulse.app.domain.SafetyScoreCalculator
import com.drivepulse.app.ui.theme.AmberWarning
import com.drivepulse.app.ui.theme.CoralDanger
import com.drivepulse.app.ui.theme.CyanAccent
import com.drivepulse.app.ui.theme.EmeraldAccent
import com.drivepulse.app.ui.theme.ObsidianBg
import com.drivepulse.app.ui.theme.SlateBorder
import com.drivepulse.app.ui.theme.SlateSurface
import com.drivepulse.app.ui.theme.TextPrimary
import com.drivepulse.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    trip: DriveSession,
    events: List<DriveEvent>,
    routeComparison: RouteComparison?,
    onBack: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)

    val breakdown = SafetyScoreCalculator.calculateBreakdown(
        distanceKm = trip.distanceKm,
        harshBrakeCount = trip.harshBrakeCount,
        rapidAccelerationCount = trip.rapidAccelerationCount,
        screenDistractionCount = trip.screenDistractionCount
    )
    val rating = SafetyScoreCalculator.ratingFor(trip.safetyScore)
    val scoreColor = when {
        trip.safetyScore >= 80 -> EmeraldAccent
        trip.safetyScore >= 60 -> AmberWarning
        else -> CoralDanger
    }

    val dateFormatter = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault())
    val timeFormatter = SimpleDateFormat("h:mm a", Locale.getDefault())
    val titleText = trip.tripName.ifBlank { dateFormatter.format(Date(trip.startTimeMillis)) }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = { Text("Trip Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete trip",
                            tint = CoralDanger
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianBg,
                    titleContentColor = TextPrimary,
                    navigationIconContentColor = TextPrimary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(110.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(SlateBorder, 0f, 360f, false, style = stroke)
                                drawArc(
                                    color = scoreColor,
                                    startAngle = -90f,
                                    sweepAngle = (trip.safetyScore.coerceIn(0, 100) / 100f) * 360f,
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = trip.safetyScore.toString(),
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary
                                )
                                Text(text = "/ 100", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = titleText, style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${dateFormatter.format(Date(trip.startTimeMillis))} • ${timeFormatter.format(Date(trip.startTimeMillis))} – ${timeFormatter.format(Date(trip.endTimeMillis))}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = scoreColor.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = rating.label,
                                    color = scoreColor,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DetailMetricTile(
                            icon = Icons.Rounded.Route,
                            label = "Distance",
                            value = String.format(Locale.US, "%.1f km", trip.distanceKm),
                            tint = CyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricTile(
                            icon = Icons.Rounded.Schedule,
                            label = "Duration",
                            value = "${trip.durationMinutes} min",
                            tint = EmeraldAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DetailMetricTile(
                            icon = Icons.Rounded.Speed,
                            label = "Average Speed",
                            value = String.format(Locale.US, "%.1f km/h", trip.avgSpeedKmh),
                            tint = AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                        DetailMetricTile(
                            icon = Icons.Rounded.TrendingUp,
                            label = "Top Speed",
                            value = String.format(Locale.US, "%.1f km/h", trip.topSpeedKmh),
                            tint = CoralDanger,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (trip.movingSeconds > 0 || trip.stoppedSeconds > 0) {
                item {
                    TrafficSplitCard(
                        movingSeconds = trip.movingSeconds,
                        stoppedSeconds = trip.stoppedSeconds
                    )
                }
            }

            routeComparison?.let { comparison ->
                item {
                    RouteIntelligenceCard(
                        tripDurationMin = trip.durationMinutes,
                        comparison = comparison
                    )
                }
            }

            item {
                EventTimelineCard(events = events)
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(text = "Score Breakdown", style = MaterialTheme.typography.titleLarge)

                        BreakdownRow("Base Score", "Starting score", "+100", EmeraldAccent)
                        BreakdownRow(
                            "Harsh Brakes",
                            "${trip.harshBrakeCount} events (-5 / 10 km)",
                            formatDeduction(breakdown.harshBrakeDeduction),
                            if (trip.harshBrakeCount > 0) CoralDanger else TextSecondary
                        )
                        BreakdownRow(
                            "Rapid Accelerations",
                            "${trip.rapidAccelerationCount} events (-3 / 10 km)",
                            formatDeduction(breakdown.rapidAccelDeduction),
                            if (trip.rapidAccelerationCount > 0) AmberWarning else TextSecondary
                        )
                        BreakdownRow(
                            "Screen Unlocks (>15 km/h)",
                            "${trip.screenDistractionCount} events (-2 each)",
                            formatDeduction(breakdown.distractionDeduction),
                            if (trip.screenDistractionCount > 0) AmberWarning else TextSecondary
                        )

                        HorizontalDivider(color = SlateBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = "Final Safety Score", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${trip.safetyScore} / 100",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = scoreColor
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = CyanAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(text = "Driving Insight", style = MaterialTheme.typography.titleMedium)
                            Text(text = buildCoachingTip(trip), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteIntelligenceCard(
    tripDurationMin: Int,
    comparison: RouteComparison
) {
    val deltaText = when {
        comparison.durationDeltaMinutes > 0 -> "+${comparison.durationDeltaMinutes} min slower than avg"
        comparison.durationDeltaMinutes < 0 -> "${-comparison.durationDeltaMinutes} min faster than avg"
        else -> "Right on your route average"
    }
    val deltaColor = when {
        comparison.durationDeltaMinutes > 2 -> AmberWarning
        comparison.durationDeltaMinutes < 0 -> EmeraldAccent
        else -> CyanAccent
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CompareArrows,
                    contentDescription = null,
                    tint = CyanAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Route Intelligence (${comparison.tripCount} drives)",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Text(
                text = "$tripDurationMin min today vs. ${comparison.avgDurationMinutes} min avg • $deltaText",
                color = deltaColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Avg Speed: ${String.format(Locale.US, "%.0f km/h", comparison.avgSpeedKmh)}",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = "Avg Stopped: ${comparison.avgStoppedMinutes}m",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = "Avg Score: ${comparison.avgSafetyScore}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun EventTimelineCard(events: List<DriveEvent>) {
    val context = LocalContext.current
    val timeFmt = SimpleDateFormat("h:mm:ss a", Locale.getDefault())
    val hasAnyLocation = events.any { it.latitude != null && it.longitude != null }

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Driving Event Timeline",
                    style = MaterialTheme.typography.titleLarge
                )
                if (hasAnyLocation) {
                    Text(
                        text = "Tap any event with a pin to open its location in Google Maps",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            if (events.isEmpty()) {
                Text(
                    text = "Clean drive — no harsh braking, rapid acceleration, or screen-unlock events recorded.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                events.forEach { ev ->
                    val (label, dotColor, detail) = when (ev.eventType) {
                        "HARSH_BRAKE" -> Triple(
                            "Harsh Brake",
                            CoralDanger,
                            String.format(
                                Locale.US,
                                "%.0f → %.0f km/h (%.1f m/s²)",
                                ev.speedBeforeKmh,
                                ev.speedAfterKmh,
                                ev.deltaMps2
                            )
                        )
                        "RAPID_ACCEL" -> Triple(
                            "Rapid Acceleration",
                            AmberWarning,
                            String.format(
                                Locale.US,
                                "%.0f → %.0f km/h (+%.1f m/s²)",
                                ev.speedBeforeKmh,
                                ev.speedAfterKmh,
                                ev.deltaMps2
                            )
                        )
                        else -> Triple(
                            "Screen Unlock",
                            CyanAccent,
                            String.format(Locale.US, "Phone unlocked at %.0f km/h", ev.speedAfterKmh)
                        )
                    }

                    val lat = ev.latitude
                    val lng = ev.longitude
                    val hasLocation = lat != null && lng != null
                    val timeLabel = timeFmt.format(Date(ev.timestampMillis))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .then(
                                if (hasLocation) {
                                    Modifier.clickable {
                                        openEventInMaps(
                                            context = context,
                                            lat = lat,
                                            lng = lng,
                                            label = "$label ($timeLabel)"
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = label, style = MaterialTheme.typography.titleMedium)
                            Text(text = detail, style = MaterialTheme.typography.labelMedium)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                            if (hasLocation) {
                                Icon(
                                    imageVector = Icons.Rounded.Place,
                                    contentDescription = "Open in Google Maps",
                                    tint = CyanAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openEventInMaps(
    context: Context,
    lat: Double,
    lng: Double,
    label: String
) {
    val encodedLabel = Uri.encode(label)
    val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
    val googleMapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    try {
        context.startActivity(googleMapsIntent)
        return
    } catch (_: ActivityNotFoundException) {
        // Fallback to any installed maps app
    }

    val genericMapsIntent = Intent(Intent.ACTION_VIEW, geoUri)
    try {
        context.startActivity(genericMapsIntent)
        return
    } catch (_: ActivityNotFoundException) {
        // Fallback to web maps
    }

    val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lng")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No maps app available", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun TrafficSplitCard(
    movingSeconds: Int,
    stoppedSeconds: Int
) {
    val total = (movingSeconds + stoppedSeconds).coerceAtLeast(1)
    val movingFraction = (movingSeconds.toFloat() / total).coerceIn(0.05f, 0.95f)
    val stoppedPct = ((stoppedSeconds.toFloat() / total) * 100f).roundToInt()

    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Moving vs. Traffic Time", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "$stoppedPct% stopped",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberWarning
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
            ) {
                Box(
                    modifier = Modifier
                        .weight(movingFraction)
                        .fillMaxHeight()
                        .background(EmeraldAccent)
                )
                Box(
                    modifier = Modifier
                        .weight(1f - movingFraction)
                        .fillMaxHeight()
                        .background(AmberWarning)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Moving", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = formatDurationSeconds(movingSeconds),
                        fontWeight = FontWeight.Bold,
                        color = EmeraldAccent
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "Stopped / Traffic", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = formatDurationSeconds(stoppedSeconds),
                        fontWeight = FontWeight.Bold,
                        color = AmberWarning
                    )
                }
            }
        }
    }
}

private fun formatDurationSeconds(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
}

@Composable
private fun DetailMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SlateSurface),
        border = BorderStroke(1.dp, SlateBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun BreakdownRow(
    label: String,
    detail: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(text = detail, style = MaterialTheme.typography.labelMedium)
        }
        Text(text = value, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = valueColor)
    }
}

private fun formatDeduction(points: Float): String {
    return if (points <= 0.05f) "0" else String.format(Locale.US, "-%.1f", points)
}

private fun buildCoachingTip(trip: DriveSession): String = when {
    trip.safetyScore >= 92 ->
        "Great smooth driving on this trip—steady pace, controlled braking, and strong road focus."
    trip.screenDistractionCount > 0 ->
        "Keeping your phone locked while above 15 km/h is the fastest way to boost your score and stay focused."
    trip.harshBrakeCount >= trip.rapidAccelerationCount && trip.harshBrakeCount > 0 ->
        "Leaving a little extra following distance lets you coast early and avoid sudden braking deductions."
    trip.rapidAccelerationCount > 0 ->
        "Easing onto the throttle from stops improves both your safety score and fuel efficiency."
    else ->
        "Solid drive overall. Keep maintaining smooth speed transitions for consistent 90+ scores."
}
