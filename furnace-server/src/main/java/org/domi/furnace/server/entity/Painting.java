// 바닐라 Painting: 블록 면에 걸리는 그림. 놓을 때 맞는 크기 중 가장 넓은 것들 가운데서 무작위로 정한다(placeable 태그).
package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.text.Text;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.net.registry.TagSet;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.decoration.Painting")
public class Painting extends HangingEntity {
    public static final int DATA_VARIANT = EntityDataIds.Painting_DATA_PAINTING_VARIANT_ID;

    private static final String REGISTRY = "minecraft:painting_variant";

    private static final class Variants {
        static final TagSet TAGS = TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt");
        static final java.util.Map<String, int[]> SIZES = new java.util.HashMap<>();
        /** 바닐라 정의(제목·작가 포함). */
        static final java.util.Map<String, org.domi.furnace.api.registry.PaintingVariant> VANILLA = new java.util.HashMap<>();

        static {
            try (var in = org.domi.furnace.server.data.BuiltinResources.stream("entities/painting_variants-" + GameVersion.RESOURCE_TAG + ".txt")) {
                for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
                    String[] p = line.trim().split(" ");
                    if (p.length < 3) continue;
                    String id = "minecraft:" + p[0];
                    int w = Integer.parseInt(p[1]), h = Integer.parseInt(p[2]);
                    SIZES.put(id, new int[] {w, h});
                    VANILLA.put(id, new org.domi.furnace.api.registry.PaintingVariant(w, h, id, p.length > 3 ? tableText(p[3]) : null, p.length > 4 ? tableText(p[4]) : null));
                }
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }

        /** 표의 "색:번역 키"("-" 는 없음). */
        private static Text tableText(String s) {
            if (s.equals("-")) return null;
            int c = s.indexOf(':');
            return Text.translatable(s.substring(c + 1)).color(org.domi.furnace.api.text.NamedTextColor.byName(s.substring(0, c)));
        }
    }

    /** 바닐라 처음 값 registry.getAny(): 데이터 팩 레지스트리는 키 이름순으로 등록되므로 첫 항목(1.21.1 은 alban). */
    private String variant = defaultVariant();

    static String defaultVariant() { return RegistrySet.current().entries(REGISTRY).get(0); }

    public Painting(ChunkLevel level, int id) {
        super(EntityType.PAINTING, level, id);
        setVariant(variant);
    }

    private Painting(ChunkLevel level, int id, Pos pos) {
        super(EntityType.PAINTING, level, id, pos);
        setVariant(variant);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VARIANT, SetEntityData.SERIALIZER_PAINTING_VARIANT, 0);   // defaultVariant()
    }

    public void setVariant(String name) {
        variant = name;
        entityData.set(DATA_VARIANT, RegistrySet.current().indexOf(REGISTRY, name));
        if (blockPos != null) recalculate();   // 값이 같아 훅이 안 불려도(생성자) 맞춘다 — 같은 위치로 두 번 맞춰도 결과는 같다
    }

    /** Painting.onSyncedDataUpdated: 변형 칸이 바뀌면 recalculateBoundingBox. 칸에 바로 쓴 번호(플러그인)도 이름을 따라가게 한다. */
    @Override
    protected void onSyncedDataUpdated(int index) {
        if (index == DATA_VARIANT) {
            List<String> names = RegistrySet.current().entries(REGISTRY);
            int i = (Integer) entityData.get(DATA_VARIANT);
            if (i >= 0 && i < names.size()) variant = names.get(i);
            recalculate();
        }
        super.onSyncedDataUpdated(index);
    }

    public String variant() { return variant; }

    private static final String VARIANT_COMPONENT = "minecraft:painting/variant";

    @Override
    protected void applyImplicitComponents(ItemStack stack) {
        applyImplicitComponentIfPresent(stack, VARIANT_COMPONENT);
        super.applyImplicitComponents(stack);
    }

    @Override
    protected boolean applyImplicitComponent(String type, Object value) {
        if (!type.equals(VARIANT_COMPONENT)) return super.applyImplicitComponent(type, value);
        setVariant((String) value);
        return true;
    }

    @Override
    public Object component(String type) { return type.equals(VARIANT_COMPONENT) ? variant : super.component(type); }

    /** Paper CraftPainting.setArt: 종류를 바꾸고 방향을 다시 맞춘 뒤, force 가 아닌데 못 붙으면 되돌려 false. */
    public boolean setVariantByApi(String name, boolean force) {
        String old = variant;
        setVariant(name);
        setDirection(direction);
        if (!force && !survives()) {
            setVariant(old);
            setDirection(direction);
            return false;
        }
        level.refreshViews(this, null, true);
        return true;
    }

    /** Painting.trackingPosition: 붙은 블록 자리(크기가 바뀌어 가운데가 움직여도 이동으로 보내지 않는다). */
    @Override public double trackingX() { return spawnX(x()); }

    @Override public double trackingY() { return spawnY(y()); }

    @Override public double trackingZ() { return spawnZ(z()); }

    private int[] size() { return sizeOf(variant); }

    /** 변종 크기(가로, 세로). 데이터 팩·플러그인 변종은 시작 때 읽은 정의에서, 없으면 바닐라 표에서. */
    public static int[] sizeOf(String v) {
        var dyn = org.domi.furnace.server.data.DynamicRegistries.current();
        var def = dyn == null ? null : dyn.definition(REGISTRY, v);
        if (def != null) {
            try {
                return new int[] {def.get("width").getAsInt(), def.get("height").getAsInt()};
            } catch (RuntimeException ignored) {
                // 모양 검사를 거친 정의라 오지 않는다
            }
        }
        return Variants.SIZES.getOrDefault(v, new int[] {1, 1});
    }

    /** 변종 정의(API 꼴). 데이터 팩·플러그인 정의가 있으면 그것, 정의 없는 바닐라 항목은 바닐라 표(asset_id 는 항목 id 와 같다). 없는 id 면 null. */
    public static org.domi.furnace.api.registry.PaintingVariant definition(String id) {
        if (!known(id)) return null;
        var dyn = org.domi.furnace.server.data.DynamicRegistries.current();
        var def = dyn == null ? null : dyn.definition(REGISTRY, id);
        if (def != null) {
            String asset = def.get("asset_id").getAsString();
            return new org.domi.furnace.api.registry.PaintingVariant(def.get("width").getAsInt(), def.get("height").getAsInt(),
                    asset.indexOf(':') < 0 ? "minecraft:" + asset : asset, text(def, "title"), text(def, "author"));
        }
        return Variants.VANILLA.get(id);
    }

    private static Text text(com.google.gson.JsonObject def, String key) {
        return def.has(key) ? org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(def.get(key).toString()) : null;
    }

    /** 레지스트리에 있는 변종인가. */
    public static boolean known(String v) { return RegistrySet.current().indexOf(REGISTRY, v) >= 0; }

    /** Painting.create: 놓을 수 있는 모양 중 이 자리에 맞는 가장 넓은 것들에서 무작위. 없으면 null. */
    public static Painting create(ChunkLevel level, Pos pos, int dir) {
        if (!Dir.horizontal(dir)) return null;
        Painting painting = new Painting(level, level.nextEntityId(), pos);
        List<String> list = new ArrayList<>();
        // placeable 태그: 데이터 팩 태그가 걸려 있으면 그것(데이터 팩·플러그인이 바꾼 것 포함), 아니면 내장 태그
        int[] ids = org.domi.furnace.server.item.ItemContext.hasTag(REGISTRY, "minecraft:placeable")
                ? org.domi.furnace.server.item.ItemContext.tagEntries(REGISTRY, "minecraft:placeable")
                : Variants.TAGS.ids(REGISTRY, "minecraft:placeable");
        if (ids == null) return null;
        List<String> all = RegistrySet.current().entries(REGISTRY);
        for (int i : ids) if (i >= 0 && i < all.size()) list.add(all.get(i));
        if (list.isEmpty()) return null;
        painting.setDirection(dir);
        list.removeIf(v -> {
            painting.setVariant(v);
            return !painting.survives();
        });
        if (list.isEmpty()) return null;
        int max = list.stream().mapToInt(v -> area(v)).max().orElse(0);
        list.removeIf(v -> area(v) < max);
        painting.setVariant(list.get(painting.random.nextInt(list.size())));
        painting.setDirection(dir);
        return painting;
    }

    private static int area(String v) {
        int[] s = sizeOf(v);
        return s[0] * s[1];
    }

    @Override
    protected AABB calculateBoundingBox(Pos pos, int dir) {
        int[] s = sizeOf(variant);
        double cx = pos.x() + 0.5 - Dir.DX[dir] * 0.46875, cy = pos.y() + 0.5 - Dir.DY[dir] * 0.46875, cz = pos.z() + 0.5 - Dir.DZ[dir] * 0.46875;
        int ccw = Dir.counterClockWise(dir);
        double ow = s[0] % 2 == 0 ? 0.5 : 0.0, oh = s[1] % 2 == 0 ? 0.5 : 0.0;
        cx += Dir.DX[ccw] * ow;
        cz += Dir.DZ[ccw] * ow;
        cy += oh;
        int axis = Dir.axis(dir);
        double sx = axis == Dir.AXIS_X ? 0.0625 : s[0], sy = s[1], sz = axis == Dir.AXIS_Z ? 0.0625 : s[0];
        return new AABB(cx - sx / 2, cy - sy / 2, cz - sz / 2, cx + sx / 2, cy + sy / 2, cz + sz / 2);
    }

    @Override
    public void dropItem(Targetable attacker) {
        if (!level.gameRule("doEntityDrops")) return;
        playSound("minecraft:entity.painting.break", 1.0F, 1.0F);
        if (attacker instanceof Player p && p.gameMode() == org.domi.furnace.server.world.GameMode.CREATIVE) return;
        spawnItem(new ItemStack(ItemContext.id("minecraft:item", "minecraft:painting"), 1));
    }

    @Override
    public void playPlacementSound() { playSound("minecraft:entity.painting.place", 1.0F, 1.0F); }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        tag.putString("variant", variant);
        tag.putByte("facing", (byte) Dir.to2D(direction));
        super.addAdditionalSaveData(tag);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        if (tag.tags().get("variant") instanceof String v && known(v.indexOf(':') < 0 ? "minecraft:" + v : v)) setVariant(v.indexOf(':') < 0 ? "minecraft:" + v : v);
        super.readAdditionalSaveData(tag);
        setDirection(Dir.from2D(tag.getIntOr0("facing")));
    }

    /** getPickResult: 그 아이템. */
    @Override public ItemStack pickResult() { return plainItem("minecraft:painting"); }
}
