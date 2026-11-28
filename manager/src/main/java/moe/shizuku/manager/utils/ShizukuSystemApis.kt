package moe.shizuku.manager.utils

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.UserInfo
import android.os.Build
import android.os.IBinder
import android.os.RemoteException
import android.os.ServiceManager
import rikka.hidden.compat.PermissionManagerApis
import rikka.hidden.compat.util.SystemServiceBinder
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import java.lang.reflect.InvocationTargetException

object ShizukuSystemApis {

    init {
        SystemServiceBinder.setOnGetBinderListener {
            return@setOnGetBinderListener ShizukuBinderWrapper(it)
        }
    }

    private val users = arrayListOf<UserInfoCompat>()

    @Suppress("UNCHECKED_CAST")
    private fun getUsers(): List<UserInfoCompat> {
        return if (!Shizuku.pingBinder()) {
            arrayListOf(UserInfoCompat(UserHandleCompat.myUserId(), "Owner"))
        } else try {
            val binder = SystemServiceBinder.get("user") ?: ServiceManager.getService("user")
            val stub = Class.forName("android.os.IUserManager\$Stub")
            val um = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
            val umClass = Class.forName("android.os.IUserManager")
            val raw = try {
                umClass.getMethod("getUsers", Boolean::class.javaPrimitiveType)
                    .invoke(um, true)
            } catch (_: NoSuchMethodException) {
                umClass.getMethod(
                    "getUsers",
                    Boolean::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType
                ).invoke(um, true, true, true)
            } as? List<UserInfo> ?: emptyList()
            val list = ArrayList<UserInfoCompat>(raw.size)
            for (ui in raw) {
                list.add(UserInfoCompat(ui.id, ui.name))
            }
            list.ifEmpty { arrayListOf(UserInfoCompat(UserHandleCompat.myUserId(), "Owner")) }
        } catch (tr: Throwable) {
            arrayListOf(UserInfoCompat(UserHandleCompat.myUserId(), "Owner"))
        }
    }

    fun getUsers(useCache: Boolean = true): List<UserInfoCompat> {
        synchronized(users) {
            if (!useCache || users.isEmpty()) {
                users.clear()
                users.addAll(getUsers())
            }
            return users
        }
    }

    fun getUserInfo(userId: Int): UserInfoCompat {
        return getUsers(useCache = true).firstOrNull { it.id == userId } ?: UserInfoCompat(
            UserHandleCompat.myUserId(),
            "Unknown"
        )
    }

    @Suppress("UNCHECKED_CAST")
    fun getInstalledPackages(flags: Long, userId: Int): List<PackageInfo> {
        return if (!Shizuku.pingBinder()) {
            ArrayList()
        } else try {
            val binder = SystemServiceBinder.get("package") ?: return ArrayList()
            val stub = Class.forName("android.content.pm.IPackageManager\$Stub")
            val pm = stub.getMethod("asInterface", IBinder::class.java).invoke(null, binder)
                ?: return ArrayList()
            val pmClass = Class.forName("android.content.pm.IPackageManager")
            val result = try {
                pmClass.getMethod("getInstalledPackages", Long::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                    .invoke(pm, flags, userId)
            } catch (_: NoSuchMethodException) {
                pmClass.getMethod("getInstalledPackages", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                    .invoke(pm, flags.toInt(), userId)
            } ?: return ArrayList()
            if (result is List<*>) {
                return result as List<PackageInfo>
            }
            (result.javaClass.getMethod("getList").invoke(result) as? List<PackageInfo>) ?: ArrayList()
        } catch (e: InvocationTargetException) {
            val cause = e.cause
            if (cause is RemoteException) {
                throw RuntimeException(cause.message, cause)
            }
            throw RuntimeException((cause ?: e).message, cause ?: e)
        } catch (tr: RemoteException) {
            throw RuntimeException(tr.message, tr)
        }
    }

    fun checkPermission(permName: String, pkgName: String, userId: Int): Int {
        return if (!Shizuku.pingBinder()) {
            PackageManager.PERMISSION_DENIED
        } else try {
            PermissionManagerApis.checkPermission(permName, pkgName, userId)
        } catch (tr: RemoteException) {
            throw RuntimeException(tr.message, tr)
        }
    }

    fun grantRuntimePermission(packageName: String, permissionName: String, userId: Int) {
        if (!Shizuku.pingBinder()) {
            return
        }
        try {
            PermissionManagerApis.grantRuntimePermission(packageName, permissionName, userId)
        } catch (tr: RemoteException) {
            throw RuntimeException(tr.message, tr)
        }
    }

    fun revokeRuntimePermission(packageName: String, permissionName: String, userId: Int) {
        if (!Shizuku.pingBinder()) {
            return
        }
        try {
            PermissionManagerApis.revokeRuntimePermission(packageName, permissionName, userId)
        } catch (tr: RemoteException) {
            throw RuntimeException(tr.message, tr)
        }
    }
}
