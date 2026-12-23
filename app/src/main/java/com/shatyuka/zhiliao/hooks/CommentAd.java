package com.shatyuka.zhiliao.hooks;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

public class CommentAd implements IHook {
    static Class<?> CommentListAd;
    static Class<?> AtmosphereHolder;
    static Class<?> AtmosphereUIHelper;
    static Class<?> CommentResponseBean;
    static Method getAtmosphereConfig;
    static Method setAtmosphereConfig;
    static final List<Method> atmosphereHelperMethods = new ArrayList<>();
    static Method atmosphereHolderBindMethod;
    static Field viewHolderItemView;

    // Exposed references mirroring RnResponseSanitizer for compatibility & unit tests
    static Class<?> RnResponseUtilClass;
    static Method rnResponseHeadersMethod;
    static Method rnDataReceivedMethod;
    static Method rnIncrementalDataMethod;
    static Method rnCompleteMethod;

    @Override
    public String getName() {
        return "去评论广告";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        CommentListAd = null;
        AtmosphereHolder = null;
        AtmosphereUIHelper = null;
        CommentResponseBean = null;
        getAtmosphereConfig = null;
        setAtmosphereConfig = null;
        atmosphereHelperMethods.clear();
        atmosphereHolderBindMethod = null;
        viewHolderItemView = null;

        RnResponseUtilClass = null;
        rnResponseHeadersMethod = null;
        rnDataReceivedMethod = null;
        rnIncrementalDataMethod = null;
        rnCompleteMethod = null;

        try {
            CommentListAd = classLoader.loadClass("com.zhihu.android.api.model.CommentListAd");
        } catch (ClassNotFoundException e) {
            CommentListAd = classLoader.loadClass("com.zhihu.android.adbase.model.CommentListAd");
        }

        // 11.x native CommentListFragment (covers native root comments and sub-comment reply sheets):
        // Discover AtmosphereUIHelper + response bean via stable reflection (avoid hooking only 5-byte ART-inlined getter).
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
                            CommentResponseBean = paramType;
                            AtmosphereUIHelper = helperType;
                            break;
                        }
                    } catch (NoSuchMethodException ignored) {
                    }
                }
                if (AtmosphereUIHelper != null) {
                    break;
                }
            }

            if (CommentResponseBean != null) {
                for (Method m : CommentResponseBean.getDeclaredMethods()) {
                    if ("setAtmosphereConfig".equals(m.getName()) && m.getParameterCount() == 1) {
                        m.setAccessible(true);
                        setAtmosphereConfig = m;
                        break;
                    }
                }
            }

            if (AtmosphereUIHelper != null && CommentResponseBean != null) {
                for (Method m : AtmosphereUIHelper.getDeclaredMethods()) {
                    if (Modifier.isStatic(m.getModifiers()) || m.isSynthetic()) {
                        continue;
                    }
                    Class<?>[] pts = m.getParameterTypes();
                    if (pts.length == 1 && pts[0] == CommentResponseBean) {
                        m.setAccessible(true);
                        atmosphereHelperMethods.add(m);
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            AtmosphereHolder = classLoader.loadClass("com.zhihu.android.comment_for_v7.view.holder.AtmosphereHolder");
            Class<?> viewHolder = classLoader.loadClass("androidx.recyclerview.widget.RecyclerView$ViewHolder");
            viewHolderItemView = viewHolder.getField("itemView");
            for (Method m : AtmosphereHolder.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers()) || m.isSynthetic() || m.isBridge()) {
                    continue;
                }
                Class<?>[] pts = m.getParameterTypes();
                if (pts.length == 1
                        && m.getReturnType() == void.class
                        && pts[0] != Object.class
                        && !pts[0].isPrimitive()
                        && !pts[0].getName().startsWith("com.zhihu.android.comment_for_v7.view.holder.")) {
                    m.setAccessible(true);
                    atmosphereHolderBindMethod = m;
                    break;
                }
            }
        } catch (Throwable ignored) {
        }

        // 11.19.0+ OneRN comments (OneRNCommentFragment) fetch /comment_v5/... via React Native NetworkingModule
        RnResponseSanitizer.init(classLoader);
        RnResponseUtilClass = RnResponseSanitizer.RnResponseUtilClass;
        rnResponseHeadersMethod = RnResponseSanitizer.rnResponseHeadersMethod;
        rnDataReceivedMethod = RnResponseSanitizer.rnDataReceivedMethod;
        rnIncrementalDataMethod = RnResponseSanitizer.rnIncrementalDataMethod;
        rnCompleteMethod = RnResponseSanitizer.rnCompleteMethod;
    }

    static boolean shouldHideAtmosphere() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && Helper.prefs.getBoolean("switch_comment_atmosphere", true);
    }

    static boolean isCommentResponseUrl(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        return url.contains("/comment_v5/")
                || url.contains("/root_comment")
                || url.contains("/child_comments")
                || url.contains("/comments?");
    }

    static String stripJsonFieldToNull(String json, String fieldName) {
        return RnResponseSanitizer.stripJsonFieldToNull(json, fieldName);
    }

    private static void collapseHolderView(Object holder) {
        if (holder == null || viewHolderItemView == null) {
            return;
        }
        try {
            Object itemView = viewHolderItemView.get(holder);
            if (itemView instanceof View view) {
                view.setVisibility(View.GONE);
                view.setPadding(0, 0, 0, 0);
                ViewGroup.LayoutParams lp = view.getLayoutParams();
                if (lp != null) {
                    lp.width = 0;
                    lp.height = 0;
                    view.setLayoutParams(lp);
                } else {
                    view.setLayoutParams(new ViewGroup.LayoutParams(0, 0));
                }
                if (view instanceof ViewGroup vg) {
                    for (int i = 0; i < vg.getChildCount(); i++) {
                        View child = vg.getChildAt(i);
                        if (child != null) {
                            child.setVisibility(View.GONE);
                        }
                    }
                }
            }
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

        // Layer 1: Block native AtmosphereUIHelper insertion methods (large non-inlined methods) before any survey item is added
        if (!atmosphereHelperMethods.isEmpty()) {
            XC_MethodHook skipHelper = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldHideAtmosphere()) {
                        param.setResult(null);
                    }
                }
            };
            for (Method m : atmosphereHelperMethods) {
                XposedBridge.hookMethod(m, skipHelper);
            }
        }

        // Layer 2: Nullify atmosphereConfig on native deserialization/setter write
        if (setAtmosphereConfig != null) {
            XposedBridge.hookMethod(setAtmosphereConfig, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldHideAtmosphere() && param.args.length > 0) {
                        param.args[0] = null;
                    }
                }
            });
        }

        // Layer 3: Fallback native getter hook (for interpreted paths)
        if (getAtmosphereConfig != null) {
            XposedBridge.hookMethod(getAtmosphereConfig, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldHideAtmosphere()) {
                        param.setResult(null);
                    }
                }
            });
        }

        // Layer 4: Collapse native AtmosphereHolder itemView & children on construction, typed bind, and onBindData
        if (AtmosphereHolder != null && viewHolderItemView != null) {
            XC_MethodHook hideAtmosphere = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (shouldHideAtmosphere()) {
                        collapseHolderView(param.thisObject);
                    }
                }
            };
            XposedBridge.hookAllConstructors(AtmosphereHolder, hideAtmosphere);
            XposedBridge.hookAllMethods(AtmosphereHolder, "onBindData", hideAtmosphere);
            if (atmosphereHolderBindMethod != null) {
                XposedBridge.hookMethod(atmosphereHolderBindMethod, hideAtmosphere);
            }
        }

        // Layer 5: Strip atmosphere_voting_config from OneRN / React Native comment API responses (all modes: text/blob/gzip/incremental)
        RnResponseSanitizer.ensureHooked();
    }
}
