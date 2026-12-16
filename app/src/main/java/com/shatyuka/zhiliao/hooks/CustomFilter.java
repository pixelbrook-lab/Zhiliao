package com.shatyuka.zhiliao.hooks;

import com.shatyuka.zhiliao.Helper;

import java.lang.reflect.Field;
import java.util.List;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

public class CustomFilter implements IHook {
    static Class<?> InnerDeserializer;
    static Class<?> ApiTemplateRoot;
    static Class<?> ApiFeedCard;
    static Class<?> MarketCard;
    static Class<?> ApiFeedContent;
    static Class<?> ApiText;
    static Class<?> ApiLine;
    static Class<?> ApiElement;
    static Class<?> Card;
    static Class<?> TextElement;
    static Class<?> Line;
    static Class<?> Avatar;
    static Class<?> Video;

    static Field ApiTemplateRoot_extra;
    static Field ApiTemplateRoot_common_card;
    static Field ApiTemplateRoot_promotionExtra;
    static Field ApiTemplateRoot_brandPromotionExtra;
    static Field ApiFeedCard_feed_content;
    static Field ApiFeedContent_title;
    static Field ApiFeedContent_content;
    static Field ApiFeedContent_sourceLine;
    static Field ApiFeedContent_video;
    static Field ApiText_panel_text;
    static Field ApiLine_elements;
    static Field ApiElement_text;
    static Field Card_elements;
    static Field Card_extra;
    static Field Card_Extra_contentType;
    static Field Card_Extra_promotion;
    static Field Element_id;
    static Field Line_elements;
    static Field TextElement_text;

    private static final java.util.regex.Pattern NON_EMPTY_SIGN_PATTERN =
            java.util.regex.Pattern.compile("\"sign\"\\s*:\\s*\"[^\"]+\"");

    @Override
    public String getName() {
        return "自定义过滤";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        InnerDeserializer = classLoader.loadClass("com.zhihu.android.api.util.ZHObjectRegistryCenter$InnerDeserializer");
        ApiTemplateRoot = classLoader.loadClass("com.zhihu.android.api.model.template.api.ApiTemplateRoot");
        ApiFeedCard = classLoader.loadClass("com.zhihu.android.api.model.template.api.ApiFeedCard");
        MarketCard = classLoader.loadClass("com.zhihu.android.api.model.MarketCard");
        ApiFeedContent = classLoader.loadClass("com.zhihu.android.api.model.template.api.ApiFeedContent");
        ApiText = classLoader.loadClass("com.zhihu.android.api.model.template.api.ApiText");
        ApiLine = classLoader.loadClass("com.zhihu.android.api.model.template.api.ApiLine");
        ApiElement = classLoader.loadClass("com.zhihu.android.api.model.template.api.ApiElement");
        Card = null;
        Card_Extra_promotion = null;
        ApiTemplateRoot_promotionExtra = null;
        ApiTemplateRoot_brandPromotionExtra = null;
        try {
            Card = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Card");
        } catch (ClassNotFoundException ignored) {
        }
        if (Card != null) {
            Card_elements = Card.getDeclaredField("elements");
            Card_elements.setAccessible(true);
            Card_extra = Card.getDeclaredField("extra");
            Card_extra.setAccessible(true);
            Card_Extra_contentType = Card_extra.getType().getDeclaredField("contentType");
            Card_Extra_contentType.setAccessible(true);
            try {
                Card_Extra_promotion = Card_extra.getType().getDeclaredField("promotion");
                Card_Extra_promotion.setAccessible(true);
            } catch (NoSuchFieldException ignored) {
            }

            Class<?> Element = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Element");
            Element_id = Element.getDeclaredField("id");
            Element_id.setAccessible(true);
            TextElement = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.TextElement");
            TextElement_text = TextElement.getDeclaredField("text");
            TextElement_text.setAccessible(true);
            Line = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Line");
            Line_elements = Line.getDeclaredField("elements");
            Line_elements.setAccessible(true);
            Avatar = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Avatar");
            Video = classLoader.loadClass("com.zhihu.android.ui.shared.sdui.model.Video");
        }

        ApiTemplateRoot_extra = ApiTemplateRoot.getField("extra");
        ApiTemplateRoot_common_card = ApiTemplateRoot.getField("common_card");
        try {
            ApiTemplateRoot_promotionExtra = ApiTemplateRoot.getField("promotionExtra");
        } catch (NoSuchFieldException ignored) {
        }
        try {
            ApiTemplateRoot_brandPromotionExtra = ApiTemplateRoot.getField("brandPromotionExtra");
        } catch (NoSuchFieldException ignored) {
        }
        ApiFeedCard_feed_content = ApiFeedCard.getField("feed_content");
        ApiFeedContent_title = ApiFeedContent.getField("title");
        ApiFeedContent_content = ApiFeedContent.getField("content");
        ApiFeedContent_sourceLine = ApiFeedContent.getField("sourceLine");
        ApiFeedContent_video = ApiFeedContent.getField("video");
        ApiText_panel_text = ApiText.getField("panel_text");
        ApiLine_elements = ApiLine.getField("elements");
        ApiElement_text = ApiElement.getField("text");
    }

    @Override
    public void hook() throws Throwable {
        XposedBridge.hookAllMethods(InnerDeserializer, "deserialize", new XC_MethodHook() {
            @SuppressWarnings("rawtypes")
            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                if (Helper.prefs.getBoolean("switch_mainswitch", false)) {
                    Object result = param.getResult();
                    if (result == null)
                        return;
                    Class<?> resultClass = result.getClass();
                    if (result != null) {
                        if (resultClass == ApiTemplateRoot) {
                            if (Helper.prefs.getBoolean("switch_zhiplus_softad", false)
                                    && isCommercialApiTemplateRoot(result)) {
                                param.setResult(null);
                                return;
                            }
                            Object extra = ApiTemplateRoot_extra.get(result);
                            String type = (extra != null && Helper.DataUnique_type != null)
                                    ? (String) Helper.DataUnique_type.get(extra) : null;
                            boolean hasVideo = false;
                            String title = "";
                            String author = "";
                            String content = "";
                            Object commonCard = ApiTemplateRoot_common_card.get(result);
                            Object feed_content = commonCard != null ? ApiFeedCard_feed_content.get(commonCard) : null;
                            if (feed_content != null) {
                                hasVideo = ApiFeedContent_video.get(feed_content) != null;

                                Object titleObj = ApiFeedContent_title.get(feed_content);
                                if (titleObj != null) {
                                    title = (String) ApiText_panel_text.get(titleObj);
                                }

                                Object sourceLine = ApiFeedContent_sourceLine.get(feed_content);
                                List elements = sourceLine != null ? (List) ApiLine_elements.get(sourceLine) : null;
                                if (elements != null && elements.size() > 1 && elements.get(1) != null) {
                                    Object elemText = ApiElement_text.get(elements.get(1));
                                    if (elemText != null) {
                                        author = (String) ApiText_panel_text.get(elemText);
                                    }
                                }

                                Object contentObj = ApiFeedContent_content.get(feed_content);
                                if (contentObj != null) {
                                    content = (String) ApiText_panel_text.get(contentObj);
                                }
                            }

                            if (filter(type, hasVideo, title, author, content)) {
                                param.setResult(null);
                            }
                        } else if (resultClass == Card) {
                            if (Helper.prefs.getBoolean("switch_zhiplus_softad", false)
                                    && isCommercialSduiCard(result)) {
                                param.setResult(null);
                                return;
                            }
                            Object extra = Card_extra.get(result);
                            String type = extra != null ? (String) Card_Extra_contentType.get(extra) : null;
                            boolean hasVideo = false;
                            String title = null;
                            String author = null;
                            String content = null;
                            List<?> elements = (List<?>) Card_elements.get(result);
                            if (elements != null) {
                                for (Object element : elements) {
                                    if (element == null) {
                                        continue;
                                    }
                                    String id = (String) Element_id.get(element);
                                    if (id == null) {
                                        continue;
                                    }
                                    if (title == null && author == null && id.equals("Text")) {
                                        title = readElementText(element);
                                        continue;
                                    }
                                    if (author == null && content == null && element.getClass() == Line && id.equals("0")) {
                                        List<?> lineElements = (List<?>) Line_elements.get(element);
                                        if (lineElements != null && !lineElements.isEmpty()) {
                                            Object avatarElement = lineElements.get(0);
                                            if (avatarElement != null && avatarElement.getClass() == Avatar) {
                                                for (Object lineElement : lineElements) {
                                                    if (lineElement != null && lineElement.getClass() == TextElement) {
                                                        author = (String) TextElement_text.get(lineElement);
                                                        break;
                                                    }
                                                }
                                                continue;
                                            }
                                        }
                                    }
                                    if (content == null && id.endsWith("_summary")) {
                                        content = readElementText(element);
                                    }
                                    if (element.getClass() == Video) {
                                        hasVideo = true;
                                    }
                                }
                            }

                            if (filter(type, hasVideo, title, author, content)) {
                                param.setResult(null);
                            }
                        } else if (resultClass == MarketCard) {
                            if (Helper.prefs.getBoolean("switch_marketcard", false)) {
                                param.setResult(null);
                            }
                        }
                    }
                }
            }
        });
    }

    /**
     * SDUI may return TextElement or HtmlTextElement for the same logical slot.
     * Never apply a Field declared by TextElement to an unrelated element class.
     */
    private static String readElementText(Object element) {
        if (element == null) {
            return null;
        }
        try {
            if (TextElement.isInstance(element)) {
                return (String) TextElement_text.get(element);
            }
            for (String fieldName : new String[]{"text", "html"}) {
                Class<?> type = element.getClass();
                while (type != null) {
                    try {
                        Field field = type.getDeclaredField(fieldName);
                        field.setAccessible(true);
                        Object value = field.get(element);
                        return value instanceof String ? (String) value : null;
                    } catch (NoSuchFieldException ignored) {
                        type = type.getSuperclass();
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Unknown server-side element variants must not break feed deserialization.
        }
        return null;
    }
    private boolean filter(String type, boolean hasVideo, String title, String author, String content) {
        if (Helper.prefs.getBoolean("switch_video", false) && ("zvideo".equals(type) || "drama".equals(type) || hasVideo)) {
            return true;
        }
        if (Helper.prefs.getBoolean("switch_removearticle", false) && ("article".equals(type) || "Post".equals(type))) {
            return true;
        }
        if (Helper.prefs.getBoolean("switch_pin", false) && "pin".equals(type)) {
            return true;
        }
        if (Helper.prefs.getBoolean("switch_feedad", true) && "SvipActivity".equals(type)) {
            return true;
        }

        if (Helper.regex_title != null && title != null && Helper.regex_title.matcher(title).find()) {
            return true;
        }
        if (Helper.regex_author != null && author != null && Helper.regex_author.matcher(author).find()) {
            return true;
        }
        if (Helper.regex_content != null && content != null && Helper.regex_content.matcher(content).find()) {
            return true;
        }

        return false;
    }

    /**
     * Identifies paid Zhi+ / commercial promotion payloads attached to disguised feed cards.
     * Matches server-issued billing/tracking credentials (Plutus AdReaper callbacks, ad-track/zplus_log,
     * bid+pctr auction params, tracking arrays, or non-empty AdPromotionExtra.sign).
     */
    static boolean isCommercialPromotion(String raw) {
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        if (trimmed.length() < 4 || "{}".equals(trimmed) || "null".equalsIgnoreCase(trimmed)) {
            return false;
        }
        if (trimmed.contains("plutus_adreaper")
                || trimmed.contains("ad-track")
                || trimmed.contains("zplus_log")
                || trimmed.contains("miaozhen")
                || trimmed.contains("reachmax")
                || trimmed.contains("impression_tracks")
                || trimmed.contains("click_tracks")
                || trimmed.contains("conversion_tracks")
                || trimmed.contains("view_tracks")
                || trimmed.contains("view_x_tracks")
                || trimmed.contains("view_r_tracks")) {
            return true;
        }
        if (trimmed.contains("bid=") && trimmed.contains("pctr=")) {
            return true;
        }
        if (trimmed.contains("\"is_card\":true")
                && (trimmed.contains("topstory_info") || trimmed.contains("plugcb="))) {
            return true;
        }
        return NON_EMPTY_SIGN_PATTERN.matcher(trimmed).find();
    }

    static boolean isCommercialSduiCard(Object card) {
        if (card == null || Card == null || !Card.isInstance(card)
                || Card_extra == null || Card_Extra_promotion == null) {
            return false;
        }
        try {
            Object extra = Card_extra.get(card);
            if (extra == null) {
                return false;
            }
            Object promotion = Card_Extra_promotion.get(extra);
            return promotion instanceof String && isCommercialPromotion((String) promotion);
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean isCommercialApiTemplateRoot(Object root) {
        if (root == null || ApiTemplateRoot == null || !ApiTemplateRoot.isInstance(root)) {
            return false;
        }
        try {
            if (ApiTemplateRoot_promotionExtra != null) {
                Object promo = ApiTemplateRoot_promotionExtra.get(root);
                if (promo instanceof String && isCommercialPromotion((String) promo)) {
                    return true;
                }
            }
            if (ApiTemplateRoot_brandPromotionExtra != null) {
                Object brand = ApiTemplateRoot_brandPromotionExtra.get(root);
                if (brand instanceof String && isCommercialPromotion((String) brand)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
