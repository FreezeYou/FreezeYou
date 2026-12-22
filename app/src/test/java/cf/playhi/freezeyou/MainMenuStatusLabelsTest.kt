package cf.playhi.freezeyou

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainMenuStatusLabelsTest {

    @Test
    fun builtInFiltersMapToTheirMenuLabelResources() {
        assertEquals(
            R.string.displayAll,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_ALL)
        )
        assertEquals(
            R.string.onlyFrozen,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_ONLY_FROZEN)
        )
        assertEquals(
            R.string.onlyUF,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_ONLY_UNFROZEN)
        )
        assertEquals(
            R.string.onlyOnekey,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_ONLY_ONEKEY)
        )
        assertEquals(
            R.string.oneKeyUF,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_ONEKEY_UNFREEZE)
        )
        assertEquals(
            R.string.freezeOnceQuit,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_FREEZE_ONCE_QUIT)
        )
        assertEquals(
            R.string.onlySA,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_ONLY_SYSTEM)
        )
        assertEquals(
            R.string.onlyUA,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_ONLY_USER)
        )
        assertEquals(
            R.string.unfrozenUA,
            MainMenuStatusLabels.builtInFilterLabelRes(MainMenuStatusLabels.FILTER_UNFROZEN_USER)
        )
        assertTrue(MainMenuStatusLabels.isBuiltInFilter(MainMenuStatusLabels.FILTER_ALL))
        assertTrue(MainMenuStatusLabels.isBuiltInFilter(MainMenuStatusLabels.FILTER_UNFROZEN_USER))
    }

    @Test
    fun customCategoryUsesItsNameOrTheCustomizationFallback() {
        assertEquals("Social", MainMenuStatusLabels.customCategoryDisplayName(" Social "))
        assertNull(MainMenuStatusLabels.customCategoryDisplayName("   "))
        assertNull(MainMenuStatusLabels.customCategoryDisplayName(null))
        assertNull(MainMenuStatusLabels.customCategoryDisplayName(""))
        assertEquals(R.string.myCustomization, MainMenuStatusLabels.customCategoryFallbackLabelRes())
    }

    @Test
    fun unrecognizedFiltersHaveNoBuiltInLabelResource() {
        assertNull(MainMenuStatusLabels.builtInFilterLabelRes("userDefined"))
        assertNull(MainMenuStatusLabels.builtInFilterLabelRes("com.example.app"))
        assertNull(MainMenuStatusLabels.builtInFilterLabelRes(""))
        assertFalse(MainMenuStatusLabels.isBuiltInFilter("userDefined"))
    }

    @Test
    fun everySortRuleMapsToItsMenuLabelResource() {
        assertEquals(
            R.string.sortBy_default,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_DEFAULT)
        )
        assertEquals(
            R.string.sortBy_no,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_NO)
        )
        assertEquals(
            R.string.uf_ascending,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_UF_ASCENDING)
        )
        assertEquals(
            R.string.uf_descending,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_UF_DESCENDING)
        )
        assertEquals(
            R.string.ff_ascending,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_FF_ASCENDING)
        )
        assertEquals(
            R.string.ff_descending,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_FF_DESCENDING)
        )
        assertEquals(
            R.string.us_ascending,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_US_ASCENDING)
        )
        assertEquals(
            R.string.us_descending,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_US_DESCENDING)
        )
        assertEquals(
            R.string.alphabetical,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_ALPHABETICAL)
        )
        assertEquals(
            R.string.lastInstall,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_LAST_INSTALLED)
        )
        assertEquals(
            R.string.lastUpdate,
            MainMenuStatusLabels.sortLabelRes(MainMenuStatusLabels.SORT_BY_LAST_UPDATED)
        )
        assertNull(MainMenuStatusLabels.sortLabelRes(-1))
        assertNull(MainMenuStatusLabels.sortLabelRes(11))
    }
}
