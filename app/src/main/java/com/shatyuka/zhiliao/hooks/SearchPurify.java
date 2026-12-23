package com.shatyuka.zhiliao.hooks;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.CompoundButton;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Purifies Zhihu 11.x search pages:
 * 1. switch_search_ai: Hides the "AI 搜索" toggle inside the search box and enables Zhihu's native
 *    single-line compact search box layout (moving the "搜索" button onto the input row and hiding
 *    the second action row without blank space).
 * 2. switch_search_voice: Hides the floating "按住提问" voice button on the search home / suggest
 *    pages as well as the floating "继续提问或按住说话" follow-up voice bar on search results.
 * 3. switch_search_pendant: Hides floating promotional activity pendants (e.g. "点击抽卡") on the
 *    OneRN search result page at both network payload level and RN view level.
 */
public class SearchPurify implements IHook {
    static Class<?> SearchWidgetHolder2;
    static Field holderContainerField;
    static Field holderCompactStateField;
    static Method holderRefreshMethod;
    static Method holderApplyCompactMethod;
    static Method holderSetSwitchSilentlyMethod;
    static Method holderUpdateAiStateMethod;
    static Method holderEnableCompactFlagMethod;
    static Method holderPublicRefreshMethod;

    static Class<?> SearchExperimentClass;
    static Method experimentKanshanUiMethod;
    static Method experimentVoiceSearchMethod;

    static Class<?> SearchVoiceHelperClass;
    static final List<Method> voiceAttachMethods = new ArrayList<>();
    static Class<?> SearchVoiceEmbedPanelView;
    static Class<?> SearchAudioPanelView;

    static Class<?> FollowUpBarController;
    static final List<Method> followUpControllerMethods = new ArrayList<>();
    static Class<?> FollowUpSearchBarView;

    static Class<?> RnBaseViewManagerClass;
    static Method rnSetTestIdMethod;

    private static final ThreadLocal<Boolean> inHolderRefresh = new ThreadLocal<>();
    private static final ThreadLocal<Boolean> inCompactEnforce = new ThreadLocal<>();
    private static final Map<View, String> rnTestIds = Collections.synchronizedMap(new WeakHashMap<>());
    private static final int TAG_PENDANT_ATTACH_LISTENER = 0x5A4C5350; // "ZLSP"

    @Override
    public String getName() {
        return "搜索页净化";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        SearchWidgetHolder2 = null;
        holderContainerField = null;
        holderCompactStateField = null;
        holderRefreshMethod = null;
        holderApplyCompactMethod = null;
        holderSetSwitchSilentlyMethod = null;
        holderUpdateAiStateMethod = null;
        holderEnableCompactFlagMethod = null;
        holderPublicRefreshMethod = null;

        SearchExperimentClass = null;
        experimentKanshanUiMethod = null;
        experimentVoiceSearchMethod = null;

        SearchVoiceHelperClass = null;
        voiceAttachMethods.clear();
        SearchVoiceEmbedPanelView = null;
        SearchAudioPanelView = null;

        FollowUpBarController = null;
        followUpControllerMethods.clear();
        FollowUpSearchBarView = null;

        RnBaseViewManagerClass = null;
        rnSetTestIdMethod = null;

        // 1. Search box holder (SearchWidgetHolder2 -> l7 on 11.19.0)
        try {
            SearchWidgetHolder2 = classLoader.loadClass("com.zhihu.android.app.ui.fragment.search.l7");
            resolveSearchHolderMembers(SearchWidgetHolder2);
        } catch (Throwable ignored) {
        }

        // 2. Search AB experiment provider (com.zhihu.android.api.e on 11.19.0)
        try {
            SearchExperimentClass = classLoader.loadClass("com.zhihu.android.api.e");
            try {
                Method m = SearchExperimentClass.getDeclaredMethod("c");
                if (m.getReturnType() == String.class && !Modifier.isStatic(m.getModifiers())) {
                    m.setAccessible(true);
                    experimentKanshanUiMethod = m;
                }
            } catch (NoSuchMethodException ignored) {
            }
            try {
                Method m = SearchExperimentClass.getDeclaredMethod("d");
                if (m.getReturnType() == boolean.class && !Modifier.isStatic(m.getModifiers())) {
                    m.setAccessible(true);
                    experimentVoiceSearchMethod = m;
                }
            } catch (NoSuchMethodException ignored) {
            }
        } catch (Throwable ignored) {
        }

        // 3. Search voice floating panel helper & views
        try {
            SearchVoiceHelperClass = classLoader.loadClass("com.zhihu.android.app.search.voice.ui.widget.q0");
            for (Method m : SearchVoiceHelperClass.getDeclaredMethods()) {
                if (!Modifier.isStatic(m.getModifiers()) || m.isSynthetic()) {
                    continue;
                }
                Class<?>[] pts = m.getParameterTypes();
                if ((pts.length == 3 || pts.length == 4)
                        && pts[0] == View.class
                        && m.getReturnType() == void.class) {
                    m.setAccessible(true);
                    voiceAttachMethods.add(m);
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            SearchVoiceEmbedPanelView = classLoader.loadClass("com.zhihu.android.app.search.voice.ui.widget.SearchVoiceEmbedPanelView");
        } catch (Throwable ignored) {
        }
        try {
            SearchAudioPanelView = classLoader.loadClass("com.zhihu.android.app.search.ui.widget.SearchAudioPanelView");
        } catch (Throwable ignored) {
        }

        // 4. Search result floating follow-up voice bar ("继续提问或按住说话")
        try {
            FollowUpSearchBarView = classLoader.loadClass("com.zhihu.android.app.search.voice.ui.widget.FollowUpSearchBarView");
        } catch (Throwable ignored) {
        }
        try {
            FollowUpBarController = classLoader.loadClass("com.zhihu.android.app.ui.fragment.search.q0");
            boolean referencesFollowUp = false;
            for (Field f : FollowUpBarController.getDeclaredFields()) {
                if (FollowUpSearchBarView != null && f.getType() == FollowUpSearchBarView) {
                    referencesFollowUp = true;
                    break;
                }
            }
            if (referencesFollowUp) {
                for (Method m : FollowUpBarController.getDeclaredMethods()) {
                    if (Modifier.isStatic(m.getModifiers()) || m.isSynthetic()) {
                        continue;
                    }
                    Class<?>[] pts = m.getParameterTypes();
                    if ((pts.length == 1 && pts[0] == View.class)
                            || (pts.length == 4 && pts[0] == boolean.class && pts[1] == String.class)) {
                        m.setAccessible(true);
                        followUpControllerMethods.add(m);
                    }
                }
            } else {
                FollowUpBarController = null;
            }
        } catch (Throwable ignored) {
        }

        // 5. Search result floating activity pendant ("点击抽卡" in OneRNSearchFragment)
        RnResponseSanitizer.init(classLoader);
        try {
            RnBaseViewManagerClass = classLoader.loadClass("com.facebook.react.uimanager.BaseViewManager");
            rnSetTestIdMethod = RnBaseViewManagerClass.getDeclaredMethod("setTestId", View.class, String.class);
            rnSetTestIdMethod.setAccessible(true);
        } catch (Throwable ignored) {
        }
    }

    private static void resolveSearchHolderMembers(Class<?> holderClass) {
        for (Field f : holderClass.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            if (holderContainerField == null && f.getType() == ViewGroup.class) {
                f.setAccessible(true);
                holderContainerField = f;
            }
        }
        try {
            Field f = holderClass.getDeclaredField("w");
            if (f.getType() == boolean.class) {
                f.setAccessible(true);
                holderCompactStateField = f;
            }
        } catch (NoSuchFieldException ignored) {
        }

        holderRefreshMethod = findMethodOrNull(holderClass, "R");
        holderApplyCompactMethod = findMethodOrNull(holderClass, "R0", boolean.class);
        holderSetSwitchSilentlyMethod = findMethodOrNull(holderClass, "F0", boolean.class);
        holderUpdateAiStateMethod = findMethodOrNull(holderClass, "P0", boolean.class, boolean.class);
        holderEnableCompactFlagMethod = findMethodOrNull(holderClass, "G0", boolean.class);
        holderPublicRefreshMethod = findMethodOrNull(holderClass, "a");
    }

    private static Method findMethodOrNull(Class<?> clazz, String name, Class<?>... params) {
        try {
            Method m = clazz.getDeclaredMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    static boolean shouldHideSearchAi() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && Helper.prefs.getBoolean("switch_search_ai", true);
    }

    static boolean shouldHideSearchVoice() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && Helper.prefs.getBoolean("switch_search_voice", true);
    }

    static boolean shouldHideSearchPendant() {
        return Helper.prefs != null
                && Helper.prefs.getBoolean("switch_mainswitch", false)
                && Helper.prefs.getBoolean("switch_search_pendant", true);
    }

    static boolean isSearchResponseUrl(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        return url.contains("/search_v3")
                || url.contains("/api/v4/search/")
                || url.contains("/search/general")
                || url.contains("/search?");
    }

    static boolean isPendantTestId(String testId) {
        return "Block:OpenUrl".equals(testId) || "Button:Close".equals(testId);
    }

    private static boolean isSearchPagerPageParent(View view) {
        if (view == null) {
            return false;
        }
        ViewParent parent = view.getParent();
        if (!(parent instanceof View parentView)) {
            return false;
        }
        String parentTestId = rnTestIds.get(parentView);
        return parentTestId != null && parentTestId.startsWith("gesture-pager-page-");
    }

    private static void hidePendantOverlayIfMatched(View view) {
        if (view == null || !shouldHideSearchPendant()) {
            return;
        }
        String testId = rnTestIds.get(view);
        if (!isPendantTestId(testId)) {
            return;
        }
        if (!isSearchPagerPageParent(view)) {
            return;
        }
        ViewParent parent = view.getParent();
        if ("Button:Close".equals(testId) && parent instanceof ViewGroup vg) {
            // Only hide Button:Close when paired with floating Block:OpenUrl inside search pager page
            boolean hasFloatingOpenUrl = false;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View sibling = vg.getChildAt(i);
                if ("Block:OpenUrl".equals(rnTestIds.get(sibling))) {
                    hasFloatingOpenUrl = true;
                    break;
                }
            }
            if (!hasFloatingOpenUrl) {
                return;
            }
        }
        collapseView(view);
        if ("Block:OpenUrl".equals(testId) && parent instanceof ViewGroup vg) {
            for (int i = 0; i < vg.getChildCount(); i++) {
                View sibling = vg.getChildAt(i);
                if (sibling != view && "Button:Close".equals(rnTestIds.get(sibling))) {
                    collapseView(sibling);
                }
            }
        }
    }

    private static void schedulePendantHideOnAttach(final View view) {
        if (Boolean.TRUE.equals(view.getTag(TAG_PENDANT_ATTACH_LISTENER))) {
            return;
        }
        view.setTag(TAG_PENDANT_ATTACH_LISTENER, Boolean.TRUE);
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                hidePendantOverlayIfMatched(v);
                v.post(() -> hidePendantOverlayIfMatched(v));
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
            }
        });
    }

    private static ViewGroup getHolderContainer(Object holder) {
        if (holder == null || holderContainerField == null) {
            return null;
        }
        try {
            Object v = holderContainerField.get(holder);
            return (v instanceof ViewGroup vg) ? vg : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isHolderCompact(Object holder) {
        if (holder == null || holderCompactStateField == null) {
            return false;
        }
        try {
            return holderCompactStateField.getBoolean(holder);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void hideAiViewsFallback(ViewGroup container, boolean compactActive) {
        if (container == null || container.getContext() == null) {
            return;
        }
        try {
            String pkg = container.getContext().getPackageName();
            int aiContainerId = container.getResources().getIdentifier("ai_search_container", "id", pkg);
            if (aiContainerId != 0) {
                View aiContainer = container.findViewById(aiContainerId);
                if (aiContainer != null) {
                    aiContainer.setVisibility(View.GONE);
                }
            }
            int aiSwitchId = container.getResources().getIdentifier("ai_switch", "id", pkg);
            if (aiSwitchId != 0) {
                View aiSwitch = container.findViewById(aiSwitchId);
                if (aiSwitch instanceof CompoundButton cb && cb.isChecked()) {
                    cb.setChecked(false);
                }
            }
            if (compactActive) {
                int contentContainerId = container.getResources().getIdentifier("content_container", "id", pkg);
                if (contentContainerId != 0) {
                    View contentContainer = container.findViewById(contentContainerId);
                    if (contentContainer != null) {
                        contentContainer.setBackground(null);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void enforceCompactSearchBox(final Object holder) {
        if (holder == null || !shouldHideSearchAi()) {
            return;
        }
        if (Boolean.TRUE.equals(inCompactEnforce.get())) {
            return;
        }
        inCompactEnforce.set(Boolean.TRUE);
        try {
            ViewGroup container = getHolderContainer(holder);
            if (holderSetSwitchSilentlyMethod != null) {
                try {
                    holderSetSwitchSilentlyMethod.invoke(holder, false);
                } catch (Throwable ignored) {
                }
            }
            if (container != null && container.getParent() instanceof ViewGroup) {
                if (holderApplyCompactMethod != null && !isHolderCompact(holder)) {
                    try {
                        holderApplyCompactMethod.invoke(holder, true);
                    } catch (Throwable ignored) {
                    }
                }
                hideAiViewsFallback(container, isHolderCompact(holder));
            } else {
                hideAiViewsFallback(container, false);
                if (container != null) {
                    scheduleCompactOnAttach(holder, container);
                }
            }
        } finally {
            inCompactEnforce.set(Boolean.FALSE);
        }
    }

    private static void scheduleCompactOnAttach(final Object holder, final ViewGroup container) {
        final int tagKey = 0x5A4C5341; // "ZLSA"
        if (Boolean.TRUE.equals(container.getTag(tagKey))) {
            return;
        }
        container.setTag(tagKey, Boolean.TRUE);
        container.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                if (!shouldHideSearchAi()) {
                    return;
                }
                enforceCompactSearchBox(holder);
                // Re-run after layout frame in case fragment finishes configuring background/state
                v.post(() -> enforceCompactSearchBox(holder));
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
            }
        });
    }

    private static void collapseView(View view) {
        if (view == null) {
            return;
        }
        try {
            view.setVisibility(View.GONE);
            view.setAlpha(0f);
            view.setClickable(false);
            view.setFocusable(false);
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            if (lp != null) {
                lp.width = 0;
                lp.height = 0;
                view.setLayoutParams(lp);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void hook() throws Throwable {
        // --- Feature 1: Hide AI Search toggle & compact search box ---
        if (experimentKanshanUiMethod != null) {
            XposedBridge.hookMethod(experimentKanshanUiMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    // Only return compact mode ("2") while inside SearchWidgetHolder2 refresh,
                    // never leaking into SearchFragment/voice panel eligibility checks.
                    if (Boolean.TRUE.equals(inHolderRefresh.get()) && shouldHideSearchAi()) {
                        param.setResult("2");
                    }
                }
            });
        }

        if (SearchWidgetHolder2 != null) {
            XposedBridge.hookAllConstructors(SearchWidgetHolder2, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (shouldHideSearchAi()) {
                        enforceCompactSearchBox(param.thisObject);
                    }
                }
            });

            if (holderApplyCompactMethod != null) {
                XposedBridge.hookMethod(holderApplyCompactMethod, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (shouldHideSearchAi() && param.args.length > 0) {
                            param.args[0] = Boolean.TRUE;
                        }
                    }
                });
            }

            if (holderRefreshMethod != null) {
                XposedBridge.hookMethod(holderRefreshMethod, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (shouldHideSearchAi()) {
                            inHolderRefresh.set(Boolean.TRUE);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        inHolderRefresh.set(Boolean.FALSE);
                        if (shouldHideSearchAi()) {
                            enforceCompactSearchBox(param.thisObject);
                        }
                    }
                });
            }

            if (holderEnableCompactFlagMethod != null) {
                XposedBridge.hookMethod(holderEnableCompactFlagMethod, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (shouldHideSearchAi()) {
                            inHolderRefresh.set(Boolean.TRUE);
                        }
                    }

                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        inHolderRefresh.set(Boolean.FALSE);
                        if (shouldHideSearchAi()) {
                            enforceCompactSearchBox(param.thisObject);
                        }
                    }
                });
            }

            if (holderPublicRefreshMethod != null) {
                XposedBridge.hookMethod(holderPublicRefreshMethod, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (shouldHideSearchAi()) {
                            enforceCompactSearchBox(param.thisObject);
                        }
                    }
                });
            }

            if (holderSetSwitchSilentlyMethod != null) {
                XposedBridge.hookMethod(holderSetSwitchSilentlyMethod, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (shouldHideSearchAi() && param.args.length > 0) {
                            param.args[0] = Boolean.FALSE;
                        }
                    }
                });
            }

            if (holderUpdateAiStateMethod != null) {
                XposedBridge.hookMethod(holderUpdateAiStateMethod, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (shouldHideSearchAi() && param.args.length > 0) {
                            param.args[0] = Boolean.FALSE;
                        }
                    }
                });
            }
        }

        // --- Feature 2: Hide floating voice ask button & result follow-up voice bar ---
        if (!voiceAttachMethods.isEmpty()) {
            XC_MethodHook skipVoicePanel = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldHideSearchVoice()) {
                        param.setResult(null);
                    }
                }
            };
            for (Method m : voiceAttachMethods) {
                XposedBridge.hookMethod(m, skipVoicePanel);
            }
        }

        if (experimentVoiceSearchMethod != null) {
            XposedBridge.hookMethod(experimentVoiceSearchMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldHideSearchVoice()) {
                        param.setResult(Boolean.FALSE);
                    }
                }
            });
        }

        if (!followUpControllerMethods.isEmpty()) {
            XC_MethodHook skipFollowUp = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (shouldHideSearchVoice()) {
                        param.setResult(null);
                    }
                }
            };
            for (Method m : followUpControllerMethods) {
                XposedBridge.hookMethod(m, skipFollowUp);
            }
        }

        XC_MethodHook collapseVoiceViewHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (shouldHideSearchVoice() && param.thisObject instanceof View view) {
                    collapseView(view);
                }
            }
        };
        for (Class<?> cls : new Class<?>[]{SearchVoiceEmbedPanelView, SearchAudioPanelView, FollowUpSearchBarView}) {
            if (cls == null) {
                continue;
            }
            XposedBridge.hookAllConstructors(cls, collapseVoiceViewHook);
            try {
                XposedBridge.hookAllMethods(cls, "onAttachedToWindow", collapseVoiceViewHook);
            } catch (Throwable ignored) {
            }
        }

        // --- Feature 3: Hide search result floating activity pendant ("点击抽卡") ---
        RnResponseSanitizer.ensureHooked();
        if (rnSetTestIdMethod != null) {
            XposedBridge.hookMethod(rnSetTestIdMethod, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args.length < 2 || !(param.args[0] instanceof View view)) {
                        return;
                    }
                    String testId = (param.args[1] instanceof String s) ? s : null;
                    if (testId == null || testId.isEmpty()) {
                        rnTestIds.remove(view);
                        return;
                    }
                    if (testId.startsWith("gesture-pager-page-") || isPendantTestId(testId)) {
                        rnTestIds.put(view, testId);
                    }
                    if (shouldHideSearchPendant()) {
                        if (isPendantTestId(testId)) {
                            hidePendantOverlayIfMatched(view);
                            schedulePendantHideOnAttach(view);
                        } else if (testId.startsWith("gesture-pager-page-") && view instanceof ViewGroup vg) {
                            for (int i = 0; i < vg.getChildCount(); i++) {
                                View child = vg.getChildAt(i);
                                if (isPendantTestId(rnTestIds.get(child))) {
                                    hidePendantOverlayIfMatched(child);
                                }
                            }
                        }
                    }
                }
            });
        }
    }
}
