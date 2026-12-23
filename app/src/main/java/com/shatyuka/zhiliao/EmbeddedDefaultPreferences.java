package com.shatyuka.zhiliao;

import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * SharedPreferences wrapper used in standalone embedded LSPatch (non-root, no-manager) mode.
 * Provides sensible out-of-the-box defaults when no external manager has written preferences yet,
 * while always giving precedence to any key explicitly present in the underlying delegate.
 */
public final class EmbeddedDefaultPreferences implements SharedPreferences {
    static final Set<String> DEFAULT_ENABLED_SWITCHES;

    static {
        LinkedHashSet<String> enabled = new LinkedHashSet<>();
        enabled.add("switch_mainswitch");
        // Ad blocking (all 8)
        enabled.add("switch_launchad");
        enabled.add("switch_feedad");
        enabled.add("switch_answerlistad");
        enabled.add("switch_commentad");
        enabled.add("switch_sharead");
        enabled.add("switch_answerad");
        enabled.add("switch_searchad");
        enabled.add("switch_cashentry");
        // Clutter removal & custom 11.x presets (non-destructive to normal reading)
        enabled.add("switch_vipbanner");
        enabled.add("switch_hotbanner");
        enabled.add("switch_feedtophot");
        enabled.add("switch_minehybrid");
        enabled.add("switch_nextanswer");
        enabled.add("switch_follow_discover_friend");
        enabled.add("switch_top_activity_tab");
        enabled.add("switch_top_audio");
        enabled.add("switch_feed_focus_banner");
        enabled.add("switch_feed_float_tip");
        enabled.add("switch_feed_close_btn");
        enabled.add("switch_hot_discussion_pill");
        enabled.add("switch_hot_top_clutter");
        enabled.add("switch_hot_vote_card");
        enabled.add("switch_mine_promo_widgets");
        enabled.add("switch_comment_atmosphere");
        enabled.add("switch_search_ai");
        enabled.add("switch_search_voice");
        enabled.add("switch_search_pendant");
        enabled.add("switch_block_app_update");
        enabled.add("switch_push_guide_dialog");
        // Experimental Zhi+ commercial soft-ad filter (verified 0 false positives on 11.19.0; documented in README)
        enabled.add("switch_zhiplus_softad");
        enabled.add("switch_related");
        enabled.add("switch_searchwords");
        enabled.add("switch_goods");
        enabled.add("switch_marketcard");
        enabled.add("switch_club");
        enabled.add("switch_externlink");
        enabled.add("switch_watermark");
        DEFAULT_ENABLED_SWITCHES = Collections.unmodifiableSet(enabled);
    }

    private final SharedPreferences delegate;

    public EmbeddedDefaultPreferences(SharedPreferences delegate) {
        this.delegate = delegate;
    }

    public static Set<String> getDefaultEnabledSwitches() {
        return DEFAULT_ENABLED_SWITCHES;
    }

    @Override
    public Map<String, ?> getAll() {
        Map<String, Object> merged = new HashMap<>();
        for (String key : DEFAULT_ENABLED_SWITCHES) {
            merged.put(key, Boolean.TRUE);
        }
        if (delegate != null) {
            try {
                Map<String, ?> all = delegate.getAll();
                if (all != null) {
                    merged.putAll(all);
                }
            } catch (Throwable ignored) {
            }
        }
        return merged;
    }

    @Nullable
    @Override
    public String getString(String key, @Nullable String defValue) {
        return delegate != null ? delegate.getString(key, defValue) : defValue;
    }

    @Nullable
    @Override
    public Set<String> getStringSet(String key, @Nullable Set<String> defValues) {
        return delegate != null ? delegate.getStringSet(key, defValues) : defValues;
    }

    @Override
    public int getInt(String key, int defValue) {
        return delegate != null ? delegate.getInt(key, defValue) : defValue;
    }

    @Override
    public long getLong(String key, long defValue) {
        return delegate != null ? delegate.getLong(key, defValue) : defValue;
    }

    @Override
    public float getFloat(String key, float defValue) {
        return delegate != null ? delegate.getFloat(key, defValue) : defValue;
    }

    @Override
    public boolean getBoolean(String key, boolean defValue) {
        if (delegate != null) {
            try {
                if (delegate.contains(key)) {
                    return delegate.getBoolean(key, defValue);
                }
            } catch (Throwable ignored) {
            }
        }
        if (DEFAULT_ENABLED_SWITCHES.contains(key)) {
            return true;
        }
        return defValue;
    }

    @Override
    public boolean contains(String key) {
        if (delegate != null) {
            try {
                if (delegate.contains(key)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return DEFAULT_ENABLED_SWITCHES.contains(key);
    }

    @Override
    public Editor edit() {
        if (delegate == null) {
            throw new UnsupportedOperationException("No backing preferences");
        }
        return delegate.edit();
    }

    @Override
    public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        if (delegate != null) {
            delegate.registerOnSharedPreferenceChangeListener(listener);
        }
    }

    @Override
    public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        if (delegate != null) {
            delegate.unregisterOnSharedPreferenceChangeListener(listener);
        }
    }
}
