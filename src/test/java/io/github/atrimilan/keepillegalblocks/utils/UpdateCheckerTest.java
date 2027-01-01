package io.github.atrimilan.keepillegalblocks.utils;

import io.papermc.paper.plugin.configuration.PluginMeta;
import org.bukkit.Server;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UpdateCheckerTest {

    private static final String SERVER_VERSION = "26.4.1";
    private static final String SERVER_LOADER = "Paper";

    private static final String KIB_VERSION = "1.6.0";
    private static final String MC_VERSION = "1.20.6"; // Lowest compatible MC version of the plugin

    @Mock
    private JavaPlugin plugin;

    @Mock
    private Server server;

    @Mock
    private PluginMeta pluginMeta;

    @Mock
    private Logger logger;

    @Mock
    private HttpClient httpClient;

    @BeforeEach
    void setUp() {
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getPluginMeta()).thenReturn(pluginMeta);
        lenient().when(plugin.getLogger()).thenReturn(logger);
        when(server.getName()).thenReturn(SERVER_LOADER);
        when(server.getMinecraftVersion()).thenReturn(SERVER_VERSION);
        when(pluginMeta.getName()).thenReturn("KeepIllegalBlocks");
        when(pluginMeta.getAuthors()).thenReturn(List.of("Atrimilan"));
        when(pluginMeta.getVersion()).thenReturn(KIB_VERSION);
        when(pluginMeta.getAPIVersion()).thenReturn(MC_VERSION);
    }

    @Test
    void shouldLogWhenUpdateIsAvailable() {
        stubApiResponse(200, """
                [{"version_number":"1.7.0-mc1.20.6","id":"latest-id"}]
                """); // Newer version than the current plugin version

        UpdateChecker.check(plugin, httpClient);

        verify(logger).info(contains("1.7.0-mc1.20.6"));
        verify(logger).info(contains("https://modrinth.com/plugin/keep-illegal-blocks/version/latest-id"));

        ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).sendAsync(requestCaptor.capture(), any());

        HttpRequest request = requestCaptor.getValue();
        assertTrue(request.uri().toString().contains("?game_versions=[%22" + SERVER_VERSION + "%22]"));
        assertTrue(request.uri().toString().contains("&loaders=[%22" + SERVER_LOADER.toLowerCase() + "%22]"));
        assertEquals("Atrimilan/KeepIllegalBlocks/" + KIB_VERSION + "-mc" + MC_VERSION,
                     request.headers().firstValue("User-Agent").orElseThrow());
    }

    @Test
    void shouldNotLogWhenCurrentVersionIsUpToDate() {
        stubApiResponse(200, """
                [{"version_number":"%s-mc%s","id":"latest-id"}]
                """.formatted(KIB_VERSION, MC_VERSION)); // Same version as the current plugin version

        UpdateChecker.check(plugin, httpClient);

        verify(logger, never()).info(anyString()); // No available update message should be logged
        verify(logger, never()).warning(anyString()); // No incompatible version warning message should be logged
    }

    @Test
    void shouldWarnWhenNoCompatibleVersionsAreAvailable() {
        stubApiResponse(200, "[]");

        UpdateChecker.check(plugin, httpClient);

        verify(logger, never()).info(anyString()); // No available update message should be logged
        verify(logger).warning(contains(SERVER_LOADER + " " + SERVER_VERSION));
    }

    @Test
    void shouldIgnoreUnsuccessfulApiResponse() {
        stubApiResponse(500, null);

        UpdateChecker.check(plugin, httpClient);

        verifyNoInteractions(logger); // Do not log when Modrinth API is unavailable or returns an error
    }

    @SuppressWarnings({"unchecked"})
    private void stubApiResponse(int statusCode, String body) {
        HttpResponse<String> response = mock(HttpResponse.class);

        when(httpClient.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(
                CompletableFuture.completedFuture(response));
        when(response.statusCode()).thenReturn(statusCode);
        if (statusCode == 200) {
            when(response.body()).thenReturn(body);
        }
    }
}
