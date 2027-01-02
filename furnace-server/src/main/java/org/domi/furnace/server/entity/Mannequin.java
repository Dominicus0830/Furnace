// 바닐라 Avatar + Mannequin(1.21.9): 플레이어 모양의 장식 생물. 프로필(스킨)·보이는 겹·주 손·자세·움직임 고정·이름 밑 설명을 가진다.
// 몸 크기·눈높이는 자세를 따른다(Avatar.POSES). 프로필은 서버가 확인하지 않고 받은 값 그대로 보낸다(스킨은 클라이언트가 찾는다).
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.CodecException;
import org.domi.furnace.server.item.Codecs;
import org.domi.furnace.server.item.DataComponents;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort({"net.minecraft.world.entity.Avatar", "net.minecraft.world.entity.decoration.Mannequin"})
public class Mannequin extends LivingEntity {

    private static final String PROFILE_COMPONENT = "minecraft:profile";

    public static final int DATA_MAIN_HAND = EntityDataIds.Avatar_DATA_PLAYER_MAIN_HAND, DATA_LAYERS = EntityDataIds.Avatar_DATA_PLAYER_MODE_CUSTOMISATION,
            DATA_PROFILE = EntityDataIds.Mannequin_DATA_PROFILE, DATA_IMMOVABLE = EntityDataIds.Mannequin_DATA_IMMOVABLE,
            DATA_DESCRIPTION = EntityDataIds.Mannequin_DATA_DESCRIPTION;

    /** PlayerModelPart 저장 이름. 자리가 곧 비트 번호다. */
    private static final List<String> PARTS = List.of("cape", "jacket", "left_sleeve", "right_sleeve", "left_pants_leg", "right_pants_leg", "hat");
    private static final byte ALL_LAYERS = (1 << 7) - 1;
    /** Mannequin.VALID_POSES 의 저장 이름. */
    private static final Map<String, Integer> POSES = Map.of("standing", POSE_STANDING, "crouching", POSE_CROUCHING, "swimming", POSE_SWIMMING,
            "fall_flying", POSE_FALL_FLYING, "sleeping", POSE_SLEEPING);

    private static final Text DEFAULT_DESCRIPTION = Text.translatable("entity.minecraft.mannequin.label");

    private final ItemStack[] equipment = new ItemStack[EquipmentSlot.values().length];
    private Text description = DEFAULT_DESCRIPTION;
    private boolean hideDescription;

    public Mannequin(ChunkLevel level, int id) {
        super(EntityType.MANNEQUIN, level, id);
        java.util.Arrays.fill(equipment, ItemStack.EMPTY);
        entityData.set(DATA_LAYERS, ALL_LAYERS);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_MAIN_HAND, SetEntityData.SERIALIZER_BYTE, (byte) 1);   // 0 왼손, 1 오른손
        entityData.define(DATA_LAYERS, SetEntityData.SERIALIZER_BYTE, (byte) 0);
        entityData.define(DATA_PROFILE, EntityDataIds.SERIALIZER_RESOLVABLE_PROFILE, Map.of());
        entityData.define(DATA_IMMOVABLE, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_DESCRIPTION, SetEntityData.SERIALIZER_OPTIONAL_COMPONENT, Text.translatable("entity.minecraft.mannequin.label"));
    }

    // ------------------------------------------------------------------ 값

    /** ResolvableProfile 정규 값(빈 프로필은 빈 맵). */
    @SuppressWarnings("unchecked")
    public Map<String, Object> profile() { return (Map<String, Object>) entityData.get(DATA_PROFILE); }

    public void setProfile(Object normalized) { entityData.set(DATA_PROFILE, normalized); }

    @Override
    protected void applyImplicitComponents(ItemStack stack) {
        applyImplicitComponentIfPresent(stack, PROFILE_COMPONENT);
        super.applyImplicitComponents(stack);
    }

    @Override
    protected boolean applyImplicitComponent(String type, Object value) {
        if (!type.equals(PROFILE_COMPONENT)) return super.applyImplicitComponent(type, value);
        setProfile(value);
        return true;
    }

    public boolean isImmovable() { return (Boolean) entityData.get(DATA_IMMOVABLE); }

    public void setImmovable(boolean v) { entityData.set(DATA_IMMOVABLE, v); }

    public boolean isLeftHanded() { return (Byte) entityData.get(DATA_MAIN_HAND) == 0; }

    public void setLeftHanded(boolean v) { entityData.set(DATA_MAIN_HAND, (byte) (v ? 0 : 1)); }

    /** 보이는 겹 비트(PlayerModelPart 마스크). */
    public int layers() { return (Byte) entityData.get(DATA_LAYERS); }

    public void setLayers(int bits) { entityData.set(DATA_LAYERS, (byte) bits); }

    /** 이름 밑 설명. 숨겼으면 null. */
    public Text description() { return (Text) entityData.get(DATA_DESCRIPTION); }

    public void setDescription(Text text) {
        description = text;
        updateDescription();
    }

    public void setHideDescription(boolean v) {
        hideDescription = v;
        updateDescription();
    }

    private void updateDescription() { entityData.set(DATA_DESCRIPTION, hideDescription ? null : description); }

    @Override
    public boolean isImmobile() { return isImmovable() || super.isImmobile(); }

    @Override
    protected boolean isEffectiveAi() { return !isImmovable() && super.isEffectiveAi(); }

    // ------------------------------------------------------------------ 몸 크기(Avatar.getDefaultDimensions)

    @Override
    protected void refreshDimensions() {
        float w = 0.6F, h = 1.8F, eye = 1.62F, scale = dimensionScale();
        switch (getPose()) {
            case POSE_SLEEPING -> { w = 0.2F; h = 0.2F; eye = 0.2F; scale = 1.0F; }   // 고정 크기
            case POSE_FALL_FLYING, POSE_SWIMMING, POSE_SPIN_ATTACK -> { h = 0.6F; eye = 0.4F; }
            case POSE_CROUCHING -> { h = 1.5F; eye = 1.27F; }
            case POSE_DYING -> { w = 0.2F; h = 0.2F; scale = 1.0F; }   // 고정 크기(눈높이는 1.62 그대로)
            default -> { }
        }
        setDimensions(w * scale, h * scale, eye * scale);
    }

    // ------------------------------------------------------------------ 장비

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) { return equipment[slot.ordinal()]; }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        ItemStack old = equipment[slot.ordinal()];
        equipment[slot.ordinal()] = stack;
        onEquipItem(slot, old, stack);
    }

    @Override
    public void updateItemSlot(EquipmentSlot slot, ItemStack stack) { equipment[slot.ordinal()] = stack; }

    // ------------------------------------------------------------------ 저장

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        NbtCompound worn = new NbtCompound();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!getItemBySlot(slot).isEmpty()) worn.putCompound(slot.slotName(), ItemStackNbt.write(getItemBySlot(slot)));
        }
        if (!worn.tags().isEmpty()) tag.putCompound("equipment", worn);
        tag.put("profile", DataComponents.PROFILE_TYPE.persistent().toNbt(profile()));
        NbtList hidden = new NbtList(NbtIo.TAG_STRING);
        for (int i = 0; i < PARTS.size(); i++) {
            if ((layers() & 1 << i) == 0) hidden.add(PARTS.get(i));
        }
        tag.putList("hidden_layers", hidden);
        tag.putString("main_hand", isLeftHanded() ? "left" : "right");
        POSES.forEach((name, pose) -> {
            if (pose == getPose()) tag.putString("pose", name);
        });
        tag.putBoolean("immovable", isImmovable());
        Text shown = description();
        if (shown == null) tag.putBoolean("hide_description", true);
        else if (!shown.equals(DEFAULT_DESCRIPTION)) tag.put("description", Codecs.textNbt(shown));
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        NbtCompound worn = tag.tags().get("equipment") instanceof NbtCompound c ? c : null;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            equipment[slot.ordinal()] = worn != null && worn.tags().get(slot.slotName()) instanceof NbtCompound c ? ItemStackNbt.read(c) : ItemStack.EMPTY;
        }
        if (tag.contains("profile")) {
            try {
                setProfile(DataComponents.PROFILE_TYPE.persistent().normalize(tag.tags().get("profile")));
            } catch (CodecException ignored) {
                // 읽지 못하면 지금 프로필을 둔다
            }
        }
        setLayers(readLayers(tag.tags().get("hidden_layers")));
        setLeftHanded("left".equals(tag.tags().get("main_hand")));
        setPose(tag.tags().get("pose") instanceof String s ? POSES.getOrDefault(s, POSE_STANDING) : POSE_STANDING);
        setImmovable(tag.getBoolean("immovable"));
        setHideDescription(tag.getBoolean("hide_description"));
        Text read = Codecs.textOrNull(tag.tags().get("description"));
        setDescription(read != null ? read : DEFAULT_DESCRIPTION);
    }

    /** LAYERS_CODEC: 숨긴 겹 이름 목록. 모르는 이름이 하나라도 있으면 목록 전체를 버리고 모두 보인다. */
    private static int readLayers(Object raw) {
        if (!(raw instanceof NbtList list)) return ALL_LAYERS;
        int bits = ALL_LAYERS;
        List<Object> items = new ArrayList<>(list.items());
        for (Object o : items) {
            int i = o instanceof String s ? PARTS.indexOf(s) : -1;
            if (i < 0) return ALL_LAYERS;
            bits &= ~(1 << i);
        }
        return bits;
    }
}
