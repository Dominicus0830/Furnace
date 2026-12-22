package org.bukkit.event.block;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.block.Block;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/** 플레이어가 표지판 글을 바꿨다(Paper 1.21.1 바이트코드 기준: 줄은 Adventure Component 로 들고, 문자열 접근자는 § 서식으로 바꿔 준다). */
public class SignChangeEvent extends BlockEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }
    private final Player player;
    private final List<Component> adventure$lines;
    private final Side side;

    public SignChangeEvent(Block theBlock, Player thePlayer, List<Component> adventure$lines, Side side) {
        super(theBlock);
        this.player = thePlayer;
        this.adventure$lines = adventure$lines;
        this.side = side;
    }

    public SignChangeEvent(Block theBlock, Player thePlayer, List<Component> adventure$lines) { this(theBlock, thePlayer, adventure$lines, Side.FRONT); }

    @Deprecated
    public SignChangeEvent(Block theBlock, Player thePlayer, String[] theLines) { this(theBlock, thePlayer, theLines, Side.FRONT); }

    @Deprecated
    public SignChangeEvent(Block theBlock, Player thePlayer, String[] theLines, Side side) {
        super(theBlock);
        this.player = thePlayer;
        this.adventure$lines = new ArrayList<>();
        for (String line : theLines) this.adventure$lines.add(LegacyComponentSerializer.legacySection().deserialize(line));
        this.side = side;
    }

    public Player getPlayer() { return player; }

    public List<Component> lines() { return adventure$lines; }

    public Component line(int index) throws IndexOutOfBoundsException { return adventure$lines.get(index); }

    public void line(int index, Component line) throws IndexOutOfBoundsException { adventure$lines.set(index, line); }

    public String[] getLines() {
        return adventure$lines.stream().map(LegacyComponentSerializer.legacySection()::serialize).toArray(String[]::new);
    }

    public String getLine(int index) throws IndexOutOfBoundsException {
        return LegacyComponentSerializer.legacySection().serialize(adventure$lines.get(index));
    }

    public void setLine(int index, String line) throws IndexOutOfBoundsException {
        adventure$lines.set(index, line != null ? LegacyComponentSerializer.legacySection().deserialize(line) : null);
    }

    public Side getSide() { return side; }
}
