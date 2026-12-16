package com.shatyuka.zhiliao.hooks;

import android.view.View;
import android.view.ViewGroup;

import com.shatyuka.zhiliao.Helper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

public class HeadZoneBanner implements IHook {
    static Class<?> feedsHotListFragment2;
    static Class<?> hotTopicClass;
    static Class<?> billboardEntryListClass;
    static Class<?> billboardLanternListClass;
    static Class<?> rankFeedClass;
    static Class<?> rankFeedContentClass;
    static Class<?> rankFeedContentDeserializer;
    static Class<?> rankFeedViewTotalHolderNew;
    static Class<?> topHotTopicViewHolder;
    static Class<?> hotTopicViewHolder;
    static Class<?> hotListHeadHolder;
    static Class<?> billbordActivityVH;
    static Class<?> hotHeadLineHolder;

    static Field head_zone;
    static Field headZones;
    static Field rankFeedListData;
    static Field rankFeedTarget;
    static Field rankFeedContentHotEvent;
    static Field rankFeedContentVoteArea;
    static Field viewHolderItemView;
    static Method hotTopicGetDisplayTopics;

    @Override
    public String getName() {
        return "隐藏热榜顶部置顶";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        feedsHotListFragment2 = null;
        hotTopicClass = null;
        billboardEntryListClass = null;
        billboardLanternListClass = null;
        rankFeedClass = null;
        rankFeedContentClass = null;
        rankFeedContentDeserializer = null;
        rankFeedViewTotalHolderNew = null;
        topHotTopicViewHolder = null;
        hotTopicViewHolder = null;
        hotListHeadHolder = null;
        billbordActivityVH = null;
        hotHeadLineHolder = null;
        head_zone = null;
        headZones = null;
        rankFeedListData = null;
        rankFeedTarget = null;
        rankFeedContentHotEvent = null;
        rankFeedContentVoteArea = null;
        viewHolderItemView = null;
        hotTopicGetDisplayTopics = null;

        try {
            Class<?> rankFeedList = classLoader.loadClass("com.zhihu.android.api.model.RankFeedList");
            head_zone = rankFeedList.getDeclaredField("head_zone");
            head_zone.setAccessible(true);
            try {
                headZones = rankFeedList.getDeclaredField("headZones");
                headZones.setAccessible(true);
            } catch (NoSuchFieldException ignored) {
            }
            try {
                rankFeedListData = rankFeedList.getField("data");
                rankFeedListData.setAccessible(true);
            } catch (NoSuchFieldException ignored) {
            }
            feedsHotListFragment2 = classLoader.loadClass("com.zhihu.android.app.feed.ui.fragment.FeedsHotListFragment2");
        } catch (ClassNotFoundException | NoSuchFieldException ignore) {
        }

        try {
            hotTopicClass = classLoader.loadClass("com.zhihu.android.api.model.HotTopic");
            hotTopicGetDisplayTopics = hotTopicClass.getDeclaredMethod("getDisplayTopics");
        } catch (ClassNotFoundException | NoSuchMethodException ignored) {
        }
        try {
            billboardEntryListClass = classLoader.loadClass("com.zhihu.android.api.model.BillboardEntryList");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            billboardLanternListClass = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.hot.model.BillboardLanternList");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            rankFeedClass = classLoader.loadClass("com.zhihu.android.api.model.RankFeed");
            rankFeedTarget = rankFeedClass.getField("target");
            rankFeedTarget.setAccessible(true);
            rankFeedContentClass = classLoader.loadClass("com.zhihu.android.api.model.RankFeedContent");
            try {
                rankFeedContentHotEvent = rankFeedContentClass.getField("hotEvent");
                rankFeedContentHotEvent.setAccessible(true);
            } catch (NoSuchFieldException ignored) {
            }
            try {
                rankFeedContentVoteArea = rankFeedContentClass.getField("voteArea");
                rankFeedContentVoteArea.setAccessible(true);
            } catch (NoSuchFieldException ignored) {
            }
        } catch (ClassNotFoundException | NoSuchFieldException ignored) {
        }
        try {
            rankFeedContentDeserializer = classLoader.loadClass("com.zhihu.android.api.model.RankFeedContentAutoJacksonDeserializer");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            rankFeedViewTotalHolderNew = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.hot.RankFeedViewTotalHolderNew");
        } catch (ClassNotFoundException ignored) {
        }

        try {
            Class<?> viewHolder = classLoader.loadClass("androidx.recyclerview.widget.RecyclerView$ViewHolder");
            viewHolderItemView = viewHolder.getField("itemView");
        } catch (ClassNotFoundException | NoSuchFieldException ignored) {
        }

        try {
            topHotTopicViewHolder = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.hot.TopHotTopicViewHolder");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            hotTopicViewHolder = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.hot.HotTopicViewHolder");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            hotListHeadHolder = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.hot.HotListHeadHolder");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            billbordActivityVH = classLoader.loadClass("com.zhihu.android.app.feed.ui2.hot.BillbordActivityVH");
        } catch (ClassNotFoundException ignored) {
        }
        try {
            hotHeadLineHolder = classLoader.loadClass("com.zhihu.android.app.feed.ui.holder.hot.HotHeadLineHolder");
        } catch (ClassNotFoundException ignored) {
        }
    }

    private static void sanitizeRankFeedContent(Object content, boolean hideHotDiscuss, boolean hideVoteCard) {
        if (content == null || rankFeedContentClass == null || !rankFeedContentClass.isInstance(content)) {
            return;
        }
        if (hideHotDiscuss && rankFeedContentHotEvent != null) {
            try {
                rankFeedContentHotEvent.set(content, null);
            } catch (Throwable ignored) {
            }
        }
        if (hideVoteCard && rankFeedContentVoteArea != null) {
            try {
                rankFeedContentVoteArea.set(content, null);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void sanitizeRankFeedItem(Object item, boolean hideHotDiscuss, boolean hideVoteCard) {
        if (item == null || (!hideHotDiscuss && !hideVoteCard)
                || rankFeedClass == null || rankFeedTarget == null) {
            return;
        }
        if (rankFeedClass.isInstance(item)) {
            try {
                sanitizeRankFeedContent(rankFeedTarget.get(item), hideHotDiscuss, hideVoteCard);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void stripHeadEntries(List<?> list, boolean hideTopClutter, boolean hideHotDiscuss, boolean hideVoteCard) {
        if (list == null) {
            return;
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            Object item = list.get(i);
            if (item == null) {
                continue;
            }
            if (hideTopClutter
                    && ((billboardEntryListClass != null && billboardEntryListClass.isInstance(item))
                            || (billboardLanternListClass != null && billboardLanternListClass.isInstance(item))
                            || (hotTopicClass != null && hotTopicClass.isInstance(item)))) {
                list.remove(i);
            } else if (hideHotDiscuss || hideVoteCard) {
                sanitizeRankFeedItem(item, hideHotDiscuss, hideVoteCard);
            }
        }
    }

    @Override
    public void hook() throws Throwable {
        if (feedsHotListFragment2 != null && head_zone != null) {
            XposedBridge.hookAllMethods(feedsHotListFragment2, "postRefreshSucceed", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws IllegalAccessException {
                    if (Helper.prefs.getBoolean("switch_mainswitch", false)
                            && param.args.length > 0
                            && head_zone.getDeclaringClass().isInstance(param.args[0])) {
                        boolean hideTopClutter = Helper.prefs.getBoolean("switch_hot_top_clutter", true);
                        boolean hideHotDiscuss = Helper.prefs.getBoolean("switch_hot_discussion_pill", true);
                        boolean hideVoteCard = Helper.prefs.getBoolean("switch_hot_vote_card", true);
                        if (hideTopClutter) {
                            head_zone.set(param.args[0], null);
                        }
                        if (headZones != null && (hideTopClutter || hideHotDiscuss || hideVoteCard)) {
                            Object hz = headZones.get(param.args[0]);
                            if (hz instanceof List<?>) {
                                stripHeadEntries((List<?>) hz, hideTopClutter, hideHotDiscuss, hideVoteCard);
                            }
                        }
                        if (rankFeedListData != null && (hideTopClutter || hideHotDiscuss || hideVoteCard)) {
                            Object data = rankFeedListData.get(param.args[0]);
                            if (data instanceof List<?>) {
                                stripHeadEntries((List<?>) data, hideTopClutter, hideHotDiscuss, hideVoteCard);
                            }
                        }
                    }
                }
            });
        }

        // Hide the horizontal "#话题 xxx 万热度" strip on top of the Hot List while preserving the rest of the list
        if (hotTopicGetDisplayTopics != null) {
            XposedBridge.hookMethod(hotTopicGetDisplayTopics, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs != null
                            && Helper.prefs.getBoolean("switch_mainswitch", false)
                            && Helper.prefs.getBoolean("switch_hot_top_clutter", true)) {
                        param.setResult(Collections.emptyList());
                    }
                }
            });
        }

        if (billboardEntryListClass != null) {
            XposedBridge.hookAllMethods(billboardEntryListClass, "getData", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs != null
                            && Helper.prefs.getBoolean("switch_mainswitch", false)
                            && Helper.prefs.getBoolean("switch_hot_top_clutter", true)) {
                        param.setResult(Collections.emptyList());
                    }
                }
            });
        }

        // Hide per-item "🔥 xxx 人正在热议 >" pills (hotEvent) and PK vote cards (voteArea) inside Hot List entries
        if (rankFeedContentDeserializer != null && rankFeedContentClass != null
                && (rankFeedContentHotEvent != null || rankFeedContentVoteArea != null)) {
            XposedBridge.hookAllMethods(rankFeedContentDeserializer, "deserialize", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null || !Helper.prefs.getBoolean("switch_mainswitch", false)) {
                        return;
                    }
                    boolean hideHotDiscuss = Helper.prefs.getBoolean("switch_hot_discussion_pill", true);
                    boolean hideVoteCard = Helper.prefs.getBoolean("switch_hot_vote_card", true);
                    if (hideHotDiscuss || hideVoteCard) {
                        sanitizeRankFeedContent(param.getResult(), hideHotDiscuss, hideVoteCard);
                    }
                }
            });
        }
        if (rankFeedViewTotalHolderNew != null) {
            XposedBridge.hookAllMethods(rankFeedViewTotalHolderNew, "onBindData", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null || !Helper.prefs.getBoolean("switch_mainswitch", false)) {
                        return;
                    }
                    boolean hideHotDiscuss = Helper.prefs.getBoolean("switch_hot_discussion_pill", true);
                    boolean hideVoteCard = Helper.prefs.getBoolean("switch_hot_vote_card", true);
                    if ((hideHotDiscuss || hideVoteCard) && param.args.length > 0) {
                        sanitizeRankFeedItem(param.args[0], hideHotDiscuss, hideVoteCard);
                    }
                }
            });
        }

        if (viewHolderItemView != null) {
            XC_MethodHook collapseHolder = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (Helper.prefs == null
                            || !Helper.prefs.getBoolean("switch_mainswitch", false)
                            || !Helper.prefs.getBoolean("switch_hot_top_clutter", true)) {
                        return;
                    }
                    try {
                        Object itemView = viewHolderItemView.get(param.thisObject);
                        if (itemView instanceof View view) {
                            collapseView(view);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            };
            if (topHotTopicViewHolder != null) {
                XposedBridge.hookAllConstructors(topHotTopicViewHolder, collapseHolder);
                XposedBridge.hookAllMethods(topHotTopicViewHolder, "onBindData", collapseHolder);
            }
            if (hotTopicViewHolder != null) {
                XposedBridge.hookAllConstructors(hotTopicViewHolder, collapseHolder);
                XposedBridge.hookAllMethods(hotTopicViewHolder, "onBindData", collapseHolder);
            }
            if (hotListHeadHolder != null) {
                XposedBridge.hookAllConstructors(hotListHeadHolder, collapseHolder);
                XposedBridge.hookAllMethods(hotListHeadHolder, "onBindData", collapseHolder);
            }
            if (billbordActivityVH != null) {
                XposedBridge.hookAllConstructors(billbordActivityVH, collapseHolder);
                XposedBridge.hookAllMethods(billbordActivityVH, "onBindData", collapseHolder);
            }
            if (hotHeadLineHolder != null) {
                XposedBridge.hookAllConstructors(hotHeadLineHolder, collapseHolder);
                XposedBridge.hookAllMethods(hotHeadLineHolder, "onBindData", collapseHolder);
            }
        }
    }

    private static void collapseView(View view) {
        view.setVisibility(View.GONE);
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null) {
            lp.height = 0;
            view.setLayoutParams(lp);
        }
    }
}
