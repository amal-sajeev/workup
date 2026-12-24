package com.workup.app.ui.kinetic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workup.app.ui.CutInBannerState
import com.workup.app.ui.theme.LocalAnimationsEnabled
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class SlabDirection { LEFT, RIGHT, TOP, BOTTOM }

enum class SlabVariant { WHITE, MINT, INK, CALM_REST }

private val SnappyDecelEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val SnappyAccelEasing = CubicBezierEasing(0.55f, 0f, 1f, 0.45f)

/**
 * Physical 2000s UI slab that enters from its directional vector with subtle 3D perspective tilt,
 * spring settle, hard offset shadow, and tactile press recoil.
 * Completely static when [LocalAnimationsEnabled] is false.
 */
@Composable
fun PhysicalSlab(
  modifier: Modifier = Modifier,
  direction: SlabDirection = SlabDirection.BOTTOM,
  staggerIndex: Int = 0,
  variant: SlabVariant = SlabVariant.WHITE,
  shadowOffset: Dp = 5.dp,
  contentPadding: Dp = 14.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val density = LocalDensity.current

  val initialDx = remember(direction) {
    when (direction) {
      SlabDirection.LEFT -> -76f
      SlabDirection.RIGHT -> 76f
      SlabDirection.TOP -> -12f
      SlabDirection.BOTTOM -> 12f
    }
  }
  val initialDy = remember(direction) {
    when (direction) {
      SlabDirection.LEFT -> 10f
      SlabDirection.RIGHT -> -10f
      SlabDirection.TOP -> -58f
      SlabDirection.BOTTOM -> 64f
    }
  }
  val initialRotZ = remember(direction) {
    when (direction) {
      SlabDirection.LEFT -> -2.0f
      SlabDirection.RIGHT -> 2.0f
      SlabDirection.TOP -> -1.2f
      SlabDirection.BOTTOM -> 1.4f
    }
  }
  val initialRotX = remember(direction) {
    when (direction) {
      SlabDirection.TOP -> 8f
      SlabDirection.BOTTOM -> -8f
      else -> 0f
    }
  }
  val initialRotY = remember(direction) {
    when (direction) {
      SlabDirection.LEFT -> -9f
      SlabDirection.RIGHT -> 9f
      else -> 0f
    }
  }

  val animProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
  LaunchedEffect(animationsEnabled, direction, staggerIndex) {
    if (!animationsEnabled) {
      animProgress.snapTo(1f)
    } else {
      animProgress.snapTo(0f)
      if (staggerIndex > 0) {
        delay((staggerIndex * 40L).coerceAtMost(240L))
      }
      animProgress.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f),
      )
    }
  }

  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressProgress by animateFloatAsState(
    targetValue = if (isPressed && onClick != null) 1f else 0f,
    animationSpec = if (animationsEnabled) {
      spring(dampingRatio = 0.65f, stiffness = 620f)
    } else {
      tween(0)
    },
    label = "slabPress",
  )

  val t = animProgress.value
  val inv = 1f - t
  val shadowPx = with(density) { shadowOffset.toPx() }
  val pressShiftPx = shadowPx * 0.65f * pressProgress

  val bgBrush: Brush = when (variant) {
    SlabVariant.WHITE -> Brush.verticalGradient(listOf(palette.plateWhite, palette.plateWhite))
    SlabVariant.MINT -> Brush.verticalGradient(listOf(palette.plateMint, palette.plateMintBottom))
    SlabVariant.INK -> Brush.verticalGradient(listOf(palette.plateInk, palette.plateInk))
    SlabVariant.CALM_REST -> Brush.verticalGradient(listOf(palette.calmRestBg, palette.calmRestBg))
  }

  Box(
    modifier = modifier
      .graphicsLayer {
        if (animationsEnabled) {
          val dpPx = density.density
          translationX = initialDx * dpPx * inv + pressShiftPx
          translationY = initialDy * dpPx * inv + pressShiftPx
          rotationZ = initialRotZ * inv
          rotationX = initialRotX * inv - (2.0f * pressProgress)
          rotationY = initialRotY * inv
          val scale = 0.95f + 0.05f * t - 0.015f * pressProgress
          scaleX = scale
          scaleY = scale
          alpha = t.coerceIn(0f, 1f)
          cameraDistance = 14f * dpPx
        }
      }
      .padding(end = shadowOffset, bottom = shadowOffset)
      .drawBehind {
        val currentShadow = (shadowPx * (1f - 0.65f * pressProgress)).coerceAtLeast(1f)
        drawRect(
          color = palette.shadow,
          topLeft = Offset(currentShadow, currentShadow),
          size = size,
        )
      }
      .background(bgBrush)
      .border(2.dp, palette.border)
      .then(
        if (onClick != null) {
          Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
          )
        } else {
          Modifier
        },
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(contentPadding),
      content = content,
    )
  }
}

/**
 * Full-screen 2000s dot-grid stage with orbiting architectural rings and echo watermark.
 * Completely static when [LocalAnimationsEnabled] is false.
 */
@Composable
fun KineticStageBackdrop(
  echoWord: String,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current

  val orbitPhase = if (animationsEnabled) {
    val infinite = rememberInfiniteTransition(label = "stageOrbit")
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 22_000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "orbitPhase",
    ).value
  } else {
    0.4f
  }

  val echoSlide = remember(echoWord) { Animatable(if (animationsEnabled) 1f else 0f) }
  LaunchedEffect(echoWord, animationsEnabled) {
    if (!animationsEnabled) {
      echoSlide.snapTo(0f)
    } else {
      echoSlide.snapTo(1f)
      echoSlide.animateTo(
        0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 280f),
      )
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(palette.paper),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val step = 20.dp.toPx()
      val dotRadius = 1.15.dp.toPx()
      var y = step / 2f
      while (y < size.height) {
        var x = step / 2f
        while (x < size.width) {
          drawCircle(color = palette.gridDot, radius = dotRadius, center = Offset(x, y))
          x += step
        }
        y += step
      }

      val cx = size.width * 0.84f + cos(orbitPhase) * 14.dp.toPx()
      val cy = size.height * 0.24f + sin(orbitPhase) * 10.dp.toPx()
      val ringR = size.width * 0.28f
      drawCircle(
        color = palette.echoStroke,
        radius = ringR,
        center = Offset(cx, cy),
        style = Stroke(width = 1.8.dp.toPx()),
      )
      drawCircle(
        color = palette.accent.copy(alpha = if (palette.isDark) 0.14f else 0.26f),
        radius = ringR * 0.62f,
        center = Offset(cx - 12.dp.toPx(), cy + 16.dp.toPx()),
        style = Stroke(width = 1.4.dp.toPx()),
      )

      val orbX = cx + cos(orbitPhase * 1.5f) * ringR
      val orbY = cy + sin(orbitPhase * 1.5f) * ringR
      drawCircle(
        color = palette.slashAccent.copy(alpha = 0.5f),
        radius = 4.dp.toPx(),
        center = Offset(orbX, orbY),
      )

      drawLine(
        color = palette.echoStroke,
        start = Offset(0f, size.height * 0.72f),
        end = Offset(size.width * 0.48f, size.height * 0.92f),
        strokeWidth = 1.5.dp.toPx(),
      )
    }

    Text(
      text = echoWord,
      fontFamily = WorkupFonts.Anton,
      fontStyle = FontStyle.Italic,
      fontSize = 132.sp,
      letterSpacing = (-2).sp,
      color = palette.echoStroke,
      maxLines = 1,
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .offset {
          IntOffset(
            x = (14.dp.toPx() + echoSlide.value * 70.dp.toPx()).roundToInt(),
            y = (-72.dp.toPx()).roundToInt(),
          )
        },
    )
  }
}

/**
 * Original 5-part mechanical 2000s UI title stinger (Wipeout / PSP / Dreamcast inspired):
 * 0. Opaque Backing Chassis Card — glides physically in from off-screen left with 3D yaw & hard
 *    offset shadow to block out page text underneath, then whips off-screen right on exit.
 * 1. Horizon Shutter Rail — whips open horizontally left→right, collapses right on exit.
 * 2. Mechanical Flip Counter — drops from above with a 3D split-flap rotationX click, flips upward on exit.
 * 3. Aperture-Clipped Wordplate — extrudes vertically UP out of the rail slot, retracts DOWN back into the slot.
 * 4. Opposing Viewfinder Brackets + Side Tag — brackets clamp diagonally inward around the lockup while
 *    the tag slides out right; on exit brackets spring outward as the assembly tucks away.
 *
 * Total runtime ~640ms, non-blocking, interruptible, and completely skipped when animations are disabled.
 */
@Composable
fun BoxScope.CutInTransitionOverlay(cutIn: CutInBannerState?) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  if (!animationsEnabled) return

  var pendingCutIn by remember { mutableStateOf<CutInBannerState?>(null) }
  if (cutIn != null && cutIn.id != pendingCutIn?.id) {
    pendingCutIn = cutIn
  }

  var renderedCutIn by remember { mutableStateOf<CutInBannerState?>(null) }

  // 5 independent physical channels moving along contrasting axes
  val cardSlideX = remember { Animatable(-1.25f) } // -1.25 off-left -> 0 locked -> +1.25 off-right
  val cardYawY = remember { Animatable(-18f) }
  val cardTiltZ = remember { Animatable(-2.4f) }
  val cardScale = remember { Animatable(0.92f) }

  val railScaleX = remember { Animatable(0f) }
  var railPivotX by remember { mutableFloatStateOf(0f) }

  val counterDrop = remember { Animatable(-1f) } // -1 above -> 0 locked -> -1 flipped out
  val counterFlipX = remember { Animatable(-84f) }

  val wordRevealY = remember { Animatable(1f) } // 1 hidden below slot -> 0 locked -> 1 retracted below
  val plateSlideX = remember { Animatable(-0.35f) }

  val bracketSpread = remember { Animatable(1f) } // 1 wide -> 0 clamped tight -> 1 spring open
  val bracketAlpha = remember { Animatable(0f) }

  val tagSlideX = remember { Animatable(-1f) } // -1 tucked behind plate -> 0 popped out right

  LaunchedEffect(pendingCutIn?.id) {
    val target = pendingCutIn ?: return@LaunchedEffect
    renderedCutIn = target

    // Reset all 5 parts cleanly for snappy launch
    cardSlideX.snapTo(-1.25f)
    cardYawY.snapTo(-18f)
    cardTiltZ.snapTo(-2.4f)
    cardScale.snapTo(0.92f)
    railPivotX = 0f
    railScaleX.snapTo(0f)
    counterDrop.snapTo(-1f)
    counterFlipX.snapTo(-84f)
    wordRevealY.snapTo(1f)
    plateSlideX.snapTo(-0.35f)
    bracketSpread.snapTo(1f)
    bracketAlpha.snapTo(0f)
    tagSlideX.snapTo(-1f)

    // PHASE 1: ASSEMBLE (0ms..190ms) — chassis card glides in first, inner parts interlock along contrasting axes
    // Part 0: Backing card object whips in smoothly from left and locks into center
    launch {
      launch { cardSlideX.animateTo(0f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 560f)) }
      launch { cardYawY.animateTo(0f, animationSpec = tween(145, easing = SnappyDecelEasing)) }
      launch { cardTiltZ.animateTo(0f, animationSpec = spring(dampingRatio = 0.74f, stiffness = 520f)) }
      cardScale.animateTo(1f, animationSpec = tween(130, easing = SnappyDecelEasing))
    }
    // Part 1: Horizon rail whips across horizontally (15ms stagger)
    launch {
      delay(15L)
      railScaleX.animateTo(1f, animationSpec = tween(105, easing = SnappyDecelEasing))
    }
    // Part 2: Counter flips down in 3D from above (30ms stagger)
    launch {
      delay(30L)
      launch { counterDrop.animateTo(0f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 740f)) }
      counterFlipX.animateTo(0f, animationSpec = tween(125, easing = SnappyDecelEasing))
    }
    // Part 3: Wordplate extrudes UP out of its aperture slot (45ms stagger)
    launch {
      delay(45L)
      launch { plateSlideX.animateTo(0f, animationSpec = tween(120, easing = SnappyDecelEasing)) }
      wordRevealY.animateTo(0f, animationSpec = tween(125, easing = SnappyDecelEasing))
    }
    // Part 4: Viewfinder brackets clamp diagonally inward + side tag pops right (65ms stagger)
    launch {
      delay(65L)
      launch { bracketAlpha.animateTo(1f, animationSpec = tween(65)) }
      launch { bracketSpread.animateTo(0f, animationSpec = spring(dampingRatio = 0.68f, stiffness = 820f)) }
      tagSlideX.animateTo(0f, animationSpec = spring(dampingRatio = 0.74f, stiffness = 760f))
    }

    // Crisp readable lock
    delay(330L)

    // PHASE 2: DISASSEMBLE (170ms — inner parts fold back as the backing card whips smoothly off-screen right!)
    railPivotX = 1f
    val j1 = launch {
      launch { bracketSpread.animateTo(1.15f, animationSpec = tween(105, easing = FastOutLinearInEasing)) }
      bracketAlpha.animateTo(0f, animationSpec = tween(95, easing = FastOutLinearInEasing))
    }
    val j2 = launch {
      tagSlideX.animateTo(-1.1f, animationSpec = tween(100, easing = SnappyAccelEasing))
    }
    val j3 = launch {
      delay(15L)
      wordRevealY.animateTo(1.15f, animationSpec = tween(110, easing = SnappyAccelEasing))
    }
    val j4 = launch {
      delay(25L)
      launch { counterDrop.animateTo(-1.1f, animationSpec = tween(105, easing = SnappyAccelEasing)) }
      counterFlipX.animateTo(86f, animationSpec = tween(105, easing = SnappyAccelEasing))
    }
    val j5 = launch {
      delay(35L)
      railScaleX.animateTo(0f, animationSpec = tween(105, easing = SnappyAccelEasing))
    }
    val j6 = launch {
      delay(40L)
      launch { cardSlideX.animateTo(1.25f, animationSpec = tween(135, easing = SnappyAccelEasing)) }
      launch { cardYawY.animateTo(16f, animationSpec = tween(135, easing = SnappyAccelEasing)) }
      launch { cardTiltZ.animateTo(2.2f, animationSpec = tween(135, easing = SnappyAccelEasing)) }
      cardScale.animateTo(0.93f, animationSpec = tween(135, easing = SnappyAccelEasing))
    }
    j1.join(); j2.join(); j3.join(); j4.join(); j5.join(); j6.join()

    if (renderedCutIn?.id == target.id) {
      renderedCutIn = null
    }
  }

  val active = renderedCutIn ?: return
  val density = LocalDensity.current
  val cardShadowOffset = 7.dp

  Box(
    modifier = Modifier
      .align(Alignment.Center)
      .fillMaxWidth()
      .padding(horizontal = 20.dp),
    contentAlignment = Alignment.Center,
  ) {
    // Part 0: Physical 2000s Backing Card Chassis (opaque high-contrast plate with hard offset shadow)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .graphicsLayer {
          translationX = cardSlideX.value * (size.width + 64.dp.toPx())
          rotationY = cardYawY.value
          rotationZ = cardTiltZ.value
          scaleX = cardScale.value
          scaleY = cardScale.value
          cameraDistance = 14f * density.density
        }
        .padding(end = cardShadowOffset, bottom = cardShadowOffset)
        .drawBehind {
          val shadowPx = cardShadowOffset.toPx()
          drawRect(
            color = palette.shadow,
            topLeft = Offset(shadowPx, shadowPx),
            size = size,
          )
        }
        .background(palette.stingerCardBg)
        .border(2.5.dp, palette.stingerCardBorder),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
      ) {
        // Subtle 2000s hardware accent header bar on top edge of the backing card
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(5.dp),
        ) {
          drawRect(color = palette.stingerBadgeBg, size = size)
          drawRect(
            color = palette.stingerBracket,
            topLeft = Offset(size.width * 0.72f, 0f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.28f, size.height),
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
          // Assembled mechanical title lockup + corner brackets
          Box(
            modifier = Modifier
              .width(IntrinsicSize.Max)
              .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
          ) {
            // Part 4a: Opposing 2000s HUD viewfinder corner brackets snapping diagonally in/out
            val spreadPx = with(density) { (bracketSpread.value * 16f).dp.toPx() }
            Canvas(
              modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = bracketAlpha.value },
            ) {
              val arm = 15.dp.toPx()
              val stroke = 3.dp.toPx()
              val c = palette.stingerBracket
              // Top-left corner bracket ┌
              val tlX = -spreadPx
              val tlY = -spreadPx
              drawLine(c, Offset(tlX, tlY), Offset(tlX + arm, tlY), stroke, StrokeCap.Square)
              drawLine(c, Offset(tlX, tlY), Offset(tlX, tlY + arm), stroke, StrokeCap.Square)
              // Bottom-right corner bracket ┘
              val brX = size.width + spreadPx
              val brY = size.height + spreadPx
              drawLine(c, Offset(brX, brY), Offset(brX - arm, brY), stroke, StrokeCap.Square)
              drawLine(c, Offset(brX, brY), Offset(brX, brY - arm), stroke, StrokeCap.Square)
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
              // Part 2: Mechanical 3D split-flap counter badge dropping from above
              Box(
                modifier = Modifier
                  .graphicsLayer {
                    translationY = counterDrop.value * 40.dp.toPx()
                    rotationX = counterFlipX.value
                    alpha = (1f - kotlin.math.abs(counterDrop.value)).coerceIn(0f, 1f)
                    cameraDistance = 12f * density.density
                  }
                  .background(palette.stingerBadgeBg)
                  .border(2.dp, palette.border)
                  .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = active.num,
                  fontFamily = WorkupFonts.Anton,
                  fontSize = 24.sp,
                  color = palette.stingerBadgeFg,
                )
              }

              // Part 3: Aperture-clipped wordplate extruding vertically UP out of the horizon slot
              Box(
                modifier = Modifier
                  .clipToBounds()
                  .graphicsLayer {
                    translationX = plateSlideX.value * 36.dp.toPx()
                  },
              ) {
                Box(
                  modifier = Modifier
                    .graphicsLayer {
                      translationY = wordRevealY.value * size.height
                    }
                    .background(palette.stingerBg)
                    .border(2.dp, palette.stingerCardBorder)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                ) {
                  Text(
                    text = active.title,
                    fontFamily = WorkupFonts.DelaGothic,
                    fontSize = 24.sp,
                    color = palette.stingerFg,
                    maxLines = 1,
                  )
                }
              }

              // Part 4b: Crisp contrasting side tag popping laterally out of the right edge
              Box(modifier = Modifier.clipToBounds()) {
                Box(
                  modifier = Modifier
                    .graphicsLayer {
                      translationX = tagSlideX.value * (size.width + 12.dp.toPx())
                    }
                    .background(palette.stingerTagBg)
                    .border(2.dp, palette.border)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                  Text(
                    text = active.tag,
                    fontFamily = WorkupFonts.JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = palette.stingerTagFg,
                    maxLines = 1,
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(6.dp))

          // Part 1: Full-width Horizon Shutter Rail with mechanical notch ticks
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(5.dp)
              .graphicsLayer {
                scaleX = railScaleX.value
                transformOrigin = TransformOrigin(railPivotX, 0.5f)
              },
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawRect(color = palette.stingerBg, size = size)
              drawRect(
                color = palette.stingerBracket,
                topLeft = Offset(0f, 0f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.28f, size.height),
              )
            }
          }
        }
      }
    }
  }
}
