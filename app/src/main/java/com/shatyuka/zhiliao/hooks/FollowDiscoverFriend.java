package com.shatyuka.zhiliao.hooks;

import android.view.View;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class FollowDiscoverFriend implements IHook {
    private static final String[] TARGET_VIEW_CLASS_NAMES = {
            "com.zhihu.android.follow.ui.widget.MostVisitView",
            "com.zhihu.android.follow.ui.widget.MostVisitRecommendCardView",
    };

    static final List<Class<?>> targetViewClasses = new ArrayList<>();
    private static final Set<Class<?>> matchedViewClasses = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<Class<?>> unmatchedViewClasses = Collections.newSetFromMap(new ConcurrentHashMap<>());

    @Override
    public String getName() {
        return "隐藏关注页发现好友";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        targetViewClasses.clear();
        matchedViewClasses.clear();
        unmatchedViewClasses.clear();

        for (String className : TARGET_VIEW_CLASS_NAMES) {
            try {
                Class<?> clazz = classLoader.loadClass(className);
                targetViewClasses.add(clazz);
                matchedViewClasses.add(clazz);
            } catch (ClassNotFoundException ignored) {
            }
        }

        if (targetViewClasses.isEmpty()) {
            throw new ClassNotFoundException("com.zhihu.android.follow.ui.widget.MostVisitView");
        }
    }

    @Override
    public void hook() throws Throwable {
        if (!isEnabled()) {
            return;
        }

        XC_MethodHook hideAfterHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.thisObject instanceof View view) {
                    hideView(view);
                }
            }
        };

        for (Class<?> clazz : targetViewClasses) {
            XposedBridge.hookAllConstructors(clazz, hideAfterHook);
            try {
                Method attached = clazz.getDeclaredMethod("onAttachedToWindow");
                XposedBridge.hookMethod(attached, hideAfterHook);
            } catch (NoSuchMethodException ignored) {
            }
        }

        XposedHelpers.findAndHookMethod(View.class, "setVisibility", int.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.thisObject != null && isTargetViewClass(param.thisObject.getClass())) {
                    param.args[0] = View.GONE;
                }
            }
        });
    }

    static boolean isEnabled() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && Helper.prefs.getBoolean("switch_follow_discover_friend", true);
    }

    static boolean isTargetViewClass(Class<?> clazz) {
        if (matchedViewClasses.contains(clazz)) {
            return true;
        }
        if (unmatchedViewClasses.contains(clazz)) {
            return false;
        }
        for (Class<?> target : targetViewClasses) {
            if (target.isAssignableFrom(clazz)) {
                matchedViewClasses.add(clazz);
                return true;
            }
        }
        unmatchedViewClasses.add(clazz);
        return false;
    }

    private static void hideView(View view) {
        if (view.getVisibility() != View.GONE) {
            view.setVisibility(View.GONE);
        }
        view.setAlpha(0f);
        view.setScaleX(0f);
        view.setScaleY(0f);
        view.setClickable(false);
        view.setEnabled(false);
    }
}
