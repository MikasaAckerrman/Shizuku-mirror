package rikka.shizuku.server.util;

import android.content.pm.PackageInfo;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.ServiceManager;

import androidx.annotation.NonNull;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;

/**
 * Android 17 (API 37) changed the return type of IPackageManager#getInstalledPackages
 * from ParceledListSlice to PackageInfoList (a subclass of ParceledListSlice).
 * Because JVM method resolution includes the return type, calls compiled against
 * dev.rikka.hidden:stub:4.4.0 throw NoSuchMethodError, which PackageManagerApis#getInstalledPackagesNoThrow
 * silently swallows and converts into an empty list.
 *
 * Resolve IPackageManager#getInstalledPackages on the runtime framework class via
 * reflection and unwrap via getList(), preserving full compatibility across Android 7..17+.
 */
public final class InstalledPackagesCompat {

    private static final Logger LOGGER = new Logger("InstalledPackagesCompat");

    private InstalledPackagesCompat() {
    }

    @SuppressWarnings("unchecked")
    @NonNull
    public static List<PackageInfo> getInstalledPackages(long flags, int userId) throws RemoteException {
        IBinder binder = ServiceManager.getService("package");
        if (binder == null) {
            return Collections.emptyList();
        }
        return getInstalledPackages(binder, flags, userId);
    }

    @SuppressWarnings("unchecked")
    @NonNull
    public static List<PackageInfo> getInstalledPackages(@NonNull IBinder packageBinder, long flags, int userId) throws RemoteException {
        try {
            Class<?> stubClass = Class.forName("android.content.pm.IPackageManager$Stub");
            Object pm = stubClass.getMethod("asInterface", IBinder.class).invoke(null, packageBinder);
            if (pm == null) {
                return Collections.emptyList();
            }
            Class<?> pmClass = Class.forName("android.content.pm.IPackageManager");
            Object result;
            try {
                Method method = pmClass.getMethod("getInstalledPackages", long.class, int.class);
                result = method.invoke(pm, flags, userId);
            } catch (NoSuchMethodException e) {
                Method method = pmClass.getMethod("getInstalledPackages", int.class, int.class);
                result = method.invoke(pm, (int) flags, userId);
            }
            return unwrapList(result);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RemoteException) {
                throw (RemoteException) cause;
            }
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            throw new RuntimeException(cause != null ? cause : e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Throwable tr) {
            throw new RuntimeException(tr);
        }
    }

    @NonNull
    public static List<PackageInfo> getInstalledPackagesNoThrow(long flags, int userId) {
        try {
            return getInstalledPackages(flags, userId);
        } catch (Throwable tr) {
            LOGGER.w(tr, "getInstalledPackages(%d, %d)", flags, userId);
            return Collections.emptyList();
        }
    }

    @SuppressWarnings("unchecked")
    @NonNull
    static List<PackageInfo> unwrapList(Object result) throws Exception {
        if (result == null) {
            return Collections.emptyList();
        }
        if (result instanceof List) {
            return (List<PackageInfo>) result;
        }
        Object list = result.getClass().getMethod("getList").invoke(result);
        return list != null ? (List<PackageInfo>) list : Collections.emptyList();
    }
}
