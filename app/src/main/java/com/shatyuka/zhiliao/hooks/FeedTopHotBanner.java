package com.shatyuka.zhiliao.hooks;

import android.view.View;
import android.view.ViewGroup;

import com.shatyuka.zhiliao.Helper;

import java.lang.reflect.Field;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

public class FeedTopHotBanner implements IHook {
    static Class<?> feedTopHotAutoJacksonDeserializer;
    static Class<?> templateHeaderHolder;
    static Field viewHolderItemView;

    @Override
    public String getName() {
        return "隐藏推荐页置顶热门";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        feedTopHotAutoJacksonDeserializer = null;
        templateHeaderHolder = null;
        viewHolderItemView = null;
        try {
            feedTopHotAutoJacksonDeserializer = classLoader.loadClass("com.zhihu.android.api.model.FeedTopHotAutoJacksonDeserializer");
        } catch (ClassNotFoundException ignore) {
        }
        try {
            templateHeaderHolder = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.template.optimal.TemplateHeaderHolder");
            Class<?> viewHolder = classLoader.loadClass("androidx.recyclerview.widget.RecyclerView$ViewHolder");
            viewHolderItemView = viewHolder.getField("itemView");
        } catch (ClassNotFoundException | NoSuchFieldException ignore) {
        }
    }

    @Override
    public void hook() throws Throwable {
        if (feedTopHotAutoJacksonDeserializer != null) {
            XposedBridge.hookAllMethods(feedTopHotAutoJacksonDeserializer, "deserialize", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (feedTopHotAutoJacksonDeserializer.isInstance(param.thisObject)
                            && Helper.prefs.getBoolean("switch_mainswitch", false)
                            && Helper.prefs.getBoolean("switch_feedtophot", false)) {
                        param.setResult(null);
                    }
                }
            });
        }
        if (templateHeaderHolder != null && viewHolderItemView != null) {
            XC_MethodHook hideHeader = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null
                            || !Helper.prefs.getBoolean("switch_mainswitch", false)
                            || !Helper.prefs.getBoolean("switch_feedtophot", false)) {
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
            XposedBridge.hookAllConstructors(templateHeaderHolder, hideHeader);
            XposedBridge.hookAllMethods(templateHeaderHolder, "onBindData", hideHeader);
        }
    }
}
