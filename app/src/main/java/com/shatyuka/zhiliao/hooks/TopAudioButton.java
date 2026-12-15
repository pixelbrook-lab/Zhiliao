package com.shatyuka.zhiliao.hooks;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

public class TopAudioButton implements IHook {
    static Class<?> TopNavigator;
    static Method getRightIconContainer;
    static final List<Method> iconBuildMethods = new ArrayList<>();
    static Class<?> iconViewClass;
    static Method iconGetDataMethod;
    static final List<Method> iconBindMethods = new ArrayList<>();

    @Override
    public String getName() {
        return "隐藏顶部听按钮";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        TopNavigator = null;
        getRightIconContainer = null;
        iconBuildMethods.clear();
        iconViewClass = null;
        iconGetDataMethod = null;
        iconBindMethods.clear();

        TopNavigator = classLoader.loadClass("com.zhihu.android.ui.top_navigator.TopNavigator");
        getRightIconContainer = TopNavigator.getMethod("getRightIconContainer");

        for (Method method : TopNavigator.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || Modifier.isAbstract(method.getModifiers())) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            Class<?> ret = method.getReturnType();
            // Render/add icon list methods: (LinearLayout, List, boolean) -> List or (List) -> List
            if (ret == List.class
                    && ((params.length == 3 && params[0] == LinearLayout.class && params[1] == List.class && params[2] == boolean.class)
                    || (params.length == 1 && params[0] == List.class))) {
                method.setAccessible(true);
                iconBuildMethods.add(method);
            }
            // Locate icon view class via method accepting (String) returning a top_navigator View with getData()
            if (iconViewClass == null && params.length == 1 && params[0] == String.class
                    && ret.getName().startsWith("com.zhihu.android.ui.top_navigator.")) {
                try {
                    Method getData = ret.getMethod("getData");
                    if (View.class.isAssignableFrom(ret)) {
                        iconViewClass = ret;
                        iconGetDataMethod = getData;
                    }
                } catch (NoSuchMethodException ignored) {
                }
            }
        }

        if (iconViewClass != null && iconGetDataMethod != null) {
            Class<?> dataClass = iconGetDataMethod.getReturnType();
            for (Method method : iconViewClass.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers()) || Modifier.isAbstract(method.getModifiers())) {
                    continue;
                }
                Class<?>[] params = method.getParameterTypes();
                if (params.length == 1 && params[0] == dataClass) {
                    method.setAccessible(true);
                    iconBindMethods.add(method);
                }
            }
        }

        if (iconBuildMethods.isEmpty() && iconBindMethods.isEmpty()) {
            throw new NoSuchMethodException("TopNavigator right icon methods not found");
        }
    }

    @Override
    public void hook() throws Throwable {
        if (!isEnabled()) {
            return;
        }

        XC_MethodHook pruneRightIconsHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    LinearLayout container = (LinearLayout) getRightIconContainer.invoke(param.thisObject);
                    pruneContainer(container);
                } catch (Throwable ignored) {
                }
                Object result = param.getResult();
                if (result instanceof List<?> views) {
                    for (Object item : views) {
                        if (item instanceof View view && isAudioButtonView(view)) {
                            hideView(view);
                        }
                    }
                }
            }
        };

        for (Method method : iconBuildMethods) {
            XposedBridge.hookMethod(method, pruneRightIconsHook);
        }

        XC_MethodHook bindIconHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (param.thisObject instanceof View view && isAudioButtonView(view)) {
                    hideView(view);
                }
            }
        };
        for (Method method : iconBindMethods) {
            XposedBridge.hookMethod(method, bindIconHook);
        }

        if (iconViewClass != null) {
            try {
                Method resetStyle = iconViewClass.getDeclaredMethod("resetStyle");
                XposedBridge.hookMethod(resetStyle, bindIconHook);
            } catch (NoSuchMethodException ignored) {
            }

            XposedHelpers.findAndHookMethod(View.class, "setVisibility", int.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.thisObject != null
                            && param.thisObject.getClass() == iconViewClass
                            && isAudioButtonView((View) param.thisObject)) {
                        param.args[0] = View.GONE;
                    }
                }
            });
        }
    }

    static boolean isEnabled() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && Helper.prefs.getBoolean("switch_top_audio", true);
    }

    private static void pruneContainer(ViewGroup container) {
        if (container == null) {
            return;
        }
        int count = container.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = container.getChildAt(i);
            if (isAudioButtonView(child)) {
                hideView(child);
            }
        }
    }

    private static boolean isAudioButtonView(View view) {
        if (view == null) {
            return false;
        }
        CharSequence desc = view.getContentDescription();
        if (desc != null && "听".contentEquals(desc)) {
            return true;
        }
        if (iconGetDataMethod != null && iconViewClass != null && iconViewClass.isInstance(view)) {
            try {
                Object data = iconGetDataMethod.invoke(view);
                if (isAudioData(data)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static boolean isAudioData(Object data) {
        if (data == null) {
            return false;
        }
        for (Field field : data.getClass().getDeclaredFields()) {
            if (field.getType() != String.class || Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                Object val = field.get(data);
                if ("audio".equals(val) || "home_page.audio".equals(val) || "听".equals(val)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        String text = data.toString();
        return text.contains("audio");
    }

    private static void hideView(View view) {
        if (view.getVisibility() != View.GONE) {
            view.setVisibility(View.GONE);
        }
        view.setAlpha(0f);
        view.setClickable(false);
        view.setEnabled(false);
    }
}
