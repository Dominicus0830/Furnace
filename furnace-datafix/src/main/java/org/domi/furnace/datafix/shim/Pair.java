// SPDX-License-Identifier: GPL-3.0-only
// com.mojang.datafixers.util.Pair 자리.
package org.domi.furnace.datafix.shim;

public record Pair<F, S>(F first, S second) {
    public static <F, S> Pair<F, S> of(F first, S second) { return new Pair<>(first, second); }

    public F getFirst() { return first; }

    public S getSecond() { return second; }
}
