package com.shatyuka.zhiliao;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.widget.Toast;

import com.shatyuka.zhiliao.hooks.LaunchAd;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

/** Modern libxposed API 102 entry point. */
public final class MainHook extends XposedModule {
    private String processName;
    private boolean initialized;
    private Application startupApplication;
    private BroadcastReceiver restartReceiver;

    @Override
    public void onModuleLoaded(XposedModuleInterface.ModuleLoadedParam param) {
        processName = param.getProcessName();
        XposedBridge.attach(this);
    }

    @Override
    public void onPackageReady(XposedModuleInterface.PackageReadyParam param) {
        if (!Helper.hookPackage.equals(param.getPackageName())
                || !Helper.hookPackage.equals(processName)
                || !param.isFirstPackage()) return;

        ClassLoader classLoader = param.getClassLoader();
        Helper.hostApkPath = param.getApplicationInfo().sourceDir;
        try {
            Helper.modRes = Helper.getModuleRes(getModuleApplicationInfo().sourceDir);
        } catch (Throwable throwable) {
            XposedBridge.log("[Zhiliao] Cannot load module resources: " + throwable);
        }

        disableTinkerSafeMode(classLoader);
        hookApplicationCreate(classLoader);
        hookAllowXposedMarker();
    }

    private void disableTinkerSafeMode(ClassLoader classLoader) {
        try {
            XposedBridge.hookAllConstructors(
                    classLoader.loadClass("com.tencent.tinker.loader.app.TinkerApplication"),
                    new XC_MethodHook() {
                        @Override protected void beforeHookedMethod(MethodHookParam param) {
                            if (param.args.length > 0) param.args[0] = 0;
                        }
                    });
        } catch (Throwable ignored) {
        }
    }

    private void hookApplicationCreate(ClassLoader classLoader) {
        XposedHelpers.findAndHookMethod(android.app.Instrumentation.class,
                "callApplicationOnCreate", Application.class, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam param) {
                        if (initialized || startupApplication != null
                                || !(param.args[0] instanceof Application application)
                                || !Helper.hookPackage.equals(application.getPackageName())) return;
                        startupApplication = application;
                        Helper.context = application;
                        try {
                            Helper.initCompatibility(resolvePreferences(application, getRemotePreferences("zhiliao_preferences")));
                            // Ad tasks can run inside Application.onCreate. Only the narrowly
                            // scoped startup hooks go here; DexKit and the rest stay after it.
                            LaunchAd.hookStartupWork(classLoader);
                        } catch (Throwable error) {
                            XposedBridge.log("[Zhiliao] Early startup hooks unavailable: " + error);
                        }
                    }

                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        if (initialized || startupApplication == null
                                || startupApplication != param.args[0] || param.hasThrowable()) return;
                        initialized = true;
                        Application application = startupApplication;
                        startupApplication = null;
                        registerRestartReceiver(application);
                        try {
                            if (Helper.packageInfo == null)
                                Helper.initCompatibility(resolvePreferences(application, getRemotePreferences("zhiliao_preferences")));
                            if (!Helper.init(classLoader)) {
                                Helper.toast("初始化失败，当前知乎版本可能暂不受支持："
                                        + Helper.packageInfo.versionName, Toast.LENGTH_SHORT);
                            } else {
                                Hooks.init(classLoader);
                            }
                        } catch (Exception error) {
                            XposedBridge.log("[Zhiliao] Initialization failed: " + error);
                        } finally {
                            DexResolver.close();
                        }
                    }
                });
    }

    private SharedPreferences resolvePreferences(Application application, SharedPreferences remotePrefs) {
        if (isEmbeddedLspatchMode(application)) {
            boolean empty = true;
            if (remotePrefs != null) {
                try {
                    Map<String, ?> all = remotePrefs.getAll();
                    empty = (all == null || all.isEmpty());
                } catch (Throwable ignored) {
                }
            }
            if (empty) {
                XposedBridge.log("[Zhiliao] Embedded LSPatch mode detected; applying built-in presets");
                return new EmbeddedDefaultPreferences(remotePrefs);
            }
        }
        return remotePrefs;
    }

    private boolean isEmbeddedLspatchMode(Application application) {
        if (application != null) {
            try (InputStream is = application.getAssets().open("lspatch/config.json")) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[1024];
                int n;
                while ((n = is.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                JSONObject cfg = new JSONObject(bos.toString(StandardCharsets.UTF_8.name()));
                return !cfg.optBoolean("useManager", false);
            } catch (Throwable ignored) {
            }
        }
        try {
            String src = getModuleApplicationInfo() != null ? getModuleApplicationInfo().sourceDir : null;
            return src != null && src.contains("/lspatch/");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void registerRestartReceiver(Application application) {
        if (restartReceiver != null) return;
        restartReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (Helper.ACTION_RESTART_ZHIHU.equals(intent.getAction()))
                    Helper.doRestart(context);
            }
        };
        try {
            IntentFilter filter = new IntentFilter(Helper.ACTION_RESTART_ZHIHU);
            application.registerReceiver(restartReceiver, filter, Helper.RESTART_PERMISSION,
                    null, Context.RECEIVER_EXPORTED);
        } catch (Throwable ignored) {
        }
    }

    private void hookAllowXposedMarker() {
        XposedHelpers.findAndHookMethod(File.class, "exists", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) {
                File file = (File) param.thisObject;
                if (".allowXposed".equals(file.getName())) param.setResult(true);
            }
        });
    }
}
