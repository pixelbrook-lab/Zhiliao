package com.shatyuka.zhiliao.hooks;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPInputStream;

/**
 * Shared OneRN / React Native HTTP response sanitizer.
 *
 * Primary path hooks {@code NetworkingModule}'s {@code okhttp3.Callback.onResponse(Call, Response)}
 * so every RN response mode (text, blob via BlobModule, base64, incremental) and gzip-encoded
 * payload is sanitized consistently before JS receives it.
 *
 * Secondary path retains hooks on {@code ResponseUtil} ({@code com.facebook.react.modules.network.m})
 * as a defensive text-level fallback.
 */
final class RnResponseSanitizer {
    static final String ATMOSPHERE_FIELD = "atmosphere_voting_config";
    static final String SEARCH_PENDANT_FIELD = "pendant";

    // Primary OkHttp-level RN callback hooks (covers text + blob + incremental + gzip)
    static Class<?> RnNetworkingCallbackClass;
    static Method rnCallbackOnResponseMethod;
    static Method okResponseCodeMethod;
    static Method okResponseRequestMethod;
    static Method okRequestUrlMethod;
    static Method okResponseHeaderMethod;
    static Method okResponseBodyMethod;
    static Method okResponseNewBuilderMethod;
    static Method okResponseBodyContentTypeMethod;
    static Method okResponseBodyBytesMethod;
    static Method okResponseBodyCreateBytesMethod;
    static Method okResponseBuilderRemoveHeaderMethod;
    static Method okResponseBuilderBodyMethod;
    static Method okResponseBuilderBuildMethod;

    // Secondary ResponseUtil text hooks
    static Class<?> RnResponseUtilClass;
    static Method rnResponseHeadersMethod;
    static Method rnDataReceivedMethod;
    static Method rnIncrementalDataMethod;
    static Method rnCompleteMethod;

    private static final AtomicBoolean hooked = new AtomicBoolean(false);
    private static ClassLoader initializedClassLoader;
    private static final Set<Integer> trackedCommentRequestIds = ConcurrentHashMap.newKeySet();
    private static final Set<Integer> trackedSearchRequestIds = ConcurrentHashMap.newKeySet();
    private static final int MAX_TRACKED_REQUESTS = 256;

    private RnResponseSanitizer() {
    }

    static synchronized void resetForTest() {
        RnNetworkingCallbackClass = null;
        rnCallbackOnResponseMethod = null;
        okResponseCodeMethod = null;
        okResponseRequestMethod = null;
        okRequestUrlMethod = null;
        okResponseHeaderMethod = null;
        okResponseBodyMethod = null;
        okResponseNewBuilderMethod = null;
        okResponseBodyContentTypeMethod = null;
        okResponseBodyBytesMethod = null;
        okResponseBodyCreateBytesMethod = null;
        okResponseBuilderRemoveHeaderMethod = null;
        okResponseBuilderBodyMethod = null;
        okResponseBuilderBuildMethod = null;

        RnResponseUtilClass = null;
        rnResponseHeadersMethod = null;
        rnDataReceivedMethod = null;
        rnIncrementalDataMethod = null;
        rnCompleteMethod = null;

        hooked.set(false);
        initializedClassLoader = null;
        trackedCommentRequestIds.clear();
        trackedSearchRequestIds.clear();
    }

    static synchronized void init(ClassLoader classLoader) {
        if (initializedClassLoader == classLoader && RnNetworkingCallbackClass != null) {
            return;
        }
        if (initializedClassLoader != classLoader) {
            RnNetworkingCallbackClass = null;
            rnCallbackOnResponseMethod = null;
            okResponseCodeMethod = null;
            okResponseRequestMethod = null;
            okRequestUrlMethod = null;
            okResponseHeaderMethod = null;
            okResponseBodyMethod = null;
            okResponseNewBuilderMethod = null;
            okResponseBodyContentTypeMethod = null;
            okResponseBodyBytesMethod = null;
            okResponseBodyCreateBytesMethod = null;
            okResponseBuilderRemoveHeaderMethod = null;
            okResponseBuilderBodyMethod = null;
            okResponseBuilderBuildMethod = null;
            RnResponseUtilClass = null;
            rnResponseHeadersMethod = null;
            rnDataReceivedMethod = null;
            rnIncrementalDataMethod = null;
            rnCompleteMethod = null;
            initializedClassLoader = classLoader;
        }
        resolveNetworkingCallback(classLoader);
        resolveRnResponseUtil(classLoader);
    }

    private static void resolveNetworkingCallback(ClassLoader classLoader) {
        try {
            Class<?> okCallback = classLoader.loadClass("okhttp3.Callback");
            Class<?> okCall = classLoader.loadClass("okhttp3.Call");
            Class<?> okResponse = classLoader.loadClass("okhttp3.Response");
            Class<?> okResponseBuilder = classLoader.loadClass("okhttp3.Response$Builder");
            Class<?> okResponseBody = classLoader.loadClass("okhttp3.ResponseBody");
            Class<?> okMediaType = classLoader.loadClass("okhttp3.MediaType");
            Class<?> okRequest = classLoader.loadClass("okhttp3.Request");

            Class<?> networkingModule = classLoader.loadClass("com.facebook.react.modules.network.NetworkingModule");
            List<Class<?>> candidates = new ArrayList<>();
            try {
                for (Class<?> inner : networkingModule.getDeclaredClasses()) {
                    candidates.add(inner);
                }
            } catch (Throwable ignored) {
            }
            for (char c = 'a'; c <= 'h'; c++) {
                try {
                    Class<?> inner = classLoader.loadClass(
                            "com.facebook.react.modules.network.NetworkingModule$" + c);
                    if (!candidates.contains(inner)) {
                        candidates.add(inner);
                    }
                } catch (Throwable ignored) {
                }
            }

            Class<?> callbackClass = null;
            Method onResponse = null;
            for (Class<?> candidate : candidates) {
                if (!okCallback.isAssignableFrom(candidate)) {
                    continue;
                }
                try {
                    Method m = candidate.getDeclaredMethod("onResponse", okCall, okResponse);
                    if (!Modifier.isAbstract(m.getModifiers()) && !m.isSynthetic()) {
                        m.setAccessible(true);
                        callbackClass = candidate;
                        onResponse = m;
                        break;
                    }
                } catch (NoSuchMethodException ignored) {
                }
            }
            if (callbackClass == null || onResponse == null) {
                return;
            }

            Method codeM = okResponse.getMethod("code");
            Method requestM = okResponse.getMethod("request");
            Method urlM = okRequest.getMethod("url");
            Method headerM = okResponse.getMethod("header", String.class);
            Method bodyM = okResponse.getMethod("body");
            Method newBuilderM = okResponse.getMethod("newBuilder");
            Method contentTypeM = okResponseBody.getMethod("contentType");
            Method bytesM = okResponseBody.getMethod("bytes");
            Method createBytesM = okResponseBody.getMethod("create", okMediaType, byte[].class);
            Method removeHeaderM = okResponseBuilder.getMethod("removeHeader", String.class);
            Method builderBodyM = okResponseBuilder.getMethod("body", okResponseBody);
            Method buildM = okResponseBuilder.getMethod("build");

            RnNetworkingCallbackClass = callbackClass;
            rnCallbackOnResponseMethod = onResponse;
            okResponseCodeMethod = codeM;
            okResponseRequestMethod = requestM;
            okRequestUrlMethod = urlM;
            okResponseHeaderMethod = headerM;
            okResponseBodyMethod = bodyM;
            okResponseNewBuilderMethod = newBuilderM;
            okResponseBodyContentTypeMethod = contentTypeM;
            okResponseBodyBytesMethod = bytesM;
            okResponseBodyCreateBytesMethod = createBytesM;
            okResponseBuilderRemoveHeaderMethod = removeHeaderM;
            okResponseBuilderBodyMethod = builderBodyM;
            okResponseBuilderBuildMethod = buildM;
        } catch (Throwable ignored) {
        }
    }

    private static void resolveRnResponseUtil(ClassLoader classLoader) {
        try {
            Class<?> reactAppContext = classLoader.loadClass("com.facebook.react.bridge.ReactApplicationContext");
            Class<?> writableMap = classLoader.loadClass("com.facebook.react.bridge.WritableMap");

            List<String> candidates = new ArrayList<>();
            candidates.add("com.facebook.react.modules.network.ResponseUtil");
            candidates.add("com.facebook.react.modules.network.m");
            for (char c = 'a'; c <= 'z'; c++) {
                String name = "com.facebook.react.modules.network." + c;
                if (!candidates.contains(name)) {
                    candidates.add(name);
                }
            }

            for (String candidateName : candidates) {
                try {
                    Class<?> cls = classLoader.loadClass(candidateName);
                    Method headersM = null;
                    Method dataM = null;
                    Method incDataM = null;
                    Method completeM = null;
                    for (Method m : cls.getDeclaredMethods()) {
                        if (!Modifier.isStatic(m.getModifiers()) || m.isSynthetic() || m.getReturnType() != void.class) {
                            continue;
                        }
                        Class<?>[] pts = m.getParameterTypes();
                        if (pts.length == 5
                                && pts[0] == reactAppContext
                                && pts[1] == int.class
                                && pts[2] == int.class
                                && pts[3] == writableMap
                                && pts[4] == String.class) {
                            headersM = m;
                        } else if (pts.length == 3
                                && pts[0] == reactAppContext
                                && pts[1] == int.class
                                && pts[2] == String.class) {
                            dataM = m;
                        } else if (pts.length == 5
                                && pts[0] == reactAppContext
                                && pts[1] == int.class
                                && pts[2] == String.class
                                && pts[3] == long.class
                                && pts[4] == long.class) {
                            incDataM = m;
                        } else if (pts.length == 2
                                && pts[0] == reactAppContext
                                && pts[1] == int.class) {
                            completeM = m;
                        }
                    }
                    if (headersM != null && dataM != null) {
                        headersM.setAccessible(true);
                        dataM.setAccessible(true);
                        if (incDataM != null) {
                            incDataM.setAccessible(true);
                        }
                        if (completeM != null) {
                            completeM.setAccessible(true);
                        }
                        RnResponseUtilClass = cls;
                        rnResponseHeadersMethod = headersM;
                        rnDataReceivedMethod = dataM;
                        rnIncrementalDataMethod = incDataM;
                        rnCompleteMethod = completeM;
                        break;
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    static void ensureHooked() {
        if (!hooked.compareAndSet(false, true)) {
            return;
        }

        // Primary channel: NetworkingModule$b.onResponse(Call, Response)
        if (rnCallbackOnResponseMethod != null) {
            XposedBridge.hookMethod(rnCallbackOnResponseMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length < 2 || param.args[1] == null) {
                        return;
                    }
                    boolean wantComment = CommentAd.shouldHideAtmosphere();
                    boolean wantPendant = SearchPurify.shouldHideSearchPendant();
                    if (!wantComment && !wantPendant) {
                        return;
                    }
                    Object response = param.args[1];
                    try {
                        Object request = okResponseRequestMethod.invoke(response);
                        if (request == null) {
                            return;
                        }
                        Object httpUrl = okRequestUrlMethod.invoke(request);
                        String url = httpUrl != null ? httpUrl.toString() : null;
                        if (url == null || url.isEmpty()) {
                            return;
                        }
                        boolean stripAtmosphere = wantComment && CommentAd.isCommentResponseUrl(url);
                        boolean stripPendant = wantPendant && SearchPurify.isSearchResponseUrl(url);
                        if (!stripAtmosphere && !stripPendant) {
                            return;
                        }

                        Object codeObj = okResponseCodeMethod.invoke(response);
                        int code = (codeObj instanceof Integer c) ? c : 0;
                        if (code < 200 || code >= 300) {
                            return;
                        }

                        Object body = okResponseBodyMethod.invoke(response);
                        if (body == null) {
                            return;
                        }
                        Object contentType = okResponseBodyContentTypeMethod.invoke(body);
                        byte[] rawBytes = (byte[]) okResponseBodyBytesMethod.invoke(body);
                        if (rawBytes == null) {
                            return;
                        }

                        Object encodingObj = okResponseHeaderMethod.invoke(response, "Content-Encoding");
                        boolean isGzip = (encodingObj instanceof String enc && "gzip".equalsIgnoreCase(enc))
                                || isGzipBytes(rawBytes);
                        byte[] decodedBytes = isGzip ? gunzip(rawBytes) : rawBytes;
                        if (decodedBytes == null) {
                            // Restore original body untouched on decompression failure
                            Object restoredBody = okResponseBodyCreateBytesMethod.invoke(null, contentType, rawBytes);
                            Object builder = okResponseNewBuilderMethod.invoke(response);
                            okResponseBuilderBodyMethod.invoke(builder, restoredBody);
                            param.args[1] = okResponseBuilderBuildMethod.invoke(builder);
                            return;
                        }

                        String text = new String(decodedBytes, StandardCharsets.UTF_8);
                        String cleaned = text;
                        if (stripAtmosphere) {
                            String next = stripJsonFieldToNull(cleaned, ATMOSPHERE_FIELD);
                            if (next != cleaned) {
                                cleaned = next;
                                XposedBridge.log("[Zhiliao] Stripped RN comment atmosphere_voting_config");
                            }
                        }
                        if (stripPendant) {
                            String next = stripJsonFieldToNull(cleaned, SEARCH_PENDANT_FIELD);
                            if (next != cleaned) {
                                cleaned = next;
                                XposedBridge.log("[Zhiliao] Stripped RN search pendant");
                            }
                        }

                        Object builder = okResponseNewBuilderMethod.invoke(response);
                        if (cleaned != text) {
                            byte[] newBytes = cleaned.getBytes(StandardCharsets.UTF_8);
                            Object newBody = okResponseBodyCreateBytesMethod.invoke(null, contentType, newBytes);
                            okResponseBuilderRemoveHeaderMethod.invoke(builder, "Content-Encoding");
                            okResponseBuilderRemoveHeaderMethod.invoke(builder, "Content-Length");
                            okResponseBuilderBodyMethod.invoke(builder, newBody);
                        } else {
                            // Always restore the consumed ResponseBody so downstream NetworkingModule reads succeed
                            Object restoredBody = okResponseBodyCreateBytesMethod.invoke(null, contentType, rawBytes);
                            okResponseBuilderBodyMethod.invoke(builder, restoredBody);
                        }
                        param.args[1] = okResponseBuilderBuildMethod.invoke(builder);
                    } catch (Throwable t) {
                        XposedBridge.log("[Zhiliao] RN response sanitize error: " + t);
                    }
                }
            });
        }

        // Secondary fallback channel: ResponseUtil text methods
        if (rnResponseHeadersMethod != null) {
            XposedBridge.hookMethod(rnResponseHeadersMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length < 5) {
                        return;
                    }
                    if (param.args[1] instanceof Integer reqId && param.args[4] instanceof String url) {
                        if (CommentAd.shouldHideAtmosphere() && CommentAd.isCommentResponseUrl(url)) {
                            if (trackedCommentRequestIds.size() >= MAX_TRACKED_REQUESTS) {
                                trackedCommentRequestIds.clear();
                            }
                            trackedCommentRequestIds.add(reqId);
                        }
                        if (SearchPurify.shouldHideSearchPendant() && SearchPurify.isSearchResponseUrl(url)) {
                            if (trackedSearchRequestIds.size() >= MAX_TRACKED_REQUESTS) {
                                trackedSearchRequestIds.clear();
                            }
                            trackedSearchRequestIds.add(reqId);
                        }
                    }
                }
            });
        }

        if (rnDataReceivedMethod != null) {
            XposedBridge.hookMethod(rnDataReceivedMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length < 3 || !(param.args[2] instanceof String data)) {
                        return;
                    }
                    Integer reqId = (param.args[1] instanceof Integer id) ? id : null;
                    boolean trackedComment = reqId != null && trackedCommentRequestIds.remove(reqId);
                    boolean trackedSearch = reqId != null && trackedSearchRequestIds.remove(reqId);
                    String cleaned = sanitizeFallbackText(data, trackedComment, trackedSearch);
                    if (cleaned != data) {
                        param.args[2] = cleaned;
                    }
                }
            });
        }

        if (rnIncrementalDataMethod != null) {
            XposedBridge.hookMethod(rnIncrementalDataMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length < 3 || !(param.args[2] instanceof String chunk)) {
                        return;
                    }
                    Integer reqId = (param.args[1] instanceof Integer id) ? id : null;
                    boolean trackedComment = reqId != null && trackedCommentRequestIds.contains(reqId);
                    boolean trackedSearch = reqId != null && trackedSearchRequestIds.contains(reqId);
                    String cleaned = sanitizeFallbackText(chunk, trackedComment, trackedSearch);
                    if (cleaned != chunk) {
                        param.args[2] = cleaned;
                    }
                }
            });
        }

        if (rnCompleteMethod != null) {
            XposedBridge.hookMethod(rnCompleteMethod, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args.length >= 2 && param.args[1] instanceof Integer reqId) {
                        trackedCommentRequestIds.remove(reqId);
                        trackedSearchRequestIds.remove(reqId);
                    }
                }
            });
        }
    }

    private static String sanitizeFallbackText(String data, boolean trackedComment, boolean trackedSearch) {
        String cleaned = data;
        if (CommentAd.shouldHideAtmosphere()
                && cleaned.contains("\"" + ATMOSPHERE_FIELD + "\"")) {
            String next = stripJsonFieldToNull(cleaned, ATMOSPHERE_FIELD);
            if (next != cleaned) {
                cleaned = next;
                XposedBridge.log("[Zhiliao] Stripped RN comment atmosphere_voting_config (fallback)");
            }
        }
        if (trackedSearch
                && SearchPurify.shouldHideSearchPendant()
                && cleaned.contains("\"" + SEARCH_PENDANT_FIELD + "\"")) {
            String next = stripJsonFieldToNull(cleaned, SEARCH_PENDANT_FIELD);
            if (next != cleaned) {
                cleaned = next;
                XposedBridge.log("[Zhiliao] Stripped RN search pendant (fallback)");
            }
        }
        return cleaned;
    }

    static boolean isGzipBytes(byte[] bytes) {
        return bytes != null
                && bytes.length >= 2
                && (bytes[0] & 0xFF) == 0x1F
                && (bytes[1] & 0xFF) == 0x8B;
    }

    static byte[] gunzip(byte[] compressed) {
        try (GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(compressed));
             ByteArrayOutputStream bos = new ByteArrayOutputStream(Math.max(256, compressed.length * 2))) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = gis.read(buf)) >= 0) {
                bos.write(buf, 0, n);
            }
            return bos.toByteArray();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Replaces the JSON value of {@code fieldName} with {@code null} only when it appears as a
     * real JSON object property key (never inside a string value such as user comment text).
     * Returns the original string instance if no modification is needed or syntax is incomplete.
     */
    static String stripJsonFieldToNull(String json, String fieldName) {
        if (json == null || fieldName == null || fieldName.isEmpty()) {
            return json;
        }
        String quotedKey = "\"" + fieldName + "\"";
        if (!json.contains(quotedKey)) {
            return json;
        }

        int len = json.length();
        StringBuilder out = null;
        int copyFrom = 0;
        int i = 0;
        boolean inString = false;
        boolean escaped = false;
        char lastNonWsOutsideString = 0;

        while (i < len) {
            char c = json.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                    lastNonWsOutsideString = '"';
                }
                i++;
                continue;
            }

            if (c == '"') {
                boolean canBeObjectKey = (lastNonWsOutsideString == '{' || lastNonWsOutsideString == ',');
                if (canBeObjectKey && json.startsWith(quotedKey, i)) {
                    int afterKey = i + quotedKey.length();
                    int colonIdx = skipWhitespace(json, afterKey);
                    if (colonIdx < len && json.charAt(colonIdx) == ':') {
                        int valueStart = skipWhitespace(json, colonIdx + 1);
                        int valueEnd = findJsonValueEnd(json, valueStart);
                        if (valueEnd > valueStart) {
                            String existing = json.substring(valueStart, valueEnd);
                            if (!"null".equals(existing)) {
                                if (out == null) {
                                    out = new StringBuilder(len);
                                }
                                out.append(json, copyFrom, valueStart);
                                out.append("null");
                                copyFrom = valueEnd;
                            }
                            lastNonWsOutsideString = json.charAt(valueEnd - 1);
                            i = valueEnd;
                            continue;
                        }
                    }
                }
                inString = true;
                i++;
                continue;
            }

            if (!Character.isWhitespace(c)) {
                lastNonWsOutsideString = c;
            }
            i++;
        }

        if (out == null) {
            return json;
        }
        out.append(json, copyFrom, len);
        return out.toString();
    }

    private static int skipWhitespace(String s, int index) {
        int len = s.length();
        while (index < len && Character.isWhitespace(s.charAt(index))) {
            index++;
        }
        return index;
    }

    private static int findJsonValueEnd(String s, int start) {
        int len = s.length();
        if (start >= len) {
            return -1;
        }
        char first = s.charAt(start);
        if (first == '{' || first == '[') {
            int depth = 0;
            boolean inStr = false;
            boolean esc = false;
            for (int i = start; i < len; i++) {
                char c = s.charAt(i);
                if (inStr) {
                    if (esc) {
                        esc = false;
                    } else if (c == '\\') {
                        esc = true;
                    } else if (c == '"') {
                        inStr = false;
                    }
                } else {
                    if (c == '"') {
                        inStr = true;
                    } else if (c == '{' || c == '[') {
                        depth++;
                    } else if (c == '}' || c == ']') {
                        depth--;
                        if (depth == 0) {
                            return i + 1;
                        }
                    }
                }
            }
            return -1;
        }
        if (first == '"') {
            boolean esc = false;
            for (int i = start + 1; i < len; i++) {
                char c = s.charAt(i);
                if (esc) {
                    esc = false;
                } else if (c == '\\') {
                    esc = true;
                } else if (c == '"') {
                    return i + 1;
                }
            }
            return -1;
        }
        int i = start;
        while (i < len) {
            char c = s.charAt(i);
            if (c == ',' || c == '}' || c == ']' || Character.isWhitespace(c)) {
                break;
            }
            i++;
        }
        return i > start ? i : -1;
    }
}
