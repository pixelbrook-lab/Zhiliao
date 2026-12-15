package com.shatyuka.zhiliao.xposed;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class XposedBridgeScopeTest {
    static abstract class BaseDeserializer {
        public Object deserialize() {
            return "base";
        }
    }

    static class FeedTopHotDeserializer extends BaseDeserializer {
    }

    static class PeopleDeserializer extends BaseDeserializer {
    }

    @Test
    public void inheritedHookOnlyTriggersForTargetSubclass() throws Throwable {
        AtomicInteger beforeHits = new AtomicInteger();
        AtomicInteger afterHits = new AtomicInteger();
        XC_MethodHook delegate = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                beforeHits.incrementAndGet();
            }

            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                afterHits.incrementAndGet();
                param.setResult(null);
            }
        };

        XC_MethodHook scoped = XposedBridge.scopeCallbackToType(FeedTopHotDeserializer.class, delegate);

        // Unrelated sibling subclass (e.g., PeopleAutoJacksonDeserializer) must never be intercepted
        XC_MethodHook.MethodHookParam peopleParam = new XC_MethodHook.MethodHookParam();
        peopleParam.thisObject = new PeopleDeserializer();
        peopleParam.setResult("healthy-people");
        scoped.beforeHookedMethod(peopleParam);
        scoped.afterHookedMethod(peopleParam);
        assertEquals(0, beforeHits.get());
        assertEquals(0, afterHits.get());
        assertEquals("healthy-people", peopleParam.getResult());

        // Target subclass (FeedTopHotAutoJacksonDeserializer) must be intercepted
        XC_MethodHook.MethodHookParam targetParam = new XC_MethodHook.MethodHookParam();
        targetParam.thisObject = new FeedTopHotDeserializer();
        targetParam.setResult("hot-banner");
        scoped.beforeHookedMethod(targetParam);
        scoped.afterHookedMethod(targetParam);
        assertEquals(1, beforeHits.get());
        assertEquals(1, afterHits.get());
        assertNull(targetParam.getResult());
    }
}
