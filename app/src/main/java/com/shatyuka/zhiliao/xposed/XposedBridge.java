package com.shatyuka.zhiliao.xposed;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

public final class XposedBridge {
    private static XposedModule module;
    private XposedBridge() {}

    public static void attach(XposedModule value) { module = value; }

    public static XC_MethodHook.Unhook hookMethod(Executable executable, XC_MethodHook callback) {
        if (module == null) throw new IllegalStateException("libxposed module is not attached");
        executable.setAccessible(true);
        XposedInterface.HookHandle handle = module.hook(executable)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept(callback::intercept);
        return callback.newUnhook(handle);
    }

    public static Set<XC_MethodHook.Unhook> hookAllMethods(Class<?> type, String name, XC_MethodHook callback) {
        Set<XC_MethodHook.Unhook> result = new LinkedHashSet<>();
        Set<String> seenSignatures = new HashSet<>();
        XC_MethodHook inheritedCallback = null;
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            boolean inherited = current != type;
            for (Method method : current.getDeclaredMethods()) {
                int modifiers = method.getModifiers();
                if (!method.getName().equals(name) || Modifier.isAbstract(modifiers)) {
                    continue;
                }
                if (inherited && Modifier.isStatic(modifiers)) {
                    continue;
                }
                String signature = Arrays.toString(method.getParameterTypes());
                if (!seenSignatures.add(signature)) {
                    continue;
                }
                XC_MethodHook effectiveCallback = callback;
                if (inherited) {
                    if (inheritedCallback == null) {
                        inheritedCallback = scopeCallbackToType(type, callback);
                    }
                    effectiveCallback = inheritedCallback;
                }
                result.add(hookMethod(method, effectiveCallback));
            }
        }
        return result;
    }

    static XC_MethodHook scopeCallbackToType(Class<?> targetType, XC_MethodHook delegate) {
        return new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                if (targetType.isInstance(param.thisObject)) {
                    delegate.beforeHookedMethod(param);
                }
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                if (targetType.isInstance(param.thisObject)) {
                    delegate.afterHookedMethod(param);
                }
            }
        };
    }

    public static Set<XC_MethodHook.Unhook> hookAllConstructors(Class<?> type, XC_MethodHook callback) {
        Set<XC_MethodHook.Unhook> result = new LinkedHashSet<>();
        for (Constructor<?> constructor : type.getDeclaredConstructors())
            result.add(hookMethod(constructor, callback));
        return result;
    }

    public static void log(String message) {
        if (module != null) module.log(android.util.Log.INFO, "Zhiliao", message);
        else android.util.Log.i("Zhiliao", message);
    }
}
