package rikka.shizuku.server.util;

import android.content.Context;
import android.content.pm.UserInfo;
import android.os.IBinder;
import android.os.ServiceManager;

import androidx.annotation.NonNull;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Android 16/17 (SDK 36/37) removed IUserManager#getUsers(boolean, boolean, boolean)
 * in favor of IUserManager#getUsers(boolean). Reflect against runtime IUserManager
 * so UserIds/UserInfo resolution never silently drops to empty or crashes.
 */
public final class UserManagerCompat {

    private static final Logger LOGGER = new Logger("UserManagerCompat");

    private UserManagerCompat() {
    }

    @SuppressWarnings("unchecked")
    @NonNull
    public static List<UserInfo> getUsers(boolean excludePartial, boolean excludeDying, boolean excludePreCreated) throws Throwable {
        IBinder binder = ServiceManager.getService(Context.USER_SERVICE);
        if (binder == null) {
            return new ArrayList<>();
        }
        return getUsers(binder, excludePartial, excludeDying, excludePreCreated);
    }

    @SuppressWarnings("unchecked")
    @NonNull
    public static List<UserInfo> getUsers(@NonNull IBinder userBinder, boolean excludePartial, boolean excludeDying, boolean excludePreCreated) throws Throwable {
        Class<?> stubClass = Class.forName("android.os.IUserManager$Stub");
        Object um = stubClass.getMethod("asInterface", IBinder.class).invoke(null, userBinder);
        if (um == null) {
            return new ArrayList<>();
        }
        Class<?> umClass = Class.forName("android.os.IUserManager");
        Object result;
        try {
            Method m1 = umClass.getMethod("getUsers", boolean.class);
            result = m1.invoke(um, excludeDying);
        } catch (NoSuchMethodException e) {
            Method m3 = umClass.getMethod("getUsers", boolean.class, boolean.class, boolean.class);
            result = m3.invoke(um, excludePartial, excludeDying, excludePreCreated);
        }
        return result != null ? (List<UserInfo>) result : new ArrayList<>();
    }

    @NonNull
    public static Collection<Integer> getUserIdsNoThrow() {
        Set<Integer> result = new LinkedHashSet<>();
        try {
            for (UserInfo ui : getUsers(true, true, true)) {
                if (ui != null) {
                    result.add(ui.id);
                }
            }
        } catch (Throwable tr) {
            LOGGER.w(tr, "getUserIdsNoThrow");
        }
        if (result.isEmpty()) {
            result.add(0);
        }
        return result;
    }
}
