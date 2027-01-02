// 바닐라 TestBlockEntity: 시험 블록의 모드·메시지·신호. 저장 키 mode, message, powered.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.gametest.TestBlockMode;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort("net.minecraft.world.level.block.entity.TestBlockEntity")
public class TestBlockEntity extends BlockEntity {

    private static final Logger log = LoggerFactory.getLogger("Furnace");
    private static final Prop MODE = B.prop("mode");
    private static final int TEST_BLOCK = B.id("test_block");

    private TestBlockMode mode;
    private String message = "";
    private boolean powered;
    private boolean triggered;

    public TestBlockEntity(Pos pos, int state) {
        super("minecraft:test_block", pos, state);
        this.mode = MODE.has(state) ? TestBlockMode.byStateName(MODE.valueName(state), TestBlockMode.FAIL) : TestBlockMode.START;
    }

    @Override
    public boolean isValid(int state) { return B.block(state) == TEST_BLOCK; }

    @Override
    public boolean hasUpdatePacket() { return true; }

    @Override
    public NbtCompound updateTag() { return saveCustomOnly(); }

    @Override
    public boolean onlyOpCanSetNbt() { return true; }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        tag.putString("mode", mode.stateName);
        tag.putString("message", message);
        tag.putBoolean("powered", powered);
    }

    @Override
    public void load(NbtCompound tag) {
        mode = TestBlockMode.byStateName(tag.getString("mode"), TestBlockMode.FAIL);
        message = tag.getString("message") == null ? "" : tag.getString("message");
        powered = tag.getBoolean("powered");
    }

    public boolean isPowered() { return powered; }

    public void setPowered(boolean b) { this.powered = b; }

    public TestBlockMode mode() { return mode; }

    public String message() { return message; }

    public void setMessage(String m) { this.message = m; }

    /** setMode: 블록 상태도 따라 바꾼다. */
    public void setMode(TestBlockMode m, BlockLevel level) {
        this.mode = m;
        int state = level.getBlockState(pos());
        if (B.block(state) == TEST_BLOCK) level.setBlock(pos(), MODE.with(state, m.stateName), BlockLevel.UPDATE_CLIENTS);
    }

    public void reset(BlockLevel level) {
        triggered = false;
        if (mode == TestBlockMode.START) {
            powered = false;
            level.updateNeighborsAt(pos(), TEST_BLOCK);
        }
    }

    public void trigger(BlockLevel level) {
        if (mode == TestBlockMode.START) {
            powered = true;
            level.updateNeighborsAt(pos(), TEST_BLOCK);
            logMessage();
        } else {
            if (mode == TestBlockMode.LOG) logMessage();
            triggered = true;
        }
    }

    private void logMessage() {
        if (!message.isBlank()) log.info("Test {} (at {}): {}", mode.stateName, pos(), message);
    }

    public boolean hasTriggered() { return triggered; }
}
