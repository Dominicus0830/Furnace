// 바닐라 1.20.1 SkullBlockEntity: 머리의 프로필(SkullOwner)·소리 블록 소리(note_block_sound).
// 용 머리 입 움직임 틱은 클라이언트 전용이라 없다.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.AbstractSkullBlock;
import org.domi.furnace.server.item.ProfileFill;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.players.GameProfile;

@VanillaPort("net.minecraft.world.level.block.entity.SkullBlockEntity")
public class SkullBlockEntity extends BlockEntity {

    /** 소유자(없으면 null). */
    private GameProfile owner;
    private String noteBlockSound;

    public SkullBlockEntity(Pos pos, int state) { super("minecraft:skull", pos, state); }

    @Override
    public boolean isValid(int state) { return BlockBehaviors.of(state) instanceof AbstractSkullBlock; }

    public GameProfile owner() { return owner; }

    public String noteBlockSound() { return noteBlockSound; }

    @Override
    public void load(NbtCompound tag) {
        if (tag.tags().get("SkullOwner") instanceof NbtCompound c) owner = ProfileFill.read(c);
        else if (tag.tags().get("ExtraType") instanceof String name && !name.isEmpty()) owner = new GameProfile(null, name);
        if (tag.tags().get("note_block_sound") instanceof String s) {
            var id = org.domi.furnace.server.data.ResourceId.tryParse(s);
            noteBlockSound = id == null ? null : id.toString();
        }
    }

    /**
     * Paper CraftSkull.applyTo: 플레이어 머리면 사본의 소유자를 그대로 적용한다 — 사본에 소유자가 없으면 지운다(바닐라 load 는 없는 SkullOwner 를 옛 값 그대로 둔다).
     * 소리 블록 소리는 Paper 도 이 길로는 지우지 못한다(저장 → 읽기라 없는 값은 그대로) — 그대로 따른다.
     */
    @Override
    public void beforeSnapshotLoad(NbtCompound tag) {
        if (!tag.contains("SkullOwner") && isPlayerHead()) owner = null;
    }

    /**
     * setOwner → updateOwnerProfile: 이름만 있거나 스킨이 없는 프로필이면 세션 서버로 확인해, 끝나면 이 블록의 region 스레드에서 소유자를 바꾸고
     * setChanged 한다(그 사이 소유자가 바뀌었으면 건드리지 않는다). 클라이언트에는 따로 보내지 않는다(바닐라도 setChanged 뿐).
     */
    @Override
    public void onAddedToLevel(org.domi.furnace.server.block.BlockLevel level) {
        var service = ProfileFill.service();
        GameProfile original = owner;
        if (service == null || !ProfileFill.needsUpdate(original)) return;
        service.resolved(original, found -> level.runOnOwner(pos(), lv -> {
            if (isRemoved() || lv.getBlockEntity(pos()) != this || !original.equals(owner)) return;
            owner = found;
            setChanged(lv);
        }));
    }

    /** PlayerHeadBlock.setPlacedBy: 아이템의 SkullOwner(묶음이나 이름)를 소유자로 삼는다. 없으면 비운다. */
    @Override
    public void placedFrom(org.domi.furnace.server.entity.ItemStack stack) {
        if (!isPlayerHead()) return;
        Object o = stack.tag().get("SkullOwner");
        if (o instanceof NbtCompound c) owner = ProfileFill.read(c);
        else owner = o instanceof String name && !name.isBlank() ? new GameProfile(null, name) : null;
    }

    private boolean isPlayerHead() {
        var b = BlockBehaviors.of(blockState());
        return b instanceof org.domi.furnace.server.block.types.PlayerHeadBlock || b instanceof org.domi.furnace.server.block.types.PlayerWallHeadBlock;
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        if (owner != null) tag.putCompound("SkullOwner", ProfileFill.write(owner));
        if (noteBlockSound != null) tag.putString("note_block_sound", noteBlockSound);
    }

    /** getUpdateTag = saveWithoutMetadata. */
    @Override
    public NbtCompound updateTag() { return saveCustomOnly(); }

    @Override
    public boolean hasUpdatePacket() { return true; }
}
