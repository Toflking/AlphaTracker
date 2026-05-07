import dev.redcoke.mcserverping.MCServerPing;
import dev.redcoke.mcserverping.ServerPingResponse;
import io.github.cdimascio.dotenv.Dotenv;
import org.jetbrains.annotations.NotNull;

import java.net.URI;
import java.net.http.HttpClient;

import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class AlphaTracker {
    private static final String ADDRESS = "alpha.hypixel.net";
    private static final Dotenv DOTENV = Dotenv.configure().ignoreIfMissing().load();
    private static final String WEBHOOK_URL = requireConfig("WEBHOOK_URL");
    private static final String ROLE_ID = requireConfig("ROLE_ID");

    private static int lastMaxPlayers = 99;

    public static void main(String[] args) {
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

        scheduler.scheduleAtFixedRate(() -> {
            try {
                triggerAlphaTracker();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                e.printStackTrace();
            } catch (IOException | TimeoutException e) {
                e.printStackTrace();
            }
        }, 0, 15, TimeUnit.SECONDS);
    }

    private static void triggerAlphaTracker() throws IOException, TimeoutException, InterruptedException {
        ServerPingResponse mcResponse = MCServerPing.getPing(ADDRESS);
        System.out.println(mcResponse.getAsJsonString());

        if (mcResponse.getMaxPlayers() == null) return;

        int maxPlayers = mcResponse.getMaxPlayers();

        if (lastMaxPlayers == -1) {
            lastMaxPlayers = maxPlayers;
            return;
        }

        if (maxPlayers == lastMaxPlayers) return;

        String json = getString(maxPlayers);

        HttpClient client = HttpClient.newHttpClient();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(WEBHOOK_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println(response.body());

        int statusCode = response.statusCode();

        if (statusCode < 200 || statusCode >= 300) {
            System.err.printf("Discord webhook failed with HTTP %d: %s%n", statusCode, response.body());
            return;
        }

        lastMaxPlayers = maxPlayers;
    }

    private static @NotNull String getString(int maxPlayers) {
        String contentString = maxPlayers >= 100
                ? "\"content\": \"<@&%s>\",".formatted(ROLE_ID)
                : "";

        String json = """
                {
                  %s
                  "embeds": [
                    {
                      "title": "Alpha Member Change",
                      "description": "Max Players is now %s",
                      "color": 16777215
                    }
                  ]
                }
                """.formatted(contentString, maxPlayers);
        return json;
    }

    private static String requireConfig(String key) {
        String value = DOTENV.get(key);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required config value: " + key);
        }

        return value;
    }
}
