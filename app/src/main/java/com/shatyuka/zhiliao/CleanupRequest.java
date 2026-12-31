package com.shatyuka.zhiliao;

import android.content.SharedPreferences;

import java.util.UUID;
import java.util.function.Supplier;

/** Only the settings app can write Vector preferences. The host owns its receipt. */
public final class CleanupRequest {
    private static final String REQUEST = "clean_once_id";
    private static final String RECEIPT = "last_claimed_id";

    public enum Action { NONE, ONCE, AUTO, SILENT, UNSAVED }

    private CleanupRequest() {}

    public static boolean submit(SharedPreferences settings) {
        // Old releases deleted files before trying to reset this flag. Never replay it.
        return settings.edit().remove("request_clean_once")
                .putString(REQUEST, UUID.randomUUID().toString()).commit();
    }

    // Only invoked in Zhihu's main process, once per Application startup.
    public static Action next(SharedPreferences settings, Supplier<SharedPreferences> local) {
        if (!settings.getBoolean("switch_mainswitch", false)) return Action.NONE;
        String id = settings.getString(REQUEST, null);
        if (id != null && !id.isEmpty()) {
            SharedPreferences receipts = local.get();
            if (!id.equals(receipts.getString(RECEIPT, null))) {
                // Persist before deletion so a process death cannot replay a partial cleanup.
                return receipts.edit().putString(RECEIPT, id).commit() ? Action.ONCE : Action.UNSAVED;
            }
        }
        if (!settings.getBoolean("switch_autoclean", false)) return Action.NONE;
        return settings.getBoolean("switch_silenceclean", false) ? Action.SILENT : Action.AUTO;
    }
}
