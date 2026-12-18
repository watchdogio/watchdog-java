package io.watchdog.analytics;

import org.json.JSONObject;
import java.util.Map;

class WatchdogTest {
    @org.junit.jupiter.api.Test
    void validation() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
            () -> new Watchdog("http://example.org", "wd_demo"));
        var client = new Watchdog("https://example.org/in", "wd_demo");
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
            () -> client.sendAsync("Buy", "/?id=1", Map.of()));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
            () -> client.payload("Buy", "/", Map.of("x", "a".repeat(2048))));
    }

    @org.junit.jupiter.api.Test
    void wireFormat() {
        var tracker = new Watchdog("https://example.org/insights", "wd_demo");
        var batch = new JSONObject(tracker.payload("Buy", "/shop", Map.of("size", "S")));
        assert batch.getString("site").equals("wd_demo");
        var event = batch.getJSONArray("events").getJSONObject(0);
        assert event.getString("name").equals("Buy");
        assert event.getJSONObject("props").getString("size").equals("S");
        for (String name : new String[]{"", "é".repeat(41), "Buy\n"}) {
            try {
                tracker.payload(name, "/", Map.of());
                throw new AssertionError();
            } catch (IllegalArgumentException expected) {}
        }
    }
}
