package com.workup.app

import androidx.compose.ui.graphics.Color
import com.workup.app.domain.AppThemeStyle
import com.workup.app.ui.theme.KineticPalette
import com.workup.app.ui.theme.paletteForStyle
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Automated WCAG 2.1 contrast audit across EVERY foreground/background color pairing
 * in all three Workup themes (Paper Mint, Kinetic Classic, Cyber Slate).
 */
class ThemeContrastAuditTest {

  private fun linearize(channel: Float): Double {
    val c = channel.toDouble()
    return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
  }

  private fun relativeLuminance(color: Color): Double {
    return 0.2126 * linearize(color.red) +
      0.7152 * linearize(color.green) +
      0.0722 * linearize(color.blue)
  }

  private fun contrastRatio(fg: Color, bg: Color): Double {
    val l1 = relativeLuminance(fg)
    val l2 = relativeLuminance(bg)
    return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
  }

  private fun assertContrast(theme: String, label: String, fg: Color, bg: Color, minRatio: Double = 4.5) {
    val ratio = contrastRatio(fg, bg)
    assertTrue(
      "[$theme] $label contrast ratio %.2f is below %.1f".format(ratio, minRatio),
      ratio >= minRatio,
    )
  }

  @Test
  fun allThemesMeetWcagAAContrastOnEverySurface() {
    for (style in AppThemeStyle.entries) {
      val p: KineticPalette = paletteForStyle(style)
      val name = style.label

      // Primary paper & white plate text
      assertContrast(name, "ink on paper", p.ink, p.paper, 7.0)
      assertContrast(name, "ink2 on paper", p.ink2, p.paper, 4.5)
      assertContrast(name, "ink on plateWhite", p.ink, p.plateWhite, 7.0)
      assertContrast(name, "ink2 on plateWhite", p.ink2, p.plateWhite, 4.5)
      assertContrast(name, "ink3 on plateWhite", p.ink3, p.plateWhite, 4.5)

      // Mint/accent plate text
      assertContrast(name, "ink on plateMint", p.ink, p.plateMint, 7.0)
      assertContrast(name, "ink2 on plateMint", p.ink2, p.plateMint, 4.5)
      assertContrast(name, "ink on plateMintBottom", p.ink, p.plateMintBottom, 7.0)
      assertContrast(name, "ink2 on plateMintBottom", p.ink2, p.plateMintBottom, 4.5)

      // Ink slab text
      assertContrast(name, "onInk on plateInk", p.onInk, p.plateInk, 7.0)
      assertContrast(name, "onInk2 on plateInk", p.onInk2, p.plateInk, 4.5)
      assertContrast(name, "inkHighlight on plateInk", p.inkHighlight, p.plateInk, 7.0)

      // Elevated & rest surfaces
      assertContrast(name, "ink on panelElevated", p.ink, p.panelElevated, 7.0)
      assertContrast(name, "calmRestFg on calmRestBg", p.calmRestFg, p.calmRestBg, 7.0)
      assertContrast(name, "ink on calmRestBg", p.ink, p.calmRestBg, 7.0)

      // Top bar & band
      assertContrast(name, "topbarFg on topbarBg", p.topbarFg, p.topbarBg, 7.0)
      assertContrast(name, "topbarSub on topbarBg", p.topbarSub, p.topbarBg, 4.5)
      assertContrast(name, "inkHighlight on bandBg", p.inkHighlight, p.bandBg, 4.5)
      assertContrast(name, "bandFg on bandBg", p.bandFg, p.bandBg, 7.0)

      // All button styles & chips
      assertContrast(name, "primaryBtnFg on primaryBtnBg", p.primaryBtnFg, p.primaryBtnBg, 6.0)
      assertContrast(name, "accentBtnFg on accentBtnBg", p.accentBtnFg, p.accentBtnBg, 7.0)
      assertContrast(name, "subtleBtnFg on subtleBtnBg", p.subtleBtnFg, p.subtleBtnBg, 7.0)
      assertContrast(name, "chipSelectedFg on chipSelectedBg", p.chipSelectedFg, p.chipSelectedBg, 7.0)
      assertContrast(name, "powerFg on powerBg", p.powerFg, p.powerBg, 7.0)
      assertContrast(name, "powerSubFg on powerBg", p.powerSubFg, p.powerBg, 6.0)

      // Multi-part title stinger & backing card
      assertContrast(name, "stingerFg on stingerBg", p.stingerFg, p.stingerBg, 7.0)
      assertContrast(name, "stingerBadgeFg on stingerBadgeBg", p.stingerBadgeFg, p.stingerBadgeBg, 7.0)
      assertContrast(name, "stingerTagFg on stingerTagBg", p.stingerTagFg, p.stingerTagBg, 4.5)
      assertContrast(name, "stingerBracket on stingerCardBg", p.stingerBracket, p.stingerCardBg, 4.5)
      assertContrast(name, "stingerCardBorder on stingerCardBg", p.stingerCardBorder, p.stingerCardBg, 7.0)

      // 2000s Telemetry visualizations & difficulty badges
      assertContrast(name, "vizWalkOnLight on plateWhite", p.vizWalkOnLight, p.plateWhite, 4.5)
      assertContrast(name, "vizLiftOnLight on plateWhite", p.vizLiftOnLight, p.plateWhite, 4.5)
      assertContrast(name, "vizFlowOnLight on plateWhite", p.vizFlowOnLight, p.plateWhite, 4.5)
      assertContrast(name, "vizWalkOnInk on plateInk", p.vizWalkOnInk, p.plateInk, 7.0)
      assertContrast(name, "vizLiftOnInk on plateInk", p.vizLiftOnInk, p.plateInk, 6.0)
      assertContrast(name, "vizFlowOnInk on plateInk", p.vizFlowOnInk, p.plateInk, 7.0)
      assertContrast(name, "diffEasyFg on diffEasyBg", p.diffEasyFg, p.diffEasyBg, 7.0)
      assertContrast(name, "diffMedFg on diffMedBg", p.diffMedFg, p.diffMedBg, 7.0)
      assertContrast(name, "diffHardFg on diffHardBg", p.diffHardFg, p.diffHardBg, 6.0)
    }
  }
}
