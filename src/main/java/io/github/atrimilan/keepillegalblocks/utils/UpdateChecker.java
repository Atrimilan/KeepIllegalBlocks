package io.github.atrimilan.keepillegalblocks.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;

public class UpdateChecker {

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private UpdateChecker() {
    }

    /**
     * Call the Modrinth API to check if a newer version of the plugin is available. Log a message in the console if an
     * update is available and compatible with the current server version and loader.
     */
    public static void check(JavaPlugin plugin) {
        check(plugin, HTTP_CLIENT);
    }

    static void check(JavaPlugin plugin, HttpClient httpClient) {
        String serverLoader = plugin.getServer().getName();
        String serverVersion = plugin.getServer().getMinecraftVersion(); // Version of the MC server

        String pluginName = plugin.getPluginMeta().getName();
        String author = plugin.getPluginMeta().getAuthors().isEmpty() ? "" : //
                        plugin.getPluginMeta().getAuthors().getFirst();
        String kibVersion = plugin.getPluginMeta().getVersion(); // Current plugin version on the server
        String mcVersion = plugin.getPluginMeta().getAPIVersion(); // Lowest compatible MC version of the plugin

        // Example: Atrimilan/KeepIllegalBlocks/1.6.0-mc1.20.6
        String userAgent = author + "/" + pluginName + "/" + kibVersion + "-mc" + mcVersion;

        // Example: ?game_versions=["26.4.1"]&loaders=["paper"]
        String url = "https://api.modrinth.com/v2/project/i4WvDCnD/version" //
                     + "?game_versions=[%22" + serverVersion + "%22]"  //
                     + "&loaders=[%22" + serverLoader.toLowerCase() + "%22]";

        HttpRequest request = HttpRequest.newBuilder(URI.create(url)) //
                .timeout(Duration.ofSeconds(10)) //
                .header("User-Agent", userAgent) //
                .build();

        httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString()) //
                .thenAccept(res -> {
                    if (res.statusCode() != 200) return;

                    JsonArray modrinthVersions = JsonParser.parseString(res.body()).getAsJsonArray();
                    if (modrinthVersions.isEmpty()) {
                        plugin.getLogger().warning( //
                                "KIB has not been tested with " + serverLoader + " " + serverVersion +
                                ", proceed at your own risk.");
                        return;
                    }

                    JsonObject latestVersion = modrinthVersions.get(0).getAsJsonObject();
                    String latestPluginVersion = latestVersion.get("version_number").getAsString();
                    if (compareVersions(kibVersion, extractKibVersion(latestPluginVersion)) < 0) {
                        plugin.getLogger().info( //
                                "KIB has updated! The latest version '" + latestPluginVersion +
                                "' is available here: https://modrinth.com/plugin/keep-illegal-blocks/version/" +
                                latestVersion.get("id").getAsString() + " (compatible with " + serverLoader + " " +
                                serverVersion + ")");
                    }
                }).exceptionally(ignored -> null);
    }

    /**
     * Extract the KIB version from the specified plugin version
     *
     * @param version The plugin version (e.g. {@code 1.5.1-mc1.20.6})
     * @return The KIB version (e.g. {@code 1.5.1})
     */
    private static String extractKibVersion(String version) {
        int index = version.indexOf("-mc");
        return index >= 0 ? version.substring(0, index) : version;
    }

    /**
     * Compare two versions using SemVer ({@code X.Y.Z}).
     *
     * @return the value {@code 0} if {@code a == b}; a value less than {@code 0} if {@code a < b}; and a value greater
     * than {@code 0} if {@code a > b}
     */
    private static int compareVersions(String a, String b) {
        try {
            int[] arrayA = Arrays.stream(a.split("\\.")).mapToInt(Integer::parseInt).toArray();
            int[] arrayB = Arrays.stream(b.split("\\.")).mapToInt(Integer::parseInt).toArray();
            int maxLength = Math.max(arrayA.length, arrayB.length);

            for (int i = 0; i < maxLength; i++) {
                int partA = i < arrayA.length ? arrayA[i] : 0; // Add '0' to make sure both versions have the same
                int partB = i < arrayB.length ? arrayB[i] : 0; // length (e.g. if length is 3, "1.6" becomes "1.6.0")
                if (partA != partB) return Integer.compare(partA, partB);
            }
            return 0;
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
