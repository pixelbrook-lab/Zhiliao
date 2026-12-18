package com.shatyuka.zhiliao.hooks;

import com.shatyuka.zhiliao.xposed.XC_MethodHook;
import org.junit.Test;
import java.io.*;
import java.util.List;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.*;

public class AnswerAdTest {
    @Test public void nullResponseLeavesWebViewInControl() {
        XC_MethodHook.MethodHookParam param = new XC_MethodHook.MethodHookParam();
        AnswerAd.filterAnswerResponse(param);
        assertNull(param.getResult());
        assertFalse(param.hasThrowable());
        assertNull(AnswerAd.filterBody(null));
    }

    @Test public void preserveOriginalFailure() {
        XC_MethodHook.MethodHookParam param = new XC_MethodHook.MethodHookParam();
        Throwable failure = new IOException();
        param.setThrowable(failure);
        AnswerAd.filterAnswerResponse(param);
        assertSame(failure, param.getThrowable());
    }

    @Test public void ignoreEmptyPathAndNonGet() {
        assertFalse(AnswerAd.shouldBlock("GET", List.of()));
        assertFalse(AnswerAd.shouldBlock("POST", List.of("api","v1","entity_word")));
        assertFalse(AnswerAd.isAnswerPage("GET", List.of("appview","answer")));
        assertFalse(AnswerAd.isAnswerPage("POST", List.of("appview","answer","1")));
        assertTrue(AnswerAd.isAnswerPage("GET", List.of("appview","answer","1")));
    }

    @Test public void shortReadsAndUnknownLength() throws IOException {
        InputStream input = new ByteArrayInputStream("中文🍏 \"searchWords\" \"search_words\" END".getBytes(UTF_8)) {
            @Override public int available() { return 0; }
            @Override public int read(byte[] b, int off, int len) { return super.read(b, off, Math.min(3, len)); }
        };
        assertEquals("中文🍏 \"searchWords_bak\" \"search_words_bak\" END",
                new String(AnswerAd.filterBody(input).readAllBytes(), UTF_8));
        assertEquals(0, AnswerAd.filterBody(new ByteArrayInputStream(new byte[0])).readAllBytes().length);
    }

    @Test public void replayPrefixAfterReadFailure() throws IOException {
        byte[] bytes = "完整内容 \"searchWords\"".getBytes(UTF_8);
        InputStream source = new FilterInputStream(new ByteArrayInputStream(bytes)) {
            int reads;
            @Override public int read(byte[] b, int off, int len) throws IOException {
                if (++reads == 2) throw new IOException();
                return super.read(b, off, Math.min(4, len));
            }
        };
        assertArrayEquals(bytes, AnswerAd.filterBody(source).readAllBytes());
    }

    @Test public void largeResponsesRemainIntact() throws IOException {
        byte[] bytes = new byte[3 * 1024 * 1024];
        bytes[0] = 23;
        bytes[bytes.length - 1] = 45;
        assertArrayEquals(bytes, AnswerAd.filterBody(new ByteArrayInputStream(bytes)).readAllBytes());
    }
}
