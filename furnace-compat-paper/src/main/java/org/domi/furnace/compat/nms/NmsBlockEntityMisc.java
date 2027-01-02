package org.domi.furnace.compat.nms;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.PotDecorations;
import org.domi.furnace.api.nbt.NbtList;

/**
 * 필드 리다이렉트 대상(block-entity.spec, 2026-12-22) 모음: 장식 단지의 장식·흔들림, 신호기 효과, 도관의 틀 칸·노리는 몹 번호, 구조 블록 좌우 뒤집기, 화로·모닥불의
 * 레시피 찾개. 값은 서버 블록 엔티티(월드 밖은 저장 꼴, 저장되지 않는 값은 그 객체에 딸린 값)에 있다({@link NmsBlockEntityState}).
 */
public final class NmsBlockEntityMisc {

    private NmsBlockEntityMisc() {}

    // ------------------------------------------------------------------ 장식 단지

    private static final String SHERDS = "DecoratedPotBlockEntity#sherds", WOBBLE_AT = "DecoratedPotBlockEntity#lastWobbleTime", WOBBLE = "DecoratedPotBlockEntity#lastWobbleStyle";

    /** 장식 넷(뒤·왼·오른·앞, 벽돌은 장식 없음). */
    public static PotDecorations decorations(BlockEntity be) {
        return NmsBlockEntityState.same(be, SHERDS, sherds(be), ids -> new PotDecorations(sherd(ids, 0), sherd(ids, 1), sherd(ids, 2), sherd(ids, 3)));
    }

    /** 바닐라 PotDecorations.getItem: 벽돌과 없는 칸은 장식 없음. */
    private static java.util.Optional<net.minecraft.world.item.Item> sherd(List<String> ids, int i) {
        if (i >= ids.size() || ids.get(i).equals("minecraft:brick")) return java.util.Optional.empty();
        return java.util.Optional.of(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.ResourceLocation.parse(ids.get(i))));
    }

    @SuppressWarnings("unchecked")
    private static List<String> sherds(BlockEntity be) {
        return (List<String>) NmsBlockEntityState.read(be, SHERDS, n -> {
            NbtList l = n.getList("sherds");
            List<String> out = new ArrayList<>(4);
            for (int i = 0; i < 4; i++) out.add(i < l.size() ? l.getString(i) : "minecraft:brick");
            return out;
        });
    }

    public static void decorations(BlockEntity be, PotDecorations v) {
        List<String> ids = new ArrayList<>(4);
        for (Item i : v.ordered()) ids.add(NmsBlockEntityState.itemId(i));
        NmsBlockEntityState.write(be, SHERDS, ids, n -> {
            NbtList l = new NbtList();
            for (String id : ids) l.add(id);
            n.putList("sherds", l);
        });
        NmsBlockEntityState.remember(be, SHERDS, sherds(be), v);
    }

    public static long wobbleStart(BlockEntity be) { return (Long) NmsBlockEntityState.unsaved(be, WOBBLE_AT, 0L); }

    public static void wobbleStart(BlockEntity be, long v) { NmsBlockEntityState.setUnsaved(be, WOBBLE_AT, v); }

    /** 마지막 흔들림(아직 없으면 null). 서버는 번호로 든다(-1 은 없음, 0·1 은 바닐라 상수 순서). */
    public static DecoratedPotBlockEntity.WobbleStyle wobbleStyle(BlockEntity be) {
        int i = (Integer) NmsBlockEntityState.unsaved(be, WOBBLE, -1);
        return i < 0 ? null : DecoratedPotBlockEntity.WobbleStyle.values()[i];
    }

    public static void wobbleStyle(BlockEntity be, DecoratedPotBlockEntity.WobbleStyle v) { NmsBlockEntityState.setUnsaved(be, WOBBLE, v == null ? -1 : v.ordinal()); }

    // ------------------------------------------------------------------ 신호기 효과

    public static Holder<MobEffect> primary(BlockEntity be) { return effect(NmsBlockEntityState.name(be, "BeaconBlockEntity#primaryPower", "primary_effect")); }

    public static void primary(BlockEntity be, Holder<MobEffect> v) { NmsBlockEntityState.name(be, "BeaconBlockEntity#primaryPower", "primary_effect", effectId(v)); }

    public static Holder<MobEffect> secondary(BlockEntity be) { return effect(NmsBlockEntityState.name(be, "BeaconBlockEntity#secondaryPower", "secondary_effect")); }

    public static void secondary(BlockEntity be, Holder<MobEffect> v) { NmsBlockEntityState.name(be, "BeaconBlockEntity#secondaryPower", "secondary_effect", effectId(v)); }

    private static Holder<MobEffect> effect(ResourceLocation id) {
        return id == null ? null : BuiltInRegistries.MOB_EFFECT.get(id).orElseThrow(() -> new IllegalStateException("unknown beacon effect " + id));
    }

    private static ResourceLocation effectId(Holder<MobEffect> v) {
        return v == null ? null : v.unwrapKey().orElseThrow(() -> new IllegalArgumentException("a beacon effect without a registry name")).location();
    }

    // ------------------------------------------------------------------ 도관

    private static final String EFFECT_BLOCKS = "ConduitBlockEntity#effectBlocks";

    /** 도관 틀을 이루는 칸들(바닐라 final ArrayList): 읽기는 그때그때 서버 목록, 바꾸기는 새 내용을 서버에 넣는다. */
    @SuppressWarnings("unchecked")
    public static List<BlockPos> effectBlocks(BlockEntity be) { return (List<BlockPos>) be.furnaceOwn("view:" + EFFECT_BLOCKS, () -> new Blocks(be)); }

    private static final class Blocks extends AbstractList<BlockPos> {
        private final BlockEntity be;

        Blocks(BlockEntity be) { this.be = be; }

        @SuppressWarnings("unchecked")
        private List<int[]> now() { return new ArrayList<>((List<int[]>) NmsBlockEntityState.unsaved(be, EFFECT_BLOCKS, List.of())); }

        private void put(List<int[]> l) { NmsBlockEntityState.setUnsaved(be, EFFECT_BLOCKS, l); }

        private static BlockPos pos(int[] a) { return new BlockPos(a[0], a[1], a[2]); }

        private static int[] raw(BlockPos p) { return new int[] {p.getX(), p.getY(), p.getZ()}; }

        @Override public int size() { return now().size(); }

        @Override public BlockPos get(int i) { return pos(now().get(i)); }

        @Override
        public BlockPos set(int i, BlockPos v) {
            List<int[]> l = now();
            int[] old = l.set(i, raw(v));
            put(l);
            return pos(old);
        }

        @Override
        public void add(int i, BlockPos v) {
            List<int[]> l = now();
            l.add(i, raw(v));
            put(l);
            modCount++;
        }

        @Override
        public BlockPos remove(int i) {
            List<int[]> l = now();
            int[] old = l.remove(i);
            put(l);
            modCount++;
            return pos(old);
        }

        @Override
        public void clear() {
            put(new ArrayList<>());
            modCount++;
        }
    }

    /** 전달체가 때리는 생물의 참조(서버는 UUID 로 든다 — 없으면 null). */
    public static net.minecraft.world.entity.EntityReference<net.minecraft.world.entity.LivingEntity> conduitTarget(BlockEntity be) {
        UUID id = (UUID) NmsBlockEntityState.read(be, "ConduitBlockEntity#destroyTargetUUID", n -> n.get("Target") instanceof int[] a && a.length == 4
                ? new UUID((long) a[0] << 32 | a[1] & 0xffffffffL, (long) a[2] << 32 | a[3] & 0xffffffffL) : null);
        return id == null ? null : new net.minecraft.world.entity.EntityReference<>(id);
    }

    public static void conduitTarget(BlockEntity be, net.minecraft.world.entity.EntityReference<net.minecraft.world.entity.LivingEntity> ref) {
        UUID v = ref == null ? null : ref.getUUID();
        NmsBlockEntityState.write(be, "ConduitBlockEntity#destroyTargetUUID", v, n -> {
            if (v == null) n.remove("Target");
            else {
                long hi = v.getMostSignificantBits(), lo = v.getLeastSignificantBits();
                n.putIntArray("Target", new int[] {(int) (hi >> 32), (int) hi, (int) (lo >> 32), (int) lo});
            }
        });
    }

    // ------------------------------------------------------------------ 구조 블록·마법 부여대

    /** 서버는 좌우 뒤집기를 번호(NONE·LEFT_RIGHT·FRONT_BACK 순 — 바닐라 열거 순서)로 든다. */
    public static Mirror structureMirror(BlockEntity be) { return Mirror.values()[(Integer) NmsBlockEntityState.read(be, "StructureBlockEntity#mirror", n -> Mirror.valueOf(n.getString("mirror")).ordinal())]; }

    public static void structureMirror(BlockEntity be, Mirror v) {
        NmsBlockEntityState.write(be, "StructureBlockEntity#mirror", v.ordinal(), n -> n.putString("mirror", v.name()));
    }

    // ------------------------------------------------------------------ 화로·모닥불 레시피

    /** RecipeType 상수(Paper 인터페이스 — 컴파일용 틀은 인터페이스 상수를 못 적어 이름으로 읽는다). */
    private static RecipeType<?> recipeType(String name) {
        try {
            return (RecipeType<?>) RecipeType.class.getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("RecipeType." + name, e);
        }
    }

    /** 바닐라 생성자가 넘기는 레시피 종류. 네 인자 생성자로 만든 것은 받은 값, 그 밖은 용광로·훈연기·화로 클래스로 정한다. */
    public static RecipeType<?> furnaceRecipes(BlockEntity be) {
        String name = be instanceof net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity ? "BLASTING"
                : be instanceof net.minecraft.world.level.block.entity.SmokerBlockEntity ? "SMOKING" : "SMELTING";
        return (RecipeType<?>) be.furnaceOwn("recipeType", () -> recipeType(name));
    }

    /** 마지막에 맞은 레시피를 기억하는 찾개(바닐라 createCheck) — 블록 엔티티마다 하나. */
    public static RecipeManager.CachedCheck<?, ?> furnaceCheck(BlockEntity be) {
        RecipeType<?> type = furnaceRecipes(be);
        return (RecipeManager.CachedCheck<?, ?>) be.furnaceOwn("quickCheck", () -> check(type));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static RecipeManager.CachedCheck<?, ?> check(RecipeType type) { return RecipeManager.createCheck(type); }
}
