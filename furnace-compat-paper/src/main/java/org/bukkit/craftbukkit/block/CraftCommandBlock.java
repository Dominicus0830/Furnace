package org.bukkit.craftbukkit.block;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;
import org.domi.furnace.compat.paper.AdventureBridge;
import org.domi.furnace.compat.paper.Compat;

/**
 * 블록 엔티티 command_block 의 블록 상태(Paper CraftCommandBlock). 값은 사본 NBT 의 바닐라 키(Command·SuccessCount·CustomName·LastOutput·TrackOutput)에서
 * 읽고 쓰며 update 때 실린다. 명령을 바꾸면 바닐라 BaseCommandBlock.setCommand 처럼 성공 횟수가 0 이 된다.
 */
public class CraftCommandBlock extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.CommandBlock, io.papermc.paper.commands.PaperCommandBlockHolder {

    private static final Text AT = Text.text("@");

    public CraftCommandBlock(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftCommandBlock(org.bukkit.World world, net.minecraft.world.level.block.entity.CommandBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override
    protected void applyToSnapshot() {
        super.applyToSnapshot();
        // BaseCommandBlock.save 는 출력 기록이 꺼져 있으면 마지막 출력을 쓰지 않는다
        if (snapshotNbt().get("TrackOutput") instanceof Byte b && b == 0) snapshotNbt().remove("LastOutput");
    }

    private Text jsonText(String key) {
        if (!(snapshotNbt().get(key) instanceof String json)) return null;
        try {
            return JsonTextSerializer.json().deserialize(json);
        } catch (RuntimeException bad) {
            return null;   // 바닐라 parseCustomNameSafe 처럼 읽지 못한 글은 없는 것으로
        }
    }

    private void putText(String key, Text t) {
        if (t == null) snapshotNbt().remove(key);
        else snapshotNbt().putString(key, JsonTextSerializer.json().serialize(t));
    }

    /** BaseCommandBlock.getName: 사용자 지정 이름, 없으면 "@". */
    private Text nameText() {
        Text t = jsonText("CustomName");
        return t != null ? t : AT;
    }

    @Override
    public String getCommand() { return snapshotNbt().get("Command") instanceof String s ? s : ""; }

    @Override
    public void setCommand(String command) {
        snapshotNbt().putString("Command", command != null ? command : "");
        snapshotNbt().putInt("SuccessCount", 0);
    }

    @Override
    public String getName() { return Compat.legacy(nameText()); }

    /** Paper: CraftChatMessage.fromStringOrNull — null·빈 문자열이면 이름을 뗀다("@"). */
    @Override
    public void setName(String name) { putText("CustomName", name == null || name.isEmpty() ? null : Compat.text(name)); }

    @Override
    public net.kyori.adventure.text.Component name() { return AdventureBridge.component(nameText()); }

    /** Paper 1.21.1: null 이면 글자 "@" 를 이름으로 단다. */
    @Override
    public void name(net.kyori.adventure.text.Component name) { putText("CustomName", name == null ? AT : AdventureBridge.text(name)); }

    @Override
    public net.kyori.adventure.text.Component lastOutput() {
        Text t = jsonText("LastOutput");
        return AdventureBridge.component(t != null ? t : Text.empty());
    }

    @Override
    public void lastOutput(net.kyori.adventure.text.Component lastOutput) { putText("LastOutput", lastOutput == null ? null : AdventureBridge.text(lastOutput)); }

    @Override
    public int getSuccessCount() { return snapshotNbt().getInt("SuccessCount"); }

    @Override
    public void setSuccessCount(int successCount) { snapshotNbt().putInt("SuccessCount", successCount); }
}
