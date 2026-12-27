package com.shatyuka.zhiliao.hooks;

import android.content.SharedPreferences;

import com.shatyuka.zhiliao.EmbeddedDefaultPreferences;
import com.shatyuka.zhiliao.HookTest;

import org.junit.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class FeedFloatAdTest {
    private static final String SPECIAL = "com.zhihu.android.ad.special.";
    private static final List<String> TYPES = List.of("AdFloatVideo", "AdFloat", "AdFloatSecond", "AdEgg");

    private static SharedPreferences prefs(Map<String, Boolean> values) {
        return (SharedPreferences) Proxy.newProxyInstance(FeedFloatAdTest.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.class}, (proxy, method, args) -> {
                    assertEquals("getBoolean", method.getName());
                    return values.getOrDefault(args[0], (Boolean) args[1]);
                });
    }

    @Test public void followsFeedAdSwitchAndEmbeddedDefaults() {
        assertFalse(FeedFloatAd.enabled(null));
        assertFalse(FeedFloatAd.enabled(prefs(Map.of("switch_feedad", true))));
        assertTrue(FeedFloatAd.enabled(prefs(Map.of("switch_mainswitch", true))));
        assertFalse(FeedFloatAd.enabled(prefs(Map.of("switch_mainswitch", true,
                "switch_feedad", false, "switch_feed_float_tip", true, "switch_search_pendant", true))));
        assertTrue(FeedFloatAd.enabled(new EmbeddedDefaultPreferences(null)));
    }

    @Test public void requiresMatchingHomeReceiverAndPlacement() {
        for (String type : TYPES) {
            assertTrue(FeedFloatAd.matches(SPECIAL + type, type));
            assertFalse(FeedFloatAd.matches(SPECIAL + "AdSearchFloatVideo", type));
            assertFalse(FeedFloatAd.matches("other." + type, type));
            assertFalse(FeedFloatAd.matches(SPECIAL + type, "AdSearchFloatVideo"));
            assertFalse(FeedFloatAd.matches(SPECIAL + type, null));
        }
        assertFalse(FeedFloatAd.matches(SPECIAL + "AdFloatVideo", "AdEgg"));
        assertFalse(FeedFloatAd.matches(SPECIAL + "AdSearchFloatVideo", "AdSearchFloatVideo"));
        assertFalse(FeedFloatAd.matches(SPECIAL + "Unknown", "Unknown"));
    }

    @Test public void missingAdClassesAreOptional() {
        FeedFloatAd ads = new FeedFloatAd(new ClassLoader(null) {}, 41910);
        assertTrue(ads.gates.isEmpty());
        assertNull(ads.payload);
    }

    @Test public void domestic41910ResolvesOneSharedGateAndKeepsSearchIndependent() throws Exception {
        ClassLoader loader = HookTest.requireDomestic1119();
        FeedFloatAd ads = new FeedFloatAd(loader, 41910);
        assertEquals(1, ads.gates.size());
        Method gate = ads.gates.iterator().next();
        assertEquals(boolean.class, gate.getReturnType());
        for (String type : TYPES) {
            assertEquals(gate, loader.loadClass(SPECIAL + type).getMethod("initData", String.class));
        }
        assertEquals(gate, loader.loadClass(SPECIAL + "AdSearchFloatVideo").getMethod("initData", String.class));
        assertNull(new FeedFloatAd(loader, 41911).payload);
    }

    @Test public void domestic41910ClearsOnlyHomeSlotsBeforeDispatch() throws Exception {
        ClassLoader loader = HookTest.requireDomestic1119();
        FeedFloatAd.Payload payload = new FeedFloatAd(loader, 41910).payload;
        assertNotNull(payload);
        Class<?> model = loader.loadClass("com.zhihu.android.adbase.model.AdFeedFloat");
        assertEquals(loader.loadClass(SPECIAL + "data.p").getMethod("k", model), payload.dispatch());
        assertFalse(payload.clear(null));
        assertFalse(payload.clear(new Object()));
        Object data = model.getConstructor().newInstance();
        model.getField("searchFloatAdJson").set(data, "keep");
        assertFalse(payload.clear(data));
        model.getField("adJson").set(data, "");
        model.getField("adJson3").set(data, "");
        assertFalse(payload.clear(data));
        assertEquals("", model.getField("adJson").get(data));
        for (String slot : List.of("adJson", "adJson2", "adJson3")) {
            model.getField(slot).set(data, "ad");
            assertTrue(payload.clear(data));
            assertNull(model.getField(slot).get(data));
            assertEquals("keep", model.getField("searchFloatAdJson").get(data));
            assertFalse(payload.clear(data));
        }
    }
}
