package cf.playhi.freezeyou.export

import cf.playhi.freezeyou.fuf.FUFSinglePackage

object FUFMode {
    /**
     * API v1
     */
    @Suppress("DeprecatedIsStillUsed")
    @Deprecated("API v1")
    const val MODE_AUTO = "MODE_AUTO"

    /**
     * 不建议使用自动切换模式
     */
    @Suppress("DeprecatedIsStillUsed")
    @Deprecated("不建议使用自动切换模式")
    const val MODE_LEGACY_AUTO = "MODE_LEGACY_AUTO"

    /**
     * API v1
     */
    @Suppress("DeprecatedIsStillUsed")
    @Deprecated("API v1")
    const val MODE_ROOT = "MODE_ROOT"
    const val MODE_ROOT_DISABLE_ENABLE = "MODE_ROOT_DISABLE_ENABLE"
    const val MODE_ROOT_HIDE_UNHIDE = "MODE_ROOT_HIDE_UNHIDE"

    /**
     * API v1
     */
    @Suppress("DeprecatedIsStillUsed")
    @Deprecated("API v1")
    const val MODE_MROOT = "MODE_MROOT"
    const val MODE_DPM = "MODE_DPM"
    const val MODE_SYSTEM_APP_ENABLE_DISABLE_UNTIL_USED = "MODE_SYSTEM_APP_ENABLE_DISABLE_UNTIL_USED"
    const val MODE_SYSTEM_APP_ENABLE_DISABLE_USER = "MODE_SYSTEM_APP_ENABLE_DISABLE_USER"
    const val MODE_SYSTEM_APP_ENABLE_DISABLE = "MODE_SYSTEM_APP_ENABLE_DISABLE"
    const val MODE_PROFILE_OWNER = "MODE_PROFILE_OWNER"
    const val MODE_DHIZUKU_HIDE = "MODE_DHIZUKU_HIDE"
    const val MODE_UNKNOWN = "MODE_UNKNOWN"

    /**
     * API id for an export method that runs through [cf.playhi.freezeyou.fuf.FUFSinglePackage.commit].
     * v1 methods ([MODE_AUTO], [MODE_MROOT], [MODE_ROOT]) keep their own provider branches.
     */
    @Suppress("DEPRECATION")
    fun apiModeForExport(method: String): Int? {
        return when (method) {
            MODE_DPM -> FUFSinglePackage.API_FREEZEYOU_MROOT_DPM
            MODE_ROOT_DISABLE_ENABLE -> FUFSinglePackage.API_FREEZEYOU_ROOT_DISABLE_ENABLE
            MODE_ROOT_HIDE_UNHIDE -> FUFSinglePackage.API_FREEZEYOU_ROOT_UNHIDE_HIDE
            MODE_LEGACY_AUTO -> FUFSinglePackage.API_FREEZEYOU_LEGACY_AUTO
            MODE_SYSTEM_APP_ENABLE_DISABLE ->
                FUFSinglePackage.API_FREEZEYOU_SYSTEM_APP_ENABLE_DISABLE
            MODE_SYSTEM_APP_ENABLE_DISABLE_USER ->
                FUFSinglePackage.API_FREEZEYOU_SYSTEM_APP_ENABLE_DISABLE_USER
            MODE_SYSTEM_APP_ENABLE_DISABLE_UNTIL_USED ->
                FUFSinglePackage.API_FREEZEYOU_SYSTEM_APP_ENABLE_DISABLE_UNTIL_USED
            MODE_PROFILE_OWNER -> FUFSinglePackage.API_FREEZEYOU_MROOT_PROFILE_OWNER
            MODE_DHIZUKU_HIDE -> FUFSinglePackage.API_FREEZEYOU_DHIZUKU_HIDE
            else -> null
        }
    }
}
