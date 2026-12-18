package com.shatyuka.zhiliao.hooks;

import android.view.View;
import android.view.ViewGroup;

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
    static Class<?> CrossPanelLifeCircle;
    static Class<?> PanelBubbleView;
    static Class<?> PanelBubbleViewNew;
    static Class<?> GrowthReadingCardView;
    static Class<?> BottomNotificationView;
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
        CrossPanelLifeCircle = null;
        PanelBubbleView = null;
        PanelBubbleViewNew = null;
        GrowthReadingCardView = null;
        BottomNotificationView = null;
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
            CrossPanelLifeCircle = classLoader.loadClass("com.zhihu.android.panel.ui.attach.Cross_PanelLifeCircle");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            PanelBubbleView = classLoader.loadClass("com.zhihu.android.panel.ui.bubble.BubbleView");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            PanelBubbleViewNew = classLoader.loadClass("com.zhihu.android.panel.ui.bubble.BubbleViewNew");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            GrowthReadingCardView = classLoader.loadClass("com.zhihu.android.growth.view.GrowthReadingCardView");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            BottomNotificationView = classLoader.loadClass("com.zhihu.android.push.inapp.BottomNotificationView");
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
                && CrossPanelLifeCircle == null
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

    private static boolean isHookableInstanceMethod(Method m) {
        int mod = m.getModifiers();
        return !Modifier.isStatic(mod)
                && !Modifier.isAbstract(mod)
                && !Modifier.isNative(mod)
                && !m.isSynthetic()
                && !m.isBridge();
    }

    private static void collapseView(Object candidate) {
        if (!(candidate instanceof View view)) {
            return;
        }
        try {
            view.setVisibility(View.GONE);
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            if (lp != null) {
                lp.width = 0;
                lp.height = 0;
                view.setLayoutParams(lp);
            }
        } catch (Throwable ignored) {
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
                if (!isHookableInstanceMethod(m)) {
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

    static List<Method> collectExtraBottomFloatMethods() {
        List<Method> result = new ArrayList<>();
        // Bottom plus-button creative topic bubble views (BubbleView / BubbleViewNew)
        Class<?>[] bubbleViews = new Class<?>[]{PanelBubbleView, PanelBubbleViewNew};
        for (Class<?> cls : bubbleViews) {
            if (cls == null) {
                continue;
            }
            for (Method m : cls.getDeclaredMethods()) {
                if (!isHookableInstanceMethod(m)) {
                    continue;
                }
                if ("setData".equals(m.getName()) && m.getParameterCount() == 1) {
                    result.add(m);
                }
            }
        }
        // Bottom "上次浏览 / 继续阅读" floating reading guide card response handler
        if (GrowthReadingCardView != null) {
            for (Method m : GrowthReadingCardView.getDeclaredMethods()) {
                if (!isHookableInstanceMethod(m)) {
                    continue;
                }
                Class<?>[] pts = m.getParameterTypes();
                if (m.getReturnType() == void.class
                        && pts.length == 1
                        && "retrofit2.Response".equals(pts[0].getName())) {
                    result.add(m);
                }
            }
        }
        // In-app bottom push banner view bind methods (2 or 3 String args)
        if (BottomNotificationView != null) {
            for (Method m : BottomNotificationView.getDeclaredMethods()) {
                if (!isHookableInstanceMethod(m)) {
                    continue;
                }
                Class<?>[] pts = m.getParameterTypes();
                if (m.getReturnType() == void.class && (pts.length == 2 || pts.length == 3)) {
                    boolean allStrings = true;
                    for (Class<?> pt : pts) {
                        if (pt != String.class) {
                            allStrings = false;
                            break;
                        }
                    }
                    if (allStrings) {
                        result.add(m);
                    }
                }
            }
        }
        // UserGuideDelegate obfuscated showUserGuide(boolean)
        if (UserGuideDelegate != null) {
            for (Method m : UserGuideDelegate.getDeclaredMethods()) {
                if (!isHookableInstanceMethod(m)) {
                    continue;
                }
                Class<?>[] pts = m.getParameterTypes();
                if (m.getReturnType() == void.class && pts.length == 1 && pts[0] == boolean.class) {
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

        XC_MethodHook hideViewAfterCtor = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (shouldBlockFeedFloatTip()) {
                    collapseView(param.thisObject);
                }
            }
        };

        XC_MethodHook blockViewBind = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (shouldBlockFeedFloatTip()) {
                    collapseView(param.thisObject);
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
            XposedBridge.hookAllConstructors(AbstractNotificationView, hideViewAfterCtor);
        }
        for (Method m : collectNotificationBindMethods()) {
            XposedBridge.hookMethod(m, blockViewBind);
        }

        // Primary root cause fix: stop Cross_PanelLifeCircle from registering MainActivity into
        // the bottom "+" publish-button creative topic bubble scheduler (panel_plus_bubble / panel_plus_bubble_new).
        if (CrossPanelLifeCircle != null) {
            XposedBridge.hookAllMethods(CrossPanelLifeCircle, "onActivityCreated", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldBlockFeedFloatTip()
                            && param.args.length > 0
                            && param.args[0] != null
                            && "MainActivity".equals(param.args[0].getClass().getSimpleName())) {
                        param.setResult(null);
                        android.util.Log.d("Zhiliao", "Blocked main panel bubble registration");
                    }
                }
            });
        }
        if (PanelBubbleView != null) {
            XposedBridge.hookAllConstructors(PanelBubbleView, hideViewAfterCtor);
        }
        if (PanelBubbleViewNew != null) {
            XposedBridge.hookAllConstructors(PanelBubbleViewNew, hideViewAfterCtor);
        }
        if (GrowthReadingCardView != null) {
            XposedBridge.hookAllConstructors(GrowthReadingCardView, hideViewAfterCtor);
        }
        if (BottomNotificationView != null) {
            XposedBridge.hookAllConstructors(BottomNotificationView, hideViewAfterCtor);
        }
        for (Method m : collectExtraBottomFloatMethods()) {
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
