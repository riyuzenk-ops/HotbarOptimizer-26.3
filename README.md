# HotbarOptimizer

Client-side-only Fabric mod for **Minecraft 26.3**. It removes the client-side wait between changing the selected hotbar slot and the slot packet being queued for the server.

> **Build status: not compiled by the author.** The project was written in a sandbox with no network access and no Minecraft/Fabric jars, so the first real compile happens in your GitHub Action. See "Unverified" below.

## What it actually optimizes

Vanilla sends `ServerboundSetCarriedItemPacket` only from `MultiPlayerGameMode#ensureHasSentCarriedItem()`. That method runs at the start of the next client tick and right before attack/use/destroy. Consequences:

* A slot change made between ticks (mouse wheel, number key) waits up to one tick (up to 50 ms) before the packet is queued.
* Another packet sent in the same tick right after the change (for example swap-offhand) can be queued *before* the slot packet, so the server acts on the old slot.

HotbarOptimizer hooks `Inventory#setSelectedSlot` (every vanilla slot write goes through it) and calls vanilla's own `ensureHasSentCarriedItem()` immediately. Vanilla still builds and sends the packet from the live selected slot, so the mod can never send a stale slot, and vanilla's `carriedIndex` check prevents duplicate packets.

It does not make the server process anything sooner, and it does not bypass any server-side packet limit.

## Settings (`config/hotbaroptimizer.json`, also in Mod Menu with Cloth Config)

| Setting | Default | Effect |
|---|---|---|
| Enable Mod | on | Off = vanilla behaviour. |
| Sync Timing | 0.1 Tick (5ms) | **0.1**: dispatch immediately, no waiting. **0.5 / 1.0**: hold the update up to 25 / 50 ms so a burst of scrolling becomes one packet. A held update is released early before any slot-dependent packet (swap-offhand, use, interact, drop, container click) so ordering stays correct. Held modes are *slower* than 0.1 by design. |
| Force Netty Flush | on | Calls `Connection#flushChannel()` right after a slot packet was actually queued, if that method exists in this Minecraft build (looked up by name once; logs a warning and does nothing if missing). Vanilla `send` normally already flushes, so the practical gain may be zero. A flush never guarantees earlier delivery. |
| Anti-Spam Protection | on | At most one early slot packet per client tick. Extra slot changes within that tick are merged and sent before the next slot-dependent packet or at the next tick. Off = every slot change is sent immediately. |

Changes apply immediately after saving; no restart needed. There is no custom timing slider because the three fixed modes cover the requested behaviour and an extra slider would be one more thing to keep honest.

## Threading

* No `Thread.sleep`. The default mode never schedules anything.
* Held modes use one lazily created daemon `ScheduledThreadPoolExecutor`. It touches no Minecraft state: it only posts a task back to the client thread with `Minecraft#execute`. It is shut down by a JVM shutdown hook.
* Each held window is stamped with a generation number. Reconnects, config changes and early release invalidate it, so a late task cannot run. State is bound to the current `ClientPacketListener`, so nothing is sent while disconnected and a new login starts clean (vanilla recreates `carriedIndex` on login).

## Verified versions

| Item | Value | Source |
|---|---|---|
| Minecraft | 26.3 | minecraft.net release notes (26.3 pre-releases / RC) |
| Java | 25 | Fabric/mod docs for 26.x state Java 25 is required; Java 21 is **not** compatible with 26.x, so this project uses 25 |
| Loom plugin | `net.fabricmc.fabric-loom` `1.19-SNAPSHOT` | FabricMC/fabric-example-mod branch `26.3`, as quoted in a third-party issue that read it via the GitHub API; Fabric docs for the plugin id |
| Fabric Loader | 0.20.1 | same |
| Fabric API | 0.166.2+26.3 | same, plus CurseForge file listing |
| Cloth Config | 26.3.159 | third-party mod READMEs (not read from Maven directly) |
| Mod Menu | 21.0.0 | same |
| Gradle | latest, installed by `gradle/actions/setup-gradle@v6` (`gradle-version: current`); no wrapper committed | gradle.org docs for the action |
| Actions | checkout@v6, setup-java@v5, setup-gradle@v6, upload-artifact@v7 | versions seen in current public workflows |

The Fabric example mod and related pages should be re-checked at https://fabricmc.net/develop/ before you change any version.

## Unverified (needs the first real build/launch)

I could not read Minecraft 26.3's decompiled source. These come from stack traces and other developers' write-ups for 26.1–26.3, not from the jar itself:

* `MultiPlayerGameMode#ensureHasSentCarriedItem()` (no args), field `carriedIndex`, `Inventory#setSelectedSlot(int)` / `getSelectedSlot()`: confirmed by name; exact descriptors assumed.
* `ClientCommonPacketListenerImpl#send(Packet)`: assumed from earlier versions (its injection uses `require = 0`, so a mismatch disables only the ordering guard).
* `Connection#flushChannel()`: unknown for 26.3; the mod survives its absence.
* Cloth Config package `me.shedaniel.clothconfig2.api` and Mod Menu `ModMenuApi`: assumed unchanged.

If CI fails with "cannot find symbol" or the game crashes at launch with a Mixin error, the log names the exact method that differs.

## Build locally

Install JDK 25 and a recent Gradle 9.x, then `gradle build`. The jar is `build/libs/hotbaroptimizer-1.0.0.jar` (ignore `-sources`). Run `gradle wrapper` if you want a wrapper.

## Install

Minecraft 26.3, Fabric Loader 0.19.5+, Fabric API, Java 25. Optional: Mod Menu and Cloth Config for the settings screen.
