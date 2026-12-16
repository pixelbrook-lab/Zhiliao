package com.shatyuka.zhiliao.hooks;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Removes promotional/activity tabs injected into the home top tab bar
 * (e.g. "年度趋势报告" rendered via TopTabs.topActivity or tabType="activity")
 * while always preserving core tabs (follow / recommend / hot) and user channels.
 */
public class TopActivityTab implements IHook {
    static Class<?> TopTabs;
    static Class<?> TopTabsDeserializer;
    static Class<?> TopTabInfo;
    static Class<?> TopTabRepo;
    static Field TopTabs_topActivity;
    static Field TopTabs_tabs;
    static Field TopTabInfo_tabType;
    static Field TopTabInfo_activityTabId;
    static Method TopTabs_setTopActivity;
    static Method TopTabs_setTabs;
    static Method TopTabs_getTopActivity;

    @Override
    public String getName() {
        return "隐藏顶部活动频道标签";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        TopTabs = null;
        TopTabsDeserializer = null;
        TopTabInfo = null;
        TopTabRepo = null;
        TopTabs_topActivity = null;
        TopTabs_tabs = null;
        TopTabInfo_tabType = null;
        TopTabInfo_activityTabId = null;
        TopTabs_setTopActivity = null;
        TopTabs_setTabs = null;
        TopTabs_getTopActivity = null;

        try {
            TopTabs = classLoader.loadClass("com.zhihu.android.api.model.TopTabs");
            TopTabs_topActivity = TopTabs.getDeclaredField("topActivity");
            TopTabs_topActivity.setAccessible(true);
            TopTabs_tabs = TopTabs.getDeclaredField("tabs");
            TopTabs_tabs.setAccessible(true);
        } catch (Throwable ignored) {
            TopTabs = null;
        }
        try {
            TopTabInfo = classLoader.loadClass("com.zhihu.android.api.model.TopTabInfo");
            TopTabInfo_tabType = TopTabInfo.getDeclaredField("tabType");
            TopTabInfo_tabType.setAccessible(true);
            TopTabInfo_activityTabId = TopTabInfo.getDeclaredField("activityTabId");
            TopTabInfo_activityTabId.setAccessible(true);
        } catch (Throwable ignored) {
            TopTabInfo = null;
        }
        if (TopTabs != null && TopTabInfo != null) {
            try {
                TopTabs_setTopActivity = TopTabs.getDeclaredMethod("setTopActivity", TopTabInfo);
                TopTabs_setTopActivity.setAccessible(true);
            } catch (NoSuchMethodException ignored) {
            }
            try {
                TopTabs_getTopActivity = TopTabs.getDeclaredMethod("getTopActivity");
                TopTabs_getTopActivity.setAccessible(true);
            } catch (NoSuchMethodException ignored) {
            }
            try {
                TopTabs_setTabs = TopTabs.getDeclaredMethod("setTabs", List.class);
                TopTabs_setTabs.setAccessible(true);
            } catch (NoSuchMethodException ignored) {
            }
        }
        try {
            TopTabsDeserializer = classLoader.loadClass("com.zhihu.android.api.model.TopTabsAutoJacksonDeserializer");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            Class<?> candidate = classLoader.loadClass("com.zhihu.android.app.feed.ui2.tab.z");
            if (TopTabs != null) {
                for (Field f : candidate.getDeclaredFields()) {
                    if (f.getType() == TopTabs) {
                        TopTabRepo = candidate;
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isEnabled() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && Helper.prefs.getBoolean("switch_top_activity_tab", true);
    }

    static boolean isActivityTopTab(Object tabInfo) {
        if (tabInfo == null || TopTabInfo == null || !TopTabInfo.isInstance(tabInfo)) {
            return false;
        }
        try {
            String tabType = TopTabInfo_tabType != null ? (String) TopTabInfo_tabType.get(tabInfo) : null;
            // Hard safeguard: never strip core home tabs
            if ("follow".equalsIgnoreCase(tabType)
                    || "recommend".equalsIgnoreCase(tabType)
                    || "hot".equalsIgnoreCase(tabType)) {
                return false;
            }
            if ("activity".equalsIgnoreCase(tabType)) {
                return true;
            }
            String activityId = TopTabInfo_activityTabId != null
                    ? (String) TopTabInfo_activityTabId.get(tabInfo)
                    : null;
            return activityId != null && !activityId.trim().isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    static List<?> filterActivityTabs(List<?> tabs) {
        if (tabs == null || tabs.isEmpty()) {
            return tabs;
        }
        ArrayList<Object> kept = null;
        for (int i = 0; i < tabs.size(); i++) {
            Object item = tabs.get(i);
            if (isActivityTopTab(item)) {
                if (kept == null) {
                    kept = new ArrayList<>(tabs.size());
                    for (int j = 0; j < i; j++) {
                        kept.add(tabs.get(j));
                    }
                }
            } else if (kept != null) {
                kept.add(item);
            }
        }
        return kept != null ? kept : tabs;
    }

    static void sanitizeTopTabs(Object topTabs) {
        if (topTabs == null || TopTabs == null || !TopTabs.isInstance(topTabs)) {
            return;
        }
        try {
            if (TopTabs_topActivity != null) {
                TopTabs_topActivity.set(topTabs, null);
            }
            if (TopTabs_tabs != null) {
                Object rawTabs = TopTabs_tabs.get(topTabs);
                if (rawTabs instanceof List<?> list) {
                    List<?> filtered = filterActivityTabs(list);
                    if (filtered != list) {
                        TopTabs_tabs.set(topTabs, filtered);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void hook() throws Throwable {
        if (TopTabs == null) {
            return;
        }

        if (TopTabsDeserializer != null) {
            XposedBridge.hookAllMethods(TopTabsDeserializer, "deserialize", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (isEnabled() && TopTabs.isInstance(param.getResult())) {
                        sanitizeTopTabs(param.getResult());
                    }
                }
            });
        }

        XposedBridge.hookAllConstructors(TopTabs, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (isEnabled()) {
                    sanitizeTopTabs(param.thisObject);
                }
            }
        });

        if (TopTabs_setTopActivity != null) {
            XposedBridge.hookMethod(TopTabs_setTopActivity, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (isEnabled() && param.args.length > 0) {
                        param.args[0] = null;
                    }
                }
            });
        }

        if (TopTabs_getTopActivity != null) {
            XposedBridge.hookMethod(TopTabs_getTopActivity, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (isEnabled()) {
                        param.setResult(null);
                    }
                }
            });
        }

        if (TopTabs_setTabs != null) {
            XposedBridge.hookMethod(TopTabs_setTabs, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (isEnabled() && param.args.length > 0 && param.args[0] instanceof List<?> list) {
                        param.args[0] = filterActivityTabs(list);
                    }
                }
            });
        }

        if (TopTabRepo != null) {
            for (Method m : TopTabRepo.getDeclaredMethods()) {
                if (m.isSynthetic() || Modifier.isAbstract(m.getModifiers())) {
                    continue;
                }
                boolean takesTopTabs = false;
                for (Class<?> pt : m.getParameterTypes()) {
                    if (pt == TopTabs) {
                        takesTopTabs = true;
                        break;
                    }
                }
                boolean returnsTopTabs = m.getReturnType() == TopTabs;
                if (!takesTopTabs && !returnsTopTabs) {
                    continue;
                }
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isEnabled()) {
                            return;
                        }
                        for (Object arg : param.args) {
                            if (TopTabs.isInstance(arg)) {
                                sanitizeTopTabs(arg);
                            }
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (isEnabled() && TopTabs.isInstance(param.getResult())) {
                            sanitizeTopTabs(param.getResult());
                        }
                    }
                });
            }
        }
    }
}
