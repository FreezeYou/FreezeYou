package cf.playhi.freezeyou

/**
 * Pure mapping from the main-list filter and sort state to menu labels.
 * Resource lookup stays in [Main] so this can be unit-tested without Android.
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

    enum class FilterKind {
        DISPLAY_ALL,
        ONLY_FROZEN,
        ONLY_UNFROZEN,
        ONLY_ONEKEY,
        ONEKEY_UNFREEZE,
        FREEZE_ONCE_QUIT,
        ONLY_SYSTEM,
        ONLY_USER,
        UNFROZEN_USER,
        CUSTOM,
        UNRECOGNIZED
    }

    enum class SortKind {
        DEFAULT,
        NONE,
        UF_ASCENDING,
        UF_DESCENDING,
        FF_ASCENDING,
        FF_DESCENDING,
        US_ASCENDING,
        US_DESCENDING,
        ALPHABETICAL,
        LAST_INSTALL,
        LAST_UPDATE,
        UNRECOGNIZED
    }

    fun isBuiltInFilter(filter: String): Boolean =
        filterKind(filter, customCategorySelected = false) != FilterKind.UNRECOGNIZED

    fun filterKind(filter: String, customCategorySelected: Boolean): FilterKind {
        if (customCategorySelected) return FilterKind.CUSTOM
        return when (filter) {
            FILTER_ALL -> FilterKind.DISPLAY_ALL
            FILTER_ONLY_FROZEN -> FilterKind.ONLY_FROZEN
            FILTER_ONLY_UNFROZEN -> FilterKind.ONLY_UNFROZEN
            FILTER_ONLY_ONEKEY -> FilterKind.ONLY_ONEKEY
            FILTER_ONEKEY_UNFREEZE -> FilterKind.ONEKEY_UNFREEZE
            FILTER_FREEZE_ONCE_QUIT -> FilterKind.FREEZE_ONCE_QUIT
            FILTER_ONLY_SYSTEM -> FilterKind.ONLY_SYSTEM
            FILTER_ONLY_USER -> FilterKind.ONLY_USER
            FILTER_UNFROZEN_USER -> FilterKind.UNFROZEN_USER
            else -> FilterKind.UNRECOGNIZED
        }
    }

    fun customCategoryDisplayName(name: String?): String? =
        name?.trim()?.takeIf { it.isNotEmpty() }

    fun sortKind(sortRule: Int): SortKind = when (sortRule) {
        SORT_BY_DEFAULT -> SortKind.DEFAULT
        SORT_BY_NO -> SortKind.NONE
        SORT_BY_UF_ASCENDING -> SortKind.UF_ASCENDING
        SORT_BY_UF_DESCENDING -> SortKind.UF_DESCENDING
        SORT_BY_FF_ASCENDING -> SortKind.FF_ASCENDING
        SORT_BY_FF_DESCENDING -> SortKind.FF_DESCENDING
        SORT_BY_US_ASCENDING -> SortKind.US_ASCENDING
        SORT_BY_US_DESCENDING -> SortKind.US_DESCENDING
        SORT_BY_ALPHABETICAL -> SortKind.ALPHABETICAL
        SORT_BY_LAST_INSTALLED -> SortKind.LAST_INSTALL
        SORT_BY_LAST_UPDATED -> SortKind.LAST_UPDATE
        else -> SortKind.UNRECOGNIZED
    }
}
