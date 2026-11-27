package it.comfy.netflush;

import io.netty.channel.Channel;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.flush.FlushConsolidationHandler;
import org.bukkit.entity.Player;

import java.util.NoSuchElementException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Adds and removes the {@link FlushConsolidationHandler} on a player's pipeline.
 *
 * <p>The handler goes first in the pipeline, right before the socket, so it sees every flush no matter which
 * handler (ViaVersion, PacketEvents, the server itself) started it. Netty pipelines are thread safe, so this can be
 * called from any thread, including Folia's region threads.
 */
final class FlushInjector {

    static final String HANDLER_NAME = "netflush";

    private final PlayerChannels channels;
    private final FlushSettings settings;
    private final Logger logger;

    FlushInjector(PlayerChannels channels, FlushSettings settings, Logger logger) {
        this.channels = channels;
        this.settings = settings;
        this.logger = logger;
    }

    /** @return whether the handler was added (false if the player is offline or already has it) */
    boolean inject(Player player) {
        Channel channel = channel(player);
        if (channel == null || !channel.isActive()) {
            return false;
        }
        ChannelPipeline pipeline = channel.pipeline();
        if (pipeline.get(HANDLER_NAME) != null) {
            return false;
        }
        try {
            pipeline.addFirst(HANDLER_NAME, new FlushConsolidationHandler(
                    settings.explicitFlushAfterFlushes(), settings.consolidateWhenNoReadInProgress()));
            return true;
        } catch (IllegalArgumentException alreadyAdded) {
            // Another thread added it in the meantime.
            return false;
        }
    }

    /** Removing the handler flushes whatever it was still holding. */
    void remove(Player player) {
        Channel channel = channel(player);
        if (channel == null) {
            return;
        }
        try {
            channel.pipeline().remove(HANDLER_NAME);
        } catch (NoSuchElementException notThere) {
            // Never added, or the connection is already closed.
        }
    }

    private Channel channel(Player player) {
        try {
            return channels.channel(player);
        } catch (Throwable t) {
            logger.log(Level.WARNING, "Can't reach the connection of " + player.getName(), t);
            return null;
        }
    }
}
