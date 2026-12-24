package com.workup.app.ui.kinetic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workup.app.domain.ActivityType
import com.workup.app.domain.CumulativeProgress
import com.workup.app.domain.DistanceUnit
import com.workup.app.domain.MuscleGroup
import com.workup.app.domain.PeriodBucket
import com.workup.app.domain.ProgressCalculator
import com.workup.app.domain.SessionPulsePoint
import com.workup.app.domain.WeightUnit
import com.workup.app.ui.theme.LocalAnimationsEnabled
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 2000s Cockpit Telemetry Deck (inspired by gamelib .r8-on-ring, .r2-gauge[data-seg], and .r2-lamps):
 * Concentric segmented orbital dial + 3 stepped LED equalizer channels + hardware status lamps.
 * Purely cumulative — never displays streaks, penalties, or negative inactivity indicators.
 */
@Composable
fun OrbitalTelemetryDeck(
  progress: CumulativeProgress,
  distanceUnit: DistanceUnit,
  weightUnit: WeightUnit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current

  val totalMovementSessions = progress.walkingSessionCount +
    progress.resistanceSessionCount +
    progress.mobilitySessionCount
  val totalMovementSec = progress.totalWalkingSeconds +
    progress.totalResistanceSeconds +
    progress.totalMobilitySeconds

  val reveal = remember { Animatable(if (animationsEnabled) 0f else 1f) }
  LaunchedEffect(totalMovementSessions, animationsEnabled) {
    if (!animationsEnabled) {
      reveal.snapTo(1f)
    } else {
      reveal.snapTo(0f)
      reveal.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 240f))
    }
  }

  val sweepDeg = if (animationsEnabled) {
    val inf = rememberInfiniteTransition(label = "orbitalSweep")
    inf.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 12_000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "sweepAngle",
    ).value
  } else {
    45f
  }

  val denom = totalMovementSessions.coerceAtLeast(1).toFloat()
  val walkFrac = progress.walkingSessionCount / denom
  val liftFrac = progress.resistanceSessionCount / denom
  val flowFrac = progress.mobilitySessionCount / denom

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Left: Concentric Segmented Orbital Tachometer Dial
      Box(
        modifier = Modifier.size(124.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cx = size.width / 2f
          val cy = size.height / 2f
          val outerR = size.minDimension * 0.47f
          val arcR = size.minDimension * 0.36f
          val innerR = size.minDimension * 0.25f

          // Outer architectural hairline ring + 36 mechanical graduation ticks
          drawCircle(
            color = palette.onInk2.copy(alpha = 0.32f),
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx()),
          )
          for (i in 0 until 36) {
            val angle = (i * 10.0 - 90.0) * PI / 180.0
            val major = i % 3 == 0
            val tickLen = if (major) 5.5.dp.toPx() else 2.8.dp.toPx()
            val startR = outerR - tickLen
            drawLine(
              color = palette.onInk2.copy(alpha = if (major) 0.72f else 0.3f),
              start = Offset(cx + (cos(angle) * startR).toFloat(), cy + (sin(angle) * startR).toFloat()),
              end = Offset(cx + (cos(angle) * outerR).toFloat(), cy + (sin(angle) * outerR).toFloat()),
              strokeWidth = if (major) 1.4.dp.toPx() else 0.9.dp.toPx(),
            )
          }

          // Orbiting reticle pip on outer ring
          val blipRad = (sweepDeg - 90f) * (PI / 180.0)
          drawCircle(
            color = palette.vizWalkOnInk,
            radius = 2.8.dp.toPx(),
            center = Offset(
              cx + (cos(blipRad) * outerR).toFloat(),
              cy + (sin(blipRad) * outerR).toFloat(),
            ),
          )

          // Inner hairline ring
          drawCircle(
            color = palette.onInk2.copy(alpha = 0.24f),
            radius = innerR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx()),
          )

          // Segmented 24-block LED ring
          val segCount = 24
          val segStep = 360f / segCount
          val segSweep = segStep * 0.68f
          val arcStroke = 9.dp.toPx()
          val arcTopLeft = Offset(cx - arcR, cy - arcR)
          val arcSize = Size(arcR * 2f, arcR * 2f)

          if (totalMovementSessions == 0) {
            for (s in 0 until segCount) {
              drawArc(
                color = palette.onInk2.copy(alpha = if (s % 2 == 0) 0.28f else 0.14f),
                startAngle = -90f + s * segStep,
                sweepAngle = segSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = arcStroke, cap = StrokeCap.Butt),
              )
            }
          } else {
            val activeSegs = (segCount * reveal.value).roundToInt().coerceIn(0, segCount)
            val walkSegs = (walkFrac * segCount).roundToInt()
            val liftSegs = (liftFrac * segCount).roundToInt()
            for (s in 0 until segCount) {
              val segColor = when {
                s >= activeSegs -> palette.onInk2.copy(alpha = 0.16f)
                s < walkSegs -> palette.vizWalkOnInk
                s < walkSegs + liftSegs -> palette.vizLiftOnInk
                else -> palette.vizFlowOnInk
              }
              drawArc(
                color = segColor,
                startAngle = -90f + s * segStep,
                sweepAngle = segSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = arcStroke, cap = StrokeCap.Butt),
              )
            }
          }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = totalMovementSessions.toString(),
            fontFamily = WorkupFonts.Anton,
            fontStyle = FontStyle.Italic,
            fontSize = 30.sp,
            lineHeight = 30.sp,
            color = palette.onInk,
          )
          Text(
            text = "MOVED",
            fontFamily = WorkupFonts.JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            letterSpacing = 1.sp,
            color = palette.onInk2,
          )
        }
      }

      // Right: 3 Skewed Stepped LED Equalizer Meters
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        InkChannelMeter(
          code = "WALK",
          summary = "${ProgressCalculator.formatDuration(progress.totalWalkingSeconds)} • ${
            ProgressCalculator.formatDistance(progress.totalWalkingDistanceKm, distanceUnit)
          }",
          fraction = if (totalMovementSessions == 0) 0f else walkFrac * reveal.value,
          fillColor = palette.vizWalkOnInk,
        )
        InkChannelMeter(
          code = "LIFT",
          summary = "${progress.totalSets} sets • ${
            ProgressCalculator.formatWeight(progress.totalWeightLiftedKg, weightUnit)
          }",
          fraction = if (totalMovementSessions == 0) 0f else liftFrac * reveal.value,
          fillColor = palette.vizLiftOnInk,
        )
        InkChannelMeter(
          code = "FLOW",
          summary = "${ProgressCalculator.formatDuration(progress.totalMobilitySeconds)} • ${progress.mobilitySessionCount}x",
          fraction = if (totalMovementSessions == 0) 0f else flowFrac * reveal.value,
          fillColor = palette.vizFlowOnInk,
        )
      }
    }

    // Bottom Hardware Status Lamp Strip (.r2-lamps) + Cumulative Time Readout
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        HardwareLamp("WALK", progress.walkingSessionCount > 0, palette.vizWalkOnInk)
        HardwareLamp("LIFT", progress.resistanceSessionCount > 0, palette.vizLiftOnInk)
        HardwareLamp("FLOW", progress.mobilitySessionCount > 0, palette.vizFlowOnInk)
        HardwareLamp("REST ${progress.restEntryCount}", progress.restEntryCount > 0, palette.onInk)
      }
      Text(
        text = ProgressCalculator.formatDuration(totalMovementSec).uppercase(),
        fontFamily = WorkupFonts.JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        color = palette.inkHighlight,
      )
    }
  }
}

@Composable
private fun InkChannelMeter(
  code: String,
  summary: String,
  fraction: Float,
  fillColor: Color,
) {
  val palette = LocalKineticPalette.current
  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = code,
        fontFamily = WorkupFonts.Anton,
        fontSize = 12.sp,
        letterSpacing = 0.8.sp,
        color = fillColor,
      )
      Text(
        text = summary,
        fontFamily = WorkupFonts.JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        color = palette.onInk,
        maxLines = 1,
      )
    }
    // Skewed 12-segment LED equalizer bar
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(9.dp),
    ) {
      val slant = 4.dp.toPx()
      val segCount = 12
      val gap = 2.dp.toPx()
      val usableW = (size.width - slant - gap * (segCount - 1)).coerceAtLeast(1f)
      val segW = usableW / segCount
      val litCount = (fraction.coerceIn(0f, 1f) * segCount).roundToInt()

      for (i in 0 until segCount) {
        val x0 = i * (segW + gap)
        val p = Path().apply {
          moveTo(x0 + slant, 0f)
          lineTo(x0 + slant + segW, 0f)
          lineTo(x0 + segW, size.height)
          lineTo(x0, size.height)
          close()
        }
        drawPath(
          path = p,
          color = if (i < litCount) fillColor else palette.onInk2.copy(alpha = 0.2f),
        )
      }
    }
  }
}

@Composable
private fun HardwareLamp(
  label: String,
  lit: Boolean,
  activeColor: Color,
) {
  val palette = LocalKineticPalette.current
  Box(
    modifier = Modifier
      .background(if (lit) activeColor else Color.Transparent)
      .border(1.dp, if (lit) activeColor else palette.onInk2.copy(alpha = 0.45f))
      .padding(horizontal = 5.dp, vertical = 2.dp),
  ) {
    Text(
      text = label,
      fontFamily = WorkupFonts.JetBrainsMono,
      fontWeight = FontWeight.Bold,
      fontSize = 9.sp,
      color = if (lit) palette.plateInk else palette.onInk2,
    )
  }
}

/**
 * 2000s Multi-Channel Vertical Stepped LED Equalizer Chart (inspired by Winamp / gamelib .ch-grid + .r2-ruler).
 * Stacks Walk, Lift, and Mobility minutes per period with animated spring rise and graduated tick ruler.
 */
@Composable
fun EqualizerTrendChart(
  buckets: List<PeriodBucket>,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current

  val rise = remember(buckets) { Animatable(if (animationsEnabled) 0f else 1f) }
  LaunchedEffect(buckets, animationsEnabled) {
    if (!animationsEnabled) {
      rise.snapTo(1f)
    } else {
      rise.snapTo(0f)
      rise.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 280f))
    }
  }

  val maxMin = (buckets.maxOfOrNull { it.totalMovementMinutes } ?: 0).coerceAtLeast(10)

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Top totals row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceAround,
    ) {
      buckets.forEach { b ->
        Text(
          text = "${b.totalMovementMinutes}m",
          fontFamily = WorkupFonts.JetBrainsMono,
          fontWeight = FontWeight.Bold,
          fontSize = 11.sp,
          color = palette.ink,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Stepped LED Equalizer Canvas + Gridlines + Ruler
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(114.dp),
    ) {
      val rulerH = 10.dp.toPx()
      val chartH = size.height - rulerH - 4.dp.toPx()
      val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))

      // 3 horizontal technical gridlines (.ch-grid)
      for (g in 0..3) {
        val y = chartH * (g / 3f)
        drawLine(
          color = palette.border.copy(alpha = if (g == 3) 0.55f else 0.16f),
          start = Offset(0f, y),
          end = Offset(size.width, y),
          strokeWidth = if (g == 3) 1.5.dp.toPx() else 1.dp.toPx(),
          pathEffect = if (g == 3) null else dashEffect,
        )
      }

      // Vertical LED block columns
      val colCount = buckets.size.coerceAtLeast(1)
      val colSlotW = size.width / colCount
      val barW = (colSlotW * 0.54f).coerceAtMost(48.dp.toPx())
      val totalBlocks = 10
      val blockGap = 2.5.dp.toPx()
      val blockH = ((chartH - 6.dp.toPx() - blockGap * (totalBlocks - 1)) / totalBlocks).coerceAtLeast(2.dp.toPx())

      buckets.forEachIndexed { idx, bucket ->
        val cx = colSlotW * (idx + 0.5f)
        val x0 = cx - barW / 2f
        val totalRatio = (bucket.totalMovementMinutes.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f) * rise.value
        val litBlocks = if (bucket.totalMovementMinutes > 0) {
          (totalRatio * totalBlocks).roundToInt().coerceIn(1, totalBlocks)
        } else {
          0
        }

        val totalKnown = (bucket.walkMinutes + bucket.resistanceMinutes + bucket.mobilityMinutes).coerceAtLeast(1)
        val walkBlocks = (litBlocks * (bucket.walkMinutes.toFloat() / totalKnown)).roundToInt()
        val liftBlocks = (litBlocks * (bucket.resistanceMinutes.toFloat() / totalKnown)).roundToInt()

        for (b in 0 until totalBlocks) {
          val yTop = chartH - 3.dp.toPx() - (b + 1) * blockH - b * blockGap
          val color = when {
            b >= litBlocks -> palette.gaugeTrack
            b < walkBlocks -> palette.vizWalkOnLight
            b < walkBlocks + liftBlocks -> palette.vizLiftOnLight
            else -> palette.vizFlowOnLight
          }
          drawRect(
            color = color,
            topLeft = Offset(x0, yTop),
            size = Size(barW, blockH),
          )
        }

        // Crisp peak cap above active column
        if (litBlocks > 0) {
          val capY = chartH - 3.dp.toPx() - litBlocks * blockH - (litBlocks - 1) * blockGap - 3.5.dp.toPx()
          drawRect(
            color = palette.slashAccent,
            topLeft = Offset(x0, capY.coerceAtLeast(0f)),
            size = Size(barW, 2.dp.toPx()),
          )
        }
      }

      // Bottom graduated 2000s tick ruler (.r2-ruler)
      val rulerTop = chartH + 4.dp.toPx()
      val tickStep = 10.dp.toPx()
      var tx = 0f
      var ti = 0
      while (tx <= size.width) {
        val major = ti % 4 == 0
        drawLine(
          color = palette.border.copy(alpha = if (major) 0.55f else 0.25f),
          start = Offset(tx, rulerTop),
          end = Offset(tx, rulerTop + if (major) rulerH else rulerH * 0.5f),
          strokeWidth = 1.dp.toPx(),
        )
        tx += tickStep
        ti++
      }
    }

    // Period labels row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceAround,
    ) {
      buckets.forEach { b ->
        Text(
          text = b.label,
          fontFamily = WorkupFonts.JetBrainsMono,
          fontWeight = FontWeight.Bold,
          fontSize = 11.sp,
          color = palette.ink2,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Compact color legend row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LegendSwatch("WALK", palette.vizWalkOnLight)
      LegendSwatch("LIFT", palette.vizLiftOnLight)
      LegendSwatch("FLOW", palette.vizFlowOnLight)
    }
  }
}

@Composable
private fun LegendSwatch(label: String, color: Color) {
  val palette = LocalKineticPalette.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(
      modifier = Modifier
        .size(width = 12.dp, height = 5.dp)
        .background(color)
        .border(0.8.dp, palette.border),
    )
    Text(
      text = label,
      fontFamily = WorkupFonts.JetBrainsMono,
      fontWeight = FontWeight.Bold,
      fontSize = 9.5.sp,
      color = palette.ink2,
    )
  }
}

/**
 * 2000s 7-Axis Muscle Load Spiderweb Radar (heptagonal tactical web + sonar sweep + vertex reticles).
 */
@Composable
fun MuscleRadarWeb(
  muscleGroupSets: Map<MuscleGroup, Int>,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val axes = MuscleGroup.entries
  val maxSets = (muscleGroupSets.values.maxOrNull() ?: 0).coerceAtLeast(1)
  val totalSets = muscleGroupSets.values.sum()

  val expand = remember(totalSets) { Animatable(if (animationsEnabled) 0f else 1f) }
  LaunchedEffect(totalSets, animationsEnabled) {
    if (!animationsEnabled) {
      expand.snapTo(1f)
    } else {
      expand.snapTo(0f)
      expand.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 240f))
    }
  }

  val sonarAngle = if (animationsEnabled) {
    val inf = rememberInfiniteTransition(label = "radarSonar")
    inf.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 8_000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "sonarAngle",
    ).value
  } else {
    30f
  }

  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Left: 7-Axis Radar Canvas
    Canvas(
      modifier = Modifier
        .size(148.dp),
    ) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      val radius = size.minDimension * 0.44f
      val n = axes.size

      fun pointAt(idx: Int, frac: Float): Offset {
        val a = (idx.toDouble() / n) * 2.0 * PI - PI / 2.0
        return Offset(
          cx + (cos(a) * radius * frac).toFloat(),
          cy + (sin(a) * radius * frac).toFloat(),
        )
      }

      // 3 concentric heptagonal radar webs
      for (ring in listOf(0.33f, 0.66f, 1.0f)) {
        val web = Path().apply {
          for (i in 0 until n) {
            val pt = pointAt(i, ring)
            if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
          }
          close()
        }
        drawPath(
          path = web,
          color = palette.border.copy(alpha = if (ring == 1f) 0.48f else 0.2f),
          style = Stroke(width = if (ring == 1f) 1.5.dp.toPx() else 1.dp.toPx()),
        )
      }

      // 7 radial spokes
      for (i in 0 until n) {
        val pt = pointAt(i, 1f)
        drawLine(
          color = palette.border.copy(alpha = 0.2f),
          start = Offset(cx, cy),
          end = pt,
          strokeWidth = 1.dp.toPx(),
        )
      }

      // Subtle rotating sonar sweep line
      val sRad = (sonarAngle - 90f) * (PI / 180.0)
      drawLine(
        color = palette.vizWalkOnLight.copy(alpha = 0.35f),
        start = Offset(cx, cy),
        end = Offset(cx + (cos(sRad) * radius).toFloat(), cy + (sin(sRad) * radius).toFloat()),
        strokeWidth = 1.8.dp.toPx(),
      )

      // Cumulative muscle load polygon
      if (totalSets > 0) {
        val poly = Path()
        val pts = axes.mapIndexed { idx, mg ->
          val count = muscleGroupSets[mg] ?: 0
          val frac = (0.14f + 0.86f * (count.toFloat() / maxSets.toFloat())) * expand.value
          pointAt(idx, if (count > 0) frac else 0.1f * expand.value)
        }
        pts.forEachIndexed { idx, pt ->
          if (idx == 0) poly.moveTo(pt.x, pt.y) else poly.lineTo(pt.x, pt.y)
        }
        poly.close()

        drawPath(poly, color = palette.vizWalkOnLight.copy(alpha = 0.24f))
        drawPath(
          poly,
          color = palette.vizWalkOnLight,
          style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Miter),
        )
        pts.forEachIndexed { idx, pt ->
          val count = muscleGroupSets[axes[idx]] ?: 0
          if (count > 0) {
            drawCircle(color = palette.slashAccent, radius = 3.5.dp.toPx(), center = pt)
            drawCircle(
              color = palette.plateWhite,
              radius = 1.4.dp.toPx(),
              center = pt,
            )
          }
        }
      } else {
        // Calm center standby reticle
        drawCircle(
          color = palette.vizWalkOnLight.copy(alpha = 0.45f),
          radius = 4.dp.toPx(),
          center = Offset(cx, cy),
          style = Stroke(width = 1.5.dp.toPx()),
        )
      }
    }

    // Right: Crisp 7-muscle set breakdown meters
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      axes.forEach { mg ->
        val count = muscleGroupSets[mg] ?: 0
        val frac = if (totalSets == 0) 0f else (count.toFloat() / maxSets.toFloat()) * expand.value
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = mg.shortCode,
            fontFamily = WorkupFonts.JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = palette.ink,
            modifier = Modifier.weight(0.30f),
          )
          Canvas(
            modifier = Modifier
              .weight(0.52f)
              .height(7.dp),
          ) {
            drawRect(color = palette.gaugeTrack, size = size)
            if (frac > 0f) {
              drawRect(
                color = palette.vizLiftOnLight,
                size = Size(size.width * frac, size.height),
              )
            }
          }
          Text(
            text = "$count",
            fontFamily = WorkupFonts.JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = palette.ink2,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.18f),
          )
        }
      }
    }
  }
}

/**
 * 2000s Session Pulse Oscilloscope / Telemetry Sparkline (inspired by gamelib .spark + .ch-grid).
 * Plots the user's last up to 12 movement sessions chronologically — no empty calendar days or gaps!
 */
@Composable
fun TelemetryPulseScope(
  points: List<SessionPulsePoint>,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current

  val sweep = remember(points) { Animatable(if (animationsEnabled) 0f else 1f) }
  LaunchedEffect(points, animationsEnabled) {
    if (!animationsEnabled) {
      sweep.snapTo(1f)
    } else {
      sweep.snapTo(0f)
      sweep.animateTo(1f, tween(durationMillis = 480))
    }
  }

  val peakMin = (points.maxOfOrNull { it.durationMinutes } ?: 0f).coerceAtLeast(1f)
  val latestMin = points.lastOrNull()?.durationMinutes ?: 0f

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = if (points.isEmpty()) "STANDBY • LAST 12 SESSIONS" else "LAST ${points.size} SESSIONS",
        fontFamily = WorkupFonts.JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        color = palette.ink2,
      )
      if (points.isNotEmpty()) {
        Text(
          text = "PEAK ${peakMin.roundToInt()}m  •  LAST ${latestMin.roundToInt()}m",
          fontFamily = WorkupFonts.JetBrainsMono,
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
          color = palette.ink,
        )
      }
    }

    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(126.dp),
    ) {
      val padTop = 10.dp.toPx()
      val padBottom = 14.dp.toPx()
      val padX = 10.dp.toPx()
      val plotH = size.height - padTop - padBottom
      val plotW = size.width - padX * 2f
      val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))

      // Oscilloscope grid
      for (r in 0..3) {
        val y = padTop + plotH * (r / 3f)
        drawLine(
          color = palette.border.copy(alpha = if (r == 3) 0.55f else 0.16f),
          start = Offset(0f, y),
          end = Offset(size.width, y),
          strokeWidth = if (r == 3) 1.5.dp.toPx() else 1.dp.toPx(),
          pathEffect = if (r == 3) null else dash,
        )
      }
      for (c in 0..4) {
        val x = padX + plotW * (c / 4f)
        drawLine(
          color = palette.border.copy(alpha = 0.12f),
          start = Offset(x, padTop),
          end = Offset(x, padTop + plotH),
          strokeWidth = 1.dp.toPx(),
        )
      }

      if (points.isEmpty()) {
        // Calm flat horizon baseline in standby mode
        val midY = padTop + plotH * 0.65f
        drawLine(
          color = palette.vizWalkOnLight.copy(alpha = 0.45f),
          start = Offset(padX, midY),
          end = Offset(size.width - padX, midY),
          strokeWidth = 2.dp.toPx(),
          pathEffect = dash,
        )
      } else {
        val coords = points.mapIndexed { idx, p ->
          val x = if (points.size == 1) {
            padX + plotW * 0.5f
          } else {
            padX + plotW * (idx.toFloat() / (points.size - 1).toFloat())
          }
          val norm = (p.durationMinutes / peakMin).coerceIn(0.08f, 1f)
          val y = padTop + plotH * (1f - norm)
          Offset(x, y)
        }

        val visibleCount = (coords.size * sweep.value).roundToInt().coerceIn(1, coords.size)
        val shown = coords.take(visibleCount)

        if (shown.size >= 2) {
          val fillPath = Path().apply {
            moveTo(shown.first().x, padTop + plotH)
            shown.forEach { lineTo(it.x, it.y) }
            lineTo(shown.last().x, padTop + plotH)
            close()
          }
          drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
              colors = listOf(
                palette.vizWalkOnLight.copy(alpha = 0.28f),
                palette.vizWalkOnLight.copy(alpha = 0.02f),
              ),
              startY = padTop,
              endY = padTop + plotH,
            ),
          )

          val linePath = Path().apply {
            shown.forEachIndexed { i, pt ->
              if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
          }
          drawPath(
            path = linePath,
            color = palette.vizWalkOnLight,
            style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Miter, cap = StrokeCap.Square),
          )
        }

        // Telemetry node pips colored by activity type + latest reticle
        shown.forEachIndexed { idx, pt ->
          val nodeColor = when (points[idx].activityType) {
            ActivityType.TREADMILL_WALK -> palette.vizWalkOnLight
            ActivityType.WEIGHT_TRAINING -> palette.vizLiftOnLight
            ActivityType.MOBILITY_STRETCHING -> palette.vizFlowOnLight
            ActivityType.REST -> palette.ink2
          }
          drawCircle(color = nodeColor, radius = 4.dp.toPx(), center = pt)
          drawCircle(color = palette.plateWhite, radius = 1.6.dp.toPx(), center = pt)
          if (idx == shown.lastIndex) {
            drawCircle(
              color = palette.slashAccent,
              radius = 8.dp.toPx(),
              center = pt,
              style = Stroke(width = 1.5.dp.toPx()),
            )
          }
        }
      }

      // Bottom tick ruler
      val rulerY = padTop + plotH + 3.dp.toPx()
      var rx = 0f
      var ri = 0
      while (rx <= size.width) {
        val major = ri % 4 == 0
        drawLine(
          color = palette.border.copy(alpha = if (major) 0.55f else 0.22f),
          start = Offset(rx, rulerY),
          end = Offset(rx, rulerY + if (major) 8.dp.toPx() else 4.dp.toPx()),
          strokeWidth = 1.dp.toPx(),
        )
        rx += 10.dp.toPx()
        ri++
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
      LegendSwatch("WALK", palette.vizWalkOnLight)
      LegendSwatch("LIFT", palette.vizLiftOnLight)
      LegendSwatch("FLOW", palette.vizFlowOnLight)
    }
  }
}
