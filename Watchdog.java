import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class Watchdog {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(Duration.ofSeconds(5)).build();
    private final URI endpoint;
    private final String site;

    public Watchdog(String endpoint, String site) {
        this.endpoint = URI.create(endpoint);
        this.site = site;
        if (!"https".equals(this.endpoint.getScheme()) || this.endpoint.getHost() == null
                || this.endpoint.getUserInfo() != null || this.endpoint.getQuery() != null
                || this.endpoint.getFragment() != null || site.isBlank()) {
            throw new IllegalArgumentException("Invalid configuration");
        }
    }

    String payload(String name, String path, Map<String, String> props) {
        var properties = new JSONObject(props);
        if (name.isBlank() || name.getBytes(UTF_8).length > 80 || !path.startsWith("/")
                || path.getBytes(UTF_8).length > 1024 || path.contains("?") || path.contains("#")
                || (name + path).codePoints().anyMatch(Character::isISOControl)
                || properties.toString().getBytes(UTF_8).length > 2048) {
            throw new IllegalArgumentException("Invalid event");
        }
        var event = new JSONObject().put("name", name).put("path", path).put("props", properties);
        String body = new JSONObject().put("site", site).put("events", new JSONArray().put(event)).toString();
        if (body.getBytes(UTF_8).length > 32768) throw new IllegalArgumentException("Batch too large");
        return body;
    }

    public int send(String name, String path, Map<String, String> props)
            throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(10))
            .header("Content-Type", "text/plain;charset=UTF-8")
            .header("User-Agent", "WatchdogJava/1")
            .POST(HttpRequest.BodyPublishers.ofString(payload(name, path, props))).build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
