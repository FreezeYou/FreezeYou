package cf.playhi.freezeyou.appfunctions

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Base64
import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionDeniedException
import androidx.appfunctions.AppFunctionDisabledException
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionNotSupportedException
import androidx.appfunctions.AppFunctionPermissionRequiredException
import cf.playhi.freezeyou.R
import cf.playhi.freezeyou.export.FUFMode
import cf.playhi.freezeyou.fuf.FUFSinglePackage
import cf.playhi.freezeyou.fuf.FreezeYouFUFSinglePackage
import cf.playhi.freezeyou.storage.key.DefaultMultiProcessMMKVStorageBooleanKeys.allowAppFunctionsFreezeSystemApps
import cf.playhi.freezeyou.storage.key.DefaultMultiProcessMMKVStorageBooleanKeys.enableAppFunctions
import cf.playhi.freezeyou.storage.key.DefaultMultiProcessMMKVStorageStringKeys.selectFUFMode
import cf.playhi.freezeyou.utils.ApplicationInfoUtils
import cf.playhi.freezeyou.utils.ApplicationLabelUtils
import cf.playhi.freezeyou.utils.AuthenticationUtils
import cf.playhi.freezeyou.utils.DevicePolicyManagerUtils
import cf.playhi.freezeyou.utils.DhizukuDevicePolicy
import cf.playhi.freezeyou.utils.FUFUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.grandcentrix.tray.AppPreferences
import rikka.shizuku.Shizuku

internal data class InstalledAppRecord(
    val packageName: String,
    val label: String,
    val isDpmFrozen: Boolean,
    val isRootOrDisableFrozen: Boolean,
    val isSystemApp: Boolean
) {
    val isFrozen: Boolean
        get() = isDpmFrozen || isRootOrDisableFrozen
}

internal interface FreezeYouAppFunctionGateway {
    fun isAppFunctionsEnabled(): Boolean
    fun isAuthenticationEnabled(): Boolean
    fun isFreezeSystemAppsAllowed(): Boolean
    fun getFreezeModeStatus(): FreezeModeStatus
    fun getInstalledApps(): List<InstalledAppRecord>
    fun getInstalledApp(packageName: String): InstalledAppRecord?
    fun getOneKeyFreezeRawPackages(): List<String>
    fun getOneKeyUnfreezeRawPackages(): List<String>
    fun getUserDefinedLists(): List<UserDefinedListInfo>
    suspend fun freezePackage(packageName: String): Int
    suspend fun unfreezePackage(packageName: String): Int
    suspend fun launchPackage(packageName: String): Boolean
}

internal enum class AppFunctionErrorKind {
    DISABLED,
    PERMISSION_REQUIRED,
    INVALID_ARGUMENT,
    NOT_FOUND,
    DENIED,
    NOT_SUPPORTED,
    UNKNOWN
}

internal fun defaultAppFunctionErrorFactory(kind: AppFunctionErrorKind, message: String): Exception {
    return when (kind) {
        AppFunctionErrorKind.DISABLED -> AppFunctionDisabledException(message)
        AppFunctionErrorKind.PERMISSION_REQUIRED -> AppFunctionPermissionRequiredException(message)
        AppFunctionErrorKind.INVALID_ARGUMENT -> AppFunctionInvalidArgumentException(message)
        AppFunctionErrorKind.NOT_FOUND -> AppFunctionElementNotFoundException(message)
        AppFunctionErrorKind.DENIED -> AppFunctionDeniedException(message)
        AppFunctionErrorKind.NOT_SUPPORTED -> AppFunctionNotSupportedException(message)
        AppFunctionErrorKind.UNKNOWN -> AppFunctionAppUnknownException(message)
    }
}

internal class FreezeYouAppFunctionRepository(
    private val gateway: FreezeYouAppFunctionGateway,
    private val base64Decoder: (String) -> String? = { encoded ->
        try {
            String(Base64.decode(encoded, Base64.DEFAULT))
        } catch (_: IllegalArgumentException) {
            null
        }
    },
    private val errorFactory: (AppFunctionErrorKind, String) -> Exception = ::defaultAppFunctionErrorFactory
) {

    fun getFreezeModeStatus(): FreezeModeStatus {
        ensureAppFunctionsEnabled()
        return gateway.getFreezeModeStatus()
    }

    fun searchApps(
        query: String,
        onlyFrozen: Boolean = false,
        includeSystemApps: Boolean = false,
        limit: Int = DEFAULT_SEARCH_LIMIT
    ): AppListResult {
        ensureAppFunctionsEnabled()
        val normalizedQuery = query.trim()
        val safeLimit = limit.coerceIn(1, MAX_SEARCH_LIMIT)

        val matched = gateway.getInstalledApps()
            .asSequence()
            .filter { it.packageName != FREEZEYOU_PACKAGE_NAME }
            .filter { includeSystemApps || !it.isSystemApp }
            .filter { !onlyFrozen || it.isFrozen }
            .filter { app ->
                normalizedQuery.isEmpty() ||
                    app.label.contains(normalizedQuery, ignoreCase = true) ||
                    app.packageName.contains(normalizedQuery, ignoreCase = true)
            }
            .sortedWith(
                compareBy<InstalledAppRecord>(
                    { matchRank(it, normalizedQuery) },
                    { it.label.lowercase() },
                    { it.packageName.lowercase() }
                )
            )
            .toList()

        val truncated = matched.size > safeLimit
        val items = matched.take(safeLimit).map { it.toSummary() }
        return AppListResult(
            apps = items,
            totalMatched = matched.size,
            truncated = truncated
        )
    }

    fun listFrozenApps(
        includeSystemApps: Boolean = false,
        limit: Int = DEFAULT_LIST_LIMIT
    ): AppListResult {
        ensureAppFunctionsEnabled()
        val safeLimit = limit.coerceIn(1, MAX_LIST_LIMIT)
        val frozen = gateway.getInstalledApps()
            .asSequence()
            .filter { it.packageName != FREEZEYOU_PACKAGE_NAME }
            .filter { includeSystemApps || !it.isSystemApp }
            .filter { it.isFrozen }
            .sortedWith(compareBy<InstalledAppRecord>({ it.label.lowercase() }, { it.packageName.lowercase() }))
            .toList()

        val truncated = frozen.size > safeLimit
        return AppListResult(
            apps = frozen.take(safeLimit).map { it.toSummary() },
            totalMatched = frozen.size,
            truncated = truncated
        )
    }

    fun getAppFreezeStatus(packageName: String): AppFreezeStatus {
        ensureAppFunctionsEnabled()
        val normalizedPackage = requireValidPackageName(packageName)
        val record = gateway.getInstalledApp(normalizedPackage)
            ?: return AppFreezeStatus(
                packageName = normalizedPackage,
                label = "",
                isInstalled = false,
                isFrozen = false,
                isDpmFrozen = false,
                isRootOrDisableFrozen = false,
                isSystemApp = false
            )
        return AppFreezeStatus(
            packageName = record.packageName,
            label = record.label,
            isInstalled = true,
            isFrozen = record.isFrozen,
            isDpmFrozen = record.isDpmFrozen,
            isRootOrDisableFrozen = record.isRootOrDisableFrozen,
            isSystemApp = record.isSystemApp
        )
    }

    fun listUserDefinedLists(): ConfiguredListsOverview {
        ensureAppFunctionsEnabled()
        val userLists = gateway.getUserDefinedLists()
        val freezeCount = expandPackageEntries(gateway.getOneKeyFreezeRawPackages(), userLists).size
        val unfreezeCount = expandPackageEntries(gateway.getOneKeyUnfreezeRawPackages(), userLists).size
        return ConfiguredListsOverview(
            oneKeyFreezeCount = freezeCount,
            oneKeyUnfreezeCount = unfreezeCount,
            userDefinedLists = userLists
        )
    }

    suspend fun freezeApp(packageName: String): PackageActionResult {
        ensureMutatingActionAllowed()
        val normalizedPackage = requireValidPackageName(packageName)
        rejectSelfPackage(normalizedPackage)

        val record = gateway.getInstalledApp(normalizedPackage)
            ?: throw errorFactory(
                AppFunctionErrorKind.NOT_FOUND,
                "Application '$normalizedPackage' is not installed."
            )

        if (record.isSystemApp && !gateway.isFreezeSystemAppsAllowed()) {
            throw errorFactory(
                AppFunctionErrorKind.DENIED,
                "Freezing system app '${record.label}' ($normalizedPackage) via AppFunctions is disabled in FreezeYou settings."
            )
        }

        if (record.isFrozen) {
            return PackageActionResult(
                packageName = record.packageName,
                label = record.label,
                action = ACTION_FREEZE,
                succeeded = true,
                alreadyInTargetState = true,
                launched = false,
                message = "Application is already frozen."
            )
        }

        val resultCode = gateway.freezePackage(normalizedPackage)
        throwIfFailed(resultCode, ACTION_FREEZE, normalizedPackage)
        return PackageActionResult(
            packageName = record.packageName,
            label = record.label,
            action = ACTION_FREEZE,
            succeeded = true,
            alreadyInTargetState = false,
            launched = false,
            message = "Application frozen."
        )
    }

    suspend fun unfreezeApp(
        packageName: String,
        launchAfterUnfreeze: Boolean = false
    ): PackageActionResult {
        ensureMutatingActionAllowed()
        val normalizedPackage = requireValidPackageName(packageName)
        rejectSelfPackage(normalizedPackage)

        val record = gateway.getInstalledApp(normalizedPackage)
            ?: throw errorFactory(
                AppFunctionErrorKind.NOT_FOUND,
                "Application '$normalizedPackage' is not installed."
            )

        if (!record.isFrozen) {
            val launched = if (launchAfterUnfreeze) gateway.launchPackage(normalizedPackage) else false
            val msg = when {
                launchAfterUnfreeze && launched -> "Application was already unfrozen and has been launched."
                launchAfterUnfreeze -> "Application was already unfrozen, but no launchable activity was found."
                else -> "Application is already unfrozen."
            }
            return PackageActionResult(
                packageName = record.packageName,
                label = record.label,
                action = ACTION_UNFREEZE,
                succeeded = true,
                alreadyInTargetState = true,
                launched = launched,
                message = msg
            )
        }

        val resultCode = gateway.unfreezePackage(normalizedPackage)
        throwIfFailed(resultCode, ACTION_UNFREEZE, normalizedPackage)
        val launched = if (launchAfterUnfreeze) gateway.launchPackage(normalizedPackage) else false
        val msg = when {
            launchAfterUnfreeze && launched -> "Application unfrozen and launched."
            launchAfterUnfreeze -> "Application unfrozen, but no launchable activity was found."
            else -> "Application unfrozen."
        }
        return PackageActionResult(
            packageName = record.packageName,
            label = record.label,
            action = ACTION_UNFREEZE,
            succeeded = true,
            alreadyInTargetState = false,
            launched = launched,
            message = msg
        )
    }

    suspend fun runOneKeyFreeze(): BatchActionResult {
        ensureMutatingActionAllowed()
        val userLists = gateway.getUserDefinedLists()
        val packages = expandPackageEntries(gateway.getOneKeyFreezeRawPackages(), userLists)
        return executeBatchAction(packages, freeze = true)
    }

    suspend fun runOneKeyUnfreeze(): BatchActionResult {
        ensureMutatingActionAllowed()
        val userLists = gateway.getUserDefinedLists()
        val packages = expandPackageEntries(gateway.getOneKeyUnfreezeRawPackages(), userLists)
        return executeBatchAction(packages, freeze = false)
    }

    suspend fun freezeUserDefinedList(listName: String): BatchActionResult {
        ensureMutatingActionAllowed()
        val targetList = findUserDefinedList(listName)
        val packages = expandPackageEntries(targetList.packages, gateway.getUserDefinedLists())
        return executeBatchAction(packages, freeze = true)
    }

    suspend fun unfreezeUserDefinedList(listName: String): BatchActionResult {
        ensureMutatingActionAllowed()
        val targetList = findUserDefinedList(listName)
        val packages = expandPackageEntries(targetList.packages, gateway.getUserDefinedLists())
        return executeBatchAction(packages, freeze = false)
    }

    private suspend fun executeBatchAction(
        packageNames: List<String>,
        freeze: Boolean
    ): BatchActionResult {
        val allowSystemFreeze = gateway.isFreezeSystemAppsAllowed()
        var succeeded = 0
        var skipped = 0
        val failed = mutableListOf<String>()

        for (pkg in packageNames) {
            if (pkg == FREEZEYOU_PACKAGE_NAME) {
                skipped++
                continue
            }
            val record = gateway.getInstalledApp(pkg)
            if (record == null) {
                skipped++
                continue
            }
            if (freeze && record.isSystemApp && !allowSystemFreeze) {
                skipped++
                continue
            }
            if ((freeze && record.isFrozen) || (!freeze && !record.isFrozen)) {
                skipped++
                continue
            }
            val resultCode = if (freeze) {
                gateway.freezePackage(pkg)
            } else {
                gateway.unfreezePackage(pkg)
            }
            if (isSuccessResultCode(resultCode)) {
                succeeded++
            } else {
                failed += pkg
            }
        }

        return BatchActionResult(
            action = if (freeze) ACTION_FREEZE else ACTION_UNFREEZE,
            totalCount = packageNames.size,
            succeededCount = succeeded,
            skippedCount = skipped,
            failedPackages = failed
        )
    }

    private fun findUserDefinedList(listName: String): UserDefinedListInfo {
        val normalized = listName.trim()
        if (normalized.isEmpty()) {
            throw errorFactory(AppFunctionErrorKind.INVALID_ARGUMENT, "User-defined list name must not be blank.")
        }
        val lists = gateway.getUserDefinedLists()
        return lists.firstOrNull { it.name == normalized }
            ?: lists.firstOrNull { it.name.equals(normalized, ignoreCase = true) }
            ?: throw errorFactory(
                AppFunctionErrorKind.NOT_FOUND,
                "User-defined list '$normalized' was not found."
            )
    }

    private fun expandPackageEntries(
        rawEntries: List<String>,
        userLists: List<UserDefinedListInfo>
    ): List<String> {
        val listByName = userLists.associateBy { it.name }
        val expanded = LinkedHashSet<String>()
        for (entry in rawEntries) {
            val trimmed = entry.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("@")) {
                val decodedName = base64Decoder(trimmed.substring(1))
                val resolved = decodedName?.let { listByName[it] }
                if (resolved != null) {
                    resolved.packages.map { it.trim() }.filter { it.isNotEmpty() }.forEach { expanded.add(it) }
                }
            } else {
                expanded.add(trimmed)
            }
        }
        return expanded.toList()
    }

    private fun ensureAppFunctionsEnabled() {
        if (!gateway.isAppFunctionsEnabled()) {
            throw errorFactory(
                AppFunctionErrorKind.DISABLED,
                "AppFunctions integration is disabled in FreezeYou settings."
            )
        }
    }

    private fun ensureMutatingActionAllowed() {
        ensureAppFunctionsEnabled()
        if (gateway.isAuthenticationEnabled()) {
            throw errorFactory(
                AppFunctionErrorKind.PERMISSION_REQUIRED,
                "Freeze and unfreeze actions via AppFunctions are disabled while FreezeYou App Lock is enabled."
            )
        }
    }

    private fun requireValidPackageName(packageName: String): String {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) {
            throw errorFactory(AppFunctionErrorKind.INVALID_ARGUMENT, "Package name must not be blank.")
        }
        return trimmed
    }

    private fun rejectSelfPackage(packageName: String) {
        if (packageName == FREEZEYOU_PACKAGE_NAME) {
            throw errorFactory(AppFunctionErrorKind.DENIED, "Operating on FreezeYou itself is not allowed.")
        }
    }

    private fun isSuccessResultCode(resultCode: Int): Boolean {
        return resultCode == FUFSinglePackage.ERROR_NO_ERROR_SUCCESS ||
            resultCode == FUFSinglePackage.ERROR_NO_ERROR_CAUGHT_UNKNOWN_RESULT
    }

    private fun throwIfFailed(resultCode: Int, action: String, packageName: String) {
        if (isSuccessResultCode(resultCode)) return
        when (resultCode) {
            FUFSinglePackage.ERROR_SINGLE_PACKAGE_NAME_IS_BLANK ->
                throw errorFactory(AppFunctionErrorKind.INVALID_ARGUMENT, "Package name must not be blank.")
            FUFSinglePackage.ERROR_NO_SUCH_API_MODE ->
                throw errorFactory(AppFunctionErrorKind.INVALID_ARGUMENT, "Configured FreezeYou execution mode is invalid.")
            FUFSinglePackage.ERROR_DEVICE_ANDROID_VERSION_TOO_LOW ->
                throw errorFactory(
                    AppFunctionErrorKind.NOT_SUPPORTED,
                    "This device's Android version does not support the configured FreezeYou mode."
                )
            FUFSinglePackage.ERROR_OPERATION_ON_FREEZEYOU_IS_NOT_ALLOWED ->
                throw errorFactory(AppFunctionErrorKind.DENIED, "Operating on FreezeYou itself is not allowed.")
            FUFSinglePackage.ERROR_USER_SET_NOT_ALLOWED_TO_FREEZE_FOREGROUND_APPLICATION ->
                throw errorFactory(
                    AppFunctionErrorKind.DENIED,
                    "Cannot freeze '$packageName' because it is currently in the foreground."
                )
            FUFSinglePackage.ERROR_USER_SET_NOT_ALLOWED_TO_FREEZE_NOTIFYING_APPLICATION ->
                throw errorFactory(
                    AppFunctionErrorKind.DENIED,
                    "Cannot freeze '$packageName' because it currently has an active notification."
                )
            FUFSinglePackage.ERROR_NO_ROOT_PERMISSION ->
                throw errorFactory(AppFunctionErrorKind.PERMISSION_REQUIRED, "FreezeYou does not have root permission.")
            FUFSinglePackage.ERROR_NOT_DEVICE_POLICY_MANAGER ->
                throw errorFactory(AppFunctionErrorKind.PERMISSION_REQUIRED, "FreezeYou is not active as Device Owner.")
            FUFSinglePackage.ERROR_NOT_PROFILE_OWNER ->
                throw errorFactory(AppFunctionErrorKind.PERMISSION_REQUIRED, "FreezeYou is not active as Profile Owner.")
            FUFSinglePackage.ERROR_NOT_SYSTEM_APP ->
                throw errorFactory(AppFunctionErrorKind.PERMISSION_REQUIRED, "FreezeYou is not installed as a system app.")
            FUFSinglePackage.ERROR_INSUFFICIENT_PERMISSION,
            FUFSinglePackage.ERROR_NO_SUFFICIENT_PERMISSION_TO_START_THIS_ACTIVITY ->
                throw errorFactory(
                    AppFunctionErrorKind.PERMISSION_REQUIRED,
                    "FreezeYou lacks permission to $action '$packageName'."
                )
            FUFSinglePackage.ERROR_DPM_EXECUTE_FAILED_FROM_SYSTEM,
            FUFSinglePackage.ERROR_PROFILE_OWNER_EXECUTE_FAILED_FROM_SYSTEM ->
                throw errorFactory(
                    AppFunctionErrorKind.UNKNOWN,
                    "System rejected the $action request for '$packageName'."
                )
            FUFSinglePackage.ERROR_DHIZUKU_NOT_AVAILABLE ->
                throw errorFactory(
                    AppFunctionErrorKind.PERMISSION_REQUIRED,
                    "Dhizuku is not installed or not activated."
                )
            FUFSinglePackage.ERROR_DHIZUKU_PERMISSION_NOT_GRANTED ->
                throw errorFactory(
                    AppFunctionErrorKind.PERMISSION_REQUIRED,
                    "Dhizuku permission is not granted."
                )
            FUFSinglePackage.ERROR_DHIZUKU_EXECUTE_FAILED ->
                throw errorFactory(
                    AppFunctionErrorKind.UNKNOWN,
                    "Dhizuku failed to hide or unhide '$packageName'."
                )
            FUFSinglePackage.ERROR_CANNOT_FIND_THE_LAUNCH_INTENT_OR_UNFREEZE_FAILED ->
                throw errorFactory(AppFunctionErrorKind.UNKNOWN, "Failed to $action or launch '$packageName'.")
            else ->
                throw errorFactory(
                    AppFunctionErrorKind.UNKNOWN,
                    "Failed to $action '$packageName' (error code $resultCode)."
                )
        }
    }

    private fun matchRank(app: InstalledAppRecord, query: String): Int {
        if (query.isEmpty()) return 0
        return when {
            app.label.equals(query, ignoreCase = true) || app.packageName.equals(query, ignoreCase = true) -> 0
            app.label.startsWith(query, ignoreCase = true) -> 1
            app.packageName.startsWith(query, ignoreCase = true) -> 2
            else -> 3
        }
    }

    private fun InstalledAppRecord.toSummary(): AppSummary {
        return AppSummary(
            packageName = packageName,
            label = label,
            isFrozen = isFrozen,
            isSystemApp = isSystemApp
        )
    }

    companion object {
        const val FREEZEYOU_PACKAGE_NAME = "cf.playhi.freezeyou"
        const val ACTION_FREEZE = "freeze"
        const val ACTION_UNFREEZE = "unfreeze"
        const val DEFAULT_SEARCH_LIMIT = 20
        const val MAX_SEARCH_LIMIT = 50
        const val DEFAULT_LIST_LIMIT = 50
        const val MAX_LIST_LIMIT = 100
    }
}

internal class AndroidFreezeYouAppFunctionGateway(
    private val context: Context
) : FreezeYouAppFunctionGateway {

    override fun isAppFunctionsEnabled(): Boolean = enableAppFunctions.getValue(context)

    override fun isAuthenticationEnabled(): Boolean = AuthenticationUtils.isAuthenticationEnabled()

    override fun isFreezeSystemAppsAllowed(): Boolean = allowAppFunctionsFreezeSystemApps.getValue(context)

    override fun getFreezeModeStatus(): FreezeModeStatus {
        @Suppress("DEPRECATION")
        val modeId = selectFUFMode.getValue(context)?.toIntOrNull()
            ?: FUFSinglePackage.API_FREEZEYOU_LEGACY_AUTO
        return when (modeId) {
            FUFSinglePackage.API_FREEZEYOU_MROOT_DPM -> {
                val ready = DevicePolicyManagerUtils.isDeviceOwner(context)
                FreezeModeStatus(
                    mode = FUFMode.MODE_DPM,
                    isReady = ready,
                    detail = if (ready) "Device Owner mode is active." else "FreezeYou is not set as Device Owner."
                )
            }
            FUFSinglePackage.API_FREEZEYOU_MROOT_PROFILE_OWNER -> {
                val ready = DevicePolicyManagerUtils.isProfileOwner(context)
                FreezeModeStatus(
                    mode = FUFMode.MODE_PROFILE_OWNER,
                    isReady = ready,
                    detail = if (ready) "Profile Owner mode is active." else "FreezeYou is not set as Profile Owner."
                )
            }
            FUFSinglePackage.API_FREEZEYOU_ROOT_DISABLE_ENABLE -> {
                val ready = FUFUtils.checkRootPermission()
                FreezeModeStatus(
                    mode = FUFMode.MODE_ROOT_DISABLE_ENABLE,
                    isReady = ready,
                    detail = if (ready) "Root disable/enable mode is ready." else "Root permission is not available."
                )
            }
            FUFSinglePackage.API_FREEZEYOU_ROOT_UNHIDE_HIDE -> {
                val ready = FUFUtils.checkRootPermission()
                FreezeModeStatus(
                    mode = FUFMode.MODE_ROOT_HIDE_UNHIDE,
                    isReady = ready,
                    detail = if (ready) "Root hide/unhide mode is ready." else "Root permission is not available."
                )
            }
            FUFSinglePackage.API_FREEZEYOU_SYSTEM_APP_ENABLE_DISABLE -> {
                val ready = FUFUtils.isSystemApp(context)
                FreezeModeStatus(
                    mode = FUFMode.MODE_SYSTEM_APP_ENABLE_DISABLE,
                    isReady = ready,
                    detail = if (ready) "System app disable mode is ready." else "FreezeYou is not a system app."
                )
            }
            FUFSinglePackage.API_FREEZEYOU_SYSTEM_APP_ENABLE_DISABLE_USER -> {
                val ready = FUFUtils.isSystemApp(context)
                FreezeModeStatus(
                    mode = FUFMode.MODE_SYSTEM_APP_ENABLE_DISABLE_USER,
                    isReady = ready,
                    detail = if (ready) "System app disable-user mode is ready." else "FreezeYou is not a system app."
                )
            }
            FUFSinglePackage.API_FREEZEYOU_SYSTEM_APP_ENABLE_DISABLE_UNTIL_USED -> {
                val ready = FUFUtils.isSystemApp(context)
                FreezeModeStatus(
                    mode = FUFMode.MODE_SYSTEM_APP_ENABLE_DISABLE_UNTIL_USED,
                    isReady = ready,
                    detail = if (ready) "System app disable-until-used mode is ready." else "FreezeYou is not a system app."
                )
            }
            FUFSinglePackage.API_FREEZEYOU_SHIZUKU_SYSTEM_APP_ENABLE_DISABLE ->
                buildShizukuStatus("MODE_SHIZUKU_DISABLE")
            FUFSinglePackage.API_FREEZEYOU_SHIZUKU_SYSTEM_APP_ENABLE_DISABLE_USER ->
                buildShizukuStatus("MODE_SHIZUKU_DISABLE_USER")
            FUFSinglePackage.API_FREEZEYOU_SHIZUKU_SYSTEM_APP_ENABLE_DISABLE_UNTIL_USED ->
                buildShizukuStatus("MODE_SHIZUKU_DISABLE_UNTIL_USED")
            FUFSinglePackage.API_FREEZEYOU_DHIZUKU_HIDE ->
                buildDhizukuStatus()
            @Suppress("DEPRECATION")
            FUFSinglePackage.API_FREEZEYOU_LEGACY_AUTO -> {
                val ready = DevicePolicyManagerUtils.isDeviceOwner(context) || FUFUtils.checkRootPermission()
                FreezeModeStatus(
                    mode = FUFMode.MODE_LEGACY_AUTO,
                    isReady = ready,
                    detail = if (ready) "Legacy auto mode is ready." else "Neither Device Owner nor Root permission is available."
                )
            }
            else -> FreezeModeStatus(
                mode = FUFMode.MODE_UNKNOWN,
                isReady = false,
                detail = "Unknown FreezeYou execution mode ($modeId)."
            )
        }
    }

    private fun buildDhizukuStatus(): FreezeModeStatus {
        val access = try {
            DhizukuDevicePolicy.status(context, refresh = true)
        } catch (_: Exception) {
            DhizukuDevicePolicy.Status.NOT_AVAILABLE
        }
        val ready = access == DhizukuDevicePolicy.Status.READY
        val detail = when (access) {
            DhizukuDevicePolicy.Status.READY -> "Dhizuku hide mode is ready."
            DhizukuDevicePolicy.Status.PERMISSION_REQUIRED -> "Dhizuku permission is not granted."
            DhizukuDevicePolicy.Status.NOT_AVAILABLE -> "Dhizuku is not installed or not activated."
        }
        return FreezeModeStatus(
            mode = FUFMode.MODE_DHIZUKU_HIDE,
            isReady = ready,
            detail = detail
        )
    }

    private fun buildShizukuStatus(modeName: String): FreezeModeStatus {
        val ready = try {
            Shizuku.pingBinder() && !Shizuku.isPreV11() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
        return FreezeModeStatus(
            mode = modeName,
            isReady = ready,
            detail = if (ready) "Shizuku mode is ready." else "Shizuku service is not running or permission is not granted."
        )
    }

    override fun getInstalledApps(): List<InstalledAppRecord> {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val apps = pm.getInstalledApplications(PackageManager.GET_UNINSTALLED_PACKAGES)
        return apps.map { appInfo -> toInstalledAppRecord(pm, appInfo) }
    }

    override fun getInstalledApp(packageName: String): InstalledAppRecord? {
        val pm = context.packageManager
        val appInfo = ApplicationInfoUtils.getApplicationInfoFromPkgName(packageName, context)
            ?: return null
        return toInstalledAppRecord(pm, appInfo)
    }

    override fun getOneKeyFreezeRawPackages(): List<String> {
        val raw = AppPreferences(context)
            .getString(context.getString(R.string.sAutoFreezeApplicationList), "")
            ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    override fun getOneKeyUnfreezeRawPackages(): List<String> {
        val raw = AppPreferences(context)
            .getString(context.getString(R.string.sOneKeyUFApplicationList), "")
            ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    override fun getUserDefinedLists(): List<UserDefinedListInfo> {
        val result = mutableListOf<UserDefinedListInfo>()
        val db = context.openOrCreateDatabase("userDefinedCategories", Context.MODE_PRIVATE, null)
        try {
            db.execSQL(
                "create table if not exists categories(_id integer primary key autoincrement,label varchar,packages varchar)"
            )
            db.query(
                "categories",
                arrayOf("label", "packages"),
                null,
                null,
                null,
                null,
                null
            ).use { cursor ->
                val labelIndex = cursor.getColumnIndexOrThrow("label")
                val packagesIndex = cursor.getColumnIndexOrThrow("packages")
                while (cursor.moveToNext()) {
                    val encodedLabel = cursor.getString(labelIndex) ?: continue
                    val decodedLabel = try {
                        String(Base64.decode(encodedLabel, Base64.DEFAULT))
                    } catch (_: IllegalArgumentException) {
                        continue
                    }
                    val pkgs = (cursor.getString(packagesIndex) ?: "")
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    result += UserDefinedListInfo(
                        name = decodedLabel,
                        packageCount = pkgs.size,
                        packages = pkgs
                    )
                }
            }
        } finally {
            db.close()
        }
        return result
    }

    override suspend fun freezePackage(packageName: String): Int {
        return withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            val apiMode = selectFUFMode.getValue(context)?.toIntOrNull()
                ?: FUFSinglePackage.API_FREEZEYOU_LEGACY_AUTO
            FreezeYouFUFSinglePackage(
                context = context,
                singlePackageName = packageName,
                actionMode = FUFSinglePackage.ACTION_MODE_FREEZE,
                apiMode = apiMode
            ).commit()
        }
    }

    override suspend fun unfreezePackage(packageName: String): Int {
        return withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            val apiMode = selectFUFMode.getValue(context)?.toIntOrNull()
                ?: FUFSinglePackage.API_FREEZEYOU_LEGACY_AUTO
            FreezeYouFUFSinglePackage(
                context = context,
                singlePackageName = packageName,
                actionMode = FUFSinglePackage.ACTION_MODE_UNFREEZE,
                apiMode = apiMode
            ).commit()
        }
    }

    override suspend fun launchPackage(packageName: String): Boolean {
        return withContext(Dispatchers.Main) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return@withContext false
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(launchIntent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun toInstalledAppRecord(
        pm: PackageManager,
        appInfo: ApplicationInfo
    ): InstalledAppRecord {
        val pkgName = appInfo.packageName
        val label = ApplicationLabelUtils.getApplicationLabel(context, pm, appInfo, pkgName)
        val isDpmFrozen = FUFUtils.checkMRootFrozen(context, pkgName)
        val isRootOrDisableFrozen = FUFUtils.checkRootFrozen(context, pkgName, pm)
        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == ApplicationInfo.FLAG_SYSTEM
        return InstalledAppRecord(
            packageName = pkgName,
            label = label,
            isDpmFrozen = isDpmFrozen,
            isRootOrDisableFrozen = isRootOrDisableFrozen,
            isSystemApp = isSystem
        )
    }
}
