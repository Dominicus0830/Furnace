// 바닐라 MushroomCow: 빨강/갈색, 그릇으로 스튜, 가위로 소로 바뀌며 버섯 5개. 갈색은 작은 꽃을 먹여 수상한 스튜 효과를 저장한다.
package org.domi.furnace.server.entity;

import java.util.List;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;
import org.domi.furnace.server.recipe.StewEffects;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.MushroomCow")
public class Mooshroom extends AbstractCow implements ImplicitComponents {
    /** 마지막으로 바꾼 번개(같은 번개로 여러 번 바뀌지 않게). 저장하지 않는다(바닐라와 같음). */
    private java.util.UUID lastLightningBoltUUID;

    /** MushroomCow.thunderHit: 새 번개면 빨강↔갈색을 바꾸고 변환 소리. */
    @Override
    public void thunderHit(ChunkLevel level, LightningBolt bolt) {
        java.util.UUID id = bolt.uuid();
        if (!id.equals(lastLightningBoltUUID)) {
            setMushroomType(mushroomType().equals("red") ? "brown" : "red");
            lastLightningBoltUUID = id;
            playSound("entity.mooshroom.convert", 2.0F, 1.0F);
        }
    }

    public static final int DATA_TYPE = EntityDataIds.MushroomCow_DATA_TYPE;
    private List<Object> stewEffects;

    public Mooshroom(ChunkLevel level, int id) { super(EntityType.MOOSHROOM, level, id); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_TYPE, SetEntityData.SERIALIZER_INT, 0);   // MushroomCow.Variant 번호(red 0, brown 1)
    }

    public String mushroomType() { return (Integer) entityData.get(DATA_TYPE) == 1 ? "brown" : "red"; }

    public void setMushroomType(String t) { entityData.set(DATA_TYPE, t.equals("brown") ? 1 : 0); }

    @Override
    public Object componentValue(String id) {
        return switch (id) {
            case "minecraft:mooshroom/variant" -> mushroomType();
            default -> null;
        };
    }

    @Override
    public void applyImplicitComponents(java.util.function.Function<String, Object> components) {
        if (components.apply("minecraft:mooshroom/variant") instanceof String s) setMushroomType(s);
    }

    @Override
    public float getWalkTargetValue(org.domi.furnace.server.block.Pos pos, ChunkLevel level) {
        if (org.domi.furnace.server.block.B.is(level.getBlockState(pos.below()), "minecraft:mycelium")) return 10.0F;
        return level.getPathfindingCostFromLightLevels(pos);
    }

    /** addParticle 은 서버에서 아무것도 안 보내지만 자리 인자(엔티티 난수 nextDouble 3번)는 평가된다. */
    private void particleRandom(int count) {
        for (int i = 0; i < count * 3; i++) random.nextDouble();
    }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        String name = held.isEmpty() ? "" : ItemTools.itemName(held);
        if (name.equals("minecraft:bowl") && !isBaby()) {
            boolean suspicious = false;
            ItemStack out;
            if (stewEffects != null) {
                suspicious = true;
                out = ItemTools.with(new ItemStack(ItemContext.id("minecraft:item", "suspicious_stew"), 1), "minecraft:suspicious_stew_effects", stewEffects);
                stewEffects = null;
            } else {
                out = new ItemStack(ItemContext.id("minecraft:item", "mushroom_stew"), 1);
            }
            swapHeld(p, hand, held, out, region);
            playSound(suspicious ? "entity.mooshroom.suspicious_milk" : "entity.mooshroom.milk", 1.0F, 1.0F);
            return true;
        }
        if (name.equals("minecraft:shears") && readyForShearing()) {
            return shearToCow(p, hand, held);
        }
        List<Object> fx = mushroomType().equals("brown") ? StewEffects.of(name) : null;   // 1.21.4: 작은 꽃 태그가 아니라 스튜 효과가 있는 것
        if (fx != null) {
            if (stewEffects != null) {
                particleRandom(2);   // 이미 가지고 있으면 연기 입자만
                return true;
            }
            if (!p.vitals().instabuild()) {
                var inv = p.inventory();
                inv.update(hand == 0 ? inv.heldWindowSlot() : 45, held, held.withCount(held.count() - 1));
            }
            particleRandom(4);
            stewEffects = fx;
            playSound("entity.mooshroom.eat", 2.0F, 1.0F);
            return true;
        }
        return super.interact(p, hand, held, region);
    }

    private void swapHeld(Player p, int hand, ItemStack held, ItemStack out, org.domi.furnace.server.world.Region region) {
        if (p.vitals().instabuild()) return;
        var inv = p.inventory();
        int ws = hand == 0 ? inv.heldWindowSlot() : 45;
        ItemStack rest = held.withCount(held.count() - 1);
        if (rest.isEmpty()) {
            inv.set(ws, out);
        } else {
            inv.update(ws, held, rest);
            ItemStack left = inv.add(out, false, 64, false);
            if (!left.isEmpty()) region.playerDrop(p, left, false, true);
        }
    }

    public boolean readyForShearing() { return isAlive() && !isBaby(); }

    private boolean shearToCow(Player p, int hand, ItemStack held) {
        if (!level.gameEvents().playerShearEntity(p, this, held, hand)) return false;
        shear("players", defaultDrops(held));
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SHEAR, p);   // 바닐라: shear 뒤 플레이어가 원인
        var inv = p.inventory();
        int ws = hand == 0 ? inv.heldWindowSlot() : 45;
        var actor = new org.domi.furnace.server.block.PlayerActor(p, hand == 0 ? held : ItemStack.EMPTY, hand == 1 ? held : ItemStack.EMPTY, 0);
        org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(level, actor, hand, held, 1);
        if (actor.handChanged(hand)) inv.update(ws, held, actor.itemInHand(hand));
        return true;
    }

    /** Shearable.shear(source): 소리 → 버섯(전리품 표)을 떨구고 소로 바뀐다. */
    public void shear(String source) { shear(source, defaultDrops(ItemStack.EMPTY)); }

    /** 표 shearing/mooshroom(종류별 버섯 5개). 하나씩 나눠 떨어뜨린다. */
    java.util.List<ItemStack> defaultDrops(ItemStack tool) {
        var out = new java.util.ArrayList<ItemStack>(5);
        for (ItemStack s : level.shearingLoot("minecraft:shearing/mooshroom", lootEntity(), x(), y(), z(), tool)) {
            for (int i = 0; i < s.count(); i++) out.add(s.withCount(1));
        }
        return out;
    }

    void shear(String source, java.util.List<ItemStack> drops) {
        level.playSound(null, this, "entity.mooshroom.shear", source, 1.0F, 1.0F);
        Cow cow = new Cow(level, level.nextEntityId());
        cow.moveTo(x(), y(), z(), yRot(), xRot());
        cow.setDeltaMovement(vx(), vy(), vz());   // ConversionType.SINGLE: 체력은 넘기지 않는다
        cow.setYBodyRot(yBodyRot());
        cow.setNoAi(isNoAi());
        if (hasCustomName()) {
            cow.setCustomName(getCustomName());
            cow.setCustomNameVisible(isCustomNameVisible());
        }
        if (isPersistenceRequired()) cow.setPersistenceRequired();
        cow.setInvulnerable(isInvulnerable());
        if (!level.gameEvents().entityTransform(this, cow, "SHEARED")) return;   // CraftBukkit EntityTransformEvent
        level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple("explosion"), x(), y() + 0.5 * dimH, z(), 1, 0.0, 0.0, 0.0, 0.0F);
        for (ItemStack drop : drops) {   // 바닐라: 전리품을 소보다 먼저 월드에 넣는다
            dropItemEntity(new ItemEntity(level, level.nextEntityId(), x(), y() + dimH, z(), drop));
        }
        level.addFreshEntity(cow.spawnReason("SHEARED"));
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.TRANSFORMATION);
    }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) {
        Mooshroom child = new Mooshroom(level, level.nextEntityId());
        String a = mushroomType(), b = ((Mooshroom) partner).mushroomType();
        String t;
        if (a.equals(b) && random.nextInt(1024) == 0) t = a.equals("brown") ? "red" : "brown";
        else t = random.nextBoolean() ? a : b;
        child.setMushroomType(t);
        return child;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Type", mushroomType());
        if (stewEffects != null) {
            var list = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
            for (Object o : stewEffects) {
                var m = (java.util.Map<?, ?>) o;
                var c = new NbtCompound();
                c.putString("id", (String) m.get("id"));
                c.putInt("duration", ((Number) m.get("duration")).intValue());
                list.add(c);
            }
            tag.putList("stew_effects", list);
        }
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setMushroomType(tag.tags().get("Type") instanceof String s && s.equals("brown") ? "brown" : "red");
        if (tag.contains("stew_effects")) {
            stewEffects = new java.util.ArrayList<>();
            for (Object o : tag.getList("stew_effects").items()) {
                var c = (NbtCompound) o;
                var m = new java.util.LinkedHashMap<String, Object>();
                m.put("id", c.tags().get("id"));
                m.put("duration", c.getInt("duration"));
                stewEffects.add(m);
            }
        }
    }

    /** Paper stewEffects(SuspiciousStewEffects): 없으면 null, 있으면 {효과 키, 지속} 복사본(빈 목록도 "있음"). */
    public List<java.util.Map.Entry<String, Integer>> stewEffectEntries() {
        if (stewEffects == null) return null;
        List<java.util.Map.Entry<String, Integer>> out = new java.util.ArrayList<>();
        for (Object o : stewEffects) {
            var m = (java.util.Map<?, ?>) o;
            out.add(java.util.Map.entry((String) m.get("id"), ((Number) m.get("duration")).intValue()));
        }
        return out;
    }

    /** null = 없음. 빈 목록은 그대로 빈 "있음"(Paper 의 withEffectRemoved 결과와 같다). */
    public void setStewEffectEntries(List<java.util.Map.Entry<String, Integer>> list) {
        if (list == null) { stewEffects = null; return; }
        List<Object> out = new java.util.ArrayList<>();
        for (var e : list) {
            var m = new java.util.LinkedHashMap<String, Object>();
            m.put("id", e.getKey());
            m.put("duration", e.getValue());
            out.add(m);
        }
        stewEffects = out;
    }
}
