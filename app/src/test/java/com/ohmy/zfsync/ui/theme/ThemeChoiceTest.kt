package com.ohmy.zfsync.ui.theme

import com.ohmy.zfsync.ui.theme.palettes.HoneyGoldPalette
import com.ohmy.zfsync.ui.theme.palettes.NewspaperPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ThemeChoiceTest {

    private val paletteNames = ThemeChoice.allThemeChoices.mapNotNull { it.paletteName }

    @Test
    fun `every palette on offer has a unique name`() {
        assertEquals(paletteNames.distinct(), paletteNames)
    }

    @Test
    fun `a saved app palette name restores the app's palette, not a library one of the same name`() {
        assertSame(NewspaperPalette, (ThemeChoice.fromPaletteName("Newspaper") as ThemeChoice.Palette).palette)
        assertSame(HoneyGoldPalette, (ThemeChoice.fromPaletteName("Honey Gold") as ThemeChoice.Palette).palette)
    }

    @Test
    fun `the app's palettes come last, after the library's`() {
        assertEquals(listOf("Newspaper", "Honey Gold"), paletteNames.takeLast(2))
    }

    @Test
    fun `renamed and unknown names still resolve`() {
        assertSame(HoneyGoldPalette, (ThemeChoice.fromPaletteName("Nikon Yellow") as ThemeChoice.Palette).palette)
        assertSame(ThemeChoice.System, ThemeChoice.fromPaletteName("No Such Palette"))
        assertSame(ThemeChoice.System, ThemeChoice.fromPaletteName(null))
    }
}
