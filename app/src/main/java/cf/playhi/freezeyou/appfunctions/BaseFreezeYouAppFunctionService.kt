package cf.playhi.freezeyou.appfunctions

import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionException
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import kotlinx.coroutines.CancellationException

/**
 * Android AppFunctions service exposing FreezeYou query and freeze/unfreeze capabilities
 * to authorized on-device assistants on Android 16 (API 36) and higher.
 */
@RequiresApi(36)
@AppFunctionServiceEntryPoint(
    serviceName = "FreezeYouAppFunctionService",
    appFunctionXmlFileName = "freezeyou_app_function_service"
)
abstract class BaseFreezeYouAppFunctionService : AppFunctionService() {

    private val repository: FreezeYouAppFunctionRepository by lazy {
        FreezeYouAppFunctionRepository(AndroidFreezeYouAppFunctionGateway(applicationContext))
    }

    /**
     * Returns FreezeYou's configured freeze/unfreeze backend mode and whether it is currently ready.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun getFreezeModeStatus(): FreezeModeStatus = runGuarded {
        repository.getFreezeModeStatus()
    }

    /**
     * Searches installed applications by display name or package name to find package identifiers and freeze status.
     *
     * @param query Optional substring to match against an application's display name or package name. Leave null or empty to list applications.
     * @param onlyFrozen When true, returns only applications that are currently frozen. Defaults to false.
     * @param includeSystemApps When true, includes system applications in the search results. Defaults to false.
     * @param limit Maximum number of matching applications to return (1 to 50). Defaults to 20.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun searchApps(
        query: String? = null,
        onlyFrozen: Boolean? = null,
        includeSystemApps: Boolean? = null,
        limit: Int? = null
    ): AppListResult = runGuarded {
        repository.searchApps(
            query = query ?: "",
            onlyFrozen = onlyFrozen ?: false,
            includeSystemApps = includeSystemApps ?: false,
            limit = limit ?: FreezeYouAppFunctionRepository.DEFAULT_SEARCH_LIMIT
        )
    }

    /**
     * Lists applications that are currently frozen on the device.
     *
     * @param includeSystemApps When true, includes frozen system applications. Defaults to false.
     * @param limit Maximum number of frozen applications to return (1 to 100). Defaults to 50.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun listFrozenApps(
        includeSystemApps: Boolean? = null,
        limit: Int? = null
    ): AppListResult = runGuarded {
        repository.listFrozenApps(
            includeSystemApps = includeSystemApps ?: false,
            limit = limit ?: FreezeYouAppFunctionRepository.DEFAULT_LIST_LIMIT
        )
    }

    /**
     * Checks whether a specific Android package is installed and whether it is currently frozen.
     *
     * @param packageName Android package name of the application to check.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun getAppFreezeStatus(
        packageName: String
    ): AppFreezeStatus = runGuarded {
        repository.getAppFreezeStatus(packageName)
    }

    /**
     * Lists FreezeYou's configured custom user-defined categories and the sizes of the One-Key Freeze and One-Key Unfreeze lists.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun listUserDefinedLists(): ConfiguredListsOverview = runGuarded {
        repository.listUserDefinedLists()
    }

    /**
     * Freezes (disables or hides) a single installed application using FreezeYou's configured mode.
     *
     * @param packageName Android package name of the application to freeze.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun freezeApp(
        packageName: String
    ): PackageActionResult = runGuarded {
        repository.freezeApp(packageName)
    }

    /**
     * Unfreezes (enables or unhides) a single installed application, optionally launching it afterward.
     *
     * @param packageName Android package name of the application to unfreeze.
     * @param launchAfterUnfreeze When true, launches the application after unfreezing it. Defaults to false.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun unfreezeApp(
        packageName: String,
        launchAfterUnfreeze: Boolean? = null
    ): PackageActionResult = runGuarded {
        repository.unfreezeApp(
            packageName = packageName,
            launchAfterUnfreeze = launchAfterUnfreeze ?: false
        )
    }

    /**
     * Freezes all applications configured in FreezeYou's One-Key Freeze list.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun runOneKeyFreeze(): BatchActionResult = runGuarded {
        repository.runOneKeyFreeze()
    }

    /**
     * Unfreezes all applications configured in FreezeYou's One-Key Unfreeze list.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun runOneKeyUnfreeze(): BatchActionResult = runGuarded {
        repository.runOneKeyUnfreeze()
    }

    /**
     * Freezes all applications belonging to a custom user-defined list configured in FreezeYou.
     *
     * @param listName Exact or case-insensitive name of the user-defined list in FreezeYou.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun freezeUserDefinedList(
        listName: String
    ): BatchActionResult = runGuarded {
        repository.freezeUserDefinedList(listName)
    }

    /**
     * Unfreezes all applications belonging to a custom user-defined list configured in FreezeYou.
     *
     * @param listName Exact or case-insensitive name of the user-defined list in FreezeYou.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true, isEnabled = false)
    suspend fun unfreezeUserDefinedList(
        listName: String
    ): BatchActionResult = runGuarded {
        repository.unfreezeUserDefinedList(listName)
    }

    private inline fun <T> runGuarded(block: () -> T): T {
        return try {
            block()
        } catch (e: AppFunctionException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AppFunctionAppUnknownException(e.message ?: "Unexpected error executing FreezeYou AppFunction.")
        }
    }
}
