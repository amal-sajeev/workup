package com.workup.app.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import com.workup.app.R

/**
 * Authentic 2000s kinetic typography bundled directly from the gamelib / bot-dashboard aesthetic:
 * - Anton: bold condensed display numerals, skewed pills, cut-in headers
 * - Dela Gothic One: chunky graphic 2000s titles
 * - Saira Condensed: technical subheaders and tags
 * - Inter Tight: crisp modern grotesque body copy
 * - JetBrains Mono: tabular numbers for timers, speed, distance, sets, and weights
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

val WorkupTypography = Typography(
  displayLarge = TextStyle(
    fontFamily = WorkupFonts.Anton,
    fontWeight = FontWeight.Normal,
    fontSize = 42.sp,
    lineHeight = 44.sp,
  ),
  headlineLarge = TextStyle(
    fontFamily = WorkupFonts.DelaGothic,
    fontWeight = FontWeight.Normal,
    fontSize = 26.sp,
    lineHeight = 30.sp,
  ),
  headlineMedium = TextStyle(
    fontFamily = WorkupFonts.DelaGothic,
    fontWeight = FontWeight.Normal,
    fontSize = 20.sp,
    lineHeight = 25.sp,
  ),
  titleLarge = TextStyle(
    fontFamily = WorkupFonts.Anton,
    fontWeight = FontWeight.Normal,
    fontSize = 18.sp,
    letterSpacing = 0.8.sp,
  ),
  titleMedium = TextStyle(
    fontFamily = WorkupFonts.InterTight,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 16.sp,
    lineHeight = 21.sp,
  ),
  bodyLarge = TextStyle(
    fontFamily = WorkupFonts.InterTight,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 21.sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = WorkupFonts.InterTight,
    fontWeight = FontWeight.Normal,
    fontSize = 13.5.sp,
    lineHeight = 19.sp,
  ),
  labelLarge = TextStyle(
    fontFamily = WorkupFonts.SairaCondensed,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
    letterSpacing = 0.9.sp,
  ),
  labelSmall = TextStyle(
    fontFamily = WorkupFonts.JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
    letterSpacing = 0.5.sp,
  ),
)
