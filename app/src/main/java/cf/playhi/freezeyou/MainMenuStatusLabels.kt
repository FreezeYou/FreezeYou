package cf.playhi.freezeyou

import androidx.annotation.StringRes

/**
 * Shared main-list filter/sort codes and the menu labels they display.
 */
internal object MainMenuStatusLabels {
    const val FILTER_ALL = "all"
    const val FILTER_ONLY_FROZEN = "OF"
    const val FILTER_ONLY_UNFROZEN = "UF"
    const val FILTER_ONLY_ONEKEY = "OO"
    const val FILTER_ONEKEY_UNFREEZE = "OOU"
    const val FILTER_FREEZE_ONCE_QUIT = "FOQ"
    const val FILTER_ONLY_SYSTEM = "OS"
    const val FILTER_ONLY_USER = "OU"
    const val FILTER_UNFROZEN_USER = "UFU"

    const val SORT_BY_DEFAULT = 0
    const val SORT_BY_NO = 1
    const val SORT_BY_UF_ASCENDING = 2
    const val SORT_BY_UF_DESCENDING = 3
    const val SORT_BY_FF_ASCENDING = 4
    const val SORT_BY_FF_DESCENDING = 5
    const val SORT_BY_US_ASCENDING = 6
    const val SORT_BY_US_DESCENDING = 7
    const val SORT_BY_ALPHABETICAL = 8
    const val SORT_BY_LAST_INSTALLED = 9
    const val SORT_BY_LAST_UPDATED = 10

    fun isBuiltInFilter(filter: String): Boolean = builtInFilterLabelRes(filter) != null

    @StringRes
    fun builtInFilterLabelRes(filter: String): Int? = when (filter) {
        FILTER_ALL -> R.string.displayAll
        FILTER_ONLY_FROZEN -> R.string.onlyFrozen
        FILTER_ONLY_UNFROZEN -> R.string.onlyUF
        FILTER_ONLY_ONEKEY -> R.string.onlyOnekey
        FILTER_ONEKEY_UNFREEZE -> R.string.oneKeyUF
        FILTER_FREEZE_ONCE_QUIT -> R.string.freezeOnceQuit
        FILTER_ONLY_SYSTEM -> R.string.onlySA
        FILTER_ONLY_USER -> R.string.onlyUA
        FILTER_UNFROZEN_USER -> R.string.unfrozenUA
        else -> null
    }

    fun customCategoryDisplayName(name: String?): String? =
        name?.trim()?.takeIf { it.isNotEmpty() }

    @StringRes
    fun customCategoryFallbackLabelRes(): Int = R.string.myCustomization

    @StringRes
    fun sortLabelRes(sortRule: Int): Int? = when (sortRule) {
        SORT_BY_DEFAULT -> R.string.sortBy_default
        SORT_BY_NO -> R.string.sortBy_no
        SORT_BY_UF_ASCENDING -> R.string.uf_ascending
        SORT_BY_UF_DESCENDING -> R.string.uf_descending
        SORT_BY_FF_ASCENDING -> R.string.ff_ascending
        SORT_BY_FF_DESCENDING -> R.string.ff_descending
        SORT_BY_US_ASCENDING -> R.string.us_ascending
        SORT_BY_US_DESCENDING -> R.string.us_descending
        SORT_BY_ALPHABETICAL -> R.string.alphabetical
        SORT_BY_LAST_INSTALLED -> R.string.lastInstall
        SORT_BY_LAST_UPDATED -> R.string.lastUpdate
        else -> null
    }
}
