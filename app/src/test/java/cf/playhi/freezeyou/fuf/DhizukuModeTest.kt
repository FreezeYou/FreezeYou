package cf.playhi.freezeyou.fuf

import cf.playhi.freezeyou.R
import cf.playhi.freezeyou.export.FUFMode
import cf.playhi.freezeyou.utils.DevicePolicyHiddenCalls
import cf.playhi.freezeyou.utils.DhizukuDevicePolicy
import cf.playhi.freezeyou.utils.FUFUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DhizukuModeTest {

    @Test
    @Suppress("DEPRECATION")
    fun dhizukuModeIdIsNextFreeValueAndFollowsShizukuInEveryModeList() {
        assertEquals(11, FUFSinglePackage.API_FREEZEYOU_DHIZUKU_HIDE)
        assertEquals(0, FUFSinglePackage.API_FREEZEYOU_LEGACY_AUTO)
        assertEquals(1, FUFSinglePackage.API_FREEZEYOU_MROOT_DPM)
        assertEquals(10, FUFSinglePackage.API_FREEZEYOU_SHIZUKU_SYSTEM_APP_ENABLE_DISABLE)

        val res = moduleResDir()
        val values = stringArrayItems(
            File(res, "values/strings.xml").readText(),
            "selectFUFModeSelectionValues"
        )
        assertEquals(listOf("10", "9", "8", "11"), values.takeLast(4))
        assertEquals(1, values.count { it == "11" })
        assertEquals(12, values.size)

        val locales = res.listFiles { file -> file.isDirectory && file.name.startsWith("values") }
            ?: error("No values directories in $res")
        var translatedLists = 0
        for (locale in locales) {
            val strings = File(locale, "strings.xml")
            if (!strings.isFile) continue
            val labels = stringArrayItems(strings.readText(), "selectFUFModeSelection")
            if (labels.isEmpty()) continue
            translatedLists++
            assertEquals(strings.path, values.size, labels.size)
            val label = labels.last()
            if (locale.name == "values-zh-rCN" || locale.name == "values-zh-rTW") {
                assertEquals(strings.path, "Dhizuku (Hide模式)", label)
            } else if (locale.name == "values" || locale.name.startsWith("values-en")) {
                assertEquals(strings.path, "Dhizuku (Hide Mode)", label)
            } else {
                assertTrue(strings.path, label.startsWith("Dhizuku"))
            }
        }
        assertEquals(9, translatedLists)
    }

    @Test
    @Suppress("DEPRECATION")
    fun exportFreezeAndUnfreezeAcceptDhizukuHideMode() {
        assertEquals(
            FUFSinglePackage.API_FREEZEYOU_DHIZUKU_HIDE,
            FUFMode.apiModeForExport(FUFMode.MODE_DHIZUKU_HIDE)
        )
        assertEquals(
            FUFSinglePackage.API_FREEZEYOU_MROOT_PROFILE_OWNER,
            FUFMode.apiModeForExport(FUFMode.MODE_PROFILE_OWNER)
        )
        assertEquals(
            FUFSinglePackage.API_FREEZEYOU_MROOT_DPM,
            FUFMode.apiModeForExport(FUFMode.MODE_DPM)
        )
        assertEquals(
            FUFSinglePackage.API_FREEZEYOU_LEGACY_AUTO,
            FUFMode.apiModeForExport(FUFMode.MODE_LEGACY_AUTO)
        )
        assertEquals(null, FUFMode.apiModeForExport(FUFMode.MODE_AUTO))
        assertEquals(null, FUFMode.apiModeForExport(FUFMode.MODE_UNKNOWN))
        assertEquals(null, FUFMode.apiModeForExport("MODE_NO_SUCH"))

        val freeze = File("src/main/java/cf/playhi/freezeyou/export/Freeze.kt")
            .takeIf { it.isFile }
            ?: File("app/src/main/java/cf/playhi/freezeyou/export/Freeze.kt")
        val unfreeze = File(freeze.parentFile, "Unfreeze.kt")
        for (provider in listOf(freeze, unfreeze)) {
            val source = provider.readText()
            assertTrue(
                provider.path,
                source.contains("FUFMode.MODE_DHIZUKU_HIDE ->") &&
                    source.contains("doApiV2Action(") &&
                    source.contains("FUFMode.apiModeForExport(method)")
            )
            assertTrue(provider.path, source.contains("FUFMode.MODE_PROFILE_OWNER ->"))
            assertTrue(
                provider.path,
                source.contains("FUFSinglePackage.API_FREEZEYOU_MROOT_DPM")
            )
        }
    }

    @Test
    fun dhizukuErrorsMapToTheirOwnMessages() {
        assertEquals(
            R.string.dhizukuNotInstalledOrNotActivated,
            FUFUtils.fufResultMessageRes(FUFSinglePackage.ERROR_DHIZUKU_NOT_AVAILABLE)
        )
        assertEquals(
            R.string.dhizukuPermissionNotGranted,
            FUFUtils.fufResultMessageRes(FUFSinglePackage.ERROR_DHIZUKU_PERMISSION_NOT_GRANTED)
        )
        assertEquals(
            R.string.dhizukuHideUnhideFailed,
            FUFUtils.fufResultMessageRes(FUFSinglePackage.ERROR_DHIZUKU_EXECUTE_FAILED)
        )
        assertEquals(
            R.string.isNotDevicePolicyManager,
            FUFUtils.fufResultMessageRes(FUFSinglePackage.ERROR_NOT_DEVICE_POLICY_MANAGER)
        )
        assertEquals(
            R.string.executeFailedFromSystem,
            FUFUtils.fufResultMessageRes(FUFSinglePackage.ERROR_DPM_EXECUTE_FAILED_FROM_SYSTEM)
        )
        assertEquals(-17, FUFSinglePackage.ERROR_DHIZUKU_NOT_AVAILABLE)
        assertEquals(-18, FUFSinglePackage.ERROR_DHIZUKU_PERMISSION_NOT_GRANTED)
        assertEquals(-19, FUFSinglePackage.ERROR_DHIZUKU_EXECUTE_FAILED)
    }

    @Test
    fun frozenStateIgnoresDhizukuWhenItIsUnavailable() {
        assertFalse(FUFUtils.combineMRootFrozen(ownDevicePolicyHidden = false, dhizukuHidden = null))
        assertTrue(FUFUtils.combineMRootFrozen(ownDevicePolicyHidden = true, dhizukuHidden = null))
        assertFalse(FUFUtils.combineMRootFrozen(ownDevicePolicyHidden = false, dhizukuHidden = false))
        assertTrue(FUFUtils.combineMRootFrozen(ownDevicePolicyHidden = false, dhizukuHidden = true))

        var queried = false
        assertNull(
            DhizukuDevicePolicy.hiddenStateFromDhizuku(DhizukuDevicePolicy.Status.NOT_AVAILABLE) {
                queried = true
                true
            }
        )
        assertNull(
            DhizukuDevicePolicy.hiddenStateFromDhizuku(DhizukuDevicePolicy.Status.PERMISSION_REQUIRED) {
                queried = true
                true
            }
        )
        assertFalse(queried)
        assertTrue(
            DhizukuDevicePolicy.hiddenStateFromDhizuku(DhizukuDevicePolicy.Status.READY) { true } == true
        )
        assertNull(
            DhizukuDevicePolicy.hiddenStateFromDhizuku(DhizukuDevicePolicy.Status.READY) {
                throw IllegalStateException("binder dead")
            }
        )
    }

    @Test
    fun hiddenApiArgumentsFollowTheDeviceSignature() {
        val component = Class.forName("android.content.ComponentName")
        val string = String::class.java
        val booleanType = java.lang.Boolean.TYPE
        val intType = Integer.TYPE
        val admin = Any()

        assertArrayEqualsAny(
            arrayOf(admin, "com.example.app", true),
            DevicePolicyHiddenCalls.buildArguments(
                arrayOf(component, string, booleanType),
                admin,
                "com.rosan.dhizuku",
                "com.example.app",
                hidden = true,
                userId = 0,
                firstBooleanIsHidden = true
            )
        )
        assertArrayEqualsAny(
            arrayOf(admin, "com.rosan.dhizuku", "com.example.app", true),
            DevicePolicyHiddenCalls.buildArguments(
                arrayOf(component, string, string, booleanType),
                admin,
                "com.rosan.dhizuku",
                "com.example.app",
                hidden = true,
                userId = 0,
                firstBooleanIsHidden = true
            )
        )
        assertArrayEqualsAny(
            arrayOf(admin, "com.rosan.dhizuku", "com.example.app", true, false),
            DevicePolicyHiddenCalls.buildArguments(
                arrayOf(component, string, string, booleanType, booleanType),
                admin,
                "com.rosan.dhizuku",
                "com.example.app",
                hidden = true,
                userId = 10,
                firstBooleanIsHidden = true
            )
        )
        assertArrayEqualsAny(
            arrayOf(admin, "com.rosan.dhizuku", "com.example.app", false),
            DevicePolicyHiddenCalls.buildArguments(
                arrayOf(component, string, string, booleanType),
                admin,
                "com.rosan.dhizuku",
                "com.example.app",
                hidden = true,
                userId = 0,
                firstBooleanIsHidden = false
            )
        )
        assertArrayEqualsAny(
            arrayOf(admin, "com.rosan.dhizuku", "com.example.app", true, 10),
            DevicePolicyHiddenCalls.buildArguments(
                arrayOf(component, string, string, booleanType, intType),
                admin,
                "com.rosan.dhizuku",
                "com.example.app",
                hidden = true,
                userId = 10,
                firstBooleanIsHidden = true
            )
        )
    }

    private fun assertArrayEqualsAny(expected: Array<Any?>, actual: Array<Any?>) {
        assertEquals(expected.size, actual.size)
        for (index in expected.indices) {
            assertEquals(expected[index], actual[index])
        }
    }

    private fun moduleResDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: error("user.dir is unset"))
        val candidates = listOf(
            File(cwd, "src/main/res"),
            File(cwd, "app/src/main/res")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Cannot find app resources from $cwd")
    }

    private fun stringArrayItems(xml: String, arrayName: String): List<String> {
        val array = Regex(
            """<string-array\s+name="$arrayName"[^>]*>(.*?)</string-array>""",
            RegexOption.DOT_MATCHES_ALL
        ).find(xml)?.groupValues?.get(1) ?: return emptyList()
        return Regex("""<item>(.*?)</item>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(array)
            .map { it.groupValues[1].trim() }
            .toList()
    }
}
