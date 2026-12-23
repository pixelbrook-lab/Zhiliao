package com.shatyuka.zhiliao.hooks;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Blocks Zhihu automatic app update / beta ("内测") / ZhongCe / force-update popups and silent
 * background APK downloads while keeping manual "Check for updates" in Zhihu Settings usable.
 */
public class AppUpdateBlock implements IHook {
    static Class<?> UpdateManagerClass;
    static Class<?> PackageInfoClass;
    static Method checkUpdateMethod;           // p(boolean fromUser)
    static Method handlePackageInfoMethod;     // v(PackageInfo, boolean fromUser)
    static Method routeUpgradeDialogMethod;    // B(PackageInfo, Activity, boolean fromUser, boolean hasApk)
    static Method silentDownloadMethod;        // f(PackageInfo, Activity, Boolean)
    static Method zhongCeActionMethod;         // l(Activity, PackageInfo, Boolean)
    static Method showForceDialogMethod;       // G(Activity, PackageInfo, int)
    static Method showZhongCeDialogMethod;     // H(Activity, PackageInfo)
    static Method checkSsoInternalMethod;      // I()
    static Method showZhongCeH5Method;         // J(Activity, PackageInfo)

    static Class<?> UpgradeDialogFragmentClass;
    static Method upgradeDialogGetArgsMethod;
    static Method upgradeDialogPopSelfMethod;

    static Class<?> ZhongCeSimpleDialogClass;
    static Class<?> ForceUpdateDialogClass;

    @Override
    public String getName() {
        return "屏蔽应用更新弹窗";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        UpdateManagerClass = null;
        PackageInfoClass = null;
        checkUpdateMethod = null;
        handlePackageInfoMethod = null;
        routeUpgradeDialogMethod = null;
        silentDownloadMethod = null;
        zhongCeActionMethod = null;
        showForceDialogMethod = null;
        showZhongCeDialogMethod = null;
        checkSsoInternalMethod = null;
        showZhongCeH5Method = null;

        UpgradeDialogFragmentClass = null;
        upgradeDialogGetArgsMethod = null;
        upgradeDialogPopSelfMethod = null;

        ZhongCeSimpleDialogClass = null;
        ForceUpdateDialogClass = null;

        try {
            UpdateManagerClass = classLoader.loadClass("com.zhihu.android.appupdate.UpdateManager");
            PackageInfoClass = classLoader.loadClass("com.zhihu.android.appupdate.model.PackageInfo");

            checkUpdateMethod = findStaticMethod(UpdateManagerClass, "p", boolean.class);
            handlePackageInfoMethod = findStaticMethod(UpdateManagerClass, "v", PackageInfoClass, boolean.class);
            routeUpgradeDialogMethod = findStaticMethod(UpdateManagerClass, "B", PackageInfoClass, Activity.class, boolean.class, boolean.class);
            silentDownloadMethod = findStaticMethod(UpdateManagerClass, "f", PackageInfoClass, Activity.class, Boolean.class);
            zhongCeActionMethod = findStaticMethod(UpdateManagerClass, "l", Activity.class, PackageInfoClass, Boolean.class);
            showForceDialogMethod = findStaticMethod(UpdateManagerClass, "G", Activity.class, PackageInfoClass, int.class);
            showZhongCeDialogMethod = findStaticMethod(UpdateManagerClass, "H", Activity.class, PackageInfoClass);
            checkSsoInternalMethod = findStaticMethod(UpdateManagerClass, "I");
            showZhongCeH5Method = findStaticMethod(UpdateManagerClass, "J", Activity.class, PackageInfoClass);
        } catch (Throwable ignored) {
        }

        try {
            UpgradeDialogFragmentClass = classLoader.loadClass("com.zhihu.android.appupdate.UpgradeDialogFragment");
            upgradeDialogGetArgsMethod = findMethodInHierarchy(UpgradeDialogFragmentClass, "getArguments");
            upgradeDialogPopSelfMethod = findMethodInHierarchy(UpgradeDialogFragmentClass, "popSelf");
        } catch (Throwable ignored) {
        }

        try {
            ZhongCeSimpleDialogClass = classLoader.loadClass("com.zhihu.android.appupdate.ZhongCeSimpleDialog");
        } catch (Throwable ignored) {
        }

        try {
            ForceUpdateDialogClass = classLoader.loadClass("com.zhihu.android.appupdate.UpdateManager$ForceUpdateDialog");
        } catch (Throwable ignored) {
        }
    }

    private static Method findStaticMethod(Class<?> clazz, String name, Class<?>... params) {
        try {
            Method m = clazz.getDeclaredMethod(name, params);
            if (Modifier.isStatic(m.getModifiers())) {
                m.setAccessible(true);
                return m;
            }
        } catch (NoSuchMethodException ignored) {
        }
        return null;
    }

    private static Method findMethodInHierarchy(Class<?> clazz, String name, Class<?>... params) {
        Class<?> cur = clazz;
        while (cur != null && cur != Object.class) {
            try {
                Method m = cur.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }

    static boolean shouldBlockAppUpdate() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && Helper.prefs.getBoolean("switch_block_app_update", true);
    }

    static boolean isFromUserArgument(Object arg) {
        if (arg instanceof Boolean b) {
            return b;
        }
        if (arg instanceof String s) {
            return "true".equalsIgnoreCase(s);
        }
        return false;
    }

    static boolean isManualUpgradeFragment(Object fragment) {
        if (fragment == null || upgradeDialogGetArgsMethod == null) {
            return false;
        }
        try {
            Object args = upgradeDialogGetArgsMethod.invoke(fragment);
            if (args instanceof Bundle bundle) {
                return "true".equalsIgnoreCase(bundle.getString("fromUser"));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void dismissDialogFragmentSafely(Object dialogFragment) {
        if (dialogFragment == null) {
            return;
        }
        try {
            Method dismiss = findMethodInHierarchy(dialogFragment.getClass(), "dismissAllowingStateLoss");
            if (dismiss != null) {
                dismiss.invoke(dialogFragment);
                return;
            }
            Method fallback = findMethodInHierarchy(dialogFragment.getClass(), "dismiss");
            if (fallback != null) {
                fallback.invoke(dialogFragment);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void hook() throws Throwable {
        // Layer 1: Block automatic update checks (fromUser == false); allow manual checks in Settings
        if (checkUpdateMethod != null) {
            XposedBridge.hookMethod(checkUpdateMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldBlockAppUpdate()
                            && param.args.length > 0
                            && !isFromUserArgument(param.args[0])) {
                        XposedBridge.log("[Zhiliao] Blocked automatic app update check");
                        param.setResult(null);
                    }
                }
            });
        }

        // Layer 2: Block automatic PackageInfo dispatch & UpgradeDialog routing
        if (handlePackageInfoMethod != null) {
            XposedBridge.hookMethod(handlePackageInfoMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldBlockAppUpdate()
                            && param.args.length > 1
                            && !isFromUserArgument(param.args[1])) {
                        XposedBridge.log("[Zhiliao] Blocked automatic app update dispatch");
                        param.setResult(null);
                    }
                }
            });
        }

        if (routeUpgradeDialogMethod != null) {
            XposedBridge.hookMethod(routeUpgradeDialogMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldBlockAppUpdate()
                            && param.args.length > 2
                            && !isFromUserArgument(param.args[2])) {
                        XposedBridge.log("[Zhiliao] Blocked app upgrade dialog route");
                        param.setResult(null);
                    }
                }
            });
        }

        // Layer 3: Unconditionally block silent APK downloads, beta/ZhongCe dialogs, force-update & SSO prompts
        List<Method> unconditionalBlocks = new ArrayList<>();
        for (Method m : new Method[]{
                silentDownloadMethod,
                zhongCeActionMethod,
                showForceDialogMethod,
                showZhongCeDialogMethod,
                checkSsoInternalMethod,
                showZhongCeH5Method
        }) {
            if (m != null) {
                unconditionalBlocks.add(m);
            }
        }
        if (!unconditionalBlocks.isEmpty()) {
            XC_MethodHook blockAlways = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldBlockAppUpdate()) {
                        XposedBridge.log("[Zhiliao] Blocked app update popup or silent download: "
                                + param.method.getName());
                        param.setResult(null);
                    }
                }
            };
            for (Method m : unconditionalBlocks) {
                XposedBridge.hookMethod(m, blockAlways);
            }
        }

        // Layer 4: Fallback guard on UpgradeDialogFragment (route zhihu://app-update/upgrade)
        if (UpgradeDialogFragmentClass != null) {
            XposedBridge.hookAllMethods(UpgradeDialogFragmentClass, "onViewCreated", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (shouldBlockAppUpdate() && !isManualUpgradeFragment(param.thisObject)) {
                        if (param.args.length > 0 && param.args[0] instanceof View root) {
                            root.setVisibility(View.GONE);
                        }
                        if (upgradeDialogPopSelfMethod != null) {
                            try {
                                XposedBridge.log("[Zhiliao] Dismissed UpgradeDialogFragment");
                                upgradeDialogPopSelfMethod.invoke(param.thisObject);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }
            });

            XposedBridge.hookAllMethods(UpgradeDialogFragmentClass, "onResume", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (shouldBlockAppUpdate() && !isManualUpgradeFragment(param.thisObject)) {
                        if (upgradeDialogPopSelfMethod != null) {
                            try {
                                upgradeDialogPopSelfMethod.invoke(param.thisObject);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                }
            });
        }

        // Layer 5: Fallback guard on ZhongCeSimpleDialog and ForceUpdateDialog
        XC_MethodHook dismissDialogHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (shouldBlockAppUpdate()) {
                    dismissDialogFragmentSafely(param.thisObject);
                }
            }
        };
        if (ZhongCeSimpleDialogClass != null) {
            XposedBridge.hookAllMethods(ZhongCeSimpleDialogClass, "onStart", dismissDialogHook);
        }
        if (ForceUpdateDialogClass != null) {
            XposedBridge.hookAllMethods(ForceUpdateDialogClass, "onStart", dismissDialogHook);
        }
    }
}
