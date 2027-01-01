// 바닐라 Animal: 사랑 모드(InLove), 먹이 주기, 번식(새끼 낳기·경험치), 걷기 선호(풀 블록 10).
package org.domi.furnace.server.entity;

import java.util.UUID;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Animal")
public abstract class Animal extends AgeableMob {
    protected int inLove;
    private UUID loveCause;

    protected Animal(EntityType type, ChunkLevel level, int id) {
        super(type, level, id);
        setPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.DANGER_FIRE, 16.0F);
        setPathfindingMalus(org.domi.furnace.server.entity.ai.navigation.PathType.DAMAGE_FIRE, -1.0F);
    }

    /** Animal.createAnimalAttributes: 유혹 거리 10. */
    @Override
    protected void createAttributes(org.domi.furnace.server.attribute.AttributeMap map) {
        super.createAttributes(map);
        if (hasTemptRange()) map.add(org.domi.furnace.server.attribute.Attribute.TEMPT_RANGE, 10.0);
    }

    /** 호글린은 바닐라에서 괴물 속성 묶음을 써 유혹 거리가 없다. */
    protected boolean hasTemptRange() { return true; }

    /** Animal.playEatingSound: 먹이를 먹을 때(종마다 다르고 기본은 없음). */
    protected void playEatingSound() {}

    /** Animal.usePlayerItem: 하나를 쓰고 남는 것(use_remainder)을 준다. */
    @Override
    protected void usePlayerItem(Player p, int hand, ItemStack held) {
        var inv = p.inventory();
        inv.set(hand == 0 ? inv.heldWindowSlot() : 45, Consumables.useOne(p, held));
    }

    /** 이 아이템이 먹이인가(Animal.isFood). */
    public abstract boolean isFood(ItemStack stack);

    @Override
    protected void aiStep() {
        super.aiStep();
        if (getAge() != 0) inLove = 0;
        if (inLove > 0) {
            inLove--;
            if (inLove % 10 == 0) {
                // addParticle(HEART)은 서버에서 아무것도 안 보내지만 인자(엔티티 난수)는 평가된다. 하트는 setInLove 의 이벤트 18 한 번뿐이다
                for (int i = 0; i < 3; i++) random.nextGaussian();
                for (int i = 0; i < 3; i++) random.nextDouble();
            }
        }
    }

    @Override
    public float getWalkTargetValue(Pos pos, ChunkLevel level) {
        if (org.domi.furnace.server.block.Blocks.get().nameOfState(level.getBlockState(pos.below())).equals("minecraft:grass_block")) return 10.0F;
        return level.getPathfindingCostFromLightLevels(pos);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) { return false; }

    @Override
    public int getAmbientSoundInterval() { return 120; }

    @Override
    protected int getExperienceReward() { return 1 + level.random().nextInt(3); }

    @Override
    public boolean canBreed() { return true; }

    /** Animal.mobInteract: 먹이를 줘서 사랑 모드로 만들거나 새끼를 키운다. */
    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        if (isFood(held)) {
            int a = getAge();
            if (a == 0 && canFallInLove()) {
                usePlayerItem(p, hand, held);
                setInLove(p, held);
                playEatingSound();
                p.swing(hand, true);   // SUCCESS_SERVER: 서버가 본인에게도 휘두르기를 보낸다
                return true;
            }
            if (isBaby()) {
                usePlayerItem(p, hand, held);
                ageUp(getSpeedUpSecondsWhenFeeding(-a), true);
                playEatingSound();
                return true;
            }
        }
        return false;
    }

    protected static int getSpeedUpSecondsWhenFeeding(int ticksUntilAdult) { return (int) (ticksUntilAdult / 20 * 0.1F); }

    public UUID getLoveCauseUuid() { return loveCause; }

    /** Paper CraftAnimals.setBreedCause: loveCause 필드를 그대로. */
    public void setLoveCauseUuid(UUID u) { loveCause = u; }

    /** 바닐라 getLoveCause: 원인 UUID 의 플레이어(이 레벨에 없으면 null). */
    public Player loveCausePlayer() {
        return loveCause == null ? null : level.getTargetableByUuid(loveCause) instanceof Player p ? p : null;
    }

    public boolean canFallInLove() { return inLove <= 0; }

    /** Paper {@code Animal.breedItem}: 사랑 모드로 만든 먹이(없으면 null). Paper 처럼 먹여서 넣을 때만 정해지고 번식 뒤에도 남는다. */
    private ItemStack breedItem;

    public ItemStack breedItem() { return breedItem; }

    public void setBreedItem(ItemStack item) { breedItem = item; }

    /** Paper {@code setInLove(Player, ItemStack)}: 먹이가 null 이 아니면 breedItem 으로 기억한 뒤 사랑 모드. */
    public void setInLove(Player cause, ItemStack item) {
        if (item != null) breedItem = item;
        Integer ticks = level.gameEvents().enterLoveMode(this, cause, 600);   // EntityEnterLoveModeEvent
        if (ticks == null) {
            breedItem = null;
            return;
        }
        inLove = ticks;
        if (cause != null) loveCause = cause.uuid();
        broadcastEntityEvent((byte) 18);
    }

    public void setInLove(Player cause) { setInLove(cause, null); }

    public void setInLoveTime(int t) { inLove = t; }

    public int inLoveTime() { return inLove; }

    public boolean isInLove() { return inLove > 0; }

    public void resetLove() { inLove = 0; }

    /** Animal.actuallyHurt(Paper): 피해가 들어가면 사랑 상태가 풀린다. */
    @Override
    protected boolean actuallyHurt(Damage source, float amount) {
        if (!super.actuallyHurt(source, amount)) return false;
        resetLove();
        return true;
    }

    public boolean canMate(Animal o) {
        if (o == this) return false;
        return o.getClass() == getClass() && isInLove() && o.isInLove();
    }

    /** Animal.spawnChildFromBreeding: 새끼를 낳고 부모 쿨다운(6000)·경험치. */
    public void spawnChildFromBreeding(ChunkLevel level, Animal partner) {
        if (!org.domi.furnace.server.entity.spawn.ChunkMobLimit.hasRoomForChild(level, this)) return;   // 번식 이벤트 취소와 같다(사랑 상태 유지)
        AgeableMob child = getBreedOffspring(level, partner);
        if (child != null) {
            child.setBaby(true);
            child.moveTo(x(), y(), z(), 0.0F, 0.0F);
            // 플러그인 EntityBreedEvent 취소: 새끼도 쿨다운도 없이(사랑 상태 유지 — CraftBukkit 과 같다)
            // Paper 는 경험치(1~7)를 이벤트 앞에 뽑아 처리기가 바꿀 수 있게 한다 — 처리기가 있을 때만 앞당겨 뽑는다(취소돼도 난수는 소비된 채, Paper 와 같다)
            var ge = level.gameEvents();
            int xp = -1;
            if (ge.has(org.domi.furnace.api.event.entity.EntityBreedEvent.class)) {
                Player breeder = loveCausePlayer();
                if (breeder == null) breeder = partner.loveCausePlayer();
                xp = ge.entityBreed(child, this, partner, breeder, breedItem, random.nextInt(7) + 1);
                if (xp < 0) return;
            }
            if (xp >= 0) finalizeBreeding(level, partner, child, child.uuid(), xp);
            else finalizeBreeding(level, partner, child);
            level.addFreshEntity(child.spawnReason("BREEDING"));
        }
    }

    /**
     * 알을 갖는 짝짓기(거북·개구리·스니퍼) 앞의 Paper EntityFertilizeEggEvent. 돌려주는 값은 쓸 경험치, 취소면 둘 다 사랑 모드를 풀고 -1.
     * Paper 는 경험치(1~7)를 여기서 뽑는다 — 처리기가 없으면 뽑지 않고 null 을 돌려주어 부른 쪽이 바닐라 자리에서 뽑는다.
     */
    protected Integer fertilizeEgg(Animal partner) {
        var ge = level.gameEvents();
        if (!ge.has(org.domi.furnace.api.event.entity.EntityFertilizeEggEvent.class)) return null;
        Player breeder = loveCausePlayer();
        if (breeder == null) breeder = partner.loveCausePlayer();
        Integer xp = ge.fertilizeEgg(this, partner, breeder, breedItem, random.nextInt(7) + 1);
        if (xp != null) return Math.max(xp, 0);
        resetLove();
        partner.resetLove();
        return -1;
    }

    public void finalizeBreeding(ChunkLevel level, Animal partner, AgeableMob child) {
        finalizeBreeding(level, partner, child, child == null ? null : child.uuid(), random.nextInt(7) + 1);
    }

    /** 짝짓기를 시킨 플레이어의 animals_bred 통계와 bred_animals 발전 과제(없으면 아무 일도 없다). */
    protected void creditBreeding(Player cause, Animal partner, AgeableMob child) {
        if (cause != null) {
            Player c = cause;
            var me = KillCredit.snapshot(lootEntity());
            var mate = KillCredit.snapshot(partner.lootEntity());
            var baby = child == null ? null : KillCredit.snapshot(child.lootEntity());
            c.runOnOwner(() -> {
                c.awardStat("minecraft:animals_bred", 1);
                var adv = c.advancements();
                if (adv != null) adv.triggerBred(me, mate, baby);
            });
        }
    }

    /** 바닐라 finalizeSpawnChildFromBreeding(level, partner, child, xp): 경험치 xp 는 부른 쪽이 뽑아 온다(새끼는 통계·발전 과제와 구슬 원인으로만 쓴다). */
    public void finalizeBreeding(ChunkLevel level, Animal partner, AgeableMob child, UUID childUuid, int xp) {
        // 바닐라 finalizeSpawnChildFromBreeding: 내 사랑 원인, 없으면 짝의 — animals_bred 통계와 bred_animals
        Player cause = loveCausePlayer();
        if (cause == null) cause = partner.loveCausePlayer();
        creditBreeding(cause, partner, child);
        setAge(6000);
        partner.setAge(6000);
        resetLove();
        partner.resetLove();
        broadcastEntityEvent((byte) 18);
        if (level.gameRule("doMobLoot") && xp > 0) {
            level.addFreshEntity(new ExperienceOrb(level, level.nextEntityId(), x(), y(), z(), xp, ExperienceOrb.BREED, ExperienceOrb.uuidOf(cause), childUuid));   // 구슬 하나(합치지 않는다)
        }
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("InLove", inLove);
        if (loveCause != null) tag.putIntArray("LoveCause", uuidToInts(loveCause));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        inLove = tag.getIntOr0("InLove");
        loveCause = tag.tags().get("LoveCause") instanceof int[] u && u.length == 4
                ? new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL) : null;
    }

    /** ItemUtils.createFilledResult: 한 개를 쓰고 결과 아이템을 같은 손에(남으면 인벤토리·바닥에). */
    protected void fillResult(Player p, int hand, ItemStack held, String result, org.domi.furnace.server.world.Region region) {
        if (p.vitals().isCreative()) return;
        var inv = p.inventory();
        int ws = hand == 0 ? inv.heldWindowSlot() : 45;
        ItemStack rest = held.withCount(held.count() - 1);
        ItemStack out = new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", result.replace("minecraft:", "")), 1);
        if (rest.isEmpty()) {
            inv.set(ws, out);
        } else {
            inv.update(ws, held, rest);
            ItemStack left = inv.add(out, false, 64, false);
            if (!left.isEmpty()) region.playerDrop(p, left, false, true);
        }
    }
}
