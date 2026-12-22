package cf.playhi.freezeyou

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainMenuStatusLabelsTest {

    @Test
    fun builtInFiltersMapToTheirMenuKinds() {
        assertEquals(
            MainMenuStatusLabels.FilterKind.DISPLAY_ALL,
            MainMenuStatusLabels.filterKind("all", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.ONLY_FROZEN,
            MainMenuStatusLabels.filterKind("OF", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.ONLY_UNFROZEN,
            MainMenuStatusLabels.filterKind("UF", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.ONLY_ONEKEY,
            MainMenuStatusLabels.filterKind("OO", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.ONEKEY_UNFREEZE,
            MainMenuStatusLabels.filterKind("OOU", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.FREEZE_ONCE_QUIT,
            MainMenuStatusLabels.filterKind("FOQ", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.ONLY_SYSTEM,
            MainMenuStatusLabels.filterKind("OS", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.ONLY_USER,
            MainMenuStatusLabels.filterKind("OU", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.UNFROZEN_USER,
            MainMenuStatusLabels.filterKind("UFU", customCategorySelected = false)
        )
        assertTrue(MainMenuStatusLabels.isBuiltInFilter("all"))
        assertTrue(MainMenuStatusLabels.isBuiltInFilter("UFU"))
    }

    @Test
    fun customCategorySelectionOverridesThePackageListFilter() {
        assertEquals(
            MainMenuStatusLabels.FilterKind.CUSTOM,
            MainMenuStatusLabels.filterKind("com.example.social,com.example.chat", customCategorySelected = true)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.CUSTOM,
            MainMenuStatusLabels.filterKind("all", customCategorySelected = true)
        )
        assertEquals("Social", MainMenuStatusLabels.customCategoryDisplayName(" Social "))
        assertNull(MainMenuStatusLabels.customCategoryDisplayName("   "))
        assertNull(MainMenuStatusLabels.customCategoryDisplayName(null))
        assertNull(MainMenuStatusLabels.customCategoryDisplayName(""))
    }

    @Test
    fun unrecognizedFiltersStayUnrecognized() {
        assertEquals(
            MainMenuStatusLabels.FilterKind.UNRECOGNIZED,
            MainMenuStatusLabels.filterKind("userDefined", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.UNRECOGNIZED,
            MainMenuStatusLabels.filterKind("com.example.app", customCategorySelected = false)
        )
        assertEquals(
            MainMenuStatusLabels.FilterKind.UNRECOGNIZED,
            MainMenuStatusLabels.filterKind("", customCategorySelected = false)
        )
        assertFalse(MainMenuStatusLabels.isBuiltInFilter("userDefined"))
    }

    @Test
    fun everySortRuleMapsToItsMenuKind() {
        assertEquals(MainMenuStatusLabels.SortKind.DEFAULT, MainMenuStatusLabels.sortKind(0))
        assertEquals(MainMenuStatusLabels.SortKind.NONE, MainMenuStatusLabels.sortKind(1))
        assertEquals(MainMenuStatusLabels.SortKind.UF_ASCENDING, MainMenuStatusLabels.sortKind(2))
        assertEquals(MainMenuStatusLabels.SortKind.UF_DESCENDING, MainMenuStatusLabels.sortKind(3))
        assertEquals(MainMenuStatusLabels.SortKind.FF_ASCENDING, MainMenuStatusLabels.sortKind(4))
        assertEquals(MainMenuStatusLabels.SortKind.FF_DESCENDING, MainMenuStatusLabels.sortKind(5))
        assertEquals(MainMenuStatusLabels.SortKind.US_ASCENDING, MainMenuStatusLabels.sortKind(6))
        assertEquals(MainMenuStatusLabels.SortKind.US_DESCENDING, MainMenuStatusLabels.sortKind(7))
        assertEquals(MainMenuStatusLabels.SortKind.ALPHABETICAL, MainMenuStatusLabels.sortKind(8))
        assertEquals(MainMenuStatusLabels.SortKind.LAST_INSTALL, MainMenuStatusLabels.sortKind(9))
        assertEquals(MainMenuStatusLabels.SortKind.LAST_UPDATE, MainMenuStatusLabels.sortKind(10))
        assertEquals(MainMenuStatusLabels.SortKind.UNRECOGNIZED, MainMenuStatusLabels.sortKind(-1))
        assertEquals(MainMenuStatusLabels.SortKind.UNRECOGNIZED, MainMenuStatusLabels.sortKind(11))
    }
}
