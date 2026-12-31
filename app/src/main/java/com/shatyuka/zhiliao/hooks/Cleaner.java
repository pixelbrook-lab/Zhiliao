package com.shatyuka.zhiliao.hooks;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.Log;
import android.widget.Toast;
import com.shatyuka.zhiliao.CleanupRequest;
import com.shatyuka.zhiliao.Helper;
import java.io.File;
import java.nio.file.Files;
import java.text.CharacterIterator;
import java.text.StringCharacterIterator;
import java.util.regex.Pattern;

public class Cleaner implements IHook {

    @Override
    public String getName() {
        return "临时文件清理";
    }

    static final Pattern regex_cache = Helper.compileRegex("(^\\d{4}-\\d{2}-\\d{2}$)|(^-?\\d+$)|(^[0-9a-fA-F]{32}$)");

    @SuppressLint("DefaultLocale")
    public static String humanReadableByteCount(long bytes) {
        long absB = bytes == Long.MIN_VALUE ? Long.MAX_VALUE : Math.abs(bytes);
        if (absB < 1024) {
            return bytes + " B";
        }
        long value = absB;
        CharacterIterator ci = new StringCharacterIterator("KMGTPE");
        for (int i = 40; i >= 0 && absB > 0xfffccccccccccccL >> i; i -= 10) {
            value >>= 10;
            ci.next();
        }
        value *= Long.signum(bytes);
        return String.format("%.1f %cB", value / 1024.0, ci.current());
    }

    // Check the original name rules only at the files/ root. Never follow links.
    static long clean(File root) {
        File[] files = root.listFiles((dir, name) -> regex_cache != null && regex_cache.matcher(name).matches());
        long size = 0;
        if (files != null) {
            for (File file : files) size += deleteTree(file);
        }
        return size;
    }

    private static long deleteTree(File file) {
        if (Files.isSymbolicLink(file.toPath())) return 0;
        if (file.isFile()) {
            long size = file.length();
            return file.delete() ? size : 0;
        }
        File[] children = file.listFiles();
        if (children == null) return 0;
        long size = 0;
        for (File child : children) size += deleteTree(child);
        if (!file.delete()) Log.d("Zhiliao", "Cleaner: directory retained");
        return size;
    }

    @Override
    public void init(ClassLoader classLoader) {
        CleanupRequest.Action action = CleanupRequest.next(Helper.prefs, () ->
                Helper.context.getSharedPreferences("zhiliao_cleanup", Context.MODE_PRIVATE));
        if (action == CleanupRequest.Action.NONE) return;
        if (action == CleanupRequest.Action.UNSAVED) {
            Log.w("Zhiliao", "Cleaner: unable to persist request, skipped");
            Toast.makeText(Helper.context, "知了：未能记录清理请求，本次已跳过", Toast.LENGTH_SHORT).show();
            return;
        }
        long bytes = clean(Helper.context.getFilesDir());
        Log.i("Zhiliao", "Cleaner: " + action + ", removed " + bytes + " bytes");
        if (action != CleanupRequest.Action.SILENT) {
            Toast.makeText(Helper.context, "共清理 " + humanReadableByteCount(bytes) + " 临时文件",
                    Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void hook() {
    }
}
