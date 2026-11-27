package cf.playhi.freezeyou.appfunctions

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionManager
import cf.playhi.freezeyou.storage.key.DefaultMultiProcessMMKVStorageBooleanKeys.enableAppFunctions
import cf.playhi.freezeyou.utils.AuthenticationUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object AppFunctionsStateManager {

    private const val TAG = "AppFunctionsState"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val readOnlyFunctionIds: List<String> = listOf(
        FreezeYouAppFunctionService.FUNCTION_ID_GET_FREEZE_MODE_STATUS,
        FreezeYouAppFunctionService.FUNCTION_ID_SEARCH_APPS,
        FreezeYouAppFunctionService.FUNCTION_ID_LIST_FROZEN_APPS,
        FreezeYouAppFunctionService.FUNCTION_ID_GET_APP_FREEZE_STATUS,
        FreezeYouAppFunctionService.FUNCTION_ID_LIST_USER_DEFINED_LISTS
    )

    private val mutatingFunctionIds: List<String> = listOf(
        FreezeYouAppFunctionService.FUNCTION_ID_FREEZE_APP,
        FreezeYouAppFunctionService.FUNCTION_ID_UNFREEZE_APP,
        FreezeYouAppFunctionService.FUNCTION_ID_RUN_ONE_KEY_FREEZE,
        FreezeYouAppFunctionService.FUNCTION_ID_RUN_ONE_KEY_UNFREEZE,
        FreezeYouAppFunctionService.FUNCTION_ID_FREEZE_USER_DEFINED_LIST,
        FreezeYouAppFunctionService.FUNCTION_ID_UNFREEZE_USER_DEFINED_LIST
    )

    @JvmStatic
    fun syncEnabledStateAsync(context: Context) {
        if (Build.VERSION.SDK_INT < 36) return
        val appContext = context.applicationContext
        scope.launch {
            syncEnabledState(appContext)
        }
    }

    suspend fun syncEnabledState(context: Context) {
        if (Build.VERSION.SDK_INT < 36) return
        val readOnlyEnabled = enableAppFunctions.getValue(context)
        val mutatingEnabled = readOnlyEnabled && !AuthenticationUtils.isAuthenticationEnabled()
        Api36Impl.applyStates(
            context = context.applicationContext,
            readOnlyIds = readOnlyFunctionIds,
            mutatingIds = mutatingFunctionIds,
            readOnlyEnabled = readOnlyEnabled,
            mutatingEnabled = mutatingEnabled
        )
    }

    @RequiresApi(36)
    private object Api36Impl {
        suspend fun applyStates(
            context: Context,
            readOnlyIds: List<String>,
            mutatingIds: List<String>,
            readOnlyEnabled: Boolean,
            mutatingEnabled: Boolean
        ) {
            val manager = try {
                AppFunctionManager.getInstance(context)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to obtain AppFunctionManager", e)
                null
            } ?: return

            val readOnlyState = if (readOnlyEnabled) {
                AppFunctionManager.APP_FUNCTION_STATE_ENABLED
            } else {
                AppFunctionManager.APP_FUNCTION_STATE_DISABLED
            }
            val mutatingState = if (mutatingEnabled) {
                AppFunctionManager.APP_FUNCTION_STATE_ENABLED
            } else {
                AppFunctionManager.APP_FUNCTION_STATE_DISABLED
            }

            for (id in readOnlyIds) {
                setStateSafely(manager, id, readOnlyState)
            }
            for (id in mutatingIds) {
                setStateSafely(manager, id, mutatingState)
            }
        }

        private suspend fun setStateSafely(
            manager: AppFunctionManager,
            functionId: String,
            newState: Int
        ) {
            try {
                manager.setAppFunctionEnabled(functionId, newState)
            } catch (e: Exception) {
                // AppFunctions indexing may still be in progress during cold startup.
                Log.w(TAG, "Failed to update AppFunction state for $functionId", e)
            }
        }
    }
}
