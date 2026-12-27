package com.shatyuka.zhiliao.hooks;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import com.shatyuka.zhiliao.Helper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

public class FeedAd implements IHook {
    private FeedFloatAd floatAds;
    static Class<?> BasePagingFragment;
    static Class<?> FeedAdvert;
    static Class<?> ListAd;
    static Class<?> Advert;
    static Class<?> Ad;
    static Class<?> HeaderAd;
    static Class<?> RecommendBannerInfos;
    static Class<?> FeedTopHot;
    static Class<?> SuperAd;
    static Class<?> BusinessCardData;
    static Class<?> RecommendFeedbackCardData;
    static Class<?> TemplateRoot;
    static Class<?> RankFeed;
    static Field TemplateRoot_promotionExtra;
    static Field TemplateRoot_brandPromotionExtra;
    static Field RankFeed_promotionExtra;
    static Field RankFeed_promotionExtraStr;
    static Class<?> AdFocusData;
    static Class<?> AdFocusDataDeserializer;
    static Class<?> AdFocusView;
    static Field AdFocusData_adJson;

    // 11.x SDUI recommend card clutter removal ("×" feedback button & "🔥 ...人正在热议 >" pill)
    static Class<?> SDUICard;
    static Class<?> SDUIEngine;
    static Class<?> SduiCardModel;
    static Class<?> SduiLineModel;
    static Class<?> SduiElement;
    static Class<?> SduiTextElement;
    static Class<?> SduiRichText;
    static Class<?> SduiTextImage;
    static Class<?> SduiButtonElement;
    static Class<?> SduiViewElement;
    static Class<?> SduiDividerElement;
    static Object sduiFeedbackActionType;
    static Method sduiCardGetElements;
    static Method sduiCardSetElements;
    static Method sduiLineGetElements;
    static Method sduiLineSetElements;
    static Method sduiLineGetTailElement;
    static Method sduiLineSetTailElement;
    static Method sduiRichTextGetElements;
    static Method sduiRichTextGetText;
    static Method sduiTextImageGetText;
    static Method sduiButtonGetText;
    static Method sduiElementChildren;
    static Method sduiElementGetAction;
    static Method sduiElementSetVisible;
    static Method sduiActionGetType;
    static Method sduiTextGetText;
    static Method sduiTextGetRichText;

    static Field FeedList_data;

    @Override
    public String getName() {
        return "去信息流广告";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        HeaderAd = null;
        RecommendBannerInfos = null;
        FeedTopHot = null;
        SuperAd = null;
        BusinessCardData = null;
        RecommendFeedbackCardData = null;
        TemplateRoot = null;
        RankFeed = null;
        TemplateRoot_promotionExtra = null;
        TemplateRoot_brandPromotionExtra = null;
        RankFeed_promotionExtra = null;
        RankFeed_promotionExtraStr = null;
        AdFocusData = null;
        AdFocusDataDeserializer = null;
        AdFocusView = null;
        AdFocusData_adJson = null;
        SDUICard = null;
        SDUIEngine = null;
        SduiCardModel = null;
        SduiLineModel = null;
        SduiElement = null;
        SduiTextElement = null;
        SduiRichText = null;
        SduiTextImage = null;
        SduiButtonElement = null;
        SduiViewElement = null;
        SduiDividerElement = null;
        sduiFeedbackActionType = null;
        sduiCardGetElements = null;
        sduiCardSetElements = null;
        sduiLineGetElements = null;
        sduiLineSetElements = null;
        sduiLineGetTailElement = null;
        sduiLineSetTailElement = null;
        sduiRichTextGetElements = null;
        sduiRichTextGetText = null;
        sduiTextImageGetText = null;
        sduiButtonGetText = null;
        sduiElementChildren = null;
        sduiElementGetAction = null;
        sduiElementSetVisible = null;
        sduiActionGetType = null;
        sduiTextGetText = null;
        sduiTextGetRichText = null;
        BasePagingFragment = classLoader.loadClass("com.zhihu.android.app.ui.fragment.paging.BasePagingFragment");
        try {
            FeedAdvert = classLoader.loadClass("com.zhihu.android.api.model.FeedAdvert");
            ListAd = classLoader.loadClass("com.zhihu.android.api.model.ListAd");
            Advert = classLoader.loadClass("com.zhihu.android.api.model.Advert");
            Ad = classLoader.loadClass("com.zhihu.android.api.model.Ad");
        } catch (ClassNotFoundException e) {
            FeedAdvert = classLoader.loadClass("com.zhihu.android.adbase.model.FeedAdvert");
            ListAd = classLoader.loadClass("com.zhihu.android.adbase.model.ListAd");
            Advert = classLoader.loadClass("com.zhihu.android.adbase.model.Advert");
            Ad = classLoader.loadClass("com.zhihu.android.adbase.model.Ad");
        }

        try {
            HeaderAd = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.template.optimal.HeaderAd");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            RecommendBannerInfos = classLoader.loadClass("com.zhihu.android.api.model.RecommendBannerInfos");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            FeedTopHot = classLoader.loadClass("com.zhihu.android.api.model.FeedTopHot");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            SuperAd = classLoader.loadClass("com.zhihu.android.app.feed.ui2.feed.delegates.ad.SuperAd");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            BusinessCardData = classLoader.loadClass("com.zhihu.android.feed.model.BusinessCardData");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            RecommendFeedbackCardData = classLoader.loadClass("com.zhihu.android.feed.model.RecommendFeedbackCardData");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            TemplateRoot = classLoader.loadClass("com.zhihu.android.api.model.template.TemplateRoot");
            try {
                TemplateRoot_promotionExtra = TemplateRoot.getField("promotionExtra");
            } catch (NoSuchFieldException ignored) {
            }
            try {
                TemplateRoot_brandPromotionExtra = TemplateRoot.getField("brandPromotionExtra");
            } catch (NoSuchFieldException ignored) {
            }
        } catch (ClassNotFoundException ignored) {
        }
        try {
            RankFeed = classLoader.loadClass("com.zhihu.android.api.model.RankFeed");
            for (String fn : new String[]{"feedPromotionExtra", "promotionExtra"}) {
                try {
                    RankFeed_promotionExtra = RankFeed.getField(fn);
                    break;
                } catch (NoSuchFieldException ignored) {
                }
            }
            try {
                RankFeed_promotionExtraStr = RankFeed.getField("promotionExtraStr");
            } catch (NoSuchFieldException ignored) {
            }
        } catch (ClassNotFoundException ignored) {
        }
        try {
            AdFocusData = classLoader.loadClass("com.zhihu.android.adbase.model.AdFocusData");
            AdFocusData_adJson = AdFocusData.getDeclaredField("adJson");
            AdFocusData_adJson.setAccessible(true);
        } catch (ClassNotFoundException | NoSuchFieldException ignored) {
        }
        try {
            AdFocusDataDeserializer = classLoader.loadClass("com.zhihu.android.adbase.model.AdFocusDataAutoJacksonDeserializer");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            AdFocusView = classLoader.loadClass("com.zhihu.android.ad_card.view.focus.AdFocusView");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            SDUICard = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.template.optimal.SDUICard");
            SDUIEngine = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.SDUI");
            SduiCardModel = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Card");
            SduiLineModel = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Line");
            SduiElement = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Element");
            SduiTextElement = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.TextElement");
            SduiRichText = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.RichText");
            SduiTextImage = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.TextImage");
            SduiButtonElement = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.ButtonElement");
            SduiViewElement = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.ViewElement");
            SduiDividerElement = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.DividerElement");
            Class<?> actionClass = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Action");
            Class<?> actionTypeClass = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Action$Type");
            sduiFeedbackActionType = actionTypeClass.getField("Feedback").get(null);
            sduiCardGetElements = SduiCardModel.getMethod("getElements");
            sduiCardSetElements = SduiCardModel.getMethod("setElements", List.class);
            sduiLineGetElements = SduiLineModel.getMethod("getElements");
            sduiLineSetElements = SduiLineModel.getMethod("setElements", List.class);
            sduiLineGetTailElement = SduiLineModel.getMethod("getTailElement");
            sduiLineSetTailElement = SduiLineModel.getMethod("setTailElement", SduiElement);
            sduiRichTextGetElements = SduiRichText.getMethod("getElements");
            sduiRichTextGetText = SduiRichText.getMethod("getText");
            sduiTextImageGetText = SduiTextImage.getMethod("getText");
            sduiButtonGetText = SduiButtonElement.getMethod("getText");
            sduiElementChildren = SduiElement.getMethod("children");
            sduiElementGetAction = SduiElement.getMethod("getAction");
            sduiElementSetVisible = SduiElement.getMethod("setVisible", boolean.class);
            sduiActionGetType = actionClass.getMethod("getType");
            sduiTextGetText = SduiTextElement.getMethod("getText");
            sduiTextGetRichText = SduiTextElement.getMethod("getRichText");
        } catch (Throwable ignored) {
            SDUICard = null;
            SDUIEngine = null;
        }

        FeedList_data = classLoader.loadClass("com.zhihu.android.api.model.FeedList").getField("data");
        floatAds = new FeedFloatAd(classLoader, Helper.versionCode);
    }

    @Override
    public void hook() throws Throwable {
        floatAds.hook();
        XposedBridge.hookAllMethods(BasePagingFragment, "postRefreshSucceed", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                if (Helper.prefs.getBoolean("switch_mainswitch", false)
                        && (Helper.prefs.getBoolean("switch_feedad", true)
                                || Helper.prefs.getBoolean("switch_zhiplus_softad", false))) {
                    if (param.args.length == 0 || param.args[0] == null
                            || !FeedList_data.getDeclaringClass().isInstance(param.args[0]))
                        return;
                    Object data = FeedList_data.get(param.args[0]);
                    if (!(data instanceof List))
                        return;
                    removeFeedAdItems((List<?>) data);
                }
            }
        });
        XposedHelpers.findAndHookMethod(BasePagingFragment, "insertDataRangeToList", int.class, List.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (Helper.prefs.getBoolean("switch_mainswitch", false)
                        && (Helper.prefs.getBoolean("switch_feedad", true)
                                || Helper.prefs.getBoolean("switch_zhiplus_softad", false))) {
                    if (param.args.length < 2 || !(param.args[1] instanceof List))
                        return;
                    List<?> list = (List<?>) param.args[1];
                    removeFeedAdItems(list);
                }
            }
        });
        try {
            XposedHelpers.findAndHookMethod(Helper.MorphAdHelper, "resolve", Context.class, FeedAdvert, boolean.class, Boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_feedad", true)) {
                        param.setResult(false);
                    }
                }
            });
        } catch (Throwable ignore) {
        }
        try {
            XposedHelpers.findAndHookMethod(Helper.MorphAdHelper, "resolve", Context.class, ListAd, Boolean.class, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_feedad", true)) {
                        param.setResult(false);
                    }
                }
            });
        } catch (Throwable ignore) {
        }
        try {
            XposedHelpers.findAndHookMethod(Advert, "isSlidingWindow", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_feedad", true)) {
                        param.setResult(false);
                    }
                }
            });
        } catch (Throwable ignore) {
        }
        try {
            XposedHelpers.findAndHookMethod(Ad, "isFloatAdCard", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_feedad", true)) {
                        param.setResult(false);
                    }
                }
            });
        } catch (Throwable ignore) {
        }
        if (SuperAd != null) {
            XC_MethodHook skipSuperAd = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_feedad", true)) {
                        param.setResult(null);
                    }
                }
            };
            XposedBridge.hookAllMethods(SuperAd, "insertAd", skipSuperAd);
            XposedBridge.hookAllMethods(SuperAd, "trySetAdAfterRender", skipSuperAd);
            XposedBridge.hookAllMethods(SuperAd, "trySetAdBeforeRender", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_feedad", true)) {
                        param.setResult(false);
                    }
                }
            });
        }

        // Suppress the top Focus Ad Banner in the Recommend feed ("写给被AI重置的我们" / AdFocusView / AdFocusData)
        if (AdFocusDataDeserializer != null && AdFocusData != null && AdFocusData_adJson != null) {
            XposedBridge.hookAllMethods(AdFocusDataDeserializer, "deserialize", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null
                            || !Helper.prefs.getBoolean("switch_mainswitch", false)
                            || !Helper.prefs.getBoolean("switch_feed_focus_banner", true)) {
                        return;
                    }
                    Object result = param.getResult();
                    if (AdFocusData.isInstance(result)) {
                        try {
                            AdFocusData_adJson.set(result, null);
                        } catch (Throwable ignored) {
                        }
                    }
                }
            });
        }
        if (AdFocusView != null) {
            XC_MethodHook hideFocusView = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null
                            || !Helper.prefs.getBoolean("switch_mainswitch", false)
                            || !Helper.prefs.getBoolean("switch_feed_focus_banner", true)) {
                        return;
                    }
                    if (param.thisObject instanceof View view) {
                        collapseFocusView(view);
                    }
                }
            };
            XposedBridge.hookAllConstructors(AdFocusView, hideFocusView);
            XposedBridge.hookAllMethods(AdFocusView, "onWindowVisibilityChanged", hideFocusView);
            for (Method method : AdFocusView.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (types.length == 2 && List.class.isAssignableFrom(types[0])) {
                    XposedBridge.hookMethod(method, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (Helper.prefs != null
                                    && Helper.prefs.getBoolean("switch_mainswitch", false)
                                    && Helper.prefs.getBoolean("switch_feed_focus_banner", true)) {
                                if (param.thisObject instanceof View view) {
                                    collapseFocusView(view);
                                }
                                param.setResult(null);
                            }
                        }
                    });
                }
            }
        }

        // Clean SDUI recommend cards: independently controlled switches for "×" (Feedback) and "🔥 ...正在热议 >" pills
        if (SDUICard != null && SduiCardModel != null) {
            XposedBridge.hookAllMethods(SDUICard, "onBindData", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null || !Helper.prefs.getBoolean("switch_mainswitch", false)) {
                        return;
                    }
                    boolean hideCloseBtn = Helper.prefs.getBoolean("switch_feed_close_btn", true);
                    boolean hideHotDiscuss = Helper.prefs.getBoolean("switch_hot_discussion_pill", true);
                    if ((hideCloseBtn || hideHotDiscuss)
                            && param.args.length > 0
                            && SduiCardModel.isInstance(param.args[0])) {
                        sanitizeSduiCard(param.args[0], hideCloseBtn, hideHotDiscuss);
                    }
                }
            });
        }
        if (SDUIEngine != null && SduiCardModel != null && SduiElement != null) {
            for (Method method : SDUIEngine.getDeclaredMethods()) {
                Class<?>[] types = method.getParameterTypes();
                if (types.length == 3 && Context.class.isAssignableFrom(types[0])
                        && types[1] == SduiElement && types[2] == boolean.class) {
                    XposedBridge.hookMethod(method, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (Helper.prefs == null || !Helper.prefs.getBoolean("switch_mainswitch", false)) {
                                return;
                            }
                            boolean hideCloseBtn = Helper.prefs.getBoolean("switch_feed_close_btn", true);
                            boolean hideHotDiscuss = Helper.prefs.getBoolean("switch_hot_discussion_pill", true);
                            if ((hideCloseBtn || hideHotDiscuss)
                                    && param.args.length > 1
                                    && SduiCardModel.isInstance(param.args[1])) {
                                sanitizeSduiCard(param.args[1], hideCloseBtn, hideHotDiscuss);
                            }
                        }
                    });
                }
            }
        }
    }

    static boolean isHotDiscussionBannerText(String text) {
        return text != null
                && text.length() <= 140
                && text.contains("正在热议")
                && !text.contains("赞同")
                && !text.contains("收藏");
    }

    private static boolean isHotDiscussionSubtree(Object el) {
        if (el == null || (SduiTextElement != null && SduiTextElement.isInstance(el))) {
            return false;
        }
        StringBuilder sb = new StringBuilder();
        collectElementText(el, sb, 0);
        return isHotDiscussionBannerText(sb.toString());
    }

    private static boolean isSpacerElement(Object el) {
        return el != null
                && ((SduiViewElement != null && SduiViewElement.isInstance(el))
                        || (SduiDividerElement != null && SduiDividerElement.isInstance(el)));
    }

    private static boolean hasFeedbackAction(Object el) {
        if (el == null || sduiElementGetAction == null || sduiActionGetType == null || sduiFeedbackActionType == null) {
            return false;
        }
        try {
            Object action = sduiElementGetAction.invoke(el);
            if (action != null) {
                Object type = sduiActionGetType.invoke(action);
                if (sduiFeedbackActionType.equals(type)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static List<Object> getDirectChildren(Object el) {
        ArrayList<Object> out = new ArrayList<>();
        if (el == null) {
            return out;
        }
        try {
            if (SduiLineModel != null && SduiLineModel.isInstance(el)) {
                Object list = sduiLineGetElements.invoke(el);
                if (list instanceof List<?>) {
                    out.addAll((List<?>) list);
                }
                Object tail = sduiLineGetTailElement.invoke(el);
                if (tail != null) {
                    out.add(tail);
                }
                return out;
            }
            if (SduiRichText != null && SduiRichText.isInstance(el)) {
                Object t = sduiRichTextGetText.invoke(el);
                if (t != null) {
                    out.add(t);
                }
                Object list = sduiRichTextGetElements.invoke(el);
                if (list instanceof List<?>) {
                    out.addAll((List<?>) list);
                }
                return out;
            }
            if (SduiTextImage != null && SduiTextImage.isInstance(el)) {
                Object t = sduiTextImageGetText.invoke(el);
                if (t != null) {
                    out.add(t);
                }
                return out;
            }
            if (SduiButtonElement != null && SduiButtonElement.isInstance(el)) {
                Object t = sduiButtonGetText.invoke(el);
                if (t != null) {
                    out.add(t);
                }
                return out;
            }
            if (sduiElementChildren != null) {
                Object children = sduiElementChildren.invoke(el);
                if (children instanceof List<?>) {
                    out.addAll((List<?>) children);
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static boolean isFeedbackSubtree(Object el, int depth) {
        if (el == null || depth > 4) {
            return false;
        }
        if (hasFeedbackAction(el)) {
            return true;
        }
        if (SduiLineModel != null && SduiLineModel.isInstance(el)) {
            List<Object> children = getDirectChildren(el);
            if (children.isEmpty()) {
                return false;
            }
            int meaningful = 0;
            for (Object child : children) {
                if (child == null || isSpacerElement(child)) {
                    continue;
                }
                meaningful++;
                if (!isFeedbackSubtree(child, depth + 1)) {
                    return false;
                }
            }
            return meaningful > 0;
        }
        return false;
    }

    private static void collectElementText(Object el, StringBuilder out, int depth) {
        if (el == null || depth > 6 || out.length() > 160) {
            return;
        }
        try {
            if (SduiTextElement != null && SduiTextElement.isInstance(el)) {
                Object t = sduiTextGetText.invoke(el);
                if (t instanceof String && !((String) t).isEmpty()) {
                    out.append((String) t);
                } else {
                    Object rt = sduiTextGetRichText.invoke(el);
                    if (rt != null) {
                        out.append(rt.toString());
                    }
                }
                return;
            }
            for (Object child : getDirectChildren(el)) {
                collectElementText(child, out, depth + 1);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void stripFromLine(Object line, int depth, boolean hideCloseBtn, boolean hideHotDiscuss) {
        if (line == null || depth > 6 || SduiLineModel == null || !SduiLineModel.isInstance(line)) {
            return;
        }
        try {
            Object tail = sduiLineGetTailElement.invoke(line);
            if (tail != null) {
                if (hideCloseBtn && isFeedbackSubtree(tail, 0)) {
                    sduiElementSetVisible.invoke(tail, false);
                    sduiLineSetTailElement.invoke(line, new Object[]{null});
                } else {
                    stripFromLine(tail, depth + 1, hideCloseBtn, hideHotDiscuss);
                }
            }
            Object elemsObj = sduiLineGetElements.invoke(line);
            if (elemsObj instanceof List<?> elems && !elems.isEmpty()) {
                ArrayList<Object> kept = null;
                for (int i = 0; i < elems.size(); i++) {
                    Object child = elems.get(i);
                    boolean removeClose = hideCloseBtn && isFeedbackSubtree(child, 0);
                    boolean removeDiscuss = !removeClose && hideHotDiscuss && isHotDiscussionSubtree(child);
                    if (removeClose || removeDiscuss) {
                        try {
                            sduiElementSetVisible.invoke(child, false);
                        } catch (Throwable ignored) {
                        }
                        if (kept == null) {
                            kept = new ArrayList<>(elems.size());
                            for (int j = 0; j < i; j++) {
                                kept.add(elems.get(j));
                            }
                        }
                        if (removeDiscuss && !kept.isEmpty() && isSpacerElement(kept.get(kept.size() - 1))) {
                            kept.remove(kept.size() - 1);
                        }
                    } else {
                        stripFromLine(child, depth + 1, hideCloseBtn, hideHotDiscuss);
                        if (kept != null) {
                            kept.add(child);
                        }
                    }
                }
                if (kept != null) {
                    sduiLineSetElements.invoke(line, kept);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    static void sanitizeSduiCard(Object card) {
        sanitizeSduiCard(card, true, true);
    }

    static void sanitizeSduiCard(Object card, boolean hideCloseBtn, boolean hideHotDiscuss) {
        if (card == null || (!hideCloseBtn && !hideHotDiscuss)
                || sduiCardGetElements == null || sduiCardSetElements == null) {
            return;
        }
        try {
            Object elemsObj = sduiCardGetElements.invoke(card);
            if (!(elemsObj instanceof List<?> elems) || elems.isEmpty()) {
                return;
            }
            ArrayList<Object> kept = new ArrayList<>(elems.size());
            boolean modified = false;
            for (int i = 0; i < elems.size(); i++) {
                Object el = elems.get(i);
                if (el == null) {
                    continue;
                }
                if (hideCloseBtn && isFeedbackSubtree(el, 0)) {
                    try {
                        sduiElementSetVisible.invoke(el, false);
                    } catch (Throwable ignored) {
                    }
                    modified = true;
                    continue;
                }
                // Check bottom-row "🔥 xxx 人正在热议 >" pill (never touches title/body TextElements)
                if (hideHotDiscuss && i >= 2 && (SduiTextElement == null || !SduiTextElement.isInstance(el))) {
                    StringBuilder sb = new StringBuilder();
                    collectElementText(el, sb, 0);
                    if (isHotDiscussionBannerText(sb.toString())) {
                        try {
                            sduiElementSetVisible.invoke(el, false);
                        } catch (Throwable ignored) {
                        }
                        if (!kept.isEmpty() && isSpacerElement(kept.get(kept.size() - 1))) {
                            kept.remove(kept.size() - 1);
                        }
                        modified = true;
                        continue;
                    }
                }
                stripFromLine(el, 0, hideCloseBtn, hideHotDiscuss);
                kept.add(el);
            }
            if (modified) {
                sduiCardSetElements.invoke(card, kept);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void collapseFocusView(View view) {
        view.setVisibility(View.GONE);
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null) {
            lp.height = 0;
            view.setLayoutParams(lp);
        }
        ViewParent parent = view.getParent();
        if (parent instanceof ViewGroup vg && vg.getChildCount() <= 1) {
            vg.setVisibility(View.GONE);
            ViewGroup.LayoutParams plp = vg.getLayoutParams();
            if (plp != null) {
                plp.height = 0;
                vg.setLayoutParams(plp);
            }
        }
    }

    private static boolean isCommercialFeedItem(Object item) {
        if (item == null) {
            return false;
        }
        if (CustomFilter.isCommercialSduiCard(item) || CustomFilter.isCommercialApiTemplateRoot(item)) {
            return true;
        }
        try {
            if (TemplateRoot != null && TemplateRoot.isInstance(item)) {
                if (TemplateRoot_promotionExtra != null && TemplateRoot_promotionExtra.get(item) != null) {
                    return true;
                }
                if (TemplateRoot_brandPromotionExtra != null && TemplateRoot_brandPromotionExtra.get(item) != null) {
                    return true;
                }
            }
            if (RankFeed != null && RankFeed.isInstance(item)) {
                if (RankFeed_promotionExtra != null && RankFeed_promotionExtra.get(item) != null) {
                    return true;
                }
                if (RankFeed_promotionExtraStr != null) {
                    Object raw = RankFeed_promotionExtraStr.get(item);
                    if (raw instanceof String s && CustomFilter.isCommercialPromotion(s)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void removeFeedAdItems(List<?> list) {
        boolean removeHardAd = Helper.prefs != null && Helper.prefs.getBoolean("switch_feedad", true);
        boolean hideTopHot = removeHardAd && Helper.prefs.getBoolean("switch_feedtophot", false);
        boolean removeZhiPlus = Helper.prefs != null && Helper.prefs.getBoolean("switch_zhiplus_softad", false);
        for (int i = list.size() - 1; i >= 0; i--) {
            Object item = list.get(i);
            if (item == null) {
                continue;
            }
            boolean isHardAd = removeHardAd && (FeedAdvert.isInstance(item)
                    || (HeaderAd != null && HeaderAd.isInstance(item))
                    || (RecommendBannerInfos != null && RecommendBannerInfos.isInstance(item))
                    || (BusinessCardData != null && BusinessCardData.isInstance(item))
                    || (RecommendFeedbackCardData != null && RecommendFeedbackCardData.isInstance(item))
                    || (hideTopHot && FeedTopHot != null && FeedTopHot.isInstance(item)));
            if (isHardAd || (removeZhiPlus && isCommercialFeedItem(item))) {
                list.remove(i);
            }
        }
    }
}
