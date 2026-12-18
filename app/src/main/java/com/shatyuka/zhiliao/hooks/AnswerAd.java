package com.shatyuka.zhiliao.hooks;

import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;

import com.shatyuka.zhiliao.Helper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Method;
import java.util.List;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

public class AnswerAd implements IHook {
    static Method shouldInterceptRequest;

    @Override
    public String getName() {
        return "去回答底部广告";
    }

    @Override
    public void init(ClassLoader classLoader) throws Throwable {
        Class<?> AppView = classLoader.loadClass("com.zhihu.android.answer.module.content.appview.AnswerAppView").getSuperclass();
        if (AppView == null)
            throw new ClassNotFoundException("com.zhihu.android.appview.AppView");
        Helper.findClass(classLoader, AppView.getName() + "$",
                (Class<?> ZhihuWebViewClient) -> {
                    shouldInterceptRequest = Helper.getMethodByParameterTypes(ZhihuWebViewClient, Helper.IZhihuWebView, WebResourceRequest.class);
                    return shouldInterceptRequest != null;
                });
        if (shouldInterceptRequest == null)
            throw new NoSuchMethodException("com.zhihu.android.appview.AppView$ZhihuWebViewClient.shouldInterceptRequest(IZhihuWebView, WebResourceRequest)");
    }

    static boolean isAnswerPage(String method, List<String> path) {
        return "GET".equals(method) && path.size() > 2 && "appview".equals(path.get(0))
                && "answer".equals(path.get(path.size() - 2));
    }

    static boolean shouldBlock(String method, List<String> path) {
        int size = path.size();
        if (!"GET".equals(method) || size == 0) return false;
        String last = path.get(size - 1);
        if ("entity_word".equals(last) && Helper.prefs.getBoolean("switch_searchwords", false)) return true;
        if (size < 3) return false;
        String parent = path.get(size - 2);
        return (Helper.prefs.getBoolean("switch_answerad", true)
                    && ("recommendations".equals(last) || ("brand".equals(path.get(2)) && "card".equals(last))))
                || "hotmodule".equals(parent)
                || ("bind_club".equals(last) && Helper.prefs.getBoolean("switch_club", false))
                || ("goods".equals(parent) && Helper.prefs.getBoolean("switch_goods", false))
                || ("recommendation".equals(last) && Helper.prefs.getBoolean("switch_article", false))
                || ("related_queries".equals(path.get(size - 3)) && Helper.prefs.getBoolean("switch_related", false));
    }

    // available() is not the body length. Replay the original bytes on large or interrupted reads.
    static InputStream filterBody(InputStream source) {
        if (source == null) return null;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        try {
            while (bytes.size() <= 2 * 1024 * 1024) {
                int count = source.read(buffer);
                if (count < 0) {
                    // A byte-preserving mapping keeps non-ASCII content intact.
                    String content = new String(bytes.toByteArray(), StandardCharsets.ISO_8859_1)
                            .replace("\"searchWords\"", "\"searchWords_bak\"")
                            .replace("\"search_words\"", "\"search_words_bak\"");
                    try { source.close(); } catch (IOException ignored) {}
                    return new ByteArrayInputStream(content.getBytes(StandardCharsets.ISO_8859_1));
                }
                if (count == 0) break;
                bytes.write(buffer, 0, count);
            }
        } catch (IOException ignored) {
            // Hand control back to WebView with the consumed prefix restored.
        }
        return new SequenceInputStream(new ByteArrayInputStream(bytes.toByteArray()), source);
    }

    static void filterAnswerResponse(XC_MethodHook.MethodHookParam param) {
        // A null response lets WebView load the URL itself. Keep that contract.
        if (param.hasThrowable() || !(param.getResult() instanceof WebResourceResponse response)
                || !Helper.prefs.getBoolean("switch_mainswitch", false)
                || !Helper.prefs.getBoolean("switch_searchwords", false)
                || !(param.args[1] instanceof WebResourceRequest request) || request.getUrl() == null
                || !isAnswerPage(request.getMethod(), request.getUrl().getPathSegments()))
            return;
        InputStream data = response.getData();
        if (data != null) response.setData(filterBody(data));
    }

    @Override
    public void hook() throws Throwable {
        XposedBridge.hookMethod(shouldInterceptRequest, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!Helper.prefs.getBoolean("switch_mainswitch", false)
                        || !(param.args[1] instanceof WebResourceRequest request) || request.getUrl() == null)
                    return;
                if (shouldBlock(request.getMethod(), request.getUrl().getPathSegments())) {
                    WebResourceResponse response = new WebResourceResponse("application/json", "UTF-8",
                            new ByteArrayInputStream("{}".getBytes(StandardCharsets.UTF_8)));
                    response.setStatusCodeAndReasonPhrase(200, "OK");
                    param.setResult(response);
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                filterAnswerResponse(param);
            }
        });
    }
}
