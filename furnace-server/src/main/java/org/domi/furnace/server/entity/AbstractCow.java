// 바닐라 AbstractCow: 소와 무시룸의 공통(밀 유혹, 우유 짜기, 소리).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.item.ItemTags;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.AbstractCow")
public abstract class AbstractCow extends Animal {

    protected AbstractCow(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MAX_HEALTH, 10.0).add(Attribute.MOVEMENT_SPEED, 0.2F);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 2.0));
        goalSelector.addGoal(2, new BreedGoal(this, 1.0));
        goalSelector.addGoal(3, new TemptGoal(this, 1.25, s -> ItemTags.is(s, "minecraft:cow_food"), false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.25));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, 6.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFood(ItemStack s) { return ItemTags.is(s, "minecraft:cow_food"); }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        if (!held.isEmpty() && org.domi.furnace.server.item.ItemTools.itemName(held).equals("minecraft:bucket") && !isBaby()) {
            level.playSound(null, p.x(), p.y(), p.z(), "entity.cow.milk", "players", 1.0F, 1.0F);
            fillResult(p, hand, held, "minecraft:milk_bucket", region);
            return true;
        }
        return super.interact(p, hand, held, region);
    }

    @Override public String getAmbientSound() { return "entity.cow.ambient"; }

    @Override protected float getSoundVolume() { return 0.4F; }

    @Override protected String getHurtSound(Damage source) { return "entity.cow.hurt"; }

    @Override protected String getDeathSound() { return "entity.cow.death"; }

    /** Cow.playStepSound: cow.step 크기 0.15(블록 소리를 쓰지 않는다). */
    @Override
    protected void playStepSound(org.domi.furnace.server.block.Pos pos, int state) { playSound("minecraft:entity.cow.step", 0.15F, 1.0F); }
}
