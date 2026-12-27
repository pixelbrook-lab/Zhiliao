package com.shatyuka.zhiliao.hooks;

import android.content.SharedPreferences;

import com.shatyuka.zhiliao.Helper;
import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import com.shatyuka.zhiliao.xposed.XposedBridge;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Home ads shown outside the paging list, including the pendant after video playback. */
final class FeedFloatAd {
    private static final String SPECIAL = "com.zhihu.android.ad.special.";
    private static final List<String> HOME = List.of("AdFloat", "AdFloatSecond", "AdFloatVideo", "AdEgg");
    final Set<Method> gates = new LinkedHashSet<>();
    final Payload payload;

    FeedFloatAd(ClassLoader loader, int versionCode) {
        // On 41910 all four types inherit one method. Resolve by the stable subclasses
        // so a renamed base class does not break filtering or cause four registrations.
        for (String type : HOME) {
            try {
                Method gate = loader.loadClass(SPECIAL + type).getMethod("initData", String.class);
                if (gate.getDeclaringClass().getName().startsWith(SPECIAL)
                        && isInstanceMethod(gate, boolean.class)) {
                    gates.add(gate);
                }
            } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
                // Other versions may only have some of these placements.
            }
        }
        payload = versionCode == 41910 ? resolvePayload(loader) : null;
    }

    private static boolean isInstanceMethod(Method method, Class<?> result) {
        int flags = method.getModifiers();
        return method.getReturnType() == result && !Modifier.isStatic(flags)
                && !Modifier.isAbstract(flags) && !Modifier.isNative(flags);
    }

    static boolean enabled(SharedPreferences prefs) {
        return prefs != null && prefs.getBoolean("switch_mainswitch", false)
                && prefs.getBoolean("switch_feedad", true);
    }

    static boolean matches(String receiver, Object placement) {
        // AdSearchFloatVideo shares initData. Require both the exact receiver and its own key.
        return placement instanceof String key && HOME.contains(key) && (SPECIAL + key).equals(receiver);
    }

    void hook() {
        for (Method gate : gates) {
            install(gate, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.thisObject != null && param.args.length == 1
                            && matches(param.thisObject.getClass().getName(), param.args[0])
                            && enabled(Helper.prefs)) {
                        // Preserve the host's no-data branch, including its startup completion callback.
                        param.setResult(false);
                    }
                }
            });
        }
        if (payload != null) {
            install(payload.dispatch, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) throws IllegalAccessException {
                    if (enabled(Helper.prefs) && payload.clear(param.args[0])) {
                        XposedBridge.log("[Zhiliao] Filtered home floating ad payload");
                    }
                }
            });
        }
    }

    private static void install(Method method, XC_MethodHook callback) {
        try {
            XposedBridge.hookMethod(method, callback);
        } catch (RuntimeException | LinkageError error) {
            XposedBridge.log("[Zhiliao] Home floating ad hook unavailable: " + method.getName()
                    + " (" + error.getClass().getSimpleName() + ")");
        }
    }

    // Both the Retrofit and the manual JSON paths notify the host here before caching
    // assets. Keep the dispatch itself and the independent searchFloatAdJson intact.
    private static Payload resolvePayload(ClassLoader loader) {
        try {
            Class<?> model = loader.loadClass("com.zhihu.android.adbase.model.AdFeedFloat");
            Method dispatch = loader.loadClass(SPECIAL + "data.o").getDeclaredMethod("k", model);
            if (!isInstanceMethod(dispatch, void.class)) return null;
            return new Payload(dispatch, slot(model, "adJson"), slot(model, "adJson2"), slot(model, "adJson3"));
        } catch (ReflectiveOperationException | LinkageError | SecurityException ignored) {
            return null;
        }
    }

    private static Field slot(Class<?> model, String name) throws NoSuchFieldException {
        Field field = model.getField(name);
        if (field.getType() != String.class || Modifier.isStatic(field.getModifiers())
                || Modifier.isFinal(field.getModifiers()) || field.getDeclaringClass() != model) {
            throw new NoSuchFieldException(name);
        }
        return field;
    }

    record Payload(Method dispatch, Field first, Field second, Field egg) {
        boolean clear(Object data) throws IllegalAccessException {
            if (!first.getDeclaringClass().isInstance(data)) return false;
            // The manual parser uses optString, so a missing placement can also be "".
            if (empty(first.get(data)) && empty(second.get(data)) && empty(egg.get(data))) return false;
            first.set(data, null);
            second.set(data, null);
            egg.set(data, null);
            return true;
        }

        private static boolean empty(Object value) {
            return value == null || "".equals(value);
        }
    }
}
