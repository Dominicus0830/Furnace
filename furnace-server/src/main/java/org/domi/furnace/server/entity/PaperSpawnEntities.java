// Paper CraftEntityTypes 의 종류별 생성(Bukkit World#spawn). /summon 과 달리 NBT 를 읽지 않고 EntityType.create 나 (level, x, y, z) 생성자로 만든다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.DiodeBlock;
import org.domi.furnace.server.item.ItemContext;

public final class PaperSpawnEntities {

    private PaperSpawnEntities() {}

    /** 아직 월드에 넣지 않은 새 엔티티(없는 종류면 null). randomize 는 Paper 의 randomizeData(finalizeSpawn 은 부르는 쪽 몫). */
    public static Entity create(ChunkLevel level, String id, double x, double y, double z, float yaw, float pitch, boolean randomize) {
        return switch (id) {
            case "minecraft:item" -> {
                var e = new ItemEntity(level, level.nextEntityId(), x, y, z, stack("stone"));
                e.setPickUpDelay(10);
                yield still(e, randomize);
            }
            case "minecraft:experience_orb" -> {
                var e = new ExperienceOrb(level, level.nextEntityId(), x, y, z, 0, "CUSTOM", null, null);
                if (!randomize) e.setYRot(0.0F);
                yield e;
            }
            case "minecraft:tnt" -> still(new PrimedTnt(level, level.nextEntityId(), x, y, z, null), randomize);
            case "minecraft:falling_block" -> FallingBlockEntity.atBlock(level, x, y, z, level.getBlockState(containing(x, y, z)));
            case "minecraft:firework_rocket" -> {
                var e = new FireworkRocketEntity(level, level.nextEntityId(), x, y, z, stack("firework_rocket"));
                if (!randomize) e.stillForSpawn();
                yield e;
            }
            case "minecraft:evoker_fangs" -> {
                var e = new EvokerFangs(level, level.nextEntityId());
                e.init(x, y, z, (float) Math.toRadians(yaw), 0, null);
                yield e;
            }
            case "minecraft:leash_knot" -> new LeashFenceKnotEntity(level, level.nextEntityId(), containing(x, y, z));
            case "minecraft:painting" -> painting(level, x, y, z, yaw, pitch, randomize);
            case "minecraft:item_frame", "minecraft:glow_item_frame" -> {
                Face f = face(level, containing(x, y, z), true);
                yield new ItemFrame(level, level.nextEntityId(), containing(x, y, z), f.direction(), id.equals("minecraft:glow_item_frame"));
            }
            // POS: 생성자 (level, x, y, z)
            case "minecraft:minecart", "minecraft:chest_minecart", "minecraft:furnace_minecart", "minecraft:tnt_minecart",
                 "minecraft:hopper_minecart", "minecraft:spawner_minecart", "minecraft:command_block_minecart",
                 "minecraft:egg", "minecraft:snowball", "minecraft:eye_of_ender", "minecraft:splash_potion", "minecraft:lingering_potion" -> {
                Entity e = fresh(level, id);
                if (e != null) e.setPos(x, y, z);
                yield e;
            }
            case "minecraft:marker", "minecraft:interaction" -> {
                Entity e = fresh(level, id);
                if (e != null) e.setPos(x, y, z);
                yield e;
            }
            case "minecraft:block_display", "minecraft:item_display", "minecraft:text_display" -> {
                Entity e = fresh(level, id);
                if (e != null) {
                    e.setPos(x, y, z);
                    e.setYRot(yaw % 360.0F);
                    e.setXRot(pitch % 360.0F);
                }
                yield e;
            }
            // MOVE_EMPTY_ROT
            case "minecraft:arrow", "minecraft:spectral_arrow", "minecraft:trident", "minecraft:ender_pearl",
                 "minecraft:experience_bottle", "minecraft:end_crystal", "minecraft:lightning_bolt" -> {
                Entity e = fresh(level, id);
                if (e != null) e.moveTo(x, y, z, 0.0F, 0.0F);
                yield e;
            }
            // MOVE
            case "minecraft:shulker_bullet", "minecraft:oak_boat", "minecraft:spruce_boat", "minecraft:birch_boat", "minecraft:jungle_boat", "minecraft:acacia_boat", "minecraft:cherry_boat", "minecraft:dark_oak_boat", "minecraft:pale_oak_boat", "minecraft:mangrove_boat", "minecraft:bamboo_raft",
                 "minecraft:oak_chest_boat", "minecraft:spruce_chest_boat", "minecraft:birch_chest_boat", "minecraft:jungle_chest_boat", "minecraft:acacia_chest_boat", "minecraft:cherry_chest_boat", "minecraft:dark_oak_chest_boat", "minecraft:pale_oak_chest_boat", "minecraft:mangrove_chest_boat", "minecraft:bamboo_chest_raft", "minecraft:llama_spit",
                 "minecraft:ominous_item_spawner", "minecraft:area_effect_cloud" -> {
                Entity e = fresh(level, id);
                if (e != null) e.moveTo(x, y, z, yaw, pitch);
                if (e instanceof AreaEffectCloud cloud) cloud.applyNewObjectDefaults();
                yield e;
            }
            default -> {
                Entity e = fresh(level, id);
                if (e instanceof AbstractHurtingProjectile p) {
                    p.moveTo(x, y, z, yaw, pitch);
                    double ry = Math.toRadians(yaw), rp = Math.toRadians(pitch), xz = Math.cos(rp);   // Location.getDirection
                    p.assignDirectionalMovement(-xz * Math.sin(ry), -Math.sin(rp), xz * Math.cos(ry), 1.0);
                } else if (e != null) {   // 생물(ABS_MOVE)
                    e.absMoveTo(x, y, z, yaw, pitch);
                    if (e instanceof LivingEntity living) living.setYHeadRot(yaw);
                }
                yield e;
            }
        };
    }

    /** EntityType.create(level): Entities.create 는 일부 종류만 알아, 모르면 태그만 든 읽기(같은 생성자)로 만든다. */
    private static Entity fresh(ChunkLevel level, String id) {
        Entity e = Entities.create(level, id);
        if (e != null) return e;
        var tag = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        tag.putString("id", id);
        return Entities.load(level, tag);
    }

    private static Entity still(Entity e, boolean randomize) {
        if (!randomize) e.setDeltaMovement(0.0, 0.0, 0.0);
        return e;
    }

    static ItemStack stack(String name) { return new ItemStack(ItemContext.id("minecraft:item", "minecraft:" + name), 1); }

    private static Pos containing(double x, double y, double z) {
        return new Pos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    /** 벽걸이: 붙을 면이 있으면 그 방향과 randomize, 없으면 북쪽을 보고 randomize 끔. */
    private record Face(int direction, boolean found) {}

    private static Face face(ChunkLevel level, Pos pos, boolean frame) {
        int[] faces = frame ? new int[] {Dir.EAST, Dir.NORTH, Dir.WEST, Dir.SOUTH, Dir.UP, Dir.DOWN}
                : new int[] {Dir.EAST, Dir.NORTH, Dir.WEST, Dir.SOUTH};
        double half = frame ? 0.375 : 0.5;
        for (int f : faces) {
            int behind = level.getBlockState(pos.relative(f));
            if (!B.isSolid(behind) && !DiodeBlock.isDiode(behind)) continue;
            int dir = Dir.opposite(f);
            double cx = pos.x() + 0.5 - Dir.DX[dir] * 0.46875, cy = pos.y() + 0.5 - Dir.DY[dir] * 0.46875, cz = pos.z() + 0.5 - Dir.DZ[dir] * 0.46875;
            int axis = Dir.axis(dir);
            double hx = axis == Dir.AXIS_X ? 0.03125 : half, hy = axis == Dir.AXIS_Y ? 0.03125 : half, hz = axis == Dir.AXIS_Z ? 0.03125 : half;
            AABB box = new AABB(cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz);
            if (!level.noCollision(box) || !level.getEntities(null, box, e -> e instanceof HangingEntity).isEmpty()) continue;
            return new Face(dir, true);
        }
        return new Face(Dir.opposite(Dir.SOUTH), false);
    }

    private static Entity painting(ChunkLevel level, double x, double y, double z, float yaw, float pitch, boolean randomize) {
        Pos pos = containing(x, y, z);
        Face f = face(level, pos, false);
        if (randomize && f.found()) {
            Painting p = Painting.create(level, pos, f.direction());
            if (p != null) return p;
        }
        var p = new Painting(level, level.nextEntityId());
        p.setPos(x, y, z);
        p.setDirection(f.direction());
        return p;
    }
}
