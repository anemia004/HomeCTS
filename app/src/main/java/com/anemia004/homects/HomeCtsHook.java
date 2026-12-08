package com.anemia004.homects;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import java.lang.reflect.Field;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;

public class HomeCtsHook implements IXposedHookLoadPackage {

    private static final String TAG = "HomeCtsHook";
    private static final String MICTS_PKG = "com.parallelc.micts";
    private static final String MICTS_ACTIVITY = "com.parallelc.micts.ui.activity.MainActivity";

    @Override
    public void handleLoadPackage(final LoadPackageParam lpparam) {
        if ("com.android.systemui".equals(lpparam.packageName)) {
            hookTarget(lpparam.classLoader, new String[]{
                "com.android.systemui.assist.AssistManager",
                "com.android.systemui.assist.AssistManagerImpl"
            }, "startAssist");
        } else if ("android".equals(lpparam.packageName)) {
            hookTarget(lpparam.classLoader, new String[]{
                "com.android.server.policy.PhoneWindowManager",
                "com.android.internal.policy.impl.PhoneWindowManager"
            }, "launchAssistAction");
        }
    }

    private void hookTarget(ClassLoader cl, String[] classes, String methodName) {
        for (String className : classes) {
            Class<?> clazz = XposedHelpers.findClassIfExists(className, cl);
            if (clazz == null) continue;

            try {
                XposedBridge.hookAllMethods(clazz, methodName, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        Context ctx = resolveContext(param.thisObject);
                        if (ctx != null && launchMiCTS(ctx)) {
                            param.setResult(null);
                        }
                    }
                });
                XposedBridge.log(TAG + ": Hooked " + className + "." + methodName);
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": Failed hooking " + className + ": " + t.getMessage());
            }
        }
    }

    private static Context resolveContext(Object target) {
        if (target == null) return null;
        try {
            Object val = XposedHelpers.getObjectField(target, "mContext");
            if (val instanceof Context) return (Context) val;
        } catch (Throwable ignored) {}

        Class<?> cls = target.getClass();
        while (cls != null && cls != Object.class) {
            for (Field f : cls.getDeclaredFields()) {
                if (Context.class.isAssignableFrom(f.getType())) {
                    try {
                        f.setAccessible(true);
                        Object val = f.get(target);
                        if (val instanceof Context) return (Context) val;
                    } catch (Throwable ignored) {}
                }
            }
            cls = cls.getSuperclass();
        }
        return null;
    }

    private static boolean launchMiCTS(Context context) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.setComponent(new ComponentName(MICTS_PKG, MICTS_ACTIVITY));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            context.startActivity(intent);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
