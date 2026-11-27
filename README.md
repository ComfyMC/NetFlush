# NetFlush

A tiny Folia/Paper plugin that sends the game packets of each player in fewer, larger writes.

## The problem

The server writes and flushes every packet on its own. Each flush is a `write()` syscall and, with
`TCP_NODELAY`, its own TCP segment. With many players close together (a spawn, a hub, an event) that is
hundreds of thousands of tiny segments per second, and the network threads spend their time in the kernel
instead of encoding packets. When they fall behind, players see others freeze or stutter while TPS stays at 20.

## What it does

When a player joins, NetFlush puts Netty's
[`FlushConsolidationHandler`](https://netty.io/4.2/api/io/netty/handler/flush/FlushConsolidationHandler.html)
at the head of their pipeline. Flushes are held while the network thread still has queued writes for that
connection, then everything goes out in a single write.

- No tick of delay: the write happens as soon as the network thread runs out of queued work.
- Nothing about the packets changes: same packets, same order, fewer syscalls.
- Works with ViaVersion, PacketEvents and anything else in the pipeline, because the handler sits right before
  the socket.

## Results

Folia 26.1.2, a spawn with 1,000 players (bots) spread over 20 areas, 32 threads:

| | Before | After |
|---|---|---|
| TCP segments sent per second | ~557,000 | ~145,000 |
| Average segment size | ~200 bytes | ~680 bytes |
| Kernel (`sys`) time per core | ~13% | ~3% |
| Idle time per core | ~40% | ~56% |

Your numbers depend on how many players see each other: the more packets per player, the bigger the gain.

## Install

1. Drop `netflush-<version>.jar` in `plugins/`.
2. Restart the server.

The log shows `Coalescing flushes (...)` when it's on. To turn it off, remove the jar and restart.

## Configuration

`plugins/NetFlush/config.yml`, read at startup:

| Option | Default | Meaning |
|---|---|---|
| `explicit-flush-after-flushes` | `256` | Flushes that may be held before one is forced through. A safety cap only. |
| `consolidate-when-no-read-in-progress` | `true` | Also hold flushes outside a read. Game packets are written by the tick threads, so leave it on. |

## Compatibility

- Tested on Folia 26.1.2. It needs a Mojang-mapped server (Paper and Folia 1.20.5 or newer); other versions
  haven't been tested.
- Packets sent before `PlayerJoinEvent` (login and configuration) are not affected.
- There is no API for the player's channel, so it is read from the server internals by type, not by name. If a
  server update changes that layout, the plugin says so and disables itself on startup.

## Build

Needs JDK 25 and Maven.

```
mvn package
```

The jar is in `target/`.

## License

[MIT](LICENSE)
