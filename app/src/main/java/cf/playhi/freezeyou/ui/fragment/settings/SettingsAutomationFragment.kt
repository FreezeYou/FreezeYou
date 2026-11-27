package cf.playhi.freezeyou.ui.fragment.settings

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.annotation.Keep
import androidx.preference.CheckBoxPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import cf.playhi.freezeyou.R
import cf.playhi.freezeyou.storage.key.DefaultMultiProcessMMKVStorageBooleanKeys.allowAppFunctionsFreezeSystemApps
import cf.playhi.freezeyou.storage.key.DefaultMultiProcessMMKVStorageBooleanKeys.enableAppFunctions
import cf.playhi.freezeyou.ui.UriAutoAllowManageActivity
import cf.playhi.freezeyou.utils.AlertDialogUtils.buildAlertDialog
import cf.playhi.freezeyou.utils.AuthenticationUtils
import java.io.File

@Keep
class SettingsAutomationFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.spr_automation, rootKey)

        findPreference<Preference?>("manageIpaAutoAllow")?.intent = Intent(
            requireActivity(),
            UriAutoAllowManageActivity::class.java
        )
            .putExtra("isIpaMode", true)

        findPreference<Preference?>("deleteAllScheduledTasks")?.setOnPreferenceClickListener {
            buildAlertDialog(
                requireActivity(),
                R.drawable.ic_warning,
                R.string.askIfDel,
                R.string.caution
            )
                .setPositiveButton(R.string.yes) { _, _ ->
                    var file: File
                    for (name in arrayOf(
                        "scheduledTasks",
                        "scheduledTriggerTasks"
                    )) {
                        file = requireContext().getDatabasePath(name)
                        if (file.exists()) file.delete()
                    }
                }
                .setNegativeButton(R.string.no, null)
                .show()
            true
        }
        configureAppFunctionsPreferences()
    }

    override fun onResume() {
        super.onResume()
        activity?.setTitle(R.string.automation)
        configureAppFunctionsPreferences()
    }

    private fun configureAppFunctionsPreferences() {
        val enablePref = findPreference<CheckBoxPreference>(enableAppFunctions.name)
        val allowSystemPref = findPreference<CheckBoxPreference>(allowAppFunctionsFreezeSystemApps.name)
        val supported = Build.VERSION.SDK_INT >= 36
        enablePref?.isVisible = supported
        allowSystemPref?.isVisible = supported
        if (supported && enablePref != null) {
            enablePref.setSummary(
                if (AuthenticationUtils.isAuthenticationEnabled()) {
                    R.string.enableAppFunctionsSummaryAppLockActive
                } else {
                    R.string.enableAppFunctionsSummary
                }
            )
        }
    }

}