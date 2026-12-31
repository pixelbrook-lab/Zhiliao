package com.shatyuka.zhiliao.hooks;

import android.content.SharedPreferences;

import com.shatyuka.zhiliao.CleanupRequest;
import com.shatyuka.zhiliao.CleanupRequest.Action;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

public class CleanerTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();
    private final Map<String, Object> settings = new HashMap<>();
    private final Map<String, Object> receipts = new HashMap<>();

    private static SharedPreferences prefs(Map<String, Object> data, boolean writable, boolean canSave) {
        ClassLoader loader = CleanerTest.class.getClassLoader();
        return (SharedPreferences) Proxy.newProxyInstance(loader, new Class[]{SharedPreferences.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getBoolean", "getString" -> data.getOrDefault(args[0], args[1]);
                    case "edit" -> {
                        if (!writable) throw new UnsupportedOperationException("Read only implementation");
                        Map<String, Object> staged = new HashMap<>(data);
                        yield Proxy.newProxyInstance(loader, new Class[]{SharedPreferences.Editor.class},
                                (editor, operation, values) -> switch (operation.getName()) {
                                    case "remove" -> { staged.remove(values[0]); yield editor; }
                                    case "putString" -> { staged.put((String) values[0], values[1]); yield editor; }
                                    case "commit" -> {
                                        if (canSave) { data.clear(); data.putAll(staged); }
                                        yield canSave;
                                    }
                                    default -> throw new AssertionError(operation);
                                });
                    }
                    default -> throw new AssertionError(method);
                });
    }

    private Action startup() {
        return CleanupRequest.next(prefs(settings, false, false), () -> prefs(receipts, true, true));
    }

    @Test public void staleLegacyFlagDoesNotReplayOrTouchDisk() {
        settings.put("switch_mainswitch", true);
        settings.put("request_clean_once", true);
        assertEquals(Action.NONE, CleanupRequest.next(prefs(settings, false, false),
                () -> { throw new AssertionError("unnecessary receipt access"); }));
    }

    @Test public void readOnlyHostClaimsOnceAndAcceptsAnotherClick() {
        settings.put("request_clean_once", true);
        SharedPreferences ui = prefs(settings, true, true);
        assertTrue(CleanupRequest.submit(ui));
        assertFalse(settings.containsKey("request_clean_once"));
        assertEquals(Action.NONE, startup());
        assertTrue(receipts.isEmpty());
        settings.put("switch_mainswitch", true);
        assertEquals(Action.ONCE, startup());
        assertEquals(Action.NONE, startup());
        assertTrue(CleanupRequest.submit(ui));
        assertTrue(CleanupRequest.submit(ui));
        assertEquals(Action.ONCE, startup());
        assertEquals(Action.NONE, startup());
        assertEquals(1, receipts.size());
    }

    @Test public void manualRequestTakesPrecedenceOverSilentAuto() {
        settings.put("switch_mainswitch", true);
        settings.put("switch_autoclean", true);
        assertEquals(Action.AUTO, startup());
        settings.put("switch_silenceclean", true);
        assertTrue(CleanupRequest.submit(prefs(settings, true, true)));
        assertEquals(Action.ONCE, startup());
        assertEquals(Action.SILENT, startup());
        settings.put("switch_mainswitch", false);
        assertEquals(Action.NONE, startup());
    }

    @Test public void failedPersistenceDoesNotAuthorizeDeletion() {
        settings.put("switch_mainswitch", true);
        assertFalse(CleanupRequest.submit(prefs(settings, true, false)));
        assertEquals(Action.NONE, startup());
        assertTrue(CleanupRequest.submit(prefs(settings, true, true)));
        assertEquals(Action.UNSAVED, CleanupRequest.next(prefs(settings, false, false),
                () -> prefs(receipts, true, false)));
        assertEquals(Action.ONCE, startup());
    }

    @Test public void countsDeletedFilesAndKeepsUnrelatedEntries() throws Exception {
        File folder = tmp.newFolder("2026-12-31");
        Files.write(new File(folder, "nested").toPath(), new byte[12]);
        Files.write(tmp.newFile("-787").toPath(), new byte[33]);
        Files.write(tmp.newFile("0123456789abcdef0123456789ABCDEF").toPath(), new byte[4]);
        File keep = tmp.newFile("123.tmp");
        File normal = tmp.newFolder("normal");
        File child = new File(normal, "456");
        assertTrue(child.createNewFile());
        assertEquals(49, Cleaner.clean(tmp.getRoot()));
        assertFalse(folder.exists());
        assertTrue(keep.exists());
        assertTrue(child.exists());
        assertEquals(0, Cleaner.clean(tmp.getRoot()));
    }
}
