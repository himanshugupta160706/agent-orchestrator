import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.*;

/** Usage: java dashboard/Dashboard.java. Type a number + Enter to send tasks, q to quit. */
public class Dashboard {
    public static void main(String[] args) throws Exception {
        String base = args.length > 0 ? args[0] : "http://localhost:8080";
        String token = System.getenv("AGENT_TOKEN");
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        Thread.ofPlatform().daemon().start(() -> {
            try (var in = new BufferedReader(new InputStreamReader(System.in))) {
                for (String line; (line = in.readLine()) != null; ) {
                    if (line.trim().equals("q")) System.exit(0);
                    if (!line.trim().matches("\\d{1,4}")) continue;
                    var task = HttpRequest.newBuilder(URI.create(base + "/api/tasks?millis=8000"))
                            .header("X-Agent-Token", token).POST(HttpRequest.BodyPublishers.noBody()).build();
                    for (int i = 0; i < Integer.parseInt(line.trim()); i++) {
                        http.sendAsync(task, HttpResponse.BodyHandlers.discarding());
                    }
                }
            } catch (Exception e) {
                System.out.println("input error: " + e.getMessage());
            }
        });
        var request = HttpRequest.newBuilder(URI.create(base + "/api/cluster"))
                .header("X-Agent-Token", token).build();
        while (true) {
            var out = new StringBuilder("\033[H\033[2JVirtual thread states (number = send tasks, q = quit)\n\n");
            out.append(String.format("%-30s %8s %8s %10s %7s%n", "NODE", "RUNNING", "WAITING", "COMPLETED", "FAILED"));
            try {
                var response = http.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) out.append("HTTP ").append(response.statusCode());
                else response.body().lines().forEach(row ->
                        out.append(String.format("%-30s %8s %8s %10s %7s%n", (Object[]) row.split(" "))));
            } catch (java.io.IOException e) {
                out.append("cannot reach ").append(base);
            }
            System.out.println(out);
            Thread.sleep(1000);
        }
    }
}
