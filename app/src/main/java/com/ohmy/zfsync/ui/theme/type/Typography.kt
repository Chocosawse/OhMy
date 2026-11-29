package com.ohmy.zfsync.ui.theme.type

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ohmy.zfsync.R

/*
 * Editorial, zine-like type: a high-contrast serif (Newsreader) for headings, section headers and
 * photo names, over a neutral grotesque (Inter) for reading text, labels and controls, and a mono
 * (JetBrains Mono, [MonoFontFamily]) for data readouts.
 *
 * Every text style in the app comes from here, every size and line height from Material 3's
 * baseline scale, letter spacing from the fonts themselves:
 * - [AppTypography]: Material's fifteen roles (MaterialTheme.typography).
 * - [AppMonoTypography]: the mono roles, at Material's own sizes (MaterialTheme.monoTypography).
 * - [DateImprintTextStyle] and [FilmEdgeTextStyle]: two decorative faces (the film's numbers are
 *   sized by the film strip itself).
 * Emphasis (medium, bold) is a weight at the call site, never a new size.
 *
 * Both are variable fonts, subset to Latin (licenses in licenses/fonts). Newsreader also has an
 * optical-size axis, which Android doesn't set from the text size, so each serif size range gets
 * its own family pinned to a matching optical size: finer contrast and tighter spacing for big
 * headings, sturdier shapes for smaller titles.
 */

@OptIn(ExperimentalTextApi::class)
private fun newsreader(opticalSize: Float) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium).map { weight ->
        Font(
            resId = R.font.newsreader,
            weight = weight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight),
                FontVariation.Setting("opsz", opticalSize),
            ),
        )
    },
)

private val NewsreaderDisplay = newsreader(opticalSize = 72f)
private val NewsreaderHeadline = newsreader(opticalSize = 36f)
private val NewsreaderTitle = newsreader(opticalSize = 20f)

@OptIn(ExperimentalTextApi::class)
private val Inter = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).flatMap { weight ->
        listOf(
            Font(
                resId = R.font.inter,
                weight = weight,
                style = FontStyle.Normal,
                variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
            ),
            Font(
                resId = R.font.inter_italic,
                weight = weight,
                style = FontStyle.Italic,
                variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
            ),
        )
    },
)

/**
 * JetBrains Mono, for data readouts (file names, exposure, timestamps), where fixed-width digits
 * keep values from jittering as they change. Variable, so real bold rather than a synthetic one.
 */
@OptIn(ExperimentalTextApi::class)
val MonoFontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.jetbrains_mono,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

/**
 * DSEG7 Classic (OFL, shipped unmodified: its license reserves the name for the original), a
 * seven-segment face for the photo's date imprint, like a film camera's LED date back. Digits,
 * spaces and the colon only; no apostrophe.
 */
private val DateImprintFontFamily = FontFamily(Font(R.font.dseg7_classic_bold, FontWeight.Bold))

/**
 * Material 3's baseline type scale (Compose's default Typography): every size and line height in
 * the app comes from it. The roles below set the faces and weights.
 */
private val Baseline = Typography()

/**
 * Letter spacing: each font's own. Material's baseline tracking is tuned for Roboto and opens up
 * Newsreader, Inter and JetBrains Mono, whose built-in spacing is already right.
 */
private val FontsOwnSpacing = 0.sp

/** [base]'s size and leading in a Newsreader optical size, regular weight. */
private fun serif(base: TextStyle, family: FontFamily) =
    base.copy(fontFamily = family, fontWeight = FontWeight.Normal, letterSpacing = FontsOwnSpacing)

/** [base]'s size and leading in Inter. */
private fun sans(base: TextStyle, weight: FontWeight = FontWeight.Normal) =
    base.copy(fontFamily = Inter, fontWeight = weight, letterSpacing = FontsOwnSpacing)

/**
 * Material's type scale, re-set: display/headline/titleLarge/titleMedium are serif (titleMedium is
 * the section header size), the rest Inter.
 */
val AppTypography = Typography(
    displayLarge = serif(Baseline.displayLarge, NewsreaderDisplay),
    displayMedium = serif(Baseline.displayMedium, NewsreaderDisplay),
    displaySmall = serif(Baseline.displaySmall, NewsreaderDisplay),
    headlineLarge = serif(Baseline.headlineLarge, NewsreaderHeadline),
    headlineMedium = serif(Baseline.headlineMedium, NewsreaderHeadline),
    headlineSmall = serif(Baseline.headlineSmall, NewsreaderHeadline),
    titleLarge = serif(Baseline.titleLarge, NewsreaderTitle),
    titleMedium = serif(Baseline.titleMedium, NewsreaderTitle),
    titleSmall = sans(Baseline.titleSmall, weight = FontWeight.Medium),
    bodyLarge = sans(Baseline.bodyLarge),
    bodyMedium = sans(Baseline.bodyMedium),
    bodySmall = sans(Baseline.bodySmall),
    labelLarge = sans(Baseline.labelLarge, weight = FontWeight.Medium),
    labelMedium = sans(Baseline.labelMedium, weight = FontWeight.Medium),
    labelSmall = sans(Baseline.labelSmall, weight = FontWeight.Medium),
)

/**
 * The mono roles, for data readouts (status, timestamps, exposure, file numbers): fixed-width
 * digits keep values from jittering as they change. Material has no mono roles, so these follow
 * its naming and take its sizes: [monoLarge] is bodyLarge's, [monoMedium] labelMedium's and
 * [monoSmall] labelSmall's.
 */
@Immutable
data class MonoTypography(
    /** Values to read at a glance: exposure readings, typed-in values. */
    val monoLarge: TextStyle,
    /** Status and readout lines: the status row, file names, the caption date, step numbers. */
    val monoMedium: TextStyle,
    /** Small labels: the date over the title, reading captions, tile numbers and chips. */
    val monoSmall: TextStyle,
)

/** [base]'s size and leading in JetBrains Mono, regular weight. */
private fun mono(base: TextStyle) =
    base.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Normal, letterSpacing = FontsOwnSpacing)

val AppMonoTypography = MonoTypography(
    monoLarge = mono(Baseline.bodyLarge),
    monoMedium = mono(Baseline.labelMedium),
    monoSmall = mono(Baseline.labelSmall),
)

/** The mono roles, beside MaterialTheme.typography. */
val MaterialTheme.monoTypography: MonoTypography
    @Composable
    @ReadOnlyComposable
    get() = AppMonoTypography

/**
 * The photo's date imprint: DSEG7's seven-segment digits, like a film camera's LED date back, at
 * bodyMedium's size. Fixed, not relative to the photo, so it's never large on a big screen.
 */
val DateImprintTextStyle = Baseline.bodyMedium.copy(
    fontFamily = DateImprintFontFamily,
    fontWeight = FontWeight.Bold,
)

/**
 * The film strip's edge numbers, printed between the sprocket holes as on real film. Their size is
 * the film's, not a text role's: the strip sets it from its own perforation band.
 */
val FilmEdgeTextStyle = TextStyle(
    fontFamily = MonoFontFamily,
    letterSpacing = FontsOwnSpacing,
)
