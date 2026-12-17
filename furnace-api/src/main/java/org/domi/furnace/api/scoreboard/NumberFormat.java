// 점수 숫자 표시 형식(바닐라 NumberFormat). 목표 전체(set_objective)나 점수 하나(set_score)에 붙인다.
// blank 는 숫자를 숨기고, styled 는 숫자에 스타일(바닐라 Style NBT)을 입히고, fixed 는 숫자 대신 글을 보인다.
package org.domi.furnace.api.scoreboard;

import java.util.Objects;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.text.Text;

public sealed interface NumberFormat {

    /** "minecraft:blank" 꼴 종류 이름. */
    String type();

    static NumberFormat blank() { return Blank.INSTANCE; }

    static NumberFormat styled(NbtCompound style) { return new Styled(style); }

    static NumberFormat fixed(Text value) { return new Fixed(value); }

    /** 숫자를 숨긴다. */
    record Blank() implements NumberFormat {
        static final Blank INSTANCE = new Blank();

        @Override public String type() { return "minecraft:blank"; }
    }

    /** 숫자에 스타일을 입힌다. style 은 바닐라 Style 꼴 NBT({color:"red", bold:1b} 등) — 바닐라가 못 읽는 꼴은 보낼 때 거부된다. 넣고 꺼낼 때 복사한다. */
    record Styled(NbtCompound style) implements NumberFormat {
        public Styled { style = Objects.requireNonNull(style, "style").copy(); }

        @Override public NbtCompound style() { return style.copy(); }

        @Override public String type() { return "minecraft:styled"; }
    }

    /** 숫자 대신 이 글을 보인다. */
    record Fixed(Text value) implements NumberFormat {
        public Fixed { Objects.requireNonNull(value, "value"); }

        @Override public String type() { return "minecraft:fixed"; }
    }
}
