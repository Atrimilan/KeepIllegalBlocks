package io.github.atrimilan.keepillegalblocks.utils;

import io.github.atrimilan.keepillegalblocks.config.Config;
import io.github.atrimilan.keepillegalblocks.config.ConfigManager;
import org.bstats.bukkit.Metrics;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedConstruction;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KibMetricsTest {

    @Mock
    private Plugin plugin;

    @Mock
    private ConfigManager configManager;

    @Test
    void shouldRegisterCustomCharts() {
        try (MockedConstruction<Metrics> metricsConstruction = mockConstruction(Metrics.class)) {
            KibMetrics.init(plugin, configManager);

            Metrics metrics = metricsConstruction.constructed().getFirst();
            verify(metrics, times(3)).addCustomChart(any());
        }
    }

    @Test
    void shouldGetGameModeLabel() {
        Config creativeOnly = new Config(false, 0, true, false, Map.of(), Map.of());
        Config allGameModes = new Config(false, 0, false, false, Map.of(), Map.of());

        assertEquals("Creative mode only", KibMetrics.getGameModeLabel(creativeOnly));
        assertEquals("All game modes", KibMetrics.getGameModeLabel(allGameModes));
    }

    @Test
    void shouldGetPacketEventsLabel() {
        Config disabled = new Config(true, 0, false, false, Map.of(), Map.of());
        Config notDetected = new Config(false, 0, false, true, Map.of(), Map.of());
        Config inUse = new Config(true, 0, false, true, Map.of(), Map.of());

        assertEquals("Disabled", KibMetrics.getPacketEventsLabel(disabled));
        assertEquals("Not detected", KibMetrics.getPacketEventsLabel(notDetected));
        assertEquals("In use", KibMetrics.getPacketEventsLabel(inUse));
    }

    @Test
    void shouldGetMaxBlocksLabel() {
        assertEquals("Disabled", KibMetrics.getMaxBlocksLabel(0));
        assertEquals("Disabled", KibMetrics.getMaxBlocksLabel(-1));
        assertEquals("<= 100", KibMetrics.getMaxBlocksLabel(100));
        assertEquals("101 - 500", KibMetrics.getMaxBlocksLabel(101));
        assertEquals("501 - 1000", KibMetrics.getMaxBlocksLabel(501));
        assertEquals("1001 - 5000", KibMetrics.getMaxBlocksLabel(1001));
        assertEquals("> 5000", KibMetrics.getMaxBlocksLabel(5001));
    }
}
