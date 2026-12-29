package com.workup.app.ui.kinetic

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.workup.app.domain.ExerciseDifficulty
import com.workup.app.ui.WorkupTab
import com.workup.app.ui.theme.LocalAnimationsEnabled
import com.workup.app.ui.theme.LocalKineticPalette
import com.workup.app.ui.theme.WorkupFonts
import com.workup.app.ui.theme.WorkupType

/**
 * Skewed 2000s parallelogram shape used for pills, chips, and dock plates.
 */
class SkewParallelogramShape(private val slantDp: Dp = 8.dp) : Shape {
  override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
    val slantPx = with(density) { slantDp.toPx() }.coerceAtMost(size.width * 0.28f)
    val path = Path().apply {
      moveTo(slantPx, 0f)
      lineTo(size.width, 0f)
      lineTo(size.width - slantPx, size.height)
      lineTo(0f, size.height)
      close()
    }
    return Outline.Generic(path)
  }
}

enum class KineticButtonStyle {
  DEFAULT,
  PRIMARY,
  MINT,
  SUBTLE,
}

/**
 * Physical 2000s tactile button with 48dp accessible touch target, deferred GPU press recoil,
 * hard offset shadow, and crisp readable label across all 3 themes.
 */
@Composable
fun KineticButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  style: KineticButtonStyle = KineticButtonStyle.DEFAULT,
  enabled: Boolean = true,
  contentDescription: String? = null,
  leadingContent: (@Composable () -> Unit)? = null,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val pressState = animateFloatAsState(
    targetValue = if (isPressed && enabled) 1f else 0f,
    animationSpec = if (animationsEnabled) spring(dampingRatio = 0.62f, stiffness = 700f) else tween(0),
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

  Box(
    modifier = modifier
      .then(
        if (contentDescription != null) {
          Modifier.semantics { this.contentDescription = contentDescription }
        } else {
          Modifier
        },
      )
      .graphicsLayer {
        val press = if (animationsEnabled) pressState.value else 0f
        val shift = shadowDp.toPx() * 0.72f * press
        translationX = shift
        translationY = shift
        alpha = if (enabled) 1f else 0.48f
      }
      .padding(end = shadowDp, bottom = shadowDp)
      .drawBehind {
        val shadowPx = shadowDp.toPx()
        val press = if (animationsEnabled) pressState.value else 0f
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
      .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
        style = WorkupType.Button,
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Hero angled physical Start slab with verified high-contrast label & readable 12sp sublabel.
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
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val pressState = animateFloatAsState(
    targetValue = if (isPressed) 1f else 0f,
    animationSpec = if (animationsEnabled) spring(dampingRatio = 0.60f, stiffness = 660f) else tween(0),
    label = "powerPress",
  )

  val slant = remember { SkewParallelogramShape(14.dp) }

  Box(
    modifier = modifier
      .graphicsLayer {
        val press = if (animationsEnabled) pressState.value else 0f
        val shift = 5.dp.toPx() * 0.7f * press
        translationX = shift
        translationY = shift
        if (animationsEnabled) {
          val s = 1f - 0.022f * press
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
        val press = if (animationsEnabled) pressState.value else 0f
        val curr = (5.dp.toPx() * (1f - 0.7f * press)).coerceAtLeast(1f)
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
      .drawWithCache {
        val slantPx = 14.dp.toPx().coerceAtMost(size.width * 0.2f)
        val inset = 4.dp.toPx()
        val innerPath = Path().apply {
          moveTo(slantPx + inset, inset)
          lineTo(size.width - inset, inset)
          lineTo(size.width - slantPx - inset, size.height - inset)
          lineTo(inset, size.height - inset)
          close()
        }
        val ringStroke = Stroke(width = 1.6.dp.toPx())
        onDrawBehind {
          drawPath(innerPath, color = palette.powerRing, style = ringStroke)
        }
      }
      .defaultMinSize(minHeight = 68.dp)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Text(
        text = label,
        fontFamily = WorkupFonts.Anton,
        fontStyle = FontStyle.Italic,
        fontSize = 21.sp,
        lineHeight = 24.sp,
        letterSpacing = 1.2.sp,
        color = palette.powerFg,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subLabel,
        style = WorkupType.DataLabel,
        letterSpacing = 0.8.sp,
        color = palette.powerSubFg,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Skewed selectable chip with matched parallelogram shadow, 44dp+ hit height, and 13.5sp label.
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
      .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
      .padding(horizontal = 14.dp, vertical = 9.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = WorkupType.Chip,
      color = fg,
      maxLines = 1,
    )
  }
}

/**
 * Sharp 2000s hard-bordered text field that matches Workup's physical slab system
 * across Paper Mint, Kinetic Classic, and Cyber Slate with WCAG-verified contrast.
 */
@Composable
fun KineticTextField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  placeholder: String = "",
  singleLine: Boolean = true,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  trailingClear: Boolean = false,
) {
  val palette = LocalKineticPalette.current
  val interactionSource = remember { MutableInteractionSource() }
  val isFocused by interactionSource.collectIsFocusedAsState()
  val borderColor = if (isFocused) palette.slashAccent else palette.border
  val borderWidth = if (isFocused) 2.2.dp else 1.6.dp

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      text = label.uppercase(),
      style = WorkupType.DataLabel,
      color = if (isFocused) palette.ink else palette.ink2,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .background(palette.plateWhite)
        .border(borderWidth, borderColor)
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.CenterStart,
      ) {
        if (value.isEmpty() && placeholder.isNotEmpty()) {
          Text(
            text = placeholder,
            style = WorkupType.Body,
            color = palette.ink2.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BasicTextField(
          value = value,
          onValueChange = onValueChange,
          singleLine = singleLine,
          keyboardOptions = keyboardOptions,
          interactionSource = interactionSource,
          textStyle = WorkupType.Body.copy(color = palette.ink),
          cursorBrush = SolidColor(palette.slashAccent),
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (trailingClear && value.isNotEmpty()) {
        Box(
          modifier = Modifier
            .background(palette.subtleBtnBg)
            .border(1.dp, palette.border)
            .clickable(role = Role.Button, onClick = { onValueChange("") })
            .semantics { contentDescription = "Clear $label" }
            .padding(horizontal = 8.dp, vertical = 4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "×",
            fontFamily = WorkupFonts.Anton,
            fontSize = 14.sp,
            color = palette.subtleBtnFg,
          )
        }
      }
    }
  }
}

/**
 * Segmented 2000s horizontal gauge for descriptive cumulative references.
 */
@Composable
fun SegmentedGauge(
  fraction: Float,
  modifier: Modifier = Modifier,
  height: Dp = 14.dp,
  altTone: Boolean = false,
) {
  val palette = LocalKineticPalette.current
  val animationsEnabled = LocalAnimationsEnabled.current
  val clamped = fraction.coerceIn(0f, 1f)
  val animatedState = animateFloatAsState(
    targetValue = clamped,
    animationSpec = if (animationsEnabled) spring(dampingRatio = 0.82f, stiffness = 280f) else tween(0),
    label = "gaugeFill",
  )

  val fillColor = if (altTone) palette.gaugeFillAlt else palette.gaugeFill

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .drawWithCache {
        val slant = 6.dp.toPx()
        val trackPath = Path().apply {
          moveTo(slant, 0f)
          lineTo(size.width, 0f)
          lineTo(size.width - slant, size.height)
          lineTo(0f, size.height)
          close()
        }
        val borderStroke = Stroke(width = 1.4.dp.toPx())
        val sepColor = palette.plateWhite.copy(alpha = 0.85f)
        val sepStroke = 1.6.dp.toPx()
        onDrawBehind {
          drawPath(trackPath, color = palette.gaugeTrack)

          val fillWidth = (size.width - slant) * animatedState.value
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
              color = sepColor,
              start = Offset(xTop, 0f),
              end = Offset(xTop - slant, size.height),
              strokeWidth = sepStroke,
            )
          }
          drawPath(trackPath, color = palette.border, style = borderStroke)
        }
      },
  )
}

/**
 * Diagonal 2000s kinetic stripe divider cached once per width via [drawWithCache].
 */
@Composable
fun KineticStripeRule(modifier: Modifier = Modifier, height: Dp = 6.dp) {
  val palette = LocalKineticPalette.current
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .border(1.dp, palette.border)
      .drawWithCache {
        val stripeWidth = 8.dp.toPx()
        val combined = Path().apply {
          var x = -size.height
          while (x < size.width + size.height) {
            moveTo(x, size.height)
            lineTo(x + stripeWidth * 0.5f, size.height)
            lineTo(x + size.height + stripeWidth * 0.5f, 0f)
            lineTo(x + size.height, 0f)
            close()
            x += stripeWidth * 1.4f
          }
        }
        val stripeColor = palette.border.copy(alpha = 0.85f)
        onDrawBehind {
          clipRect {
            drawRect(color = palette.plateMint)
            drawPath(combined, color = stripeColor)
          }
        }
      },
  )
}

/**
 * Clean 2000s page header without kickers, eyebrows, or filler subtitles.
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
        style = WorkupType.ScreenTitle,
        color = palette.ink,
        modifier = Modifier.weight(1f),
      )
      if (!trailingText.isNullOrBlank()) {
        Text(
          text = trailingText,
          style = WorkupType.DataLabel,
          color = palette.ink2,
          modifier = Modifier.padding(start = 8.dp, bottom = 2.dp),
        )
      }
    }
    KineticStripeRule(height = 6.dp)
  }
}

/**
 * Floating 2000s skewed bottom navigation dock with 52dp accessible touch targets.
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
      .padding(horizontal = 8.dp, vertical = 6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      tabs.forEach { tab ->
        val selected = tab == currentTab
        val liftState = animateFloatAsState(
          targetValue = if (selected) -3f else 0f,
          animationSpec = if (animationsEnabled) spring(dampingRatio = 0.68f, stiffness = 540f) else tween(0),
          label = "dockLift",
        )
        DockItem(
          tab = tab,
          selected = selected,
          liftProvider = { liftState.value },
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
  liftProvider: () -> Float,
  slant: Shape,
  onClick: () -> Unit,
) {
  val palette = LocalKineticPalette.current
  val bg = if (selected) palette.accentBtnBg else Color.Transparent
  val fg = if (selected) palette.accentBtnFg else palette.ink2

  Box(
    modifier = Modifier
      .weight(1f)
      .height(50.dp)
      .graphicsLayer {
        translationY = liftProvider() * density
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
      .clickable(role = Role.Tab, onClick = onClick)
      .semantics { contentDescription = "${tab.label} tab" },
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = tab.code,
      fontFamily = WorkupFonts.Anton,
      fontSize = 15.sp,
      letterSpacing = 0.9.sp,
      color = fg,
      maxLines = 1,
    )
  }
}

/**
 * Unified top header for dedicated nested sub-scenes with 48dp BACK button.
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
        contentDescription = "Go back",
        onClick = onBack,
        modifier = Modifier.testTag("subscene_back_button"),
      )
      Text(
        text = title,
        style = WorkupType.SubSceneTitle,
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
 * Uses readable 16sp InterTight titles and 13.5sp InterTight details (no tiny mono subtitles).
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
      .defaultMinSize(minHeight = 60.dp)
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style = WorkupType.RowTitle,
        color = palette.ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!detail.isNullOrBlank()) {
        Text(
          text = detail,
          style = WorkupType.Detail,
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
 * Sticky bottom action bar for editor/builder sub-scenes and active sessions.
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
 * Crisp 2000s 3-pip hardware difficulty indicator (EASY / MED / HARD) at 12sp readability floor.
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
      .semantics { contentDescription = "Difficulty: ${difficulty.label}" }
      .background(bg)
      .border(1.2.dp, palette.border)
      .padding(horizontal = 7.dp, vertical = 3.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Canvas(
      modifier = Modifier
        .height(10.dp)
        .defaultMinSize(minWidth = 15.dp),
    ) {
      val barW = 3.5.dp.toPx()
      val gap = 2.dp.toPx()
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
      style = WorkupType.DataLabel,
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
 * Tactile 2000s button that opens a short YouTube form tutorial.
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
    contentDescription = "Watch short YouTube tutorial",
    onClick = { onClickOpen(url) },
    modifier = modifier,
  )
}
