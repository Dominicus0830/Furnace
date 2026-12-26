// 바닐라 Sheep: 색깔(데이터 17 의 하위 4비트)·깎임(16 비트), 풀 먹고 양털 다시 자람, 가위로 깎기. 새끼 색은 염료 섞기 레시피(2칸) 결과.
package org.domi.furnace.server.entity;

import java.util.Map;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTags;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.Sheep")
public class Sheep extends Animal {
    public static final int DATA_WOOL_ID = EntityDataIds.Sheep_DATA_WOOL_ID;
    private EatBlockGoal eatBlockGoal;
    /** 바닐라 eatAnimationTick: 풀 뜯기 목표의 남은 틱(매 틱 옮겨 적는다). */
    public int eatAnimationTick;

    @Override
    protected void customServerAiStep() {
        eatAnimationTick = eatBlockGoal.getEatAnimationTick();
        super.customServerAiStep();
    }

    /** 염료 섞기 레시피(순서 무관 2칸): 바닐라 crafting_shapeless 중 재료 2개짜리. */
    private static final Map<Long, DyeColor> MIX = Map.of(
            key(DyeColor.RED, DyeColor.YELLOW), DyeColor.ORANGE,
            key(DyeColor.RED, DyeColor.WHITE), DyeColor.PINK,
            key(DyeColor.BLACK, DyeColor.WHITE), DyeColor.GRAY,
            key(DyeColor.GRAY, DyeColor.WHITE), DyeColor.LIGHT_GRAY,
            key(DyeColor.GREEN, DyeColor.WHITE), DyeColor.LIME,
            key(DyeColor.BLUE, DyeColor.WHITE), DyeColor.LIGHT_BLUE,
            key(DyeColor.BLUE, DyeColor.GREEN), DyeColor.CYAN,
            key(DyeColor.BLUE, DyeColor.RED), DyeColor.PURPLE,
            key(DyeColor.PURPLE, DyeColor.PINK), DyeColor.MAGENTA);

    private static long key(DyeColor a, DyeColor b) { return Math.min(a.id(), b.id()) * 16L + Math.max(a.id(), b.id()); }

    public Sheep(ChunkLevel level, int id) { super(EntityType.SHEEP, level, id); }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 8.0).add(Attribute.MOVEMENT_SPEED, 0.23F);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_WOOL_ID, SetEntityData.SERIALIZER_BYTE, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        eatBlockGoal = new EatBlockGoal(this, this::ate);
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        goalSelector.addGoal(3, new TemptGoal(this, 1.1, s -> ItemTags.is(s, "minecraft:sheep_food"), false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
        goalSelector.addGoal(5, eatBlockGoal);
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, 6.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFood(ItemStack s) { return ItemTags.is(s, "minecraft:sheep_food"); }

    public DyeColor getColor() { return DyeColor.byId((Byte) entityData.get(DATA_WOOL_ID) & 15); }

    public void setColor(DyeColor c) {
        byte b = (Byte) entityData.get(DATA_WOOL_ID);
        entityData.set(DATA_WOOL_ID, (byte) (b & 240 | c.id() & 15));
    }

    public boolean isSheared() { return ((Byte) entityData.get(DATA_WOOL_ID) & 16) != 0; }

    public void setSheared(boolean v) {
        byte b = (Byte) entityData.get(DATA_WOOL_ID);
        entityData.set(DATA_WOOL_ID, (byte) (v ? b | 16 : b & -17));
    }

    public boolean readyForShearing() { return isAlive() && !isSheared() && !isBaby(); }

    /** Sheep.getRandomSheepColor. */
    public static DyeColor getRandomSheepColor(org.domi.furnace.server.block.RandomSource r) {
        int i = r.nextInt(100);
        if (i < 5) return DyeColor.BLACK;
        if (i < 10) return DyeColor.GRAY;
        if (i < 15) return DyeColor.LIGHT_GRAY;
        if (i < 18) return DyeColor.BROWN;
        return r.nextInt(500) == 0 ? DyeColor.PINK : DyeColor.WHITE;
    }

    @Override
    public void finalizeSpawn(org.domi.furnace.server.block.RandomSource r, DifficultyInstance difficulty) {
        setColor(getRandomSheepColor(r));   // world.getRandom()
        super.finalizeSpawn(r, difficulty);
    }

    /** Sheep.ate: Mob.ate(eat 게임 이벤트) 뒤 양털이 다시 자란다(아기는 나이 -60 으로 앞당긴다). */
    private void ate() {
        if (!level.gameEvents().sheepRegrowWool(this)) return;   // SheepRegrowWoolEvent
        gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.EAT);
        setSheared(false);
        if (isBaby()) ageUp(60);
    }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        if (!held.isEmpty() && ItemTools.itemName(held).equals("minecraft:shears")) {
            if (readyForShearing()) {
                if (!level.gameEvents().playerShearEntity(p, this, held, hand)) return false;
                shear("players");
                gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.SHEAR, p);   // 바닐라: shear 뒤 플레이어가 원인
                var inv = p.inventory();
                int ws = hand == 0 ? inv.heldWindowSlot() : 45;
                PlayerActor actor = new PlayerActor(p, hand == 0 ? held : ItemStack.EMPTY, hand == 1 ? held : ItemStack.EMPTY, 0);
                org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(level, actor, hand, held, 1);
                if (actor.handChanged(hand)) inv.set(ws, actor.itemInHand(hand));
                p.swing(hand, true);   // SUCCESS
                return true;
            }
            return false;
        }
        // Mob.checkAndHandleImportantInteractions 의 아이템 상호작용(DyeItem.interactLivingEntity): 내가 맨 끈 풀기가 먼저
        if (!held.isEmpty() && ItemTools.itemName(held).endsWith("_dye") && getLeashHolder() != p && dye(p, hand, held)) return true;
        return super.interact(p, hand, held, region);
    }

    /** 바닐라 DyeItem.interactLivingEntity(+Paper SheepDyeWoolEvent): 살아 있고 깎이지 않았고 색이 다를 때만. 크리에이티브는 염료가 안 줄어든다. */
    private boolean dye(Player p, int hand, ItemStack held) {
        String n = ItemTools.itemName(held);
        DyeColor dye = null;
        for (DyeColor c : DyeColor.values()) if (n.equals("minecraft:" + c.key() + "_dye")) dye = c;
        if (dye == null || !isAlive() || isSheared() || getColor() == dye) return false;
        var inv = p.inventory();
        PlayerActor actor = new PlayerActor(p, hand == 0 ? held : ItemStack.EMPTY, hand == 1 ? held : ItemStack.EMPTY, 0);
        level.playSound(actor, this, "item.dye.use", "players", 1.0F, 1.0F);
        int color = level.gameEvents().sheepDyeWool(p, this, dye.id());
        if (color < 0) return false;   // Paper: 취소하면 PASS(소리는 이미 났다)
        setColor(DyeColor.byId(color));
        if (!p.vitals().isCreative()) inv.set(hand == 0 ? inv.heldWindowSlot() : 45, held.withCount(held.count() - 1));
        return true;
    }

    public void shear(String source) { shear(source, defaultDrops()); }

    /** 깎으면 나오는 양털 1~3개(개체 난수를 쓴다). */
    java.util.List<ItemStack> defaultDrops() {
        int n = 1 + random.nextInt(3);
        var out = new java.util.ArrayList<ItemStack>(n);
        for (int i = 0; i < n; i++) out.add(new ItemStack(ItemContext.id("minecraft:item", getColor().key() + "_wool"), 1));
        return out;
    }

    void shear(String source, java.util.List<ItemStack> drops) {
        level.playSound(null, this, "entity.sheep.shear", source, 1.0F, 1.0F);
        setSheared(true);
        for (ItemStack drop : drops) {
            ItemEntity ie = spawnAtLocation(drop);
            if (ie != null) {
                ie.setDeltaMovement(ie.vx() + (random.nextFloat() - random.nextFloat()) * 0.1F, ie.vy() + random.nextFloat() * 0.05F,
                        ie.vz() + (random.nextFloat() - random.nextFloat()) * 0.1F);
            }
        }
    }

    /** Sheep.getDefaultLootTable: 깎였으면 종류 기본 표(entities/sheep, 양고기), 아니면 색별 표. */
    @Override
    public String lootTable() { return isSheared() ? super.lootTable() : "minecraft:entities/sheep/" + getColor().key(); }

    @Override
    public AgeableMob getBreedOffspring(ChunkLevel level, AgeableMob partner) {
        Sheep child = new Sheep(level, level.nextEntityId());
        child.setColor(getOffspringColor(this, (Sheep) partner));
        return child;
    }

    private DyeColor getOffspringColor(Sheep a, Sheep b) {
        DyeColor ca = a.getColor(), cb = b.getColor();
        DyeColor mixed = MIX.get(key(ca, cb));
        if (mixed != null) return mixed;
        return level.random().nextBoolean() ? ca : cb;
    }

    @Override public String getAmbientSound() { return "entity.sheep.ambient"; }

    @Override protected String getHurtSound(Damage source) { return "entity.sheep.hurt"; }

    @Override protected String getDeathSound() { return "entity.sheep.death"; }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Sheared", isSheared());
        tag.putByte("Color", (byte) getColor().id());
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setSheared(tag.getBoolean("Sheared"));
        setColor(DyeColor.byId(tag.getByte("Color")));
    }

    /** Sheep.playStepSound: sheep.step 크기 0.15(블록 소리를 쓰지 않는다). */
    @Override
    protected void playStepSound(org.domi.furnace.server.block.Pos pos, int state) { playSound("minecraft:entity.sheep.step", 0.15F, 1.0F); }

    /** getStandingEyeHeight(1.20.1). */
    @Override
    protected float getStandingEyeHeight(int pose, EntityDimensions d) { return 0.95F * d.height(); }
}
