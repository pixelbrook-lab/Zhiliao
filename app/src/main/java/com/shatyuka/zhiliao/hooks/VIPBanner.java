package com.shatyuka.zhiliao.hooks;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.R;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XC_MethodReplacement;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

public class VIPBanner implements IHook {
    static Class<?> VipEntranceView;
    static Class<?> MoreVipData;
    static Class<?> NewMoreFragment;
    static Class<?> VipProfileImpl;
    static Class<?> ProfileServiceAreaRenderData;
    static Class<?> ProfileWidget;
    static Field profileWidgetTitle;
    static Method observableJust;

    static Method initView;
    static Method initView_new;

    @Override
    public String getName() {
        return "隐藏会员卡片";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        VipEntranceView = null;
        MoreVipData = null;
        NewMoreFragment = null;
        VipProfileImpl = null;
        ProfileServiceAreaRenderData = null;
        ProfileWidget = null;
        profileWidgetTitle = null;
        observableJust = null;
        initView = null;
        initView_new = null;

        try {
            VipEntranceView = classLoader.loadClass("com.zhihu.android.app.ui.fragment.more.more.widget.VipEntranceView");
            initView = VipEntranceView.getDeclaredMethod("a", Context.class);
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
            try {
                VipEntranceView = classLoader.loadClass("com.zhihu.android.premium.view.VipEntranceView");
                initView_new = VipEntranceView.getDeclaredMethod("initView", Context.class);
            } catch (ClassNotFoundException | NoSuchMethodException ignored2) {
            }
        }

        try {
            MoreVipData = classLoader.loadClass("com.zhihu.android.api.MoreVipData");
            NewMoreFragment = classLoader.loadClass("com.zhihu.android.app.ui.fragment.more.more.NewMoreFragment");
        } catch (ClassNotFoundException ignored) {
        }

        try {
            VipProfileImpl = classLoader.loadClass("com.zhihu.android.premium.profile.VipProfileImpl");
            Class<?> observableClass = classLoader.loadClass("io.reactivex.Observable");
            observableJust = observableClass.getMethod("just", Object.class);
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
        }

        try {
            ProfileServiceAreaRenderData = classLoader.loadClass("com.zhihu.android.profile.profile.model.ProfileServiceAreaRenderData");
            ProfileWidget = classLoader.loadClass("com.zhihu.android.profile.data.model.ProfileWidget");
            profileWidgetTitle = ProfileWidget.getDeclaredField("title");
            profileWidgetTitle.setAccessible(true);
        } catch (ClassNotFoundException | NoSuchFieldException ignored) {
        }

        if (VipEntranceView == null && VipProfileImpl == null && ProfileServiceAreaRenderData == null) {
            throw new ClassNotFoundException("VipEntranceView / VipProfileImpl");
        }
    }

    static boolean shouldHideProfileWidgetTitle(String title) {
        if (title == null) {
            return false;
        }
        return title.contains("社交星系") || title.contains("圈子广场");
    }

    static List<?> filterProfileWidgets(List<?> widgets) {
        if (widgets == null || widgets.isEmpty() || profileWidgetTitle == null) {
            return widgets;
        }
        ArrayList<Object> filtered = null;
        for (int i = 0; i < widgets.size(); i++) {
            Object item = widgets.get(i);
            boolean hide = false;
            if (item != null && (ProfileWidget == null || ProfileWidget.isInstance(item))) {
                try {
                    Object title = profileWidgetTitle.get(item);
                    if (title instanceof String && shouldHideProfileWidgetTitle((String) title)) {
                        hide = true;
                    }
                } catch (Throwable ignored) {
                }
            }
            if (hide) {
                if (filtered == null) {
                    filtered = new ArrayList<>(widgets.size());
                    for (int j = 0; j < i; j++) {
                        filtered.add(widgets.get(j));
                    }
                }
            } else if (filtered != null) {
                filtered.add(item);
            }
        }
        return filtered != null ? filtered : widgets;
    }

    @Override
    public void hook() throws Throwable {
        if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_vipbanner", false)) {
            if (initView != null) {
                XposedBridge.hookMethod(initView, new XC_MethodReplacement() {
                    @Override
                    protected Object replaceHookedMethod(MethodHookParam param) {
                        XmlResourceParser layout_vipentranceview = Helper.modRes.getLayout(R.layout.layout_vipentranceview);
                        LayoutInflater.from((Context) param.args[0]).inflate(layout_vipentranceview, (ViewGroup) param.thisObject);
                        return null;
                    }
                });
            }
            if (initView_new != null) {
                XposedBridge.hookMethod(initView_new, new XC_MethodReplacement() {
                    @Override
                    protected Object replaceHookedMethod(MethodHookParam param) {
                        XmlResourceParser layout_vipentranceview = Helper.modRes.getLayout(R.layout.layout_vipentranceview_new);
                        LayoutInflater.from((Context) param.args[0]).inflate(layout_vipentranceview, (ViewGroup) param.thisObject);
                        return null;
                    }
                });
            }
            if (VipEntranceView != null) {
                for (Method method : VipEntranceView.getMethods()) {
                    if (method.getName().equals("setData")) {
                        XposedBridge.hookMethod(method, XC_MethodReplacement.returnConstant(null));
                        break;
                    }
                }
                try {
                    XposedHelpers.findAndHookMethod(VipEntranceView, "onClick", View.class, XC_MethodReplacement.returnConstant(null));
                } catch (Throwable ignored) {
                }
                XposedBridge.hookAllMethods(VipEntranceView, "resetStyle", XC_MethodReplacement.returnConstant(null));
            }

            if (MoreVipData != null && NewMoreFragment != null) {
                try {
                    XposedHelpers.findAndHookMethod(NewMoreFragment, "a", MoreVipData, XC_MethodReplacement.returnConstant(null));
                } catch (Throwable ignored) {
                }
            }

            if (MoreVipData != null) {
                XposedBridge.hookAllMethods(MoreVipData, "isLegal", XC_MethodReplacement.returnConstant(Boolean.FALSE));
            }

            // 11.x Profile2 ("我的" page): hide VIP membership cards (盐选会员/知识会员) while keeping normal widgets (最近浏览/我的书架等)
            if (VipProfileImpl != null && observableJust != null) {
                XposedBridge.hookAllMethods(VipProfileImpl, "loadItems", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                        param.setResult(observableJust.invoke(null, Collections.emptyList()));
                    }
                });
                XposedBridge.hookAllMethods(VipProfileImpl, "bindDoubleRow", XC_MethodReplacement.returnConstant(null));
            }
        }

        // 11.x Profile2 ("我的" page): hide promotional cards (知乎社交星系/圈子广场) while preserving 最近浏览/我的书架
        if (ProfileServiceAreaRenderData != null && profileWidgetTitle != null) {
            XposedBridge.hookAllConstructors(ProfileServiceAreaRenderData, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null
                            || !Helper.prefs.getBoolean("switch_mainswitch", false)
                            || !(Helper.prefs.getBoolean("switch_vipbanner", false)
                                    || Helper.prefs.getBoolean("switch_minehybrid", false))) {
                        return;
                    }
                    if (param.args.length >= 2 && param.args[1] instanceof List<?>) {
                        param.args[1] = filterProfileWidgets((List<?>) param.args[1]);
                    }
                }
            });
            XposedBridge.hookAllMethods(ProfileServiceAreaRenderData, "getWidgets", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null
                            || !Helper.prefs.getBoolean("switch_mainswitch", false)
                            || !(Helper.prefs.getBoolean("switch_vipbanner", false)
                                    || Helper.prefs.getBoolean("switch_minehybrid", false))) {
                        return;
                    }
                    Object result = param.getResult();
                    if (result instanceof List<?>) {
                        List<?> filtered = filterProfileWidgets((List<?>) result);
                        if (filtered != result) {
                            param.setResult(filtered);
                        }
                    }
                }
            });
        }
    }
}
