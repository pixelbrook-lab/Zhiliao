package com.shatyuka.zhiliao.hooks;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import com.shatyuka.zhiliao.Helper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;
import com.shatyuka.zhiliao.xposed.XposedHelpers;

public class FeedAd implements IHook {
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
    static Class<?> AdFocusData;
    static Class<?> AdFocusDataDeserializer;
    static Class<?> AdFocusView;
    static Field AdFocusData_adJson;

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
        AdFocusData = null;
        AdFocusDataDeserializer = null;
        AdFocusView = null;
        AdFocusData_adJson = null;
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

        FeedList_data = classLoader.loadClass("com.zhihu.android.api.model.FeedList").getField("data");
    }

    @Override
    public void hook() throws Throwable {
        XposedBridge.hookAllMethods(BasePagingFragment, "postRefreshSucceed", new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_feedad", true)) {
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
                if (Helper.prefs.getBoolean("switch_mainswitch", false) && Helper.prefs.getBoolean("switch_feedad", true)) {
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
                            || !Helper.prefs.getBoolean("switch_feedad", true)) {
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
                            || !Helper.prefs.getBoolean("switch_feedad", true)) {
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
                                    && Helper.prefs.getBoolean("switch_feedad", true)) {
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

    private static void removeFeedAdItems(List<?> list) {
        boolean hideTopHot = Helper.prefs != null && Helper.prefs.getBoolean("switch_feedtophot", false);
        for (int i = list.size() - 1; i >= 0; i--) {
            Object item = list.get(i);
            if (item == null) {
                continue;
            }
            if (FeedAdvert.isInstance(item)
                    || (HeaderAd != null && HeaderAd.isInstance(item))
                    || (RecommendBannerInfos != null && RecommendBannerInfos.isInstance(item))
                    || (BusinessCardData != null && BusinessCardData.isInstance(item))
                    || (RecommendFeedbackCardData != null && RecommendFeedbackCardData.isInstance(item))
                    || (hideTopHot && FeedTopHot != null && FeedTopHot.isInstance(item))) {
                list.remove(i);
            }
        }
    }
}
