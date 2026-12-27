package org.bukkit.craftbukkit.inventory;

import com.destroystokyo.paper.profile.SharedPlayerProfile;
import com.google.common.collect.ImmutableMap;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.util.CraftNamespacedKey;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.domi.furnace.compat.nms.Profiles;
import org.domi.furnace.compat.paper.MetaKind;
import org.domi.furnace.compat.paper.ProfileValue;

/**
 * 머리: 주인(SkullOwner)과 소리 블록 소리(BlockEntityTag.note_block_sound). 스킨이 없는 주인은 칸에 쓰인 뒤 서버가 채운다
 * ({@link org.domi.furnace.compat.paper.SkullProfileFill}).
 */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
class CraftMetaSkull extends CraftMetaItem implements SkullMeta {

    static final ItemMetaKey SKULL_PROFILE = new ItemMetaKey("SkullProfile");
    static final ItemMetaKey SKULL_OWNER = new ItemMetaKey("SkullOwner", "skull-owner");
    static final ItemMetaKey BLOCK_ENTITY_TAG = new ItemMetaKey("BlockEntityTag");
    static final ItemMetaKey NOTE_BLOCK_SOUND = new ItemMetaKey("note_block_sound");
    static final int MAX_OWNER_LENGTH = 16;

    // profile·serializedProfile·setProfile 은 Paper 와 같은 이름이다. 머리 스킨을 넣는 플러그인이 리플렉션으로 읽고 쓰거나 부른다.
    // authlib 은 그것을 쓰는 플러그인이 있을 때만 있어(없으면 profile 이 늘 null) 값은 value 가 가진다.
    // 모두 deserializeInternal(위 생성자 안에서 불린다)이 채우므로 초기값을 적지 않는다.
    private GameProfile profile;
    private CompoundTag serializedProfile;
    /** serializedProfile 이 적지 못하는 빈 이름("")까지 든 지금 값(머리 스킨 플러그인은 흔히 UUID·빈 이름·textures 로 만든다). */
    private ProfileValue value;
    /** serializedProfile 을 만든 profile. 다르면 플러그인이 profile 칸만 바꾼 것이다. */
    private GameProfile serializedFrom;
    private ResourceLocation noteBlockSound;

    CraftMetaSkull(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaSkull other)) return;
        other.sync();
        profile = serializedFrom = other.profile;
        serializedProfile = other.serializedProfile;
        value = other.value;
        noteBlockSound = other.noteBlockSound;
    }

    CraftMetaSkull(CompoundTag tag) {
        super(tag);
        Tag owner = tag.get(SKULL_OWNER.NBT);
        if (owner instanceof CompoundTag c) readOwner(c);
        else if (owner != null && owner.getId() == Tag.TAG_STRING && !owner.getAsString().isBlank()) owner(new ProfileValue(null, owner.getAsString(), List.of()));
        readSound(tag);
    }

    CraftMetaSkull(Map<String, Object> map) {
        super(map);
        if (serializedProfile == null) {
            if (map.get(SKULL_OWNER.BUKKIT) instanceof PlayerProfile p) setOwnerProfile(p);
            else setOwner(SerializableMeta.getString(map, SKULL_OWNER.BUKKIT, true));
        }
        if (noteBlockSound == null) setNoteBlockSound(SerializableMeta.getObject(NamespacedKey.class, map, NOTE_BLOCK_SOUND.BUKKIT, true));
    }

    @Override
    void deserializeInternal(CompoundTag tag, Object context) {
        super.deserializeInternal(tag, context);
        if (tag.contains(SKULL_PROFILE.NBT, Tag.TAG_COMPOUND)) readOwner(tag.getCompound(SKULL_PROFILE.NBT));
        readSound(tag);
    }

    /** 읽을 수 없는 주인(이름도 UUID 도 없음, 틀린 UUID)은 없는 것으로 본다. */
    private void readOwner(CompoundTag tag) {
        ProfileValue value = ProfileValue.fromNbt(tag.furnace());
        if (value != null) owner(value);
    }

    private void readSound(CompoundTag tag) {
        CompoundTag block = tag.getCompound(BLOCK_ENTITY_TAG.NBT);
        if (block.contains(NOTE_BLOCK_SOUND.NBT, Tag.TAG_STRING)) noteBlockSound = ResourceLocation.tryParse(block.getString(NOTE_BLOCK_SOUND.NBT));
    }

    private void setProfile(GameProfile profile) {
        this.profile = serializedFrom = profile;
        value = profile == null ? null : new ProfileValue(profile.getId(), profile.getName(), ProfileValue.fromApi(Profiles.properties(profile)));
        serializedProfile = value == null ? null : CompoundTag.fromFurnace(value.toNbt());
    }

    /** 플러그인이 리플렉션으로 profile 칸만 바꿨으면 저장 꼴을 맞춘다. */
    private void sync() {
        if (profile != serializedFrom) setProfile(profile);
    }

    private void owner(ProfileValue value) {
        if (value != null && value.id() == null && (value.name() == null || value.name().isBlank())) {
            throw new IllegalArgumentException("Name and ID cannot both be blank");   // authlib GameProfile 과 같다
        }
        profile = serializedFrom = value == null ? null : Profiles.of(value.id(), value.name(), value.apiProperties());
        serializedProfile = value == null ? null : CompoundTag.fromFurnace(value.toNbt());
        this.value = value;
    }

    private ProfileValue owner() {
        sync();
        return value;
    }

    @Override
    void applyToItem(CompoundTag tag) {
        super.applyToItem(tag);
        if (profile != null || serializedFrom != null) setProfile(profile);   // 넣은 뒤에 속성을 더한 프로필도 지금 값으로
        if (serializedProfile != null) tag.put(SKULL_OWNER.NBT, serializedProfile);
        if (noteBlockSound == null) return;
        CompoundTag block = new CompoundTag();   // Paper: BlockEntityTag 의 다른 값은 남지 않는다
        block.putString(NOTE_BLOCK_SOUND.NBT, noteBlockSound.toString());
        tag.put(BLOCK_ENTITY_TAG.NBT, block);
    }

    @Override
    boolean isEmpty() { return super.isEmpty() && isSkullEmpty(); }

    boolean isSkullEmpty() {
        sync();
        return serializedProfile == null && noteBlockSound == null;
    }

    @Override
    boolean applicableTo(Material type) { return MetaKind.of(type) == MetaKind.SKULL; }

    @Override
    public CraftMetaSkull clone() { return (CraftMetaSkull) super.clone(); }

    // ------------------------------------------------------------------ 주인

    /** 이름이 있어야 주인이 있는 것이다(UUID 만 있는 머리는 {@link #getPlayerProfile()} 로만 보인다). */
    @Override
    public boolean hasOwner() { return getOwner() != null; }

    @Override
    public String getOwner() {
        ProfileValue p = owner();
        return p == null ? null : p.name();
    }

    @Override
    public boolean setOwner(String name) {
        if (name != null && name.length() > MAX_OWNER_LENGTH) return false;
        if (name == null) owner((ProfileValue) null);
        else if (Bukkit.getPlayerExact(name) instanceof CraftPlayer online) owner(profileOf(online));   // 접속 중이면 스킨까지
        else owner(new ProfileValue(null, name, List.of()));
        return true;
    }

    private static ProfileValue profileOf(CraftPlayer player) { return ((SharedPlayerProfile) player.getPlayerProfile()).buildValue(); }

    @Override
    public OfflinePlayer getOwningPlayer() {
        ProfileValue p = owner();
        if (p == null || p.name() == null) return null;
        return p.id() != null ? Bukkit.getOfflinePlayer(p.id()) : Bukkit.getOfflinePlayer(p.name());
    }

    @Override
    public boolean setOwningPlayer(OfflinePlayer owner) {
        if (owner == null) owner((ProfileValue) null);
        else if (owner instanceof CraftPlayer online) owner(profileOf(online));
        else owner(new ProfileValue(owner.getUniqueId(), owner.getName(), List.of()));
        return true;
    }

    @Override
    public void setPlayerProfile(com.destroystokyo.paper.profile.PlayerProfile profile) {
        owner(profile == null ? null : ((com.destroystokyo.paper.profile.CraftPlayerProfile) profile).clone().buildValue());
    }

    @Override
    public com.destroystokyo.paper.profile.PlayerProfile getPlayerProfile() {
        ProfileValue p = owner();
        return p == null ? null : new com.destroystokyo.paper.profile.CraftPlayerProfile(p);
    }

    @Override
    @Deprecated
    public PlayerProfile getOwnerProfile() { return hasOwner() ? new org.bukkit.craftbukkit.profile.CraftPlayerProfile(owner()) : null; }

    @Override
    @Deprecated
    public void setOwnerProfile(PlayerProfile profile) {
        owner(profile == null ? null : org.bukkit.craftbukkit.profile.CraftPlayerProfile.validateSkullProfile(((SharedPlayerProfile) profile).buildValue()));
    }

    // ------------------------------------------------------------------ 소리

    @Override
    public void setNoteBlockSound(NamespacedKey noteBlockSound) { this.noteBlockSound = noteBlockSound == null ? null : CraftNamespacedKey.toMinecraft(noteBlockSound); }

    @Override
    public NamespacedKey getNoteBlockSound() { return noteBlockSound == null ? null : CraftNamespacedKey.fromMinecraft(noteBlockSound); }

    // ------------------------------------------------------------------ 메타 공통

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        ProfileValue p = owner();
        if (p != null && p.name() != null) hash = 61 * hash + (31 * (p.id() == null ? 0 : p.id().hashCode()) + p.name().hashCode());   // GameProfile#hashCode
        if (noteBlockSound != null) hash = 61 * hash + noteBlockSound.hashCode();
        return original != hash ? CraftMetaSkull.class.hashCode() ^ hash : hash;
    }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        if (!(meta instanceof CraftMetaSkull that)) return true;
        sync();
        that.sync();
        return Objects.equals(serializedProfile, that.serializedProfile) && Objects.equals(noteBlockSound, that.noteBlockSound);
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaSkull || isSkullEmpty()); }

    /** Paper: 주인이 있으면 소리는 적지 않는다. */
    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        ProfileValue p = owner();
        if (p != null) return builder.put(SKULL_OWNER.BUKKIT, new com.destroystokyo.paper.profile.CraftPlayerProfile(p));
        return noteBlockSound == null ? builder : builder.put(NOTE_BLOCK_SOUND.BUKKIT, getNoteBlockSound());
    }
}
