package net.minecraft.commands.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.selector.EntitySelector;

/**
 * 엔티티 명령 인자(Mojang 이름 shim): 읽기만 손 몸통이다 — 서버 선택자 읽개로 읽어 서버 선택자를 든 {@link EntitySelector} 를 만든다
 * ({@code org.domi.furnace.compat.nms.NmsSelectors}). 꺼내기({@code getPlayers} 등)·오류 상수·자동완성은 Paper 몸통 그대로.
 */
class EntityArgument {

    final boolean single;
    final boolean playersOnly;

    protected EntityArgument(boolean single, boolean playersOnly) {
        this.single = single;
        this.playersOnly = playersOnly;
    }

    @Override
    public EntitySelector parse(StringReader reader) throws CommandSyntaxException {
        return this.parse(reader, true);
    }

    @Override
    public <S> EntitySelector parse(StringReader reader, S source) throws CommandSyntaxException {
        return this.parse(reader, org.domi.furnace.compat.nms.NmsSelectors.allowSelectors(source));
    }

    private EntitySelector parse(StringReader reader, boolean allowSelectors) throws CommandSyntaxException {
        return this.parse(reader, allowSelectors, false);
    }

    /** Paper: 권한 넘기기(overridePermissions)는 선택자 허락과 같은 뜻으로만 쓰인다 — 허락 판단은 서버 선택자가 실행 때 다시 한다. */
    public EntitySelector parse(StringReader reader, boolean allowSelectors, boolean overridePermissions) throws CommandSyntaxException {
        return org.domi.furnace.compat.nms.NmsSelectors.parse(reader, this.single, this.playersOnly, allowSelectors || overridePermissions);
    }
}
