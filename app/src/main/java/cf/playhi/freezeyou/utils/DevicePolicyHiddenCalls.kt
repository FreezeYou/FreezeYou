package cf.playhi.freezeyou.utils

import android.annotation.SuppressLint
import android.content.ComponentName
import android.os.IBinder
import java.lang.reflect.InvocationTargetException

/**
 * Calls the hidden [android.app.admin.IDevicePolicyManager] binder the same way the
 * Shizuku modes call `IPackageManager`: reflect the framework Stub on the device and
 * invoke it. Transaction codes then match that Android version.
 *
 * `setApplicationHidden` / `isApplicationHidden` gained a caller package on API 26 and
 * a parent-profile boolean on API 30. The argument list is built from the method that
 * actually exists on the device.
 */
@SuppressLint("PrivateApi")
internal object DevicePolicyHiddenCalls {
    private const val INTERFACE_NAME = "android.app.admin.IDevicePolicyManager"

    fun asInterface(binder: IBinder): Any {
        val stub = Class.forName("$INTERFACE_NAME\$Stub")
        return stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
            ?: throw IllegalStateException("IDevicePolicyManager.Stub.asInterface returned null")
    }

    fun setApplicationHidden(
        manager: Any,
        admin: ComponentName,
        callerPackage: String,
        packageName: String,
        hidden: Boolean,
        userId: Int
    ): Boolean {
        return invokeBoolean(
            manager,
            "setApplicationHidden",
            admin,
            callerPackage,
            packageName,
            hidden,
            userId,
            firstBooleanIsHidden = true
        )
    }

    fun isApplicationHidden(
        manager: Any,
        admin: ComponentName,
        callerPackage: String,
        packageName: String,
        userId: Int
    ): Boolean {
        return invokeBoolean(
            manager,
            "isApplicationHidden",
            admin,
            callerPackage,
            packageName,
            hidden = false,
            userId,
            firstBooleanIsHidden = false
        )
    }

    /**
     * @param firstBooleanIsHidden true for `setApplicationHidden`, where the first boolean
     * is the hidden flag and a later boolean is the parent-profile flag. False for
     * `isApplicationHidden`, where the only boolean is that parent-profile flag.
     */
    internal fun buildArguments(
        parameterTypes: Array<Class<*>>,
        admin: Any,
        callerPackage: String,
        packageName: String,
        hidden: Boolean,
        userId: Int,
        firstBooleanIsHidden: Boolean
    ): Array<Any?> {
        val stringCount = parameterTypes.count { it == String::class.java }
        var stringIndex = 0
        var booleanIndex = 0
        return Array(parameterTypes.size) { index ->
            val type = parameterTypes[index]
            when {
                ComponentName::class.java.isAssignableFrom(type) -> admin
                type == String::class.java -> {
                    val which = stringIndex++
                    if (stringCount >= 2 && which == 0) callerPackage else packageName
                }
                isBoolean(type) -> {
                    val which = booleanIndex++
                    if (firstBooleanIsHidden && which == 0) hidden else false
                }
                isInt(type) -> userId
                else -> throw IllegalArgumentException(
                    "Unsupported ${type.name} in ${parameterTypes.joinToString { it.name }}"
                )
            }
        }
    }

    private fun invokeBoolean(
        manager: Any,
        methodName: String,
        admin: ComponentName,
        callerPackage: String,
        packageName: String,
        hidden: Boolean,
        userId: Int,
        firstBooleanIsHidden: Boolean
    ): Boolean {
        val iface = Class.forName(INTERFACE_NAME)
        val method = iface.methods
            .filter { it.name == methodName }
            .maxByOrNull { it.parameterTypes.size }
            ?: throw NoSuchMethodException("$INTERFACE_NAME.$methodName")
        val args = buildArguments(
            method.parameterTypes,
            admin,
            callerPackage,
            packageName,
            hidden,
            userId,
            firstBooleanIsHidden
        )
        try {
            return method.invoke(manager, *args) as? Boolean
                ?: throw IllegalStateException("$methodName returned null")
        } catch (e: InvocationTargetException) {
            throw e.cause ?: e
        }
    }

    private fun isBoolean(type: Class<*>): Boolean {
        return type == Boolean::class.javaPrimitiveType || type == Boolean::class.javaObjectType
    }

    private fun isInt(type: Class<*>): Boolean {
        return type == Int::class.javaPrimitiveType || type == Int::class.javaObjectType
    }
}
