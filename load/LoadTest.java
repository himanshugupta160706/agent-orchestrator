import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/** Usage: java load/LoadTest.java [connections]. Restart the app first so "peak" starts at 0. */
public class LoadTest {
    public static void main(String[] args) {
        int total = args.length > 0 ? Integer.parseInt(args[0]) : 10_000;
        var client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(30)).build();
        var request = HttpRequest.newBuilder(URI.create("http://localhost:8080/api/simulate?tasks=1&millis=10000"))
                .header("X-Agent-Token", System.getenv("AGENT_TOKEN"))
                .POST(HttpRequest.BodyPublishers.noBody()).build();
        var ok = new AtomicInteger();
        var peak = new AtomicInteger();
        var pattern = Pattern.compile("\"peak\":(\\d+)");
        var calls = new ArrayList<CompletableFuture<Void>>();
        for (int i = 0; i < total; i++) {
            calls.add(client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
                if (response.statusCode() == 200) ok.incrementAndGet();
                var match = pattern.matcher(response.body());
                if (match.find()) peak.accumulateAndGet(Integer.parseInt(match.group(1)), Math::max);
            }).exceptionally(error -> null));
        }
        CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new)).join();
        System.out.printf("ok=%d failed=%d serverPeak=%d%n", ok.get(), total - ok.get(), peak.get());
    }
}
