package cf.playhi.freezeyou.appfunctions

import androidx.appfunctions.AppFunctionSerializable

/**
 * Current freeze/unfreeze backend mode and readiness state of FreezeYou.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class FreezeModeStatus(
    /** Identifier of the currently selected FreezeYou execution mode. */
    val mode: String,
    /** Whether the selected mode appears ready to freeze and unfreeze apps. */
    val isReady: Boolean,
    /** Short human-readable explanation of the current mode readiness. */
    val detail: String
)

/**
 * Summary information about an installed application.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class AppSummary(
    /** Android package name of the application. */
    val packageName: String,
    /** User-visible label of the application. */
    val label: String,
    /** Whether the application is currently frozen (hidden or disabled). */
    val isFrozen: Boolean,
    /** Whether the application is marked as a system application. */
    val isSystemApp: Boolean
)

/**
 * Result of listing or searching installed applications.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class AppListResult(
    /** Matched applications up to the requested limit. */
    val apps: List<AppSummary>,
    /** Total number of applications matching the filter before truncation. */
    val totalMatched: Int,
    /** Whether additional matching applications were omitted due to the limit. */
    val truncated: Boolean
)

/**
 * Detailed freeze status for a single Android package.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class AppFreezeStatus(
    /** Android package name queried. */
    val packageName: String,
    /** User-visible label of the application, or empty if not installed. */
    val label: String,
    /** Whether the package is currently installed for the user. */
    val isInstalled: Boolean,
    /** Whether the application is currently frozen by either DPM or disable/hide mode. */
    val isFrozen: Boolean,
    /** Whether the application is hidden via Device Owner or Profile Owner. */
    val isDpmFrozen: Boolean,
    /** Whether the application is disabled via PackageManager, Root, or Shizuku. */
    val isRootOrDisableFrozen: Boolean,
    /** Whether the application is marked as a system application. */
    val isSystemApp: Boolean
)

/**
 * A user-defined application category configured in FreezeYou.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class UserDefinedListInfo(
    /** User-defined name of the category. */
    val name: String,
    /** Number of package entries configured in the category. */
    val packageCount: Int,
    /** Package names included in the category. */
    val packages: List<String>
)

/**
 * Overview of built-in one-key lists and custom user-defined categories in FreezeYou.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class ConfiguredListsOverview(
    /** Number of package entries in the One-Key Freeze list. */
    val oneKeyFreezeCount: Int,
    /** Number of package entries in the One-Key Unfreeze list. */
    val oneKeyUnfreezeCount: Int,
    /** Custom user-defined lists configured in FreezeYou. */
    val userDefinedLists: List<UserDefinedListInfo>
)

/**
 * Result of freezing or unfreezing a single application.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class PackageActionResult(
    /** Android package name acted upon. */
    val packageName: String,
    /** User-visible label of the application. */
    val label: String,
    /** Action performed: "freeze" or "unfreeze". */
    val action: String,
    /** Whether the application ended in the requested state. */
    val succeeded: Boolean,
    /** Whether the application was already in the requested state before execution. */
    val alreadyInTargetState: Boolean,
    /** Whether the application was launched after unfreezing. */
    val launched: Boolean,
    /** Short human-readable summary of the outcome. */
    val message: String
)

/**
 * Result of freezing or unfreezing a batch of applications from a list.
 */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class BatchActionResult(
    /** Action performed: "freeze" or "unfreeze". */
    val action: String,
    /** Total number of distinct package entries processed from the list. */
    val totalCount: Int,
    /** Number of packages successfully frozen or unfrozen. */
    val succeededCount: Int,
    /** Number of packages skipped (already in target state, uninstalled, or protected). */
    val skippedCount: Int,
    /** Package names that failed to change state. */
    val failedPackages: List<String>
)
