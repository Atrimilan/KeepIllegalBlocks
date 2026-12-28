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

        // Enabled in game modes
        metrics.addCustomChart(new SimplePie(Rule.ONLY_USE_KIB_IN_CREATIVE_MODE.getName(), () -> {
            boolean onlyEnabledInCreativeMode = configManager.getConfig().onlyEnabledInCreativeMode();
            return onlyEnabledInCreativeMode ? "Creative mode only" : "All game modes";
        }));

        // PacketEvents status
        metrics.addCustomChart(new SimplePie(Rule.USE_PACKET_EVENTS_IF_DETECTED.getName(), () -> {
            Config config = configManager.getConfig();
            if (!config.usePacketEventsIfDetected()) return "Disabled";
            if (!config.packetEventsPresent()) return "Not detected";
            return "In use";
        }));

        // Max blocks recorded
        metrics.addCustomChart(new SimplePie(Rule.MAX_BLOCKS.getName(), () -> {
            int maxBlocks = configManager.getConfig().maxBlocks();
            if (maxBlocks <= 0) return "Disabled";
            if (maxBlocks <= 100) return "<= 100";
            if (maxBlocks <= 500) return "101 - 500";
            if (maxBlocks <= 1000) return "501 - 1000";
            if (maxBlocks <= 5000) return "1001 - 5000";
            return "> 5000";
        }));
    }
}
