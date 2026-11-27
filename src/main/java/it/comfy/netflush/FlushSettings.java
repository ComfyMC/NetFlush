package it.comfy.netflush;

import org.bukkit.configuration.file.FileConfiguration;

/**
 * Options passed to Netty's {@link io.netty.handler.flush.FlushConsolidationHandler}.
 *
 * @param explicitFlushAfterFlushes   how many flushes may be held back before one is forced through
 * @param consolidateWhenNoReadInProgress also hold flushes that happen outside a read, which is where almost all
 *                                        game packets come from (they are written by the tick threads)
 */
record FlushSettings(int explicitFlushAfterFlushes, boolean consolidateWhenNoReadInProgress) {

    static final int DEFAULT_FLUSHES = 256;

    FlushSettings {
        if (explicitFlushAfterFlushes < 1) {
            throw new IllegalArgumentException("explicit-flush-after-flushes must be at least 1");
        }
    }

    static FlushSettings from(FileConfiguration config) {
        return new FlushSettings(
                Math.max(1, config.getInt("explicit-flush-after-flushes", DEFAULT_FLUSHES)),
                config.getBoolean("consolidate-when-no-read-in-progress", true));
    }

    @Override
    public String toString() {
        return "explicit-flush-after-flushes=" + explicitFlushAfterFlushes
                + ", consolidate-when-no-read-in-progress=" + consolidateWhenNoReadInProgress;
    }
}
