package com.shatyuka.zhiliao.hooks;

import android.view.View;

import com.shatyuka.zhiliao.Helper;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

public class HotBanner implements IHook {
    static Class<?> InternalNotificationManager;
    static Class<?> FloatNotificationManager;
    static Class<?> AbstractNotificationView;
    static Class<?> FloatNotificationViewTextLeft;
    static Class<?> FloatNotificationViewTextRight;
    static Class<?> UserGuideDelegate;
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
        AbstractNotificationView = null;
        FloatNotificationViewTextLeft = null;
        FloatNotificationViewTextRight = null;
        UserGuideDelegate = null;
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
            AbstractNotificationView = classLoader.loadClass("com.zhihu.android.app.feed.ui.widget.AbstractNotificationView");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            FloatNotificationViewTextLeft = classLoader.loadClass("com.zhihu.android.app.feed.ui.widget.FloatNotificationViewTextLeft");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            FloatNotificationViewTextRight = classLoader.loadClass("com.zhihu.android.app.feed.ui.widget.FloatNotificationViewTextRight");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            UserGuideDelegate = classLoader.loadClass("com.zhihu.android.app.feed.ui2.feed.delegates.feed.userguidedelegate.UserGuideDelegate");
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

    private static boolean shouldBlockFeedFloatTip() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && (Helper.prefs.getBoolean("switch_feed_float_tip", true)
                        || Helper.prefs.getBoolean("switch_hotbanner", false));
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

    static List<Method> collectNotificationBindMethods() {
        List<Method> result = new ArrayList<>();
        Class<?>[] notifViews = new Class<?>[]{
                AbstractNotificationView,
                FloatNotificationViewTextLeft,
                FloatNotificationViewTextRight,
        };
        for (Class<?> viewCls : notifViews) {
            if (viewCls == null) {
                continue;
            }
            for (Method m : viewCls.getDeclaredMethods()) {
                int mod = m.getModifiers();
                if (Modifier.isStatic(mod) || Modifier.isAbstract(mod) || Modifier.isNative(mod) || m.isSynthetic()) {
                    continue;
                }
                Class<?>[] pts = m.getParameterTypes();
                if (pts.length >= 1
                        && pts[0].getName().startsWith("com.zhihu.android.api.model.InternalNotification")) {
                    result.add(m);
                }
            }
        }
        return result;
    }

    @Override
    public void hook() throws Throwable {
        XC_MethodHook blockFloatHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (shouldBlockFeedFloatTip()) {
                    param.setResult(null);
                }
            }
        };

        if (InternalNotificationManager != null) {
            XposedBridge.hookAllMethods(InternalNotificationManager, "fetchFloatNotification", blockFloatHook);
            XposedBridge.hookAllMethods(InternalNotificationManager, "showInternalNotification", blockFloatHook);
        }
        if (FloatNotificationManager != null) {
            XposedBridge.hookAllMethods(FloatNotificationManager, "fetchAndShow", blockFloatHook);
            XposedBridge.hookAllMethods(FloatNotificationManager, "showIfExistUnConsumeWindow", blockFloatHook);
            XposedBridge.hookAllMethods(FloatNotificationManager, "transformToHomeWindow", blockFloatHook);
            XposedBridge.hookAllMethods(FloatNotificationManager, "transformToPicTextWindow", blockFloatHook);
            XposedBridge.hookAllMethods(FloatNotificationManager, "consumeWindow", blockFloatHook);
        }
        if (AbstractNotificationView != null) {
            XposedBridge.hookAllConstructors(AbstractNotificationView, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (shouldBlockFeedFloatTip() && param.thisObject instanceof View view) {
                        view.setVisibility(View.GONE);
                    }
                }
            });
        }
        XC_MethodHook blockViewBind = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (shouldBlockFeedFloatTip()) {
                    if (param.thisObject instanceof View view) {
                        view.setVisibility(View.GONE);
                    }
                    param.setResult(null);
                }
            }
        };
        for (Method m : collectNotificationBindMethods()) {
            XposedBridge.hookMethod(m, blockViewBind);
        }
        if (UserGuideDelegate != null) {
            XposedBridge.hookAllMethods(UserGuideDelegate, "fetchUserGuideConfig", blockFloatHook);
            XposedBridge.hookAllMethods(UserGuideDelegate, "showUserGuide", blockFloatHook);
            XposedBridge.hookAllMethods(UserGuideDelegate, "canShowUserGuide", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldBlockFeedFloatTip()) {
                        param.setResult(Boolean.FALSE);
                    }
                }
            });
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
