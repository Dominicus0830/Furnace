// 기능 플래그(바닐라 FeatureFlags) — 1.21.3: vanilla · winter_drop · trade_rebalance · redstone_experiments · minecart_improvements.
package org.domi.furnace.server.data;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.flag.FeatureFlags")
public final class FeatureFlags {

    public static final String VANILLA = "minecraft:vanilla", WINTER_DROP = "minecraft:winter_drop", TRADE_REBALANCE = "minecraft:trade_rebalance",
            REDSTONE_EXPERIMENTS = "minecraft:redstone_experiments", MINECART_IMPROVEMENTS = "minecraft:minecart_improvements";
    /** 등록 순서(바닐라 REGISTRY). */
    public static final List<String> ALL = List.of(VANILLA, WINTER_DROP, TRADE_REBALANCE, REDSTONE_EXPERIMENTS, MINECART_IMPROVEMENTS);
    public static final Set<String> DEFAULT = Set.of(VANILLA);

    private FeatureFlags() {}

    private static volatile Set<String> enabled = DEFAULT;

    /** 이 서버 월드에 켜진 기능 플래그(데이터 팩 구성이 정해질 때마다 DataPackManager 가 건다). */
    public static void install(Set<String> flags) {
        enabled = Set.copyOf(flags);
        redstoneExperiments = enabled.contains(REDSTONE_EXPERIMENTS);
    }

    private static volatile boolean redstoneExperiments;

    /**
     * 바닐라 FeatureElement.isEnabled: 아이템·블록·엔티티 가운데 winter_drop 것(1.21.3 의 52개 모두 이름에 아래 조각이 있고 바닐라 것에는 없다)은
     * 그 팩을 켠 월드에만 있다. 명령·창작 모드·아이템 사용처럼 바닐라가 거르는 자리에서 부른다.
     */
    public static boolean elementEnabled(String id) {
        if (isEnabled(WINTER_DROP) || !id.startsWith("minecraft:")) return true;
        return !(id.contains("pale_oak") || id.contains("pale_moss") || id.contains("pale_hanging_moss") || id.contains("creaking"));
    }

    /** 바닐라 ItemStack.isItemEnabled(빈 칸은 켜짐). */
    public static boolean stackEnabled(org.domi.furnace.server.entity.ItemStack s) {
        if (s.isEmpty() || !org.domi.furnace.server.item.ItemContext.installed()) return true;
        String name = org.domi.furnace.server.item.ItemContext.name("minecraft:item", s.itemId());
        return name == null || elementEnabled(name);
    }

    /** 레드스톤 실험 기능이 켜졌는가 — 이웃 갱신마다 물으므로 따로 들고 있다. */
    public static boolean redstoneExperiments() { return redstoneExperiments; }

    /** 아이템·기능이 켜져 있는가(ItemStack.isItemEnabled / Level.enabledFeatures().contains). 바닐라 플래그는 늘 켜져 있다. */
    public static boolean isEnabled(String flag) { return VANILLA.equals(flag) || enabled.contains(flag); }

    public static boolean isSubset(Set<String> flags, Set<String> enabled) { return enabled.containsAll(flags); }

    /** 바닐라 FeatureFlags.printMissingFlags — 등록 순서로 ", " 연결. */
    public static String printMissing(Set<String> enabled, Set<String> required) {
        return ALL.stream().filter(f -> required.contains(f) && !enabled.contains(f)).collect(Collectors.joining(", "));
    }

    /** 알려진 플래그만 남긴다(모르는 이름은 바닐라처럼 경고 후 무시). */
    public static Set<String> known(Iterable<String> names, org.slf4j.Logger log) {
        Set<String> out = new LinkedHashSet<>();
        for (String n : names) {
            String id = ResourceId.parse(n).toString();
            if (ALL.contains(id)) out.add(id);
            else log.warn("Unknown feature flag: {}", id);
        }
        return out;
    }
}
