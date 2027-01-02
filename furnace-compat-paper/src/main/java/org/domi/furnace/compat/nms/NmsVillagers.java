package org.domi.furnace.compat.nms;

import com.google.common.collect.ImmutableSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.domi.furnace.api.Furnace;

/**
 * 주민 종류·직업 레지스트리 shim(엔티티 데이터 설계 D4). 처음 읽을 때 바닐라 bootstrap 차례로 등록하고, 그 번호 순서가 서버 내장 레지스트리 목록
 * ({@code builtIn("minecraft:villager_type")} 7개, {@code builtIn("minecraft:villager_profession")} 15개 — 바닐라 reports/registries.json)과 같은지
 * 그때 본다. 기본값은 바닐라 DefaultedMappedRegistry 처럼 plains·none.
 * 직업 성분은 바닐라 VillagerProfession 등록과 같다(서버 주민 정의와 NmsVillagersTest 가 견준다).
 */
public final class NmsVillagers {

    private NmsVillagers() {}

    /** 바닐라 VillagerProfession.ALL_ACQUIRABLE_JOBS. */
    public static final Predicate<Holder<PoiType>> ALL_ACQUIRABLE_JOBS = holder -> holder.is(PoiTypeTags.ACQUIRABLE_JOB_SITE);

    private static final NmsDefaultedRegistry<VillagerType> TYPES =
            new NmsDefaultedRegistry<>(Registries.VILLAGER_TYPE, ResourceLocation.withDefaultNamespace("plains"));
    private static final NmsDefaultedRegistry<VillagerProfession> PROFESSIONS =
            new NmsDefaultedRegistry<>(Registries.VILLAGER_PROFESSION, ResourceLocation.withDefaultNamespace("none"));
    private static volatile boolean checked;
    private static boolean filling;

    static {
        // 처음 읽을 때 채우고 서버 목록과 견준다 — BuiltInRegistries 필드는 그 전에 생긴다
        TYPES.fillUntil(r -> check(), NmsVillagers.class);
        PROFESSIONS.fillUntil(r -> check(), NmsVillagers.class);
    }

    public static DefaultedRegistry<VillagerType> typeRegistry() { return TYPES; }

    public static DefaultedRegistry<VillagerProfession> professionRegistry() { return PROFESSIONS; }

    /**
     * 바닐라 {@code bootstrap} 처럼 두 레지스트리를 차례로 채우고, 번호 순서가 서버 내장 레지스트리 목록과 같은지 한 번 본다 — 다르면 조용히 틀린 번호를
     * 주지 않는다. 채우는 도중 다시 불리면(같은 스레드) 지나간다.
     */
    private static boolean check() {
        if (checked) return true;
        synchronized (NmsVillagers.class) {
            if (checked) return true;
            if (filling) return false;
            filling = true;
            for (var k : List.of(VillagerType.DESERT, VillagerType.JUNGLE, VillagerType.PLAINS, VillagerType.SAVANNA, VillagerType.SNOW, VillagerType.SWAMP, VillagerType.TAIGA)) {
                TYPES.add(k.location(), new VillagerType());
            }
            for (var k : List.of(VillagerProfession.NONE, VillagerProfession.ARMORER, VillagerProfession.BUTCHER, VillagerProfession.CARTOGRAPHER, VillagerProfession.CLERIC, VillagerProfession.FARMER, VillagerProfession.FISHERMAN, VillagerProfession.FLETCHER, VillagerProfession.LEATHERWORKER, VillagerProfession.LIBRARIAN, VillagerProfession.MASON, VillagerProfession.NITWIT, VillagerProfession.SHEPHERD, VillagerProfession.TOOLSMITH, VillagerProfession.WEAPONSMITH)) {
                PROFESSIONS.add(k.location(), create(k.location().getPath()));
            }
            same("minecraft:villager_type", TYPES);
            same("minecraft:villager_profession", PROFESSIONS);
            checked = true;
        }
        return true;
    }

    private static void same(String registry, NmsDefaultedRegistry<?> r) {
        List<String> have = new java.util.ArrayList<>();
        r.listElements().forEach(h -> have.add(h.key().location().toString()));
        List<String> want = Furnace.server().gameRegistries().builtIn(registry);
        if (!have.equals(want)) throw new IllegalStateException(registry + " differs from the server list: " + have + " vs " + want);
    }

    /** 바닐라 VillagerProfession 등록(이름 → 직업 블록 키·요청 아이템·보조 지점·일 소리). 무직·바보는 직업 블록 없음, 무직만 직업 블록 태그를 얻을 수 있다. */
    private static VillagerProfession create(String name) {
        return switch (name) {
            case "none" -> new VillagerProfession(title(name), PoiType.NONE, ALL_ACQUIRABLE_JOBS, ImmutableSet.of(), ImmutableSet.of(), null);
            case "nitwit" -> new VillagerProfession(title(name), PoiType.NONE, PoiType.NONE, ImmutableSet.of(), ImmutableSet.of(), null);
            case "farmer" -> job(name, PoiTypes.FARMER, ImmutableSet.of(Items.WHEAT, Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.BONE_MEAL),
                    ImmutableSet.of(Blocks.FARMLAND), SoundEvents.VILLAGER_WORK_FARMER);
            case "armorer" -> job(name, PoiTypes.ARMORER, SoundEvents.VILLAGER_WORK_ARMORER);
            case "butcher" -> job(name, PoiTypes.BUTCHER, SoundEvents.VILLAGER_WORK_BUTCHER);
            case "cartographer" -> job(name, PoiTypes.CARTOGRAPHER, SoundEvents.VILLAGER_WORK_CARTOGRAPHER);
            case "cleric" -> job(name, PoiTypes.CLERIC, SoundEvents.VILLAGER_WORK_CLERIC);
            case "fisherman" -> job(name, PoiTypes.FISHERMAN, SoundEvents.VILLAGER_WORK_FISHERMAN);
            case "fletcher" -> job(name, PoiTypes.FLETCHER, SoundEvents.VILLAGER_WORK_FLETCHER);
            case "leatherworker" -> job(name, PoiTypes.LEATHERWORKER, SoundEvents.VILLAGER_WORK_LEATHERWORKER);
            case "librarian" -> job(name, PoiTypes.LIBRARIAN, SoundEvents.VILLAGER_WORK_LIBRARIAN);
            case "mason" -> job(name, PoiTypes.MASON, SoundEvents.VILLAGER_WORK_MASON);
            case "shepherd" -> job(name, PoiTypes.SHEPHERD, SoundEvents.VILLAGER_WORK_SHEPHERD);
            case "toolsmith" -> job(name, PoiTypes.TOOLSMITH, SoundEvents.VILLAGER_WORK_TOOLSMITH);
            case "weaponsmith" -> job(name, PoiTypes.WEAPONSMITH, SoundEvents.VILLAGER_WORK_WEAPONSMITH);
            default -> throw new IllegalStateException("villager profession without a definition: " + name);
        };
    }

    private static VillagerProfession job(String name, ResourceKey<PoiType> site, SoundEvent sound) {
        return job(name, site, ImmutableSet.of(), ImmutableSet.of(), sound);
    }

    private static net.minecraft.network.chat.Component title(String name) { return net.minecraft.network.chat.Component.translatable("entity.minecraft.villager." + name); }

    /** 바닐라처럼 들고 있는·얻을 직업 블록 조건은 따로 만든 두 람다다(record equals 가 다르게 본다). */
    private static VillagerProfession job(String name, ResourceKey<PoiType> site, ImmutableSet<net.minecraft.world.item.Item> requested,
                                          ImmutableSet<net.minecraft.world.level.block.Block> secondary, SoundEvent sound) {
        Predicate<Holder<PoiType>> held = h -> h.is(site);
        Predicate<Holder<PoiType>> acquirable = h -> h.is(site);
        return new VillagerProfession(title(name), held, acquirable, requested, secondary, sound);
    }

    /** 바닐라 VillagerType BY_BIOME(바이옴 이름 → 종류), 표에 없으면 PLAINS. */
    public static ResourceKey<VillagerType> typeForBiome(String biome) {
        String t = switch (biome.startsWith("minecraft:") ? biome.substring(10) : "-") {
            case "badlands", "desert", "eroded_badlands", "wooded_badlands" -> "desert";
            case "bamboo_jungle", "jungle", "sparse_jungle" -> "jungle";
            case "savanna_plateau", "savanna", "windswept_savanna" -> "savanna";
            case "deep_frozen_ocean", "frozen_ocean", "frozen_river", "ice_spikes", "snowy_beach", "snowy_taiga", "snowy_plains", "grove", "snowy_slopes",
                    "frozen_peaks", "jagged_peaks" -> "snow";
            case "swamp", "mangrove_swamp" -> "swamp";
            case "old_growth_spruce_taiga", "old_growth_pine_taiga", "windswept_hills", "windswept_gravelly_hills", "windswept_forest", "taiga" -> "taiga";
            default -> "plains";
        };
        return ResourceKey.create(Registries.VILLAGER_TYPE, ResourceLocation.withDefaultNamespace(t));
    }

}
