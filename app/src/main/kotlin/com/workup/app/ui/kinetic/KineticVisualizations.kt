package com.workup.app.ui.kinetic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.workup.app.ui.theme.WorkupType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Largest-remainder segment allocator guaranteeing at least 1 visible LED segment
 * for every modality with count > 0 so a small logged slice never disappears due to rounding.
 */
internal fun allocateRingSegments(walk: Int, lift: Int, flow: Int, totalSegs: Int = 24): Triple<Int, Int, Int> {
  val sum = walk + lift + flow
  if (sum <= 0 || totalSegs <= 0) return Triple(0, 0, 0)
  val counts = intArrayOf(walk, lift, flow)
  val alloc = IntArray(3)
  var remaining = totalSegs

  for (i in 0..2) {
    if (counts[i] > 0 && remaining > 0) {
      alloc[i] = 1
      remaining--
    }
  }

  val exact = DoubleArray(3) { i ->
    if (counts[i] > 0) (counts[i].toDouble() / sum.toDouble()) * remaining else 0.0
  }
  val extras = IntArray(3) { i -> exact[i].toInt() }
  var leftover = remaining - extras.sum()
  val order = (0..2).sortedByDescending { i -> exact[i] - extras[i] }
  for (idx in order) {
    if (leftover <= 0) break
    if (counts[idx] > 0) {
      extras[idx]++
      leftover--
    }
  }

  return Triple(alloc[0] + extras[0], alloc[1] + extras[1], alloc[2] + extras[2])
}

/**
 * 2000s Cockpit Telemetry Deck:
 * Concentric segmented orbital dial + 3 stepped LED equalizer channels + hardware status lamps.
 * - Zero continuous idle animation (event-driven spring reveal only -> 0fps GPU burn at rest).
 * - Static ring/tick geometry cached via [drawWithCache].
 * - All typography >= 12sp for effortless readability on mid-range screens.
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
      reveal.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = 280f))
    }
  }

  val denom = totalMovementSessions.coerceAtLeast(1).toFloat()
  val walkFrac = progress.walkingSessionCount / denom
  val liftFrac = progress.resistanceSessionCount / denom
  val flowFrac = progress.mobilitySessionCount / denom
  val (walkSegs, liftSegs, _) = remember(
    progress.walkingSessionCount,
    progress.resistanceSessionCount,
    progress.mobilitySessionCount,
  ) {
    allocateRingSegments(
      walk = progress.walkingSessionCount,
      lift = progress.resistanceSessionCount,
      flow = progress.mobilitySessionCount,
      totalSegs = 24,
    )
  }

  val a11ySummary = "$totalMovementSessions total movement sessions: " +
    "${progress.walkingSessionCount} walks, ${progress.resistanceSessionCount} weight sessions, " +
    "${progress.mobilitySessionCount} mobility sessions, ${progress.restEntryCount} rest entries."

  Column(
    modifier = modifier
      .fillMaxWidth()
      .semantics { contentDescription = a11ySummary },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Left: Concentric Segmented Orbital Tachometer Dial
      Box(
        modifier = Modifier.size(112.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
              val cx = size.width / 2f
              val cy = size.height / 2f
              val outerR = size.minDimension * 0.48f
              val arcR = size.minDimension * 0.37f
              val innerR = size.minDimension * 0.25f
              val tickStarts = Array(36) { Offset.Zero }
              val tickEnds = Array(36) { Offset.Zero }
              for (i in 0 until 36) {
                val angle = (i * 10.0 - 90.0) * PI / 180.0
                val major = i % 3 == 0
                val tickLen = if (major) 5.dp.toPx() else 2.5.dp.toPx()
                val startR = outerR - tickLen
                val c = cos(angle).toFloat()
                val s = sin(angle).toFloat()
                tickStarts[i] = Offset(cx + c * startR, cy + s * startR)
                tickEnds[i] = Offset(cx + c * outerR, cy + s * outerR)
              }

              val outerStroke = Stroke(width = 1.dp.toPx())
              val innerStroke = Stroke(width = 1.dp.toPx())
              val majorW = 1.4.dp.toPx()
              val minorW = 0.9.dp.toPx()
              val majorCol = palette.onInk2.copy(alpha = 0.68f)
              val minorCol = palette.onInk2.copy(alpha = 0.28f)
              val ringCol = palette.onInk2.copy(alpha = 0.30f)
              val innerCol = palette.onInk2.copy(alpha = 0.22f)
              val unlitEven = palette.onInk2.copy(alpha = 0.28f)
              val unlitOdd = palette.onInk2.copy(alpha = 0.14f)
              val unlitSeg = palette.onInk2.copy(alpha = 0.16f)

              val segCount = 24
              val segStep = 360f / segCount
              val segSweep = segStep * 0.68f
              val arcStroke = Stroke(width = 8.5.dp.toPx(), cap = StrokeCap.Butt)
              val arcTopLeft = Offset(cx - arcR, cy - arcR)
              val arcSize = Size(arcR * 2f, arcR * 2f)

              onDrawBehind {
                drawCircle(color = ringCol, radius = outerR, center = Offset(cx, cy), style = outerStroke)
                for (i in 0 until 36) {
                  val major = i % 3 == 0
                  drawLine(
                    color = if (major) majorCol else minorCol,
                    start = tickStarts[i],
                    end = tickEnds[i],
                    strokeWidth = if (major) majorW else minorW,
                  )
                }
                drawCircle(color = innerCol, radius = innerR, center = Offset(cx, cy), style = innerStroke)

                if (totalMovementSessions == 0) {
                  for (s in 0 until segCount) {
                    drawArc(
                      color = if (s % 2 == 0) unlitEven else unlitOdd,
                      startAngle = -90f + s * segStep,
                      sweepAngle = segSweep,
                      useCenter = false,
                      topLeft = arcTopLeft,
                      size = arcSize,
                      style = arcStroke,
                    )
                  }
                } else {
                  val activeSegs = (segCount * reveal.value).roundToInt().coerceIn(0, segCount)
                  for (s in 0 until segCount) {
                    val segColor = when {
                      s >= activeSegs -> unlitSeg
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
                      style = arcStroke,
                    )
                  }
                }
              }
            },
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = totalMovementSessions.toString(),
            fontFamily = WorkupFonts.Anton,
            fontStyle = FontStyle.Italic,
            fontSize = 28.sp,
            lineHeight = 28.sp,
            color = palette.onInk,
          )
          Text(
            text = "MOVED",
            style = WorkupType.DataLabel,
            color = palette.onInk2,
          )
        }
      }

      // Right: 3 Skewed Stepped LED Equalizer Meters (readable 12.5–13.5sp!)
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        InkChannelMeter(
          code = "WALK",
          summary = "${ProgressCalculator.formatCompactChartDuration(progress.totalWalkingSeconds)} • ${
            ProgressCalculator.formatDistance(progress.totalWalkingDistanceKm, distanceUnit)
          }",
          fractionProvider = { if (totalMovementSessions == 0) 0f else walkFrac * reveal.value },
          fillColor = palette.vizWalkOnInk,
        )
        InkChannelMeter(
          code = "LIFT",
          summary = "${progress.totalSets} sets • ${
            ProgressCalculator.formatWeight(progress.totalWeightLiftedKg, weightUnit)
          }",
          fractionProvider = { if (totalMovementSessions == 0) 0f else liftFrac * reveal.value },
          fillColor = palette.vizLiftOnInk,
        )
        InkChannelMeter(
          code = "FLOW",
          summary = "${ProgressCalculator.formatCompactChartDuration(progress.totalMobilitySeconds)} • ${progress.mobilitySessionCount}x",
          fractionProvider = { if (totalMovementSessions == 0) 0f else flowFrac * reveal.value },
          fillColor = palette.vizFlowOnInk,
        )
      }
    }

    // Bottom Hardware Status Lamp Strip + Cumulative Time Readout (all >= 12sp!)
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
        text = ProgressCalculator.formatCompactChartDuration(totalMovementSec).uppercase(),
        style = WorkupType.DataLabel,
        color = palette.inkHighlight,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun InkChannelMeter(
  code: String,
  summary: String,
  fractionProvider: () -> Float,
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
        fontSize = 13.5.sp,
        letterSpacing = 0.8.sp,
        color = fillColor,
      )
      Text(
        text = summary,
        style = WorkupType.DataLabel,
        color = palette.onInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 6.dp),
      )
    }
    // Skewed 12-segment LED equalizer bar cached per size
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .drawWithCache {
          val slant = 4.dp.toPx()
          val segCount = 12
          val gap = 2.dp.toPx()
          val usableW = (size.width - slant - gap * (segCount - 1)).coerceAtLeast(1f)
          val segW = usableW / segCount
          val paths = Array(segCount) { i ->
            val x0 = i * (segW + gap)
            Path().apply {
              moveTo(x0 + slant, 0f)
              lineTo(x0 + slant + segW, 0f)
              lineTo(x0 + segW, size.height)
              lineTo(x0, size.height)
              close()
            }
          }
          val unlit = palette.onInk2.copy(alpha = 0.2f)
          onDrawBehind {
            val litCount = (fractionProvider().coerceIn(0f, 1f) * segCount).roundToInt()
            for (i in 0 until segCount) {
              drawPath(path = paths[i], color = if (i < litCount) fillColor else unlit)
            }
          }
        },
    )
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
      .border(1.dp, if (lit) activeColor else palette.onInk2.copy(alpha = 0.5f))
      .padding(horizontal = 6.dp, vertical = 2.dp),
  ) {
    Text(
      text = label,
      style = WorkupType.DataLabel,
      color = if (lit) palette.plateInk else palette.onInk2,
      maxLines = 1,
    )
  }
}

/**
 * 2000s Multi-Channel Vertical Stepped LED Equalizer Chart.
 * Honours sub-minute sessions cleanly (e.g. "40s" lights 1 LED block instead of vanishing as "0m").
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
      rise.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 320f))
    }
  }

  val maxSec = (buckets.maxOfOrNull { it.totalMovementSeconds } ?: 0L).coerceAtLeast(600L)
  val a11ySummary = buckets.joinToString(", ") {
    "${it.label}: ${ProgressCalculator.formatCompactChartDuration(it.totalMovementSeconds)}"
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .semantics { contentDescription = "Movement equalizer trend: $a11ySummary" },
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceAround,
    ) {
      buckets.forEach { b ->
        Text(
          text = ProgressCalculator.formatCompactChartDuration(b.totalMovementSeconds),
          style = WorkupType.DataLabel,
          color = palette.ink,
          textAlign = TextAlign.Center,
          maxLines = 1,
          modifier = Modifier.weight(1f),
        )
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(92.dp)
        .drawWithCache {
          val rulerH = 9.dp.toPx()
          val chartH = size.height - rulerH - 4.dp.toPx()
          val dashEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
          val baseLineCol = palette.border.copy(alpha = 0.55f)
          val gridLineCol = palette.border.copy(alpha = 0.16f)
          val majorTickCol = palette.border.copy(alpha = 0.55f)
          val minorTickCol = palette.border.copy(alpha = 0.25f)

          val colCount = buckets.size.coerceAtLeast(1)
          val colSlotW = size.width / colCount
          val barW = (colSlotW * 0.54f).coerceAtMost(48.dp.toPx())
          val totalBlocks = 9
          val blockGap = 2.dp.toPx()
          val blockH = ((chartH - 6.dp.toPx() - blockGap * (totalBlocks - 1)) / totalBlocks).coerceAtLeast(2.dp.toPx())

          onDrawBehind {
            for (g in 0..3) {
              val y = chartH * (g / 3f)
              drawLine(
                color = if (g == 3) baseLineCol else gridLineCol,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (g == 3) 1.5.dp.toPx() else 1.dp.toPx(),
                pathEffect = if (g == 3) null else dashEffect,
              )
            }

            val riseVal = rise.value
            buckets.forEachIndexed { idx, bucket ->
              val cx = colSlotW * (idx + 0.5f)
              val x0 = cx - barW / 2f
              val totalRatio = (bucket.totalMovementSeconds.toFloat() / maxSec.toFloat()).coerceIn(0f, 1f) * riseVal
              val litBlocks = if (bucket.totalMovementSeconds > 0L) {
                (totalRatio * totalBlocks).roundToInt().coerceIn(1, totalBlocks)
              } else {
                0
              }

              val totalKnown = (bucket.walkSeconds + bucket.resistanceSeconds + bucket.mobilitySeconds).coerceAtLeast(1L)
              val walkBlocks = (litBlocks * (bucket.walkSeconds.toFloat() / totalKnown)).roundToInt()
              val liftBlocks = (litBlocks * (bucket.resistanceSeconds.toFloat() / totalKnown)).roundToInt()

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

              if (litBlocks > 0) {
                val capY = chartH - 3.dp.toPx() - litBlocks * blockH - (litBlocks - 1) * blockGap - 3.dp.toPx()
                drawRect(
                  color = palette.slashAccent,
                  topLeft = Offset(x0, capY.coerceAtLeast(0f)),
                  size = Size(barW, 2.dp.toPx()),
                )
              }
            }

            val rulerTop = chartH + 4.dp.toPx()
            val tickStep = 10.dp.toPx()
            var tx = 0f
            var ti = 0
            while (tx <= size.width) {
              val major = ti % 4 == 0
              drawLine(
                color = if (major) majorTickCol else minorTickCol,
                start = Offset(tx, rulerTop),
                end = Offset(tx, rulerTop + if (major) rulerH else rulerH * 0.5f),
                strokeWidth = 1.dp.toPx(),
              )
              tx += tickStep
              ti++
            }
          }
        },
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceAround,
    ) {
      buckets.forEach { b ->
        Text(
          text = b.label,
          style = WorkupType.DataLabel,
          color = palette.ink2,
          textAlign = TextAlign.Center,
          maxLines = 1,
          modifier = Modifier.weight(1f),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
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
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier = Modifier
        .size(width = 12.dp, height = 6.dp)
        .background(color)
        .border(0.8.dp, palette.border),
    )
    Text(
      text = label,
      style = WorkupType.DataLabel,
      color = palette.ink2,
    )
  }
}

/**
 * 2000s 7-Axis Muscle Load Spiderweb Radar (heptagonal tactical web + cached grid, zero idle burn).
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
      expand.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 280f))
    }
  }

  val a11ySummary = axes.joinToString(", ") { "${it.label}: ${muscleGroupSets[it] ?: 0} sets" }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .semantics { contentDescription = "Muscle group sets radar: $a11ySummary" },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier = Modifier
        .size(134.dp)
        .drawWithCache {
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

          val webs = listOf(0.33f, 0.66f, 1.0f).map { ring ->
            Path().apply {
              for (i in 0 until n) {
                val pt = pointAt(i, ring)
                if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
              }
              close()
            }
          }
          val spokeEnds = List(n) { i -> pointAt(i, 1f) }
          val outerWebStroke = Stroke(width = 1.5.dp.toPx())
          val innerWebStroke = Stroke(width = 1.dp.toPx())
          val outerCol = palette.border.copy(alpha = 0.48f)
          val innerCol = palette.border.copy(alpha = 0.20f)
          val polyStroke = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Miter)
          val polyFill = palette.vizWalkOnLight.copy(alpha = 0.24f)

          onDrawBehind {
            webs.forEachIndexed { i, web ->
              val isOuter = i == webs.lastIndex
              drawPath(
                path = web,
                color = if (isOuter) outerCol else innerCol,
                style = if (isOuter) outerWebStroke else innerWebStroke,
              )
            }
            spokeEnds.forEach { pt ->
              drawLine(color = innerCol, start = Offset(cx, cy), end = pt, strokeWidth = 1.dp.toPx())
            }

            if (totalSets > 0) {
              val exVal = expand.value
              val poly = Path()
              val pts = axes.mapIndexed { idx, mg ->
                val count = muscleGroupSets[mg] ?: 0
                val frac = (0.14f + 0.86f * (count.toFloat() / maxSets.toFloat())) * exVal
                pointAt(idx, if (count > 0) frac else 0.1f * exVal)
              }
              pts.forEachIndexed { idx, pt ->
                if (idx == 0) poly.moveTo(pt.x, pt.y) else poly.lineTo(pt.x, pt.y)
              }
              poly.close()
              drawPath(poly, color = polyFill)
              drawPath(poly, color = palette.vizWalkOnLight, style = polyStroke)
              pts.forEachIndexed { idx, pt ->
                val count = muscleGroupSets[axes[idx]] ?: 0
                if (count > 0) {
                  drawCircle(color = palette.slashAccent, radius = 3.5.dp.toPx(), center = pt)
                  drawCircle(color = palette.plateWhite, radius = 1.4.dp.toPx(), center = pt)
                }
              }
            } else {
              drawCircle(
                color = palette.vizWalkOnLight.copy(alpha = 0.45f),
                radius = 4.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx()),
              )
            }
          }
        },
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      axes.forEach { mg ->
        val count = muscleGroupSets[mg] ?: 0
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = mg.shortCode,
            style = WorkupType.DataLabel,
            color = palette.ink,
            maxLines = 1,
            modifier = Modifier.weight(0.36f),
          )
          Box(
            modifier = Modifier
              .weight(0.44f)
              .height(8.dp)
              .drawWithCache {
                onDrawBehind {
                  val frac = if (totalSets == 0) 0f else (count.toFloat() / maxSets.toFloat()) * expand.value
                  drawRect(color = palette.gaugeTrack, size = size)
                  if (frac > 0f) {
                    drawRect(color = palette.vizLiftOnLight, size = Size(size.width * frac, size.height))
                  }
                }
              },
          )
          Text(
            text = "$count",
            style = WorkupType.DataLabel,
            color = palette.ink2,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(0.20f),
          )
        }
      }
    }
  }
}

/**
 * 2000s Session Pulse Oscilloscope / Telemetry Sparkline.
 * Plots the user's last up to 12 movement sessions chronologically — honours sub-minute sessions cleanly!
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
      sweep.animateTo(1f, tween(durationMillis = 420))
    }
  }

  val peakSec = (points.maxOfOrNull { it.durationSeconds } ?: 0L).coerceAtLeast(1L)
  val latestSec = points.lastOrNull()?.durationSeconds ?: 0L
  val a11ySummary = if (points.isEmpty()) {
    "No recent movement sessions plotted yet."
  } else {
    "Last ${points.size} sessions. Peak ${ProgressCalculator.formatCompactChartDuration(peakSec)}, latest ${ProgressCalculator.formatCompactChartDuration(latestSec)}."
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .semantics { contentDescription = a11ySummary },
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = if (points.isEmpty()) "STANDBY • 12 SLOTS" else "LAST ${points.size} SESSIONS",
        style = WorkupType.DataLabel,
        color = palette.ink2,
      )
      if (points.isNotEmpty()) {
        Text(
          text = "PEAK ${ProgressCalculator.formatCompactChartDuration(peakSec)} • LAST ${
            ProgressCalculator.formatCompactChartDuration(latestSec)
          }",
          style = WorkupType.DataLabel,
          color = palette.ink,
        )
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(106.dp)
        .drawWithCache {
          val padTop = 8.dp.toPx()
          val padBottom = 12.dp.toPx()
          val padX = 10.dp.toPx()
          val plotH = size.height - padTop - padBottom
          val plotW = size.width - padX * 2f
          val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
          val baseCol = palette.border.copy(alpha = 0.55f)
          val gridCol = palette.border.copy(alpha = 0.16f)
          val vGridCol = palette.border.copy(alpha = 0.12f)
          val fillBrush = Brush.verticalGradient(
            colors = listOf(
              palette.vizWalkOnLight.copy(alpha = 0.28f),
              palette.vizWalkOnLight.copy(alpha = 0.02f),
            ),
            startY = padTop,
            endY = padTop + plotH,
          )
          val lineStroke = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Miter, cap = StrokeCap.Square)
          val reticleStroke = Stroke(width = 1.5.dp.toPx())
          val coords = points.mapIndexed { idx, p ->
            val x = if (points.size == 1) {
              padX + plotW * 0.5f
            } else {
              padX + plotW * (idx.toFloat() / (points.size - 1).toFloat())
            }
            val norm = (p.durationSeconds.toFloat() / peakSec.toFloat()).coerceIn(0.10f, 1f)
            Offset(x, padTop + plotH * (1f - norm))
          }

          onDrawBehind {
            for (r in 0..3) {
              val y = padTop + plotH * (r / 3f)
              drawLine(
                color = if (r == 3) baseCol else gridCol,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (r == 3) 1.5.dp.toPx() else 1.dp.toPx(),
                pathEffect = if (r == 3) null else dash,
              )
            }
            for (c in 0..4) {
              val x = padX + plotW * (c / 4f)
              drawLine(color = vGridCol, start = Offset(x, padTop), end = Offset(x, padTop + plotH), strokeWidth = 1.dp.toPx())
            }

            if (coords.isEmpty()) {
              val midY = padTop + plotH * 0.65f
              drawLine(
                color = palette.vizWalkOnLight.copy(alpha = 0.45f),
                start = Offset(padX, midY),
                end = Offset(size.width - padX, midY),
                strokeWidth = 2.dp.toPx(),
                pathEffect = dash,
              )
            } else {
              val visibleCount = (coords.size * sweep.value).roundToInt().coerceIn(1, coords.size)
              val shown = coords.take(visibleCount)

              if (shown.size >= 2) {
                val fillPath = Path().apply {
                  moveTo(shown.first().x, padTop + plotH)
                  shown.forEach { lineTo(it.x, it.y) }
                  lineTo(shown.last().x, padTop + plotH)
                  close()
                }
                drawPath(path = fillPath, brush = fillBrush)

                val linePath = Path().apply {
                  shown.forEachIndexed { i, pt ->
                    if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                  }
                }
                drawPath(path = linePath, color = palette.vizWalkOnLight, style = lineStroke)
              }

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
                  drawCircle(color = palette.slashAccent, radius = 7.5.dp.toPx(), center = pt, style = reticleStroke)
                }
              }
            }

            val rulerY = padTop + plotH + 3.dp.toPx()
            var rx = 0f
            var ri = 0
            while (rx <= size.width) {
              val major = ri % 4 == 0
              drawLine(
                color = palette.border.copy(alpha = if (major) 0.55f else 0.22f),
                start = Offset(rx, rulerY),
                end = Offset(rx, rulerY + if (major) 7.dp.toPx() else 3.5.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
              )
              rx += 10.dp.toPx()
              ri++
            }
          }
        },
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
    ) {
      LegendSwatch("WALK", palette.vizWalkOnLight)
      LegendSwatch("LIFT", palette.vizLiftOnLight)
      LegendSwatch("FLOW", palette.vizFlowOnLight)
    }
  }
}
