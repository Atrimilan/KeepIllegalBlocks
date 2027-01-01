package io.github.atrimilan.keepillegalblocks.utils;

import io.github.atrimilan.keepillegalblocks.config.Config;
import io.github.atrimilan.keepillegalblocks.config.ConfigManager;
import io.github.atrimilan.keepillegalblocks.config.Rule;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.Plugin;

public class KibMetrics {

    private static final int SERVICE_ID = 28933;

    private KibMetrics() {
    }

    public static void init(Plugin plugin, ConfigManager configManager) {
        Metrics metrics = new Metrics(plugin, SERVICE_ID);

        metrics.addCustomChart(new SimplePie( // Enabled in game modes
                Rule.ONLY_USE_KIB_IN_CREATIVE_MODE.getName(), () -> getGameModeLabel(configManager.getConfig())));

        metrics.addCustomChart(new SimplePie( // PacketEvents status
                Rule.USE_PACKET_EVENTS_IF_DETECTED.getName(), () -> getPacketEventsLabel(configManager.getConfig())));

        metrics.addCustomChart(new SimplePie( // Max blocks recorded
                Rule.MAX_BLOCKS.getName(), () -> getMaxBlocksLabel(configManager.getConfig().maxBlocks())));
    }

    static String getGameModeLabel(Config config) {
        return config.onlyEnabledInCreativeMode() ? "Creative mode only" : "All game modes";
    }

    static String getPacketEventsLabel(Config config) {
        if (!config.usePacketEventsIfDetected()) return "Disabled";
        if (!config.packetEventsPresent()) return "Not detected";
        return "In use";
    }

    static String getMaxBlocksLabel(int maxBlocks) {
        if (maxBlocks <= 0) return "Disabled";
        if (maxBlocks <= 100) return "<= 100";
        if (maxBlocks <= 500) return "101 - 500";
        if (maxBlocks <= 1000) return "501 - 1000";
        if (maxBlocks <= 5000) return "1001 - 5000";
        return "> 5000";
    }
}
