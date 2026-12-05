package org.domi.furnace.compat.nms;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * 필드 리다이렉트 대상(item-inventory.spec 의 {@code =>} 줄): 아이템 표가 ShimCtor 로 만든 아이템 객체의 Paper 생성자 필드를 바닐라
 * {@code Items} 등록 인자로 보여 준다. 1.21.1 바닐라 Items 의 등록 규칙(이름 = 인자)을 따르고, 값은 모두 고정 표라 어느 스레드에서 읽어도 된다(pure).
 */
public final class NmsItemFields {

    private NmsItemFields() {}

    private static String path(Item self) {
        String id = self.furnaceKey();
        if (!id.startsWith("minecraft:")) throw new IllegalStateException("not a vanilla item: " + id);
        return id.substring("minecraft:".length());
    }

    /** 바닐라 BlockItem.block(AirItem.block 도): 그 아이템을 놓는 블록 — 손 getBlock 연결과 같은 블록 표. */
    public static Block block(Item self) { return NmsBlocks.byItem(self); }

    private static final java.util.concurrent.ConcurrentHashMap<Item, Block> WALL = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 바닐라 StandingAndWallBlockItem.wallBlock: 같은 아이템을 내는 두 블록 중 서 있는 쪽(getBlock) 아닌 것(횃불↔벽 횃불, 깃발↔벽 깃발, 표지판↔벽 표지판,
     * 머리↔벽 머리, 산호 부채↔벽 산호 부채 — Items 등록과 같다).
     */
    public static Block wallBlock(Item self) {
        return WALL.computeIfAbsent(self, item -> {
            Block standing = NmsBlocks.byItem(item);
            for (Block b : BuiltInRegistries.BLOCK) {
                if (b != standing && b.asItem() == item) return b;
            }
            throw new IllegalStateException("no wall block for " + item);
        });
    }

    /** 바닐라 DyeItem.dyeColor: {@code <색>_dye}. */
    public static net.minecraft.world.item.DyeColor dyeColor(Item self) {
        String p = path(self);
        if (!p.endsWith("_dye")) throw new IllegalStateException("not a dye item: " + p);
        net.minecraft.world.item.DyeColor c = net.minecraft.world.item.DyeColor.byName(p.substring(0, p.length() - 4), null);
        if (c == null) throw new IllegalStateException("unknown dye color of " + p);
        return c;
    }

    private static net.minecraft.world.entity.EntityType<?> entity(String path) {
        ResourceLocation id = ResourceLocation.withDefaultNamespace(path);
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(id)) throw new IllegalStateException("unknown entity type " + id);
        return BuiltInRegistries.ENTITY_TYPE.get(id);
    }

    /** 바닐라 SpawnEggItem.defaultType: {@code <엔티티>_spawn_egg}(1.21.1 알 모두 이 규칙 — 종류 표로 확인). */
    public static net.minecraft.world.entity.EntityType<?> spawnEggType(Item self) {
        String p = path(self);
        if (!p.endsWith("_spawn_egg")) throw new IllegalStateException("not a spawn egg: " + p);
        return entity(p.substring(0, p.length() - "_spawn_egg".length()));
    }

    /** 바닐라 MobBucketItem.type: {@code <엔티티>_bucket}(복어·연어·대구·열대어·아홀로틀·올챙이). */
    public static net.minecraft.world.entity.EntityType<?> mobBucketType(Item self) {
        String p = path(self);
        if (!p.endsWith("_bucket")) throw new IllegalStateException("not a mob bucket: " + p);
        return entity(p.substring(0, p.length() - "_bucket".length()));
    }

    /** 바닐라 HangingEntityItem.type: 그림·아이템 액자·발광 아이템 액자(아이템 이름 = 엔티티 이름). */
    public static net.minecraft.world.entity.EntityType<?> hangingType(Item self) { return entity(path(self)); }

    /** 바닐라 BucketItem.content: 빈 양동이는 EMPTY, 용암 양동이는 LAVA, 물·물고기 양동이는 WATER. */
    public static net.minecraft.world.level.material.Fluid bucketContent(Item self) {
        String p = path(self);
        if (p.equals("bucket")) return net.minecraft.world.level.material.Fluids.EMPTY;
        if (p.equals("lava_bucket")) return net.minecraft.world.level.material.Fluids.LAVA;
        if (p.endsWith("_bucket")) return net.minecraft.world.level.material.Fluids.WATER;
        throw new IllegalStateException("not a bucket: " + p);
    }
}
