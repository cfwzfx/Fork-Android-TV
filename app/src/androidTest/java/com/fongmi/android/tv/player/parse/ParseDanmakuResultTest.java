package com.fongmi.android.tv.player.parse;

import com.google.gson.JsonParser;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ParseDanmakuResultTest {

    @Test
    public void readsNestedDanmakuWhenRootIsEmpty() {
        var response = JsonParser.parseString("""
                {"danmaku":[],"data":{"danmaku":[{"name":"Nested","url":"https://example.test/nested.xml"}]}}
                """).getAsJsonObject();
        assertEquals("Nested", ParseJob.readDanmakuResult(response).getDanmaku(true).get(0).getName());
    }

    @Test
    public void preservesRootPriorityAndIgnoresNonObjectData() {
        var response = JsonParser.parseString("""
                {"danmaku":[{"name":"Root","url":"https://example.test/root.xml"}],
                 "data":{"danmaku":[{"name":"Nested","url":"https://example.test/nested.xml"}]}}
                """).getAsJsonObject();
        assertEquals("Root", ParseJob.readDanmakuResult(response).getDanmaku(true).get(0).getName());
        var malformed = JsonParser.parseString("{\"data\":[]}").getAsJsonObject();
        assertTrue(ParseJob.readDanmakuResult(malformed).getDanmaku(true).isEmpty());
    }
}
