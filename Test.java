import org.json.JSONObject;
import java.util.Map;

class Test {
    public static void main(String[] args) {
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
