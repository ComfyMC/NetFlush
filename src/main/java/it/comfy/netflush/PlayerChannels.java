package it.comfy.netflush;

import io.netty.channel.Channel;
import org.bukkit.entity.Player;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Finds the Netty channel behind a {@link Player}.
 *
 * <p>The API doesn't expose it, so it is read from the server internals:
 * {@code CraftPlayer.getHandle()} &rarr; {@code ServerPlayer.connection} &rarr;
 * {@code ServerCommonPacketListenerImpl.connection} &rarr; {@code Connection.channel}.
 * Fields are looked up by type rather than by name, so a renamed field doesn't break it.
 * Everything is resolved once at startup: if the layout ever changes, the plugin fails on enable instead of on
 * every join.
 */
final class PlayerChannels {

    private static final String CRAFT_PLAYER = "org.bukkit.craftbukkit.entity.CraftPlayer";
    private static final String GAME_LISTENER = "net.minecraft.server.network.ServerGamePacketListenerImpl";
    private static final String CONNECTION = "net.minecraft.network.Connection";

    private final MethodHandle getHandle;
    private final MethodHandle listener;
    private final MethodHandle connection;
    private final MethodHandle channel;

    private PlayerChannels(MethodHandle getHandle, MethodHandle listener, MethodHandle connection,
                           MethodHandle channel) {
        this.getHandle = getHandle;
        this.listener = listener;
        this.connection = connection;
        this.channel = channel;
    }

    static PlayerChannels resolve() throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.lookup();

        Class<?> craftPlayer = Class.forName(CRAFT_PLAYER);
        Method getHandle = craftPlayer.getMethod("getHandle");
        Class<?> serverPlayer = getHandle.getReturnType();
        Class<?> gameListener = Class.forName(GAME_LISTENER);
        Class<?> connection = Class.forName(CONNECTION);

        return new PlayerChannels(
                lookup.unreflect(getHandle),
                lookup.unreflectGetter(fieldOfType(serverPlayer, gameListener)),
                lookup.unreflectGetter(fieldOfType(gameListener, connection)),
                lookup.unreflectGetter(fieldOfType(connection, Channel.class)));
    }

    /** @return the player's channel, or null if the player has no connection (yet, or anymore) */
    Channel channel(Player player) throws Throwable {
        Object serverPlayer = getHandle.invoke(player);
        Object gameListener = listener.invoke(serverPlayer);
        if (gameListener == null) {
            return null;
        }
        Object conn = connection.invoke(gameListener);
        return conn == null ? null : (Channel) channel.invoke(conn);
    }

    /** First field, in the class or its superclasses, whose type is {@code type} or a subtype of it. */
    private static Field fieldOfType(Class<?> owner, Class<?> type) throws NoSuchFieldException {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (type.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    return field;
                }
            }
        }
        throw new NoSuchFieldException("no " + type.getName() + " field in " + owner.getName());
    }
}
