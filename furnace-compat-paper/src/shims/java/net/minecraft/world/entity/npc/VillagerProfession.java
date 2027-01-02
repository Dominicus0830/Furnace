package net.minecraft.world.entity.npc;

import com.google.common.collect.ImmutableSet;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.domi.furnace.compat.nms.NmsVillagers;

/**
 * 주민 직업(Mojang 이름 shim, 엔티티 데이터 설계 D4). 바닐라 record 와 같은 여섯 성분이고, 1.21.5 부터 상수는 등록 이름, 값은 내장 레지스트리
 * {@code minecraft:villager_profession} 에 있다.
 * 직업 블록·요청 아이템·보조 지점·일 소리는 바닐라 등록과 같다({@link NmsVillagers} — 서버 주민 정의와 시험으로 견준다).
 */
record VillagerProfession {

    /** 바닐라: 직업 블록 태그 #acquirable_job_site 에 드는 관심 지점. */
    public static final Predicate<Holder<PoiType>> ALL_ACQUIRABLE_JOBS = NmsVillagers.ALL_ACQUIRABLE_JOBS;

    public static final ResourceKey<VillagerProfession> NONE = createKey("none");
    public static final ResourceKey<VillagerProfession> ARMORER = createKey("armorer");
    public static final ResourceKey<VillagerProfession> BUTCHER = createKey("butcher");
    public static final ResourceKey<VillagerProfession> CARTOGRAPHER = createKey("cartographer");
    public static final ResourceKey<VillagerProfession> CLERIC = createKey("cleric");
    public static final ResourceKey<VillagerProfession> FARMER = createKey("farmer");
    public static final ResourceKey<VillagerProfession> FISHERMAN = createKey("fisherman");
    public static final ResourceKey<VillagerProfession> FLETCHER = createKey("fletcher");
    public static final ResourceKey<VillagerProfession> LEATHERWORKER = createKey("leatherworker");
    public static final ResourceKey<VillagerProfession> LIBRARIAN = createKey("librarian");
    public static final ResourceKey<VillagerProfession> MASON = createKey("mason");
    public static final ResourceKey<VillagerProfession> NITWIT = createKey("nitwit");
    public static final ResourceKey<VillagerProfession> SHEPHERD = createKey("shepherd");
    public static final ResourceKey<VillagerProfession> TOOLSMITH = createKey("toolsmith");
    public static final ResourceKey<VillagerProfession> WEAPONSMITH = createKey("weaponsmith");

    private static ResourceKey<VillagerProfession> createKey(String name) {
        return ResourceKey.create(net.minecraft.core.registries.Registries.VILLAGER_PROFESSION, net.minecraft.resources.ResourceLocation.withDefaultNamespace(name));
    }
}
