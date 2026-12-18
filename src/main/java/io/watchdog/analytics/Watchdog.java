package io.watchdog.analytics;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.json.JSONArray;
import org.json.JSONObject;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Immutable first-party client. Safe to share across threads. */
public final class Watchdog {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(Duration.ofSeconds(5)).build();
    private final URI endpoint;
    private final String site;

    /**
     * Configure a reusable client without sending an event.
     * @param endpoint absolute HTTPS URL without credentials, query or fragment
     * @param site public Watchdog site ID
     * @throws IllegalArgumentException for invalid configuration
     */
    public Watchdog(String endpoint, String site) {
        this.endpoint = URI.create(endpoint);
        this.site = site;
        if (!"https".equals(this.endpoint.getScheme()) || this.endpoint.getHost() == null
                || this.endpoint.getUserInfo() != null || this.endpoint.getQuery() != null
                || this.endpoint.getFragment() != null || site.isBlank() || site.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Invalid configuration");
        }
    }

    String payload(String name, String path, Map<String, String> props) {
        var properties = new JSONObject(Map.copyOf(props));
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

    private HttpRequest request(String name, String path, Map<String, String> props) {
        return HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(10))
            .header("Content-Type", "text/plain;charset=UTF-8")
            .header("User-Agent", "WatchdogJava/1")
            .POST(HttpRequest.BodyPublishers.ofString(payload(name, path, props))).build();
    }

    /**
     * Record one visible screen change.
     * @param path stable screen path beginning with a slash
     * @return HTTP status, with 202 indicating acceptance
     * @throws IOException if the network operation fails
     * @throws InterruptedException if the caller is interrupted
     * @throws IllegalArgumentException for invalid event data
     */
    public int pageview(String path) throws IOException, InterruptedException {
        return send("pageview", path, Map.of());
    }

    /**
     * Send an action on the calling thread.
     * @param name action name, up to 80 UTF-8 bytes
     * @param path stable screen path beginning with a slash
     * @param props string metadata or an empty map
     * @return HTTP status, with 202 indicating acceptance
     * @throws IOException if the network operation fails
     * @throws InterruptedException if the caller is interrupted
     * @throws IllegalArgumentException for invalid event data
     */
    public int send(String name, String path, Map<String, String> props)
            throws IOException, InterruptedException {
        return CLIENT.send(request(name, path, props), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    /**
     * Validate immediately, then send without blocking the caller.
     * @param name action name, up to 80 UTF-8 bytes
     * @param path stable screen path beginning with a slash
     * @param props string metadata or an empty map
     * @return a future containing the HTTP status or a transport exception
     * @throws IllegalArgumentException for invalid event data
     */
    public CompletableFuture<Integer> sendAsync(String name, String path, Map<String, String> props) {
        return CLIENT.sendAsync(request(name, path, props), HttpResponse.BodyHandlers.discarding())
                     .thenApply(HttpResponse::statusCode);
    }
}
