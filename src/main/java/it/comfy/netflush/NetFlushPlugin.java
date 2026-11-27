package it.comfy.netflush;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/**
 * Entry point: reads the config, then adds the flush handler to every player that joins
 * (and to the ones already online, so the plugin also works after a reload).
 */
public final class NetFlushPlugin extends JavaPlugin implements Listener {

    private FlushInjector injector;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        FlushSettings settings = FlushSettings.from(getConfig());

        PlayerChannels channels;
        try {
            channels = PlayerChannels.resolve();
        } catch (ReflectiveOperationException e) {
            getLogger().log(Level.SEVERE, "This server version isn't supported: can't reach the player connections", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        injector = new FlushInjector(channels, settings, getLogger());
        getServer().getPluginManager().registerEvents(this, this);

        int injected = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (injector.inject(player)) {
                injected++;
            }
        }
        getLogger().info("Coalescing flushes (" + settings + ")"
                + (injected > 0 ? ", added to " + injected + " online players" : ""));
    }

    @Override
    public void onDisable() {
        if (injector == null) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            injector.remove(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        injector.inject(event.getPlayer());
    }
}
