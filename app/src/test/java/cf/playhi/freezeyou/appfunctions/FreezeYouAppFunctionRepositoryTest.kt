package cf.playhi.freezeyou.appfunctions

import cf.playhi.freezeyou.fuf.FUFSinglePackage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class FreezeYouAppFunctionRepositoryTest {

    private class TestAppFunctionError(
        val kind: AppFunctionErrorKind,
        message: String
    ) : Exception(message)

    private class FakeGateway : FreezeYouAppFunctionGateway {
        var appFunctionsEnabled: Boolean = true
        var authenticationEnabled: Boolean = false
        var freezeSystemAppsAllowed: Boolean = false
        var modeStatus: FreezeModeStatus = FreezeModeStatus("MODE_DPM", true, "Device Owner mode is active.")
        val apps = linkedMapOf<String, InstalledAppRecord>()
        var oneKeyFreezeRaw: List<String> = emptyList()
        var oneKeyUnfreezeRaw: List<String> = emptyList()
        var configuredUserDefinedLists: List<UserDefinedListInfo> = emptyList()
        var freezeResultByPkg: MutableMap<String, Int> = mutableMapOf()
        var unfreezeResultByPkg: MutableMap<String, Int> = mutableMapOf()
        var launchablePackages: MutableSet<String> = mutableSetOf()
        val launchedPackages = mutableListOf<String>()
        val frozenCalls = mutableListOf<String>()
        val unfrozenCalls = mutableListOf<String>()

        override fun isAppFunctionsEnabled(): Boolean = appFunctionsEnabled
        override fun isAuthenticationEnabled(): Boolean = authenticationEnabled
        override fun isFreezeSystemAppsAllowed(): Boolean = freezeSystemAppsAllowed
        override fun getFreezeModeStatus(): FreezeModeStatus = modeStatus
        override fun getInstalledApps(): List<InstalledAppRecord> = apps.values.toList()
        override fun getInstalledApp(packageName: String): InstalledAppRecord? = apps[packageName]
        override fun getOneKeyFreezeRawPackages(): List<String> = oneKeyFreezeRaw
        override fun getOneKeyUnfreezeRawPackages(): List<String> = oneKeyUnfreezeRaw
        override fun getUserDefinedLists(): List<UserDefinedListInfo> = configuredUserDefinedLists

        override suspend fun freezePackage(packageName: String): Int {
            frozenCalls += packageName
            val code = freezeResultByPkg[packageName] ?: FUFSinglePackage.ERROR_NO_ERROR_SUCCESS
            if (code == FUFSinglePackage.ERROR_NO_ERROR_SUCCESS) {
                apps[packageName]?.let { apps[packageName] = it.copy(isDpmFrozen = true) }
            }
            return code
        }

        override suspend fun unfreezePackage(packageName: String): Int {
            unfrozenCalls += packageName
            val code = unfreezeResultByPkg[packageName] ?: FUFSinglePackage.ERROR_NO_ERROR_SUCCESS
            if (code == FUFSinglePackage.ERROR_NO_ERROR_SUCCESS) {
                apps[packageName]?.let {
                    apps[packageName] = it.copy(isDpmFrozen = false, isRootOrDisableFrozen = false)
                }
            }
            return code
        }

        override suspend fun launchPackage(packageName: String): Boolean {
            if (packageName in launchablePackages) {
                launchedPackages += packageName
                return true
            }
            return false
        }
    }

    private fun createRepository(gateway: FakeGateway): FreezeYouAppFunctionRepository {
        return FreezeYouAppFunctionRepository(
            gateway = gateway,
            base64Decoder = { encoded ->
                try {
                    String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8)
                } catch (_: IllegalArgumentException) {
                    null
                }
            },
            errorFactory = { kind, message -> TestAppFunctionError(kind, message) }
        )
    }

    private suspend fun assertErrorKind(
        expected: AppFunctionErrorKind,
        block: suspend () -> Unit
    ) {
        try {
            block()
            fail("Expected $expected error")
        } catch (e: TestAppFunctionError) {
            assertEquals(expected, e.kind)
        }
    }

    @Test
    fun disabledAppFunctionsRejectsReadOnlyAndMutatingCalls() = runBlocking {
        val gateway = FakeGateway().apply { appFunctionsEnabled = false }
        val repo = createRepository(gateway)

        assertErrorKind(AppFunctionErrorKind.DISABLED) { repo.getFreezeModeStatus() }
        assertErrorKind(AppFunctionErrorKind.DISABLED) { repo.freezeApp("com.example.chat") }
    }

    @Test
    fun appLockKeepsReadOnlyAllowedAndBlocksMutatingCalls() = runBlocking {
        val gateway = FakeGateway().apply {
            appFunctionsEnabled = true
            authenticationEnabled = true
            apps["com.example.chat"] = InstalledAppRecord(
                packageName = "com.example.chat",
                label = "Chat",
                isDpmFrozen = true,
                isRootOrDisableFrozen = false,
                isSystemApp = false
            )
        }
        val repo = createRepository(gateway)

        // Read-only queries stay allowed
        assertEquals("MODE_DPM", repo.getFreezeModeStatus().mode)
        assertEquals(1, repo.listFrozenApps().apps.size)
        assertTrue(repo.getAppFreezeStatus("com.example.chat").isFrozen)

        // Mutating calls are blocked
        assertErrorKind(AppFunctionErrorKind.PERMISSION_REQUIRED) { repo.freezeApp("com.example.chat") }
        assertErrorKind(AppFunctionErrorKind.PERMISSION_REQUIRED) { repo.unfreezeApp("com.example.chat") }
        assertErrorKind(AppFunctionErrorKind.PERMISSION_REQUIRED) { repo.runOneKeyFreeze() }
        assertErrorKind(AppFunctionErrorKind.PERMISSION_REQUIRED) { repo.runOneKeyUnfreeze() }
    }

    @Test
    fun freezeAppRespectsSelfPackageAndSystemAppGuardrails() = runBlocking {
        val gateway = FakeGateway().apply {
            apps["cf.playhi.freezeyou"] = InstalledAppRecord("cf.playhi.freezeyou", "FreezeYou", false, false, false)
            apps["com.android.settings"] = InstalledAppRecord("com.android.settings", "Settings", false, false, true)
            apps["com.example.shop"] = InstalledAppRecord("com.example.shop", "Shop", false, false, false)
        }
        val repo = createRepository(gateway)

        assertErrorKind(AppFunctionErrorKind.DENIED) { repo.freezeApp("cf.playhi.freezeyou") }
        assertErrorKind(AppFunctionErrorKind.DENIED) { repo.freezeApp("com.android.settings") }

        // Enabling secondary toggle allows freezing system apps
        gateway.freezeSystemAppsAllowed = true
        val sysResult = repo.freezeApp("com.android.settings")
        assertTrue(sysResult.succeeded)
        assertFalse(sysResult.alreadyInTargetState)
        assertEquals(listOf("com.android.settings"), gateway.frozenCalls)

        assertErrorKind(AppFunctionErrorKind.NOT_FOUND) { repo.freezeApp("com.example.missing") }
        assertErrorKind(AppFunctionErrorKind.INVALID_ARGUMENT) { repo.freezeApp("   ") }
    }

    @Test
    fun unfreezeAppSupportsOptionalLaunchAfterUnfreeze() = runBlocking {
        val gateway = FakeGateway().apply {
            apps["com.example.shop"] = InstalledAppRecord("com.example.shop", "Shop", true, false, false)
            launchablePackages += "com.example.shop"
        }
        val repo = createRepository(gateway)

        val result = repo.unfreezeApp("com.example.shop", launchAfterUnfreeze = true)
        assertTrue(result.succeeded)
        assertFalse(result.alreadyInTargetState)
        assertTrue(result.launched)
        assertEquals(listOf("com.example.shop"), gateway.unfrozenCalls)
        assertEquals(listOf("com.example.shop"), gateway.launchedPackages)

        val second = repo.unfreezeApp("com.example.shop", launchAfterUnfreeze = false)
        assertTrue(second.succeeded)
        assertTrue(second.alreadyInTargetState)
        assertFalse(second.launched)
        assertEquals(1, gateway.launchedPackages.size)
    }

    @Test
    fun searchAppsRanksMatchesFiltersSystemAppsAndTruncates() {
        val gateway = FakeGateway().apply {
            apps["com.example.chatplus"] = InstalledAppRecord("com.example.chatplus", "Chat Plus", false, false, false)
            apps["com.example.mychat"] = InstalledAppRecord("com.example.mychat", "My Chat", true, false, false)
            apps["com.example.chat"] = InstalledAppRecord("com.example.chat", "Chat", false, false, false)
            apps["com.android.chat"] = InstalledAppRecord("com.android.chat", "System Chat", false, false, true)
        }
        val repo = createRepository(gateway)

        val result = repo.searchApps(query = "chat", includeSystemApps = false, limit = 2)
        assertEquals(3, result.totalMatched)
        assertTrue(result.truncated)
        assertEquals(listOf("com.example.chat", "com.example.chatplus"), result.apps.map { it.packageName })

        val frozenOnly = repo.searchApps(query = "chat", onlyFrozen = true, includeSystemApps = true, limit = 10)
        assertEquals(listOf("com.example.mychat"), frozenOnly.apps.map { it.packageName })
    }

    @Test
    fun batchOneKeyAndUserDefinedListsExpandAliasesAndRespectGuardrails() = runBlocking {
        val shoppingEncoded = Base64.getEncoder().encodeToString("Shopping".toByteArray(StandardCharsets.UTF_8))
        val gateway = FakeGateway().apply {
            apps["com.example.a"] = InstalledAppRecord("com.example.a", "App A", false, false, false)
            apps["com.example.b"] = InstalledAppRecord("com.example.b", "App B", true, false, false)
            apps["com.android.sys"] = InstalledAppRecord("com.android.sys", "Sys", false, false, true)
            apps["com.example.fail"] = InstalledAppRecord("com.example.fail", "Fail", false, false, false)
            freezeResultByPkg["com.example.fail"] = FUFSinglePackage.ERROR_DPM_EXECUTE_FAILED_FROM_SYSTEM
            configuredUserDefinedLists = listOf(
                UserDefinedListInfo(
                    name = "Shopping",
                    packageCount = 3,
                    packages = listOf("com.example.a", "com.example.b", "com.android.sys")
                )
            )
            oneKeyFreezeRaw = listOf("@$shoppingEncoded", "com.example.fail", "com.example.missing")
        }
        val repo = createRepository(gateway)

        val overview = repo.listUserDefinedLists()
        assertEquals(5, overview.oneKeyFreezeCount)
        assertEquals(1, overview.userDefinedLists.size)

        val batch = repo.runOneKeyFreeze()
        assertEquals("freeze", batch.action)
        assertEquals(5, batch.totalCount)
        assertEquals(1, batch.succeededCount)
        assertEquals(3, batch.skippedCount)
        assertEquals(listOf("com.example.fail"), batch.failedPackages)

        val unfrozen = repo.unfreezeUserDefinedList("shopping")
        assertEquals("unfreeze", unfrozen.action)
        assertEquals(3, unfrozen.totalCount)
        assertEquals(2, unfrozen.succeededCount)
        assertEquals(1, unfrozen.skippedCount)
        assertTrue(unfrozen.failedPackages.isEmpty())
    }

    @Test
    fun freezeErrorCodesMapToTypedAppFunctionExceptions() = runBlocking {
        val gateway = FakeGateway().apply {
            apps["com.example.fg"] = InstalledAppRecord("com.example.fg", "FG", false, false, false)
            freezeResultByPkg["com.example.fg"] =
                FUFSinglePackage.ERROR_USER_SET_NOT_ALLOWED_TO_FREEZE_FOREGROUND_APPLICATION
            apps["com.example.noroot"] = InstalledAppRecord("com.example.noroot", "NoRoot", false, false, false)
            freezeResultByPkg["com.example.noroot"] = FUFSinglePackage.ERROR_NO_ROOT_PERMISSION
        }
        val repo = createRepository(gateway)

        assertErrorKind(AppFunctionErrorKind.DENIED) { repo.freezeApp("com.example.fg") }
        assertErrorKind(AppFunctionErrorKind.PERMISSION_REQUIRED) { repo.freezeApp("com.example.noroot") }
    }
}
