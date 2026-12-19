package net.minecraft.commands.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.resources.ResourceLocation;

/**
 * 차원 명령 인자(Mojang 이름 shim): 읽기는 바닐라처럼 자원 이름 하나({@link ResourceLocation#read}). 꺼내기({@code getDimension})·제안·오류 상수는 Paper 몸통.
 * 하나만 만들어 돌려준다(상태 없는 인자라 바닐라의 매번 새 객체와 관측이 같다).
 */
class DimensionArgument {

    private static final DimensionArgument INSTANCE = new DimensionArgument();

    private DimensionArgument() {}

    public static DimensionArgument dimension() { return INSTANCE; }

    @Override
    public ResourceLocation parse(StringReader reader) throws CommandSyntaxException {
        return ResourceLocation.read(reader);
    }
}
