package com.shatyuka.zhiliao.hooks;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import com.shatyuka.zhiliao.Helper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

public class CommentAd implements IHook {
    static Class<?> CommentListAd;
    static Class<?> AtmosphereHolder;
    static Method getAtmosphereConfig;
    static Field viewHolderItemView;

    @Override
    public String getName() {
        return "去评论广告";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        CommentListAd = null;
        AtmosphereHolder = null;
        getAtmosphereConfig = null;
        viewHolderItemView = null;

        try {
            CommentListAd = classLoader.loadClass("com.zhihu.android.api.model.CommentListAd");
        } catch (ClassNotFoundException e) {
            CommentListAd = classLoader.loadClass("com.zhihu.android.adbase.model.CommentListAd");
        }

        // 11.x CommentListFragment: suppress "你对该内容下的评论氛围是否满意？" survey cards via stable reflection
        try {
            Class<?> commentListFragment = classLoader.loadClass("com.zhihu.android.comment_for_v7.view.CommentListFragment");
            for (Field field : commentListFragment.getDeclaredFields()) {
                Class<?> helperType = field.getType();
                if (!helperType.getName().startsWith("com.zhihu.android.comment_for_v7.view.helper.")) {
                    continue;
                }
                for (Method m : helperType.getDeclaredMethods()) {
                    if (Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 1) {
                        continue;
                    }
                    Class<?> paramType = m.getParameterTypes()[0];
                    if (paramType.isPrimitive() || !paramType.getName().startsWith("com.zhihu.android.comment_for_v7.")) {
                        continue;
                    }
                    try {
                        Method cfgMethod = paramType.getDeclaredMethod("getAtmosphereConfig");
                        if (cfgMethod.getParameterCount() == 0 && !Modifier.isStatic(cfgMethod.getModifiers())) {
                            cfgMethod.setAccessible(true);
                            getAtmosphereConfig = cfgMethod;
                            break;
                        }
                    } catch (NoSuchMethodException ignored) {
                    }
                }
                if (getAtmosphereConfig != null) {
                    break;
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            AtmosphereHolder = classLoader.loadClass("com.zhihu.android.comment_for_v7.view.holder.AtmosphereHolder");
            Class<?> viewHolder = classLoader.loadClass("androidx.recyclerview.widget.RecyclerView$ViewHolder");
            viewHolderItemView = viewHolder.getField("itemView");
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void hook() throws Throwable {
        try {
            XposedHelpers.findAndHookMethod(Helper.MorphAdHelper, "resolveCommentAdParam", Context.class, CommentListAd, Boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_commentad", true)) {
                        param.setResult(false);
                    }
                }
            });
        } catch (Throwable ignored) {
        }

        if (getAtmosphereConfig != null) {
            XposedBridge.hookMethod(getAtmosphereConfig, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs != null
                            && Helper.prefs.getBoolean("switch_mainswitch", false)
                            && Helper.prefs.getBoolean("switch_comment_atmosphere", true)) {
                        param.setResult(null);
                    }
                }
            });
        }

        if (AtmosphereHolder != null && viewHolderItemView != null) {
            XC_MethodHook hideAtmosphere = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null
                            || !Helper.prefs.getBoolean("switch_mainswitch", false)
                            || !Helper.prefs.getBoolean("switch_comment_atmosphere", true)) {
                        return;
                    }
                    try {
                        Object itemView = viewHolderItemView.get(param.thisObject);
                        if (itemView instanceof View view) {
                            view.setVisibility(View.GONE);
                            ViewGroup.LayoutParams lp = view.getLayoutParams();
                            if (lp != null) {
                                lp.height = 0;
                                view.setLayoutParams(lp);
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
            };
            XposedBridge.hookAllConstructors(AtmosphereHolder, hideAtmosphere);
            XposedBridge.hookAllMethods(AtmosphereHolder, "onBindData", hideAtmosphere);
        }
    }
}
