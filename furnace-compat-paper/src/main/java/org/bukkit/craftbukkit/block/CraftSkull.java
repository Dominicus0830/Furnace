package org.bukkit.craftbukkit.block;

import com.destroystokyo.paper.profile.SharedPlayerProfile;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.SkullType;
import org.bukkit.block.BlockFace;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.paper.CompatBlockData;
import org.domi.furnace.compat.paper.ProfileValue;

/**
 * Paper CraftSkull: 머리 블록 엔티티 NBT(바닐라 SkullBlockEntity — profile, note_block_sound) 사본 위에서 소유자·소리를 읽고 쓴다.
 * 소유자는 플레이어 머리일 때만 사본에 적고(Paper applyTo 와 같다), 서버의 확인(Mojang 에 스킨을 묻는 resolve)은 하지 않는다 — 받은 값 그대로 둔다.
 */
public class CraftSkull extends CraftBlockEntityState implements org.bukkit.block.Skull {

    private static final int MAX_OWNER_LENGTH = 16;

    /** 바닥 머리 rotation 0..15 의 방향(0 = 남쪽, 4 = 서쪽, 8 = 북쪽, 12 = 동쪽). */
    private static final BlockFace[] ROTATIONS = {
        BlockFace.SOUTH, BlockFace.SOUTH_SOUTH_WEST, BlockFace.SOUTH_WEST, BlockFace.WEST_SOUTH_WEST,
        BlockFace.WEST, BlockFace.WEST_NORTH_WEST, BlockFace.NORTH_WEST, BlockFace.NORTH_NORTH_WEST,
        BlockFace.NORTH, BlockFace.NORTH_NORTH_EAST, BlockFace.NORTH_EAST, BlockFace.EAST_NORTH_EAST,
        BlockFace.EAST, BlockFace.EAST_SOUTH_EAST, BlockFace.SOUTH_EAST, BlockFace.SOUTH_SOUTH_EAST
    };

    /** Paper 와 같은 이름·형의 필드: 머리 스킨 플러그인이 리플렉션으로 ResolvableProfile 을 써 넣는다. authlib 이 없으면 늘 null 이고 값은 value 가 가진다. */
    private net.minecraft.world.item.component.ResolvableProfile profile;
    /** profile 과 value 를 함께 정했을 때의 profile. 다르면 플러그인이 profile 칸만 바꾼 것이다. */
    private net.minecraft.world.item.component.ResolvableProfile profileFrom;
    private ProfileValue value;
    private NamespacedKey noteBlockSound;

    public CraftSkull(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) {
        super(dimension, pos, data);
        NbtCompound n = snapshotNbt();
        if (n.contains("profile")) owner(ProfileValue.fromNbt(n.get("profile")));
        if (n.get("note_block_sound") instanceof String s) noteBlockSound = NamespacedKey.fromString(s);
    }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftSkull(org.bukkit.World world, net.minecraft.world.level.block.entity.SkullBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    // ------------------------------------------------------------------ 소유자

    private void owner(ProfileValue next) {
        profile = profileFrom = next == null ? null : resolvable(next);
        value = next;
    }

    private static net.minecraft.world.item.component.ResolvableProfile resolvable(ProfileValue v) {
        var game = org.domi.furnace.compat.nms.Profiles.of(v.id() == null ? new UUID(0L, 0L) : v.id(), v.name(),
                v.properties().stream().map(q -> new org.domi.furnace.api.entity.ProfileProperty(q.getName(), q.getValue(), q.getSignature())).toList());
        if (game == null) return null;
        return new net.minecraft.world.item.component.ResolvableProfile(java.util.Optional.ofNullable(v.name()).filter(n -> !n.isEmpty()),
                java.util.Optional.ofNullable(v.id()), game.getProperties());
    }

    private ProfileValue owner() {
        if (profile != profileFrom) {
            var p = profile;
            value = p == null ? null : new ProfileValue(p.id().orElse(null), p.name().orElse(null),
                    ProfileValue.fromApi(org.domi.furnace.compat.nms.Profiles.properties(p.gameProfile())));
            profileFrom = p;   // 플러그인이 넣은 객체를 그대로 둔다
        }
        return value;
    }

    @Override
    public boolean hasOwner() { return owner() != null; }

    @Override
    public String getOwner() { return hasOwner() ? owner().name() : null; }

    @Override
    public boolean setOwner(String name) {
        if (name == null || name.length() > MAX_OWNER_LENGTH) return false;
        var found = Compat.furnace().profileByName(name).orElse(null);
        if (found == null) return false;
        owner(new ProfileValue(found.id(), found.name(), ProfileValue.fromApi(found.properties())));
        return true;
    }

    @Override
    public OfflinePlayer getOwningPlayer() {
        ProfileValue p = owner();
        if (p != null) {
            if (p.id() != null && !p.id().equals(new UUID(0L, 0L))) return Bukkit.getOfflinePlayer(p.id());
            if (p.name() != null && !p.name().isEmpty()) return Bukkit.getOfflinePlayer(p.name());
        }
        return null;
    }

    @Override
    public void setOwningPlayer(OfflinePlayer player) {
        Objects.requireNonNull(player, "player");
        if (player instanceof org.bukkit.craftbukkit.entity.CraftPlayer craft) {
            owner(((SharedPlayerProfile) craft.getPlayerProfile()).buildValue());
        } else {
            owner(new ProfileValue(player.getUniqueId(), player.getName() == null ? "" : player.getName(), java.util.List.of()));
        }
    }

    @Override
    public void setPlayerProfile(com.destroystokyo.paper.profile.PlayerProfile profile) {
        Objects.requireNonNull(profile, "profile");
        owner(((SharedPlayerProfile) profile).buildValue());
    }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile getPlayerProfile() {
        ProfileValue p = owner();
        return p != null ? new com.destroystokyo.paper.profile.CraftPlayerProfile(p) : null;
    }

    @Override
    public org.bukkit.profile.PlayerProfile getOwnerProfile() {
        return hasOwner() ? new org.bukkit.craftbukkit.profile.CraftPlayerProfile(owner()) : null;
    }

    @Override
    public void setOwnerProfile(org.bukkit.profile.PlayerProfile profile) {
        owner(profile == null ? null
                : org.bukkit.craftbukkit.profile.CraftPlayerProfile.validateSkullProfile(((SharedPlayerProfile) profile).buildValue()));
    }

    // ------------------------------------------------------------------ 소리

    @Override
    public NamespacedKey getNoteBlockSound() { return noteBlockSound; }

    @Override
    public void setNoteBlockSound(NamespacedKey noteBlockSound) { this.noteBlockSound = noteBlockSound; }

    // ------------------------------------------------------------------ 방향·종류

    @Override
    public BlockFace getRotation() {
        var props = ((org.bukkit.craftbukkit.block.data.CraftBlockData) getBlockData()).furnace().properties();
        if (props.containsKey("rotation")) return ROTATIONS[Integer.parseInt(props.get("rotation"))];
        return BlockFace.valueOf(props.get("facing").toUpperCase(java.util.Locale.ROOT));
    }

    @Override
    public void setRotation(BlockFace rotation) {
        Objects.requireNonNull(rotation, "rotation");
        var data = ((org.bukkit.craftbukkit.block.data.CraftBlockData) getBlockData()).furnace();
        if (data.properties().containsKey("rotation")) {
            for (int i = 0; i < ROTATIONS.length; i++) {
                if (ROTATIONS[i] == rotation) {
                    setBlockData(CompatBlockData.of(data.with("rotation", Integer.toString(i))));
                    return;
                }
            }
            throw new IllegalArgumentException("Illegal rotation " + rotation);
        }
        switch (rotation) {
            case NORTH, SOUTH, EAST, WEST -> setBlockData(CompatBlockData.of(data.with("facing", rotation.name().toLowerCase(java.util.Locale.ROOT))));
            default -> throw new IllegalArgumentException("Invalid facing " + rotation + ", only NORTH, EAST, SOUTH and WEST are allowed for a wall head");
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public SkullType getSkullType() {
        return switch (getType()) {
            case SKELETON_SKULL, SKELETON_WALL_SKULL -> SkullType.SKELETON;
            case WITHER_SKELETON_SKULL, WITHER_SKELETON_WALL_SKULL -> SkullType.WITHER;
            case ZOMBIE_HEAD, ZOMBIE_WALL_HEAD -> SkullType.ZOMBIE;
            case PIGLIN_HEAD, PIGLIN_WALL_HEAD -> SkullType.PIGLIN;
            case PLAYER_HEAD, PLAYER_WALL_HEAD -> SkullType.PLAYER;
            case CREEPER_HEAD, CREEPER_WALL_HEAD -> SkullType.CREEPER;
            case DRAGON_HEAD, DRAGON_WALL_HEAD -> SkullType.DRAGON;
            default -> throw new IllegalArgumentException("Unknown SkullType for " + getType());
        };
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setSkullType(SkullType skullType) { throw new UnsupportedOperationException("Must change block type"); }

    /** Paper load(SkullBlockEntity): 블록 엔티티의 지금 값을 이 상태에 싣는다. */
    public void load(net.minecraft.world.level.block.entity.SkullBlockEntity skull) {
        NbtCompound n = snapshotNbt();
        n.clear();
        var now = (NbtCompound) net.minecraft.nbt.NbtBridge.toFurnace(skull.saveWithFullMetadata(net.minecraft.server.MinecraftServer.getServer().registryAccess()));
        for (String key : now.keys()) n.put(key, now.get(key));
        owner(n.contains("profile") ? ProfileValue.fromNbt(n.get("profile")) : null);
        noteBlockSound = n.get("note_block_sound") instanceof String s ? NamespacedKey.fromString(s) : null;
    }

    /** Paper applyTo(SkullBlockEntity): 이 상태의 값을 블록 엔티티에 싣는다(월드에 반영은 부른 쪽). */
    public void applyTo(net.minecraft.world.level.block.entity.SkullBlockEntity skull) {
        skull.loadWithComponents(getSnapshotNBT(), null);
        // 바닐라 load 는 profile 이 없으면 옛 주인을 남긴다
        if (getSkullType() == SkullType.PLAYER && profile == null) org.domi.furnace.compat.nms.NmsHeadsAndBanners.owner(skull, null);
    }

    /** Paper getSkullType(SkullType): 옛 머리 데이터 값(PIGLIN 은 Paper 처럼 0). */
    @SuppressWarnings("deprecation")
    static int getSkullType(SkullType type) {
        // enum switch 는 Paper 와 이름이 같은 합성 클래스(CraftSkull$1)를 만든다 — if 사슬로
        if (type == SkullType.WITHER) return 1;
        if (type == SkullType.ZOMBIE) return 2;
        if (type == SkullType.PLAYER) return 3;
        if (type == SkullType.CREEPER) return 4;
        if (type == SkullType.DRAGON) return 5;
        return 0;
    }

    // ------------------------------------------------------------------ 사본에 적기

    /**
     * 소유자(플레이어 머리만)와 소리를 사본에 적는다. 소유자가 없으면 사본에서 profile 을 지운다 — 서버가 사본을 실을 때 플레이어 머리의
     * 소유자를 비운다(Paper skull.setOwner(null)). 소리는 지워도 서버의 옛 값이 남는다(Paper 와 같은 저장→읽기 길).
     */
    @Override
    protected void applyToSnapshot() {
        super.applyToSnapshot();
        NbtCompound n = snapshotNbt();
        if (getSkullType() == SkullType.PLAYER) {
            ProfileValue p = owner();
            if (p != null) n.putCompound("profile", p.toNbt());
            else n.remove("profile");
        }
        if (noteBlockSound != null) n.putString("note_block_sound", noteBlockSound.toString());
        else n.remove("note_block_sound");
    }

    /** 머리의 이름은 저장 키 custom_name(JSON 글)이다(용기의 CustomName 과 다르다). */
    @Override
    public net.kyori.adventure.text.Component customName() {
        if (!(snapshotNbt().get("custom_name") instanceof String json)) return null;
        try {
            return org.domi.furnace.compat.paper.AdventureBridge.component(org.domi.furnace.api.text.serializer.JsonTextSerializer.json().deserialize(json));
        } catch (RuntimeException badJson) {
            return null;
        }
    }

    @Override
    public void customName(net.kyori.adventure.text.Component customName) {
        if (customName == null) snapshotNbt().remove("custom_name");
        else snapshotNbt().putString("custom_name", org.domi.furnace.api.text.serializer.JsonTextSerializer.json()
                .serialize(org.domi.furnace.compat.paper.AdventureBridge.text(customName)));
    }
}
