package com.shatyuka.zhiliao.hooks;

import android.view.View;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XC_MethodReplacement;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class NextAnswer implements IHook {
    private static final String[] TARGET_VIEW_CLASS_NAMES = {
            "com.zhihu.android.answer.widget.NextAnswerAnimationView",
            "com.zhihu.android.mix.widget.NextContentAnimationView",
            "com.zhihu.android.mix.widget.CapsuleNextButton",
            "com.zhihu.android.mix.widget.PopupMenuNextButton",
            "com.zhihu.android.mixshortcontainer.MixNextButtonFrameLayout",
            "com.zhihu.android.mixshortcontainer.function.next.NextContentAnimationView",
            "com.zhihu.android.mixshortcontainer.function.next.PopupMenuNextButton",
            "com.zhihu.android.feature.short_container_feature.ui.widget.next.NextContentAnimationView",
            "com.zhihu.android.feature.short_container_feature.ui.widget.next.PopupMenuNextButton",
            "com.zhihu.android.ui.shared.reader_common.widget.other.NextContentAnimationView",
            "com.zhihu.android.app.sku.manuscript.draftpage.NextContentAnimationView",
            "com.zhihu.android.feature.kvip_manuscript.draftpage.NextContentAnimationView",
            "com.zhihu.android.video_entity.serial.widget.NextAnswerAnimationView",
    };

    static final List<Class<?>> targetViewClasses = new ArrayList<>();
    static Method setupNextAnswerBtn;

    private static final Set<Class<?>> matchedViewClasses = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private static final Set<Class<?>> unmatchedViewClasses = Collections.newSetFromMap(new ConcurrentHashMap<>());

    @Override
    public String getName() {
        return "移除下一个回答按钮";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        targetViewClasses.clear();
        matchedViewClasses.clear();
        unmatchedViewClasses.clear();
        setupNextAnswerBtn = null;

        for (String className : TARGET_VIEW_CLASS_NAMES) {
            try {
                Class<?> clazz = classLoader.loadClass(className);
                targetViewClasses.add(clazz);
                matchedViewClasses.add(clazz);
            } catch (ClassNotFoundException ignored) {
            }
        }

        if (Helper.AnswerPagerFragment != null) {
            try {
                setupNextAnswerBtn = Helper.AnswerPagerFragment.getDeclaredMethod("setupNextAnswerBtn");
            } catch (NoSuchMethodException ignored) {
            }
        }

        if (targetViewClasses.isEmpty() && setupNextAnswerBtn == null) {
            throw new ClassNotFoundException("No next-answer button classes found");
        }
    }

    @Override
    public void hook() throws Throwable {
        if (!isEnabled()) {
            return;
        }

        if (setupNextAnswerBtn != null) {
            XposedBridge.hookMethod(setupNextAnswerBtn, XC_MethodReplacement.returnConstant(null));
        }

        XC_MethodHook hideAfterHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.thisObject instanceof View view) {
                    hideView(view);
                }
            }
        };

        XC_MethodHook blockShowHook = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.thisObject instanceof View view) {
                    hideView(view);
                }
                param.setResult(null);
            }
        };

        for (Class<?> clazz : targetViewClasses) {
            XposedBridge.hookAllConstructors(clazz, hideAfterHook);

            try {
                Method showMethod = clazz.getDeclaredMethod("show");
                XposedBridge.hookMethod(showMethod, blockShowHook);
            } catch (NoSuchMethodException ignored) {
            }

            try {
                Method attachedMethod = clazz.getDeclaredMethod("onAttachedToWindow");
                XposedBridge.hookMethod(attachedMethod, hideAfterHook);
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
                && Helper.prefs.getBoolean("switch_nextanswer", true);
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
