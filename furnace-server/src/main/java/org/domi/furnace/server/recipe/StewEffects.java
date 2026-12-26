// 수상한 스튜 효과(SuspiciousEffectHolder) — 꽃 아이템 → 효과 하나. 원본: items/stew_effects_<판>.txt (tools/vanilla-data/ExportStewEffects.java).
package org.domi.furnace.server.recipe;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.effect.MobEffect;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

@VanillaPort("net.minecraft.world.level.block.SuspiciousEffectHolder")
public final class StewEffects {

    private StewEffects() { }

    /** getSuspiciousEffect 와 getEffectDuration(틱). */
    public record Stew(MobEffect effect, int duration) {}

    private static volatile Map<String, Stew> table;

    private static Map<String, Stew> table() {
        Map<String, Stew> t = table;
        if (t != null) return t;
        t = new HashMap<>();
        try (InputStream in = org.domi.furnace.server.data.BuiltinResources.stream("items/stew_effects_" + GameVersion.RESOURCE_TAG + ".txt")) {
            if (in == null) throw new IllegalStateException("items/stew_effects_" + GameVersion.RESOURCE_TAG + ".txt is missing");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isEmpty() || line.charAt(0) == '#') continue;
                String[] p = line.split(" ");
                int c = p[1].lastIndexOf(':');
                t.put(p[0], new Stew(MobEffect.byName(p[1].substring(0, c)), Integer.parseInt(p[1].substring(c + 1))));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        table = t;
        return t;
    }

    /** 그 꽃 아이템의 수상한 스튜 효과, 해당 없으면 null. */
    public static Stew of(String item) { return item == null ? null : table().get(item); }
}
