package com.twoi.combatdoll.compat;

/**
 * Presence marker for the shared 2i recall key protocol. When UselessStretcher is installed,
 * the independent mod neither creates nor consumes a recall key mapping (B by default).
 * UselessStretcher must keep its own recall mapping and its legacy packet. The independent
 * mod routes that packet to its own recall handler first, then lets the legacy handler run
 * if the request remains unhandled. The legacy handler owns returns from the legacy starfield.
 * Detect this marker with {@code Class.forName(name, false, loader)}.
 */
public final class StretcherRecallKeyV1 {
    private StretcherRecallKeyV1() { }
}
