package org.domi.furnace.compat.nms;

import java.lang.ref.WeakReference;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnCommandBlock;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.text.serializer.JsonTextSerializer;

/**
 * 바닐라 {@code CommandBlockEntity.getCommandBlock()}(2026-12-21): 블록 엔티티마다 같은 객체. 바닐라 {@code BaseCommandBlock} 의 필드 일곱 칸(명세 {@code => bound})은
 * 월드에 놓인 블록 엔티티면 그 칸의 서버 명령 블록으로(주인 스레드 규칙은 블록 엔티티 저장과 같다), 월드 밖이면 자기 저장 꼴 NBT 로 돈다
 * ({@link CommandBlockEntity#furnaceDetachedSave} — 넣을 때 그 내용이 그대로 실린다). 메서드 몸통은 껍데기의 Paper 몸통이다(저장·읽기·이름·출력).
 * Paper 의 익명 하위 클래스와 같게 위치·유효성·갱신은 블록 엔티티에서 읽는다. Bukkit 보낸이는 Paper 처럼 {@code CraftBlockCommandSender}.
 */
public final class NmsLinkedCommandBlock extends BaseCommandBlock implements NmsBoundView {

    /** Paper 설정 {@code command-blocks.permissions-level} 의 기본값(바닐라 명령 블록은 늘 2). */
    private static final int COMMAND_BLOCK_PERMISSION_LEVEL = 2;

    private final WeakReference<CommandBlockEntity> be;
    private final NmsCommandBlockState state;

    public NmsLinkedCommandBlock(CommandBlockEntity be) {
        super();
        this.be = new WeakReference<>(be);
        this.state = new NmsCommandBlockState(new NmsCommandBlockState.Host() {
            @Override public boolean detached() { return false; }

            @Override public Object edit(String what, OnCommandBlock op) { return NmsLinkedCommandBlock.edit(be, what, op); }
        });
    }

    private CommandBlockEntity entity() {
        CommandBlockEntity e = be.get();
        if (e == null) throw new IllegalStateException("the command block entity of this view was garbage collected");
        return e;
    }

    @Override
    public boolean furnaceBound() { return state != null; }

    @Override
    public Object furnaceBoundField(String key) { return state.get(key); }

    @Override
    public void furnaceSetBoundField(String key, Object value) { state.set(key, value); }

    // ------------------------------------------------------------------ 호스트: 월드에 있으면 서버, 월드 밖이면 저장 꼴

    private static Object edit(CommandBlockEntity be, String what, OnCommandBlock op) {
        var chunk = be.furnaceViewChunk();
        if (chunk != null) return chunk.furnaceBlockEntityCommandBlock(be, what, op);
        return detached(be, op);
    }

    private static Object detached(CommandBlockEntity be, OnCommandBlock op) {
        if (op.key().equals("perform")) return Boolean.FALSE;   // 월드 밖 블록 엔티티는 명령을 돌 곳이 없다
        NbtCompound all = be.furnaceDetachedSave();
        String nbtKey = switch (op.key()) {
            case "command" -> "Command";
            case "customName" -> "CustomName";
            case "lastOutput" -> "LastOutput";
            case "successCount" -> "SuccessCount";
            case "trackOutput" -> "TrackOutput";
            case "updateLastExecution" -> "UpdateLastExecution";
            case "lastExecution" -> "LastExecution";
            default -> throw new UnsupportedNmsCall("BaseCommandBlock#" + op.key(), "no such command block field");
        };
        if (!op.write()) {
            switch (op.key()) {
                case "command": return all.contains(nbtKey) ? all.getString(nbtKey) : "";
                case "customName", "lastOutput": return readText(all, nbtKey);
                case "successCount": return all.contains(nbtKey) ? all.getInt(nbtKey) : 0;
                case "trackOutput", "updateLastExecution": return all.contains(nbtKey) ? all.getBoolean(nbtKey) : Boolean.TRUE;
                default: return all.contains(nbtKey) ? all.getLong(nbtKey) : -1L;   // lastExecution
            }
        }
        Object v = op.value();
        switch (op.key()) {
            case "command" -> all.putString(nbtKey, (String) v);
            case "customName", "lastOutput" -> {
                if (v == null) all.remove(nbtKey);
                else all.putString(nbtKey, JsonTextSerializer.json().serialize((org.domi.furnace.api.text.Text) v));
            }
            case "successCount" -> all.putInt(nbtKey, (Integer) v);
            case "trackOutput", "updateLastExecution" -> all.putBoolean(nbtKey, (Boolean) v);
            default -> all.putLong(nbtKey, (Long) v);
        }
        be.furnaceDetachedLoad(all);
        return null;
    }

    private static org.domi.furnace.api.text.Text readText(NbtCompound all, String key) {
        if (!(all.get(key) instanceof String json)) return null;
        try {
            return JsonTextSerializer.json().deserialize(json);
        } catch (RuntimeException bad) {
            return null;   // 바닐라 parseCustomNameSafe 처럼 읽지 못한 글은 없는 것으로
        }
    }

    // ------------------------------------------------------------------ Paper CommandBlockEntity$1 (익명 하위 클래스)

    @Override
    public net.minecraft.commands.CommandSourceStack createCommandSourceStack() {
        CommandBlockEntity e = entity();
        Direction facing = e.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
        ServerLevel level = getLevel();
        return new net.minecraft.commands.CommandSourceStack(this, Vec3.atCenterOf(e.getBlockPos()), new Vec2(0.0F, facing.toYRot()), level,
                COMMAND_BLOCK_PERMISSION_LEVEL, getName().getString(), getName(), level.getServer(), null);
    }

    @Override
    public org.bukkit.command.CommandSender getBukkitSender(net.minecraft.commands.CommandSourceStack wrapper) {
        return new org.bukkit.craftbukkit.command.CraftBlockCommandSender(wrapper, entity());
    }

    /** performCommand: 서버 명령 블록에 맡긴다 — 주 스레드면 그 자리에서, 아니면 소유 스레드로 넘겨 결과까지 기다린다(Paper 처럼 동기 결과). */
    @Override
    public boolean performCommand(net.minecraft.world.level.Level level) { return state.perform(); }

    @Override
    public ServerLevel getLevel() { return (ServerLevel) entity().getLevel(); }

    @Override
    public Vec3 getPosition() { return Vec3.atCenterOf(entity().getBlockPos()); }

    @Override
    public boolean isValid() { return !entity().isRemoved(); }

    @Override
    public void onUpdated() {
        CommandBlockEntity e = entity();
        net.minecraft.world.level.block.state.BlockState state = e.getLevel().getBlockState(e.getBlockPos());
        getLevel().sendBlockUpdated(e.getBlockPos(), state, state, 3);
    }

    @Override
    public void setCommand(String command) {
        super.setCommand(command);
        entity().setChanged();
    }
}
