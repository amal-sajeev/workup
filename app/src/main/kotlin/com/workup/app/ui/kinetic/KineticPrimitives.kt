package com.workup.app.ui.kinetic

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workup.app.domain.ExerciseDifficulty
import com.workup.app.ui.WorkupTab
import com.workup.app.ui.theme.LocalAnimationsEnabled
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts

/**
 * Skewed parallelogram shape for 2000s kinetic pills, chips, and dock items.
 */
class SkewParallelogramShape(private val slantDp: Dp = 8.dp) : Shape {
  override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
    val slant = with(density) { slantDp.toPx() }.coerceAtMost(size.width * 0.25f)
    val path = Path().apply {
      moveTo(slant, 0f)
      lineTo(size.width, 0f)
      lineTo(size.width - slant, size.height)
      lineTo(0f, size.height)
      close()
    }
    return Outline.Generic(path)
  }
}

enum class KineticButtonStyle { DEFAULT, PRIMARY, MINT, SUBTLE }

/**
 * Tactile 2000s physical button with verified high-contrast colors across every theme,
 * minimum 44dp touch height, and hard offset shadow compression on press.
 */
@Composable
fun KineticButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  style: KineticButtonStyle = KineticButtonStyle.DEFAULT,
  enabled: Boolean = true,
  leadingContent: (@Composable () -> Unit)? = null,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val density = LocalDensity.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val press by animateFloatAsState(
    targetValue = if (isPressed && enabled) 1f else 0f,
    animationSpec = if (animationsEnabled) spring(dampingRatio = 0.6f, stiffness = 700f) else tween(0),
    label = "btnPress",
  )

  val bg = when (style) {
    KineticButtonStyle.DEFAULT -> palette.plateWhite
    KineticButtonStyle.PRIMARY -> palette.primaryBtnBg
    KineticButtonStyle.MINT -> palette.accentBtnBg
    KineticButtonStyle.SUBTLE -> palette.subtleBtnBg
  }
  val fg = when (style) {
    KineticButtonStyle.DEFAULT -> palette.ink
    KineticButtonStyle.PRIMARY -> palette.primaryBtnFg
    KineticButtonStyle.MINT -> palette.accentBtnFg
    KineticButtonStyle.SUBTLE -> palette.subtleBtnFg
  }
  val borderColor = when (style) {
    KineticButtonStyle.PRIMARY -> palette.primaryBtnBorder
    else -> palette.border
  }
  val shadowDp = 3.dp
  val shadowPx = with(density) { shadowDp.toPx() }
  val shift = shadowPx * 0.72f * press

  Box(
    modifier = modifier
      .graphicsLayer {
        translationX = shift
        translationY = shift
        alpha = if (enabled) 1f else 0.48f
      }
      .padding(end = shadowDp, bottom = shadowDp)
      .drawBehind {
        val curr = (shadowPx * (1f - 0.72f * press)).coerceAtLeast(0.5f)
        drawRect(
          color = palette.shadow,
          topLeft = Offset(curr, curr),
          size = size,
        )
      }
      .background(bg)
      .border(1.8.dp, borderColor)
      .clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
      if (leadingContent != null) leadingContent()
      Text(
        text = text,
        fontFamily = WorkupFonts.Anton,
        fontSize = 13.5.sp,
        letterSpacing = 0.9.sp,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Hero angled physical Start slab with verified high-contrast label & sublabel across all themes.
 */
@Composable
fun PowerStartButton(
  label: String,
  subLabel: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val density = LocalDensity.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val press by animateFloatAsState(
    targetValue = if (isPressed) 1f else 0f,
    animationSpec = if (animationsEnabled) spring(dampingRatio = 0.58f, stiffness = 620f) else tween(0),
    label = "powerPress",
  )

  val slant = remember { SkewParallelogramShape(14.dp) }
  val shadowPx = with(density) { 5.dp.toPx() }
  val shift = shadowPx * 0.7f * press

  Box(
    modifier = modifier
      .graphicsLayer {
        translationX = shift
        translationY = shift
        if (animationsEnabled) {
          val s = 1f - 0.025f * press
          scaleX = s
          scaleY = s
        }
      }
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .drawBehind {
        val slantPx = 14.dp.toPx().coerceAtMost(size.width * 0.2f)
        val curr = (shadowPx * (1f - 0.7f * press)).coerceAtLeast(1f)
        val shadowPath = Path().apply {
          moveTo(slantPx + curr, curr)
          lineTo(size.width + curr, curr)
          lineTo(size.width - slantPx + curr, size.height + curr)
          lineTo(curr, size.height + curr)
          close()
        }
        drawPath(shadowPath, color = palette.slashAccent)
      }
      .clip(slant)
      .background(palette.powerBg)
      .drawBehind {
        val slantPx = 14.dp.toPx().coerceAtMost(size.width * 0.2f)
        val inset = 4.dp.toPx()
        val innerPath = Path().apply {
          moveTo(slantPx + inset, inset)
          lineTo(size.width - inset, inset)
          lineTo(size.width - slantPx - inset, size.height - inset)
          lineTo(inset, size.height - inset)
          close()
        }
        drawPath(innerPath, color = palette.powerRing, style = Stroke(width = 1.6.dp.toPx()))
      }
      .defaultMinSize(minHeight = 64.dp)
      .padding(horizontal = 24.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = label,
        fontFamily = WorkupFonts.Anton,
        fontStyle = FontStyle.Italic,
        fontSize = 22.sp,
        letterSpacing = 1.6.sp,
        color = palette.powerFg,
      )
      Text(
        text = subLabel,
        fontFamily = WorkupFonts.JetBrainsMono,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        letterSpacing = 1.1.sp,
        color = palette.powerSubFg,
      )
    }
  }
}

/**
 * Skewed selectable chip with matched parallelogram shadow and high-contrast selected state.
 */
@Composable
fun KineticChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val slant = remember { SkewParallelogramShape(6.dp) }
  val bg = if (selected) palette.chipSelectedBg else palette.plateWhite
  val fg = if (selected) palette.chipSelectedFg else palette.ink
  val border = if (selected) palette.chipSelectedBorder else palette.border

  Box(
    modifier = modifier
      .padding(end = 3.dp, bottom = 3.dp)
      .drawBehind {
        if (selected) {
          val slantPx = 6.dp.toPx().coerceAtMost(size.width * 0.25f)
          val s = 3.dp.toPx()
          val shadowPath = Path().apply {
            moveTo(slantPx + s, s)
            lineTo(size.width + s, s)
            lineTo(size.width - slantPx + s, size.height + s)
            lineTo(s, size.height + s)
            close()
          }
          drawPath(shadowPath, color = palette.slashAccent)
        }
      }
      .clip(slant)
      .background(bg)
      .border(1.6.dp, border, slant)
      .clickable(role = Role.Button, onClick = onClick)
      .defaultMinSize(minHeight = 38.dp)
      .padding(horizontal = 13.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      fontFamily = WorkupFonts.InterTight,
      fontWeight = FontWeight.ExtraBold,
      fontSize = 12.5.sp,
      color = fg,
      maxLines = 1,
    )
  }
}

/**
 * Segmented 2000s horizontal gauge for descriptive cumulative references.
 */
@Composable
fun SegmentedGauge(
  fraction: Float,
  modifier: Modifier = Modifier,
  height: Dp = 12.dp,
  altTone: Boolean = false,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val clamped = fraction.coerceIn(0f, 1f)
  val animated by animateFloatAsState(
    targetValue = clamped,
    animationSpec = if (animationsEnabled) spring(dampingRatio = 0.8f, stiffness = 240f) else tween(0),
    label = "gaugeFill",
  )

  val fillColor = if (altTone) palette.gaugeFillAlt else palette.gaugeFill

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(height),
  ) {
    val slant = 6.dp.toPx()
    val trackPath = Path().apply {
      moveTo(slant, 0f)
      lineTo(size.width, 0f)
      lineTo(size.width - slant, size.height)
      lineTo(0f, size.height)
      close()
    }
    drawPath(trackPath, color = palette.gaugeTrack)

    val fillWidth = (size.width - slant) * animated
    if (fillWidth > 1f) {
      val fillPath = Path().apply {
        moveTo(slant, 0f)
        lineTo(slant + fillWidth, 0f)
        lineTo(fillWidth, size.height)
        lineTo(0f, size.height)
        close()
      }
      drawPath(fillPath, color = fillColor)
    }

    val segCount = 10
    for (i in 1 until segCount) {
      val xTop = slant + (size.width - slant) * (i.toFloat() / segCount)
      drawLine(
        color = palette.plateWhite.copy(alpha = 0.85f),
        start = Offset(xTop, 0f),
        end = Offset(xTop - slant, size.height),
        strokeWidth = 1.6.dp.toPx(),
      )
    }
    drawPath(trackPath, color = palette.border, style = Stroke(width = 1.4.dp.toPx()))
  }
}

/**
 * Diagonal 2000s kinetic stripe divider clipped cleanly inside its border.
 */
@Composable
fun KineticStripeRule(modifier: Modifier = Modifier, height: Dp = 8.dp) {
  val palette = LocalKineticPalette.current
  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .border(1.dp, palette.border),
  ) {
    clipRect {
      drawRect(color = palette.plateMint)
      val stripeWidth = 8.dp.toPx()
      var x = -size.height
      while (x < size.width + size.height) {
        val p = Path().apply {
          moveTo(x, size.height)
          lineTo(x + stripeWidth * 0.5f, size.height)
          lineTo(x + size.height + stripeWidth * 0.5f, 0f)
          lineTo(x + size.height, 0f)
          close()
        }
        drawPath(p, color = palette.border.copy(alpha = 0.85f))
        x += stripeWidth * 1.4f
      }
    }
  }
}

/**
 * Clean 2000s page header without kickers, eyebrows, or filler subtitles.
 * Follows Compose convention: [modifier] is the first optional parameter.
 */
@Composable
fun KineticSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  trailingText: String? = null,
) {
  val palette = LocalKineticPalette.current

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(bottom = 2.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.Bottom,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = title,
        fontFamily = WorkupFonts.DelaGothic,
        fontSize = 24.sp,
        lineHeight = 27.sp,
        color = palette.ink,
        modifier = Modifier.weight(1f),
      )
      if (!trailingText.isNullOrBlank()) {
        Text(
          text = trailingText,
          fontFamily = WorkupFonts.JetBrainsMono,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp,
          color = palette.ink2,
        )
      }
    }
    KineticStripeRule(height = 6.dp)
  }
}

/**
 * Floating 2000s skewed bottom navigation dock with 48dp touch height.
 */
@Composable
fun KineticBottomDock(
  tabs: List<WorkupTab>,
  currentTab: WorkupTab,
  onSelect: (WorkupTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val slant = remember { SkewParallelogramShape(7.dp) }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .background(palette.plateWhite)
      .drawBehind {
        drawLine(
          color = palette.border,
          start = Offset(0f, 0f),
          end = Offset(size.width, 0f),
          strokeWidth = 2.dp.toPx(),
        )
      }
      .padding(horizontal = 8.dp, vertical = 7.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      tabs.forEach { tab ->
        val selected = tab == currentTab
        val lift by animateFloatAsState(
          targetValue = if (selected) -3f else 0f,
          animationSpec = if (animationsEnabled) spring(dampingRatio = 0.65f, stiffness = 500f) else tween(0),
          label = "dockLift",
        )
        DockItem(
          tab = tab,
          selected = selected,
          liftDp = lift,
          slant = slant,
          onClick = { onSelect(tab) },
        )
      }
    }
  }
}

@Composable
private fun RowScope.DockItem(
  tab: WorkupTab,
  selected: Boolean,
  liftDp: Float,
  slant: Shape,
  onClick: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val bg = if (selected) palette.accentBtnBg else Color.Transparent
  val fg = if (selected) palette.accentBtnFg else palette.ink2

  Box(
    modifier = Modifier
      .weight(1f)
      .height(48.dp)
      .graphicsLayer {
        translationY = liftDp * density
      }
      .padding(end = 3.dp, bottom = 3.dp)
      .drawBehind {
        if (selected) {
          val slantPx = 7.dp.toPx().coerceAtMost(size.width * 0.25f)
          val s = 3.dp.toPx()
          val shadowPath = Path().apply {
            moveTo(slantPx + s, s)
            lineTo(size.width + s, s)
            lineTo(size.width - slantPx + s, size.height + s)
            lineTo(s, size.height + s)
            close()
          }
          drawPath(shadowPath, color = palette.slashAccent)
        }
      }
      .clip(slant)
      .background(bg)
      .then(if (selected) Modifier.border(2.dp, palette.border, slant) else Modifier)
      .clickable(role = Role.Tab, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = tab.code,
      fontFamily = WorkupFonts.Anton,
      fontSize = 14.5.sp,
      letterSpacing = 0.9.sp,
      color = fg,
      maxLines = 1,
    )
  }
}

/**
 * Unified top header for dedicated nested sub-scenes with tactile BACK button (48dp touch target)
 * and crisp 2000s stripe divider.
 */
@Composable
fun SubSceneHeader(
  title: String,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  val palette = LocalKineticPalette.current

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(bottom = 2.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      KineticButton(
        text = "← BACK",
        style = KineticButtonStyle.SUBTLE,
        onClick = onBack,
        modifier = Modifier.testTag("subscene_back_button"),
      )
      Text(
        text = title,
        fontFamily = WorkupFonts.DelaGothic,
        fontSize = 20.sp,
        lineHeight = 23.sp,
        color = palette.ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (trailingContent != null) {
        trailingContent()
      }
    }
    KineticStripeRule(height = 6.dp)
  }
}

/**
 * Clean flat-divider navigation row for directory slabs (Home choices, Log hub, Setup directory).
 * Guarantees >= 56dp height and crisp contrast without nested cards.
 */
@Composable
fun KineticNavRow(
  title: String,
  cta: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  detail: String? = null,
  ctaStyle: KineticButtonStyle = KineticButtonStyle.DEFAULT,
  ctaTestTag: String? = null,
) {
  val palette = LocalKineticPalette.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        fontFamily = WorkupFonts.InterTight,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.5.sp,
        color = palette.ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!detail.isNullOrBlank()) {
        Text(
          text = detail,
          fontFamily = WorkupFonts.JetBrainsMono,
          fontWeight = FontWeight.Bold,
          fontSize = 11.sp,
          color = palette.ink2,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    KineticButton(
      text = cta,
      style = ctaStyle,
      onClick = onClick,
      modifier = if (ctaTestTag != null) Modifier.testTag(ctaTestTag) else Modifier,
    )
  }
}

@Composable
fun KineticFlatDivider(modifier: Modifier = Modifier) {
  val palette = LocalKineticPalette.current
  HorizontalDivider(
    modifier = modifier,
    thickness = 1.5.dp,
    color = palette.border.copy(alpha = 0.25f),
  )
}

/**
 * Sticky bottom action bar for editor/builder sub-scenes and active sessions
 * so primary save/action buttons stay 1 tap away without scrolling.
 */
@Composable
fun SubSceneStickyFooter(
  modifier: Modifier = Modifier,
  content: @Composable RowScope.() -> Unit,
) {
  val palette = LocalKineticPalette.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .background(palette.plateWhite)
      .drawBehind {
        drawLine(
          color = palette.border,
          start = Offset(0f, 0f),
          end = Offset(size.width, 0f),
          strokeWidth = 2.dp.toPx(),
        )
      }
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    content = content,
  )
}

/**
 * Crisp 2000s 3-pip hardware difficulty indicator (EASY / MED / HARD) with verified WCAG contrast.
 */
@Composable
fun DifficultyBadge(
  difficulty: ExerciseDifficulty,
  modifier: Modifier = Modifier,
) {
  val palette = LocalKineticPalette.current
  val bg = when (difficulty) {
    ExerciseDifficulty.BEGINNER -> palette.diffEasyBg
    ExerciseDifficulty.INTERMEDIATE -> palette.diffMedBg
    ExerciseDifficulty.ADVANCED -> palette.diffHardBg
  }
  val fg = when (difficulty) {
    ExerciseDifficulty.BEGINNER -> palette.diffEasyFg
    ExerciseDifficulty.INTERMEDIATE -> palette.diffMedFg
    ExerciseDifficulty.ADVANCED -> palette.diffHardFg
  }

  Row(
    modifier = modifier
      .background(bg)
      .border(1.dp, palette.border)
      .padding(horizontal = 6.dp, vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    // 3 stepped mechanical level pips
    Canvas(
      modifier = Modifier
        .height(8.dp)
        .padding(end = 1.dp)
        .defaultMinSize(minWidth = 14.dp),
    ) {
      val barW = 3.2.dp.toPx()
      val gap = 1.8.dp.toPx()
      for (i in 0 until 3) {
        val hFrac = when (i) {
          0 -> 0.5f
          1 -> 0.75f
          else -> 1f
        }
        val barH = size.height * hFrac
        val filled = i < difficulty.level
        drawRect(
          color = if (filled) fg else fg.copy(alpha = 0.28f),
          topLeft = Offset(i * (barW + gap), size.height - barH),
          size = Size(barW, barH),
        )
      }
    }
    Text(
      text = difficulty.shortCode,
      fontFamily = WorkupFonts.JetBrainsMono,
      fontWeight = FontWeight.Bold,
      fontSize = 9.5.sp,
      letterSpacing = 0.6.sp,
      color = fg,
      maxLines = 1,
    )
  }
}

/**
 * Safely opens a verified YouTube Short tutorial externally via Android VIEW intent
 * (keeps the app 100% local with zero INTERNET permission).
 */
fun openExternalTutorialUrl(context: Context, url: String): Boolean {
  return runCatching {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
  }.isSuccess
}

/**
 * Compact tactile 2000s button that opens a short YouTube form tutorial.
 */
@Composable
fun YoutubeTutorialButton(
  url: String,
  onClickOpen: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  KineticButton(
    text = "▶ YT",
    style = KineticButtonStyle.SUBTLE,
    onClick = { onClickOpen(url) },
    modifier = modifier,
  )
}
