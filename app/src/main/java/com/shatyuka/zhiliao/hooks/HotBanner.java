package com.shatyuka.zhiliao.hooks;

import com.shatyuka.zhiliao.Helper;

import java.lang.reflect.Method;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

public class HotBanner implements IHook {
    static Class<?> InternalNotificationManager;
    static Class<?> FloatNotificationManager;
    static Class<?> PushGuideDialogInterfaceImpl;
    static Class<?> FeedGuideOpenPushDialog;

    @Override
    public String getName() {
        return "隐藏热点通知";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        InternalNotificationManager = null;
        FloatNotificationManager = null;
        PushGuideDialogInterfaceImpl = null;
        FeedGuideOpenPushDialog = null;
        try {
            InternalNotificationManager = classLoader.loadClass("com.zhihu.android.app.feed.notification.InternalNotificationManager");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            FloatNotificationManager = classLoader.loadClass("com.zhihu.android.app.feed.notification.FloatNotificationManager");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            PushGuideDialogInterfaceImpl = classLoader.loadClass("com.zhihu.android.growth.impl.PushGuideDialogInterfaceImpl");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            FeedGuideOpenPushDialog = classLoader.loadClass("com.zhihu.android.app.ui.dialog.FeedGuideOpenPushDialog");
        } catch (ClassNotFoundException ignored) {
        }
        if (InternalNotificationManager == null
                && FloatNotificationManager == null
                && PushGuideDialogInterfaceImpl == null) {
            throw new ClassNotFoundException("InternalNotificationManager / FloatNotificationManager");
        }
    }

    private static void notifyDismissCallback(Object callback) {
        if (callback == null) {
            return;
        }
        try {
            Method dismiss = callback.getClass().getMethod("onDialogDismiss");
            dismiss.invoke(callback);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void hook() throws Throwable {
        XC_MethodHook blockFloatHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (Helper.prefs != null
                        && Helper.prefs.getBoolean("switch_mainswitch", false)
                        && (Helper.prefs.getBoolean("switch_hotbanner", false)
                                || Helper.prefs.getBoolean("switch_feedad", false))) {
                    param.setResult(null);
                }
            }
        };

        if (InternalNotificationManager != null) {
            XposedBridge.hookAllMethods(InternalNotificationManager, "fetchFloatNotification", blockFloatHook);
        }
        if (FloatNotificationManager != null) {
            XposedBridge.hookAllMethods(FloatNotificationManager, "fetchAndShow", blockFloatHook);
            XposedBridge.hookAllMethods(FloatNotificationManager, "showIfExistUnConsumeWindow", blockFloatHook);
            XposedBridge.hookAllMethods(FloatNotificationManager, "transformToHomeWindow", blockFloatHook);
            XposedBridge.hookAllMethods(FloatNotificationManager, "transformToPicTextWindow", blockFloatHook);
        }

        // Suppress "开启私信通知 / 开启推送通知" permission nag dialogs across message/feed/answer pages
        if (PushGuideDialogInterfaceImpl != null) {
            XC_MethodHook blockPushGuideVoid = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs != null
                            && Helper.prefs.getBoolean("switch_mainswitch", false)
                            && Helper.prefs.getBoolean("switch_push_guide_dialog", true)) {
                        if (param.args.length >= 3) {
                            notifyDismissCallback(param.args[2]);
                        }
                        param.setResult(null);
                    }
                }
            };
            XposedBridge.hookAllMethods(PushGuideDialogInterfaceImpl, "showPushDialogForFolMsg", blockPushGuideVoid);
            XposedBridge.hookAllMethods(PushGuideDialogInterfaceImpl, "showPushDialogForAnsArtQue", blockPushGuideVoid);
            XposedBridge.hookAllMethods(PushGuideDialogInterfaceImpl, "showPushDialogForCommented", blockPushGuideVoid);
            XposedBridge.hookAllMethods(PushGuideDialogInterfaceImpl, "showPushDialogForFollowQuestion", blockPushGuideVoid);
            XposedBridge.hookAllMethods(PushGuideDialogInterfaceImpl, "feedFetchPushDialog", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs != null
                            && Helper.prefs.getBoolean("switch_mainswitch", false)
                            && Helper.prefs.getBoolean("switch_push_guide_dialog", true)) {
                        param.setResult(Boolean.FALSE);
                    }
                }
            });
        }
        if (FeedGuideOpenPushDialog != null) {
            XposedBridge.hookAllMethods(FeedGuideOpenPushDialog, "show", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs != null
                            && Helper.prefs.getBoolean("switch_mainswitch", false)
                            && Helper.prefs.getBoolean("switch_push_guide_dialog", true)) {
                        param.setResult(null);
                    }
                }
            });
        }
    }
}
