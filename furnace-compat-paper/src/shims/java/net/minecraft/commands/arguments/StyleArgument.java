package net.minecraft.commands.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.network.chat.Style;

/**
 * 글자 모양 명령 인자(Mojang 이름 shim): 읽기는 서버 바닐라 style 인자 읽개(같은 JSON 문법·오류 문구·커서) — shim {@link Style} 은 Furnace 스타일 값이라
 * Paper 의 Style 코덱을 거치지 않는다. 꺼내기({@code getStyle})·오류 상수는 Paper 몸통.
 */
class StyleArgument {

    private final net.minecraft.core.HolderLookup.Provider registries;

    private StyleArgument(net.minecraft.core.HolderLookup.Provider registries) {
        super(null);   // 바닐라 문법표 — 읽기는 아래 parse 가 서버에 맡긴다
        this.registries = registries;
    }

    public static StyleArgument style(net.minecraft.commands.CommandBuildContext context) {
        return new StyleArgument(context);
    }

    @Override
    public Style parse(StringReader reader) throws CommandSyntaxException {
        Object v = org.domi.furnace.compat.nms.NmsSelectors.parseVanilla(org.domi.furnace.api.command.VanillaArg.STYLE, 0, reader);
        return Style.fromFurnace((org.domi.furnace.api.text.Style) v);
    }
}
