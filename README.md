# Watchdog for Java

[![GitHub v0.1.1](https://img.shields.io/badge/GitHub-v0.1.1-24292f)](https://github.com/watchdogio/watchdog-java/releases/tag/v0.1.1) [![Maven Central pending](https://img.shields.io/badge/Maven%20Central-pending-966100)](#install)

A thread-safe client backed by the JDK HTTP client with blocking and CompletableFuture APIs.

## Install

Maven Central publication is pending. [Download the v0.1.1 source](https://github.com/watchdogio/watchdog-java/archive/refs/tags/v0.1.1.zip), extract it and run `mvn install` in the extracted directory with Maven 3.9 and JDK 17. For Gradle builds, include `mavenLocal()` in your dependency repositories.

Use JDK 17+. Add the dependency to your Maven project.

```xml
<dependency>
  <groupId>io.watchdog</groupId>
  <artifactId>watchdog-java</artifactId>
  <version>0.1.1</version>
</dependency>
```

For Gradle use `implementation("io.watchdog:watchdog-java:0.1.1")` with Maven Central enabled.

## Record a view and an action

Use your public site ID and your own [first-party HTTPS endpoint](https://watchdog.io/docs/first-party#wire-contract-for-any-server). Keep the proxy key on the server. Run these calls only after consent.

```java
import io.watchdog.analytics.Watchdog;
import java.io.IOException;
import java.util.Map;

class Catalog {
    private final Watchdog client = new Watchdog(
        "https://example.org/insights", "wd_YOUR_SITE_ID");

    void visible() throws IOException, InterruptedException {
        int status = client.pageview("/catalog");
        if (status != 202) System.err.println("Watchdog returned " + status);
    }

    java.util.concurrent.CompletableFuture<Integer> onSort() {
        return client.sendAsync("SortChanged", "/catalog", Map.of("sort", "price"));
    }
}
```

Use `pageview` and `send` on a worker thread. The asynchronous method validates arguments immediately, then returns a future. Handle failed futures and restore the interrupt flag if you catch `InterruptedException` without propagating it. Pass string properties and a non-null map, such as `Map.of()` for no properties.

The client is immutable. In Spring applications, create a singleton `@Bean` for the endpoint and inject it through the constructor. Keep event data local to each call. The Maven artifact uses the `io.watchdog.analytics` package, so existing single-file users should add the import above.

## What gets counted

Send one `pageview` per visible screen change. A custom action such as `SortChanged` counts separately and does not extend the five-minute online window. Use stable paths like `/catalog` without queries, fragments or customer IDs. Properties are stored in your archive. Leave personal information out.

Names must be nonblank and fit in 80 UTF-8 bytes. Paths start with `/` and fit in 1,024 bytes. Serialized properties have a 2,048-byte limit. The entire request must fit in 32,768 bytes.

| Result | How to handle it |
| --- | --- |
| 202 | Accepted. Check the screen or action in Real-time. |
| 204 | Dropped. Do not retry. |
| 400 or 413 | Check field names, types and UTF-8 sizes. |
| 403 or 404 | Check your site ID, proxy route, key and origin policy. |
| Other status or transport failure | Delivery is uncertain. Replaying the event can double count it. |

Requests describe the device making the call. Native apps usually omit `Origin`. For strict websites, use a separate app site with relaxed origins. Never fabricate an origin. For server-side forwarding, follow the [proxy rules](https://watchdog.io/docs/first-party) to preserve visitor attribution. See the [collection guide](https://watchdog.io/docs/native-apps) for the wire format.

## Development

Run `mvn clean verify` with Maven 3.9 and JDK 17. The build runs the offline tests and creates binary, sources and API documentation JARs.

## License

[MIT](https://github.com/watchdogio/watchdog-java/blob/v0.1.1/LICENSE) · Copyright 2026 Watchdog.io
