// 바닐라 SkullBlockEntity: 머리의 프로필(profile)·소리 블록 소리(note_block_sound)·이름(custom_name) 보존과 컴포넌트 주고받기.
// 1.21.9 부터 서버는 프로필을 확인하지 않는다(스킨은 클라이언트가 찾는다). 받은 값을 그대로 둔다.
// 용 머리 입 움직임 틱은 클라이언트 전용이라 없다.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.AbstractSkullBlock;
import org.domi.furnace.server.item.DataComponents;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.level.block.entity.SkullBlockEntity")
public class SkullBlockEntity extends BlockEntity {

    /** ResolvableProfile 정규 값(없으면 null). */
    private Object profile;
    private String noteBlockSound;
    private String customName;

    public SkullBlockEntity(Pos pos, int state) { super("minecraft:skull", pos, state); }

    @Override
    public boolean isValid(int state) { return BlockBehaviors.of(state) instanceof AbstractSkullBlock; }

    public Object profile() { return profile; }

    public String noteBlockSound() { return noteBlockSound; }

    public String customName() { return customName; }

    @Override
    public void load(NbtCompound tag) {
        if (tag.contains("profile")) {
            try {
                profile = DataComponents.PROFILE_TYPE.persistent().normalize(tag.tags().get("profile"));
            } catch (RuntimeException e) {
                // Failed to load profile from player head
            }
        }
        if (tag.tags().get("note_block_sound") instanceof String s) {
            var id = org.domi.furnace.server.data.ResourceId.tryParse(s);
            noteBlockSound = id == null ? null : id.toString();
        }
        customName = org.domi.furnace.server.item.FlatText.ofTag(tag.tags().get("custom_name"));
    }

    /**
     * Paper CraftSkull.applyTo: 플레이어 머리면 사본의 소유자를 그대로 적용한다 — 사본에 소유자가 없으면 지운다(바닐라 load 는 없는 profile 을 옛 값 그대로 둔다).
     * 소리 블록 소리는 Paper 도 이 길로는 지우지 못한다(저장 → 읽기라 없는 값은 그대로) — 그대로 따른다.
     */
    @Override
    public void beforeSnapshotLoad(NbtCompound tag) {
        if (!tag.contains("profile") && isPlayerHead()) profile = null;
    }

    private boolean isPlayerHead() {
        var b = BlockBehaviors.of(blockState());
        return b instanceof org.domi.furnace.server.block.types.PlayerHeadBlock || b instanceof org.domi.furnace.server.block.types.PlayerWallHeadBlock;
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        if (profile != null) tag.put("profile", DataComponents.PROFILE_TYPE.persistent().toNbt(profile));
        if (noteBlockSound != null) tag.putString("note_block_sound", noteBlockSound);
        if (customName != null) tag.put("custom_name", org.domi.furnace.server.item.FlatText.toTag(customName));
    }

    @Override
    protected void applyImplicitComponents(ComponentInput in) {
        profile = in.get("minecraft:profile");
        noteBlockSound = in.get("minecraft:note_block_sound") instanceof String s ? s : null;
        customName = org.domi.furnace.server.item.FlatText.ofValue(in.get("minecraft:custom_name"));
    }

    @Override
    protected void collectImplicitComponents(java.util.Map<String, Object> out) {
        out.put("minecraft:profile", profile);
        out.put("minecraft:note_block_sound", noteBlockSound);
        out.put("minecraft:custom_name", org.domi.furnace.server.item.FlatText.toValue(customName));
    }

    /** getUpdateTag = saveCustomOnly. */
    @Override
    public NbtCompound updateTag() { return saveCustomOnly(); }

    @Override
    public boolean hasUpdatePacket() { return true; }

    /** 컴포넌트로 옮겨지는 저장 항목(removeComponentsFromTag). */
    @Override
    public void removeComponentsFromTag(NbtCompound tag) {
        tag.tags().remove("profile");
        tag.tags().remove("note_block_sound");
        tag.tags().remove("custom_name");
    }
}
