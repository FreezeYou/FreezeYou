package cf.playhi.freezeyou.utils

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Process
import android.os.SystemClock
import com.rosan.dhizuku.api.Dhizuku
import com.rosan.dhizuku.api.DhizukuRequestPermissionListener
import rikka.shizuku.SystemServiceHelper
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hide and unhide packages with the device-owner powers Dhizuku lends out.
 *
 * The device-policy binder is obtained locally, then wrapped with
 * [Dhizuku.binderWrapper] so each transaction runs as the device owner.
 * [android.app.admin.DevicePolicyManager]'s private service field is left alone.
 * Nothing here runs unless the caller asked for Dhizuku mode, except the frozen-state
 * probe, which returns immediately when Dhizuku is not the owner.
 */
internal object DhizukuDevicePolicy {
    const val PACKAGE_NAME = "com.rosan.dhizuku"
    private const val DEVICE_POLICY_SERVICE = "device_policy"
    private const val CACHE_MS = 1500L

    enum class Status {
        NOT_AVAILABLE,
        PERMISSION_REQUIRED,
        READY
    }

    private val cacheLock = Any()
    private val permissionRequestInFlight = AtomicBoolean(false)
    private var cachedStatus: Status? = null
    private var cachedAt = 0L
    private var policyBinder: IBinder? = null
    private var policyManager: Any? = null
    private var ownerAdmin: ComponentName? = null
    private var callerPackage: String? = null

    /**
     * Hidden state borrowed from Dhizuku, or null when Dhizuku is not the owner,
     * permission is missing, or the query failed. Null is not "hidden".
     * Safe to call for every row in the app list.
     */
    fun peekHidden(context: Context, packageName: String): Boolean? {
        return hiddenStateFromDhizuku(status(context, refresh = false)) {
            isApplicationHidden(packageName)
        }
    }

    /**
     * Dhizuku contributes a hidden bit only when the borrowed device-owner call is allowed.
     * Unavailable and permission-denied states do not query and do not count as hidden.
     */
    internal fun hiddenStateFromDhizuku(status: Status, query: () -> Boolean): Boolean? {
        if (status != Status.READY) return null
        return try {
            query()
        } catch (e: Exception) {
            null
        }
    }

    fun status(context: Context, refresh: Boolean): Status {
        if (!refresh) {
            val now = SystemClock.elapsedRealtime()
            val snapshot = cachedStatus
            if (snapshot != null && now - cachedAt < CACHE_MS) return snapshot
        }
        synchronized(cacheLock) {
            val now = SystemClock.elapsedRealtime()
            val snapshot = cachedStatus
            if (!refresh && snapshot != null && now - cachedAt < CACHE_MS) return snapshot
            val computed = computeStatus(context)
            cachedStatus = computed
            cachedAt = SystemClock.elapsedRealtime()
            return computed
        }
    }

    fun requestPermission(context: Context) {
        if (!permissionRequestInFlight.compareAndSet(false, true)) return
        val appContext = context.applicationContext ?: context
        try {
            Dhizuku.requestPermission(object : DhizukuRequestPermissionListener() {
                override fun onRequestPermission(grantResult: Int) {
                    permissionRequestInFlight.set(false)
                    invalidate()
                    if (grantResult == PackageManager.PERMISSION_GRANTED) {
                        status(appContext, refresh = true)
                    }
                }
            })
        } catch (e: Exception) {
            permissionRequestInFlight.set(false)
        }
    }

    fun setApplicationHidden(packageName: String, hidden: Boolean): Boolean {
        synchronized(cacheLock) {
            if (!ensureManager()) {
                throw IllegalStateException("Dhizuku device policy binder is unavailable")
            }
            return DevicePolicyHiddenCalls.setApplicationHidden(
                policyManager!!,
                ownerAdmin!!,
                callerPackage!!,
                packageName,
                hidden,
                Process.myUid() / 100000
            )
        }
    }

    fun isApplicationHidden(packageName: String): Boolean {
        synchronized(cacheLock) {
            if (!ensureManager()) {
                throw IllegalStateException("Dhizuku device policy binder is unavailable")
            }
            return DevicePolicyHiddenCalls.isApplicationHidden(
                policyManager!!,
                ownerAdmin!!,
                callerPackage!!,
                packageName,
                Process.myUid() / 100000
            )
        }
    }

    fun invalidate() {
        synchronized(cacheLock) {
            cachedStatus = null
            cachedAt = 0L
            clearManager()
        }
    }

    private fun computeStatus(context: Context): Status {
        if (!isOfficialOwner(context)) return Status.NOT_AVAILABLE
        val appContext = context.applicationContext ?: context
        val initialized = try {
            Dhizuku.init(appContext)
        } catch (e: Exception) {
            false
        }
        if (!initialized) return Status.NOT_AVAILABLE
        val granted = try {
            Dhizuku.isPermissionGranted()
        } catch (e: Exception) {
            false
        }
        if (!granted) return Status.PERMISSION_REQUIRED
        return if (ensureManager()) Status.READY else Status.NOT_AVAILABLE
    }

    private fun isOfficialOwner(context: Context): Boolean {
        return try {
            val manager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                ?: return false
            manager.isDeviceOwnerApp(PACKAGE_NAME) || manager.isProfileOwnerApp(PACKAGE_NAME)
        } catch (e: Exception) {
            false
        }
    }

    private fun ensureManager(): Boolean {
        val current = policyBinder
        if (current != null && current.isBinderAlive && policyManager != null && ownerAdmin != null && callerPackage != null) {
            return true
        }
        clearManager()
        return try {
            val raw = SystemServiceHelper.getSystemService(DEVICE_POLICY_SERVICE) ?: return false
            if (!raw.isBinderAlive) return false
            val wrapped = Dhizuku.binderWrapper(raw)
            val manager = DevicePolicyHiddenCalls.asInterface(wrapped)
            val owner = Dhizuku.getOwnerComponent()
            policyBinder = wrapped
            policyManager = manager
            ownerAdmin = owner
            callerPackage = owner.packageName
            true
        } catch (e: Exception) {
            clearManager()
            false
        }
    }

    private fun clearManager() {
        policyBinder = null
        policyManager = null
        ownerAdmin = null
        callerPackage = null
    }
}
