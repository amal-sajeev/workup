package com.workup.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.workup.app.R

/**
 * Authentic 2000s kinetic typography paired with Google-Fit-caliber legibility:
 * - Anton: bold condensed display numerals, skewed pills, cut-in headers
 * - Dela Gothic One: chunky graphic 2000s titles
 * - Saira Condensed: technical tags
 * - Inter Tight: crisp grotesque body copy, row titles, and readable descriptions
 * - JetBrains Mono: tabular numbers for timers, speed, distance, sets, weights, and chart axes
 *
 * Strict readability floor: NO text role below 12sp anywhere in the application.
 */
object WorkupFonts {
  val Anton = FontFamily(
    Font(R.font.anton_regular, FontWeight.Normal),
    Font(R.font.anton_regular, FontWeight.Bold),
  )

  val DelaGothic = FontFamily(
    Font(R.font.dela_gothic_one, FontWeight.Normal),
    Font(R.font.dela_gothic_one, FontWeight.Bold),
  )

  val SairaCondensed = FontFamily(
    Font(R.font.saira_condensed_medium, FontWeight.Medium),
    Font(R.font.saira_condensed_bold, FontWeight.Bold),
  )

  val InterTight = FontFamily(
    Font(R.font.inter_tight_regular, FontWeight.Normal),
    Font(R.font.inter_tight_semibold, FontWeight.SemiBold),
    Font(R.font.inter_tight_bold, FontWeight.Bold),
    Font(R.font.inter_tight_extrabold, FontWeight.ExtraBold),
  )

  val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
  )
}

/**
 * Semantic role scale shared across every screen and theme so hierarchy is unmistakable
 * and comfortable to read on mid-range phones in bright light or dark rooms.
 */
object WorkupType {
  val ScreenTitle = TextStyle(
    fontFamily = WorkupFonts.DelaGothic,
    fontSize = 24.sp,
    lineHeight = 28.sp,
  )

  val SubSceneTitle = TextStyle(
    fontFamily = WorkupFonts.DelaGothic,
    fontSize = 20.sp,
    lineHeight = 24.sp,
  )

  val CardTitle = TextStyle(
    fontFamily = WorkupFonts.DelaGothic,
    fontSize = 17.sp,
    lineHeight = 22.sp,
  )

  val RowTitle = TextStyle(
    fontFamily = WorkupFonts.InterTight,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 16.sp,
    lineHeight = 20.sp,
  )

  val Body = TextStyle(
    fontFamily = WorkupFonts.InterTight,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 21.sp,
  )

  val Detail = TextStyle(
    fontFamily = WorkupFonts.InterTight,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.5.sp,
    lineHeight = 18.sp,
  )

  val DataHero = TextStyle(
    fontFamily = WorkupFonts.JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 40.sp,
    lineHeight = 44.sp,
  )

  val DataDisplay = TextStyle(
    fontFamily = WorkupFonts.Anton,
    fontSize = 28.sp,
    lineHeight = 30.sp,
  )

  val DataMetric = TextStyle(
    fontFamily = WorkupFonts.Anton,
    fontSize = 24.sp,
    lineHeight = 26.sp,
  )

  val DataValue = TextStyle(
    fontFamily = WorkupFonts.JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 14.5.sp,
    lineHeight = 18.sp,
  )

  val DataLabel = TextStyle(
    fontFamily = WorkupFonts.JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 12.sp,
    lineHeight = 15.sp,
    letterSpacing = 0.5.sp,
  )

  val Button = TextStyle(
    fontFamily = WorkupFonts.Anton,
    fontSize = 14.5.sp,
    letterSpacing = 0.8.sp,
  )

  val Chip = TextStyle(
    fontFamily = WorkupFonts.InterTight,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 13.5.sp,
    lineHeight = 16.sp,
  )
}

val WorkupTypography = Typography(
  displayLarge = TextStyle(
    fontFamily = WorkupFonts.Anton,
    fontWeight = FontWeight.Normal,
    fontSize = 42.sp,
    lineHeight = 44.sp,
  ),
  headlineLarge = WorkupType.ScreenTitle,
  headlineMedium = WorkupType.SubSceneTitle,
  titleLarge = TextStyle(
    fontFamily = WorkupFonts.Anton,
    fontWeight = FontWeight.Normal,
    fontSize = 18.sp,
    letterSpacing = 0.8.sp,
  ),
  titleMedium = WorkupType.RowTitle,
  bodyLarge = WorkupType.Body,
  bodyMedium = WorkupType.Detail,
  labelLarge = WorkupType.Chip,
  labelSmall = WorkupType.DataLabel,
)
