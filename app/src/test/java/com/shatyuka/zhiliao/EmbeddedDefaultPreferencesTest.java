package com.shatyuka.zhiliao;

import android.content.SharedPreferences;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class EmbeddedDefaultPreferencesTest {

    private static final class MapPreferences implements SharedPreferences {
        private final Map<String, Object> map = new HashMap<>();

        MapPreferences putBool(String k, boolean v) {
            map.put(k, v);
            return this;
        }

        @Override public Map<String, ?> getAll() { return map; }
        @Override public String getString(String key, String defValue) { return map.containsKey(key) ? (String) map.get(key) : defValue; }
        @SuppressWarnings("unchecked")
        @Override public Set<String> getStringSet(String key, Set<String> defValues) { return map.containsKey(key) ? (Set<String>) map.get(key) : defValues; }
        @Override public int getInt(String key, int defValue) { return map.containsKey(key) ? (Integer) map.get(key) : defValue; }
        @Override public long getLong(String key, long defValue) { return map.containsKey(key) ? (Long) map.get(key) : defValue; }
        @Override public float getFloat(String key, float defValue) { return map.containsKey(key) ? (Float) map.get(key) : defValue; }
        @Override public boolean getBoolean(String key, boolean defValue) { return map.containsKey(key) ? (Boolean) map.get(key) : defValue; }
        @Override public boolean contains(String key) { return map.containsKey(key); }
        @Override public Editor edit() { throw new UnsupportedOperationException(); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}
    }

    @Test
    public void defaultsEnableCoreClutterBlockingAndRespectExplicitOverrides() {
        MapPreferences backing = new MapPreferences().putBool("switch_vipbanner", false);
        EmbeddedDefaultPreferences prefs = new EmbeddedDefaultPreferences(backing);

        assertTrue(prefs.getBoolean("switch_mainswitch", false));
        assertTrue(prefs.getBoolean("switch_feedad", false));
        assertTrue(prefs.getBoolean("switch_nextanswer", false));
        assertTrue(prefs.getBoolean("switch_follow_discover_friend", false));
        assertTrue(prefs.getBoolean("switch_top_activity_tab", false));
        assertTrue(prefs.getBoolean("switch_top_audio", false));
        assertTrue(prefs.getBoolean("switch_feed_focus_banner", false));
        assertTrue(prefs.getBoolean("switch_feed_float_tip", false));
        assertTrue(prefs.getBoolean("switch_feed_close_btn", false));
        assertTrue(prefs.getBoolean("switch_hot_discussion_pill", false));
        assertTrue(prefs.getBoolean("switch_hot_top_clutter", false));
        assertTrue(prefs.getBoolean("switch_hot_vote_card", false));
        assertTrue(prefs.getBoolean("switch_mine_promo_widgets", false));
        assertTrue(prefs.getBoolean("switch_comment_atmosphere", false));
        assertTrue(prefs.getBoolean("switch_search_ai", false));
        assertTrue(prefs.getBoolean("switch_search_voice", false));
        assertTrue(prefs.getBoolean("switch_search_pendant", false));
        assertTrue(prefs.getBoolean("switch_block_app_update", false));
        assertTrue(prefs.getBoolean("switch_push_guide_dialog", false));
        assertTrue(prefs.getBoolean("switch_zhiplus_softad", false));
        assertTrue(prefs.getBoolean("switch_hotbanner", false));
        // Explicit user override wins over built-in preset
        assertFalse(prefs.getBoolean("switch_vipbanner", true));
        // Destructive content filters remain off by default
        assertFalse(prefs.getBoolean("switch_video", false));
        assertFalse(prefs.getBoolean("switch_removearticle", false));
        assertFalse(prefs.getBoolean("switch_pin", false));
    }

    @Test
    public void everyEmbeddedPresetKeyExistsInSettingsUi() throws Exception {
        String settings = Files.readString(
                new File("src/main/java/com/shatyuka/zhiliao/MainActivity.kt").toPath(),
                StandardCharsets.UTF_8);
        for (String key : EmbeddedDefaultPreferences.getDefaultEnabledSwitches()) {
            assertTrue("Preset key missing from MainActivity: " + key,
                    settings.contains("\"" + key + "\""));
        }
    }
}
