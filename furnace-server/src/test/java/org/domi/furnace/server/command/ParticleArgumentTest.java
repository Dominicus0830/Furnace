// ParticleArgument: 바닐라 1.20.1 공백 문법("dust r g b scale" …) 파싱, particle.notFound, 저장용 글자(writeToString).
package org.domi.furnace.server.command;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.command.arguments.ParticleArgument;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.junit.jupiter.api.Test;

class ParticleArgumentTest {

    private static ParticleOptions parse(String s) throws CommandSyntaxException {
        StringReader r = new StringReader(s);
        ParticleOptions p = ParticleArgument.particle().parse(r);
        assertFalse(r.canRead(), "남은 입력: " + s);
        return p;
    }

    private static void invalid(String s) {
        assertThrows(CommandSyntaxException.class, () -> ParticleArgument.particle().parse(new StringReader(s)), s);
    }

    @Test
    void simpleLeavesTheRestUnread() throws Exception {
        assertEquals(new ParticleOptions.Simple("minecraft:smoke"), parse("smoke"));
        assertEquals(new ParticleOptions.Simple("minecraft:entity_effect"), parse("entity_effect"));
        StringReader r = new StringReader("smoke 1 2 3");   // 옵션이 없는 종류는 id 만 읽는다(뒤는 좌표 인자)
        ParticleArgument.particle().parse(r);
        assertEquals(" 1 2 3", r.getRemaining());
    }

    @Test
    void unknownParticle() {
        var e = assertThrows(CommandSyntaxException.class, () -> parse("nope"));
        assertTrue(e.getRawMessage().toString().contains("notFound") || e.getMessage().contains("notFound"));
    }

    @Test
    void dustAndTransition() throws Exception {
        assertEquals(new ParticleOptions.Dust(1, 0, 0, 1.5F), parse("dust 1 0 0 1.5"));
        assertEquals(new ParticleOptions.Dust(1, 0, 0, 4.0F), parse("dust 1 0 0 5"));   // 크기는 0.01~4 로 죔
        assertEquals(new ParticleOptions.DustTransition(1, 0, 0, 0, 0, 1, 2), parse("dust_color_transition 1 0 0 2 0 0 1"));
        invalid("dust");
        invalid("dust 1 0 0");
        invalid("dust{color:[1,0,0],scale:1}");
        invalid("dust_color_transition 1 0 0 2");
    }

    @Test
    void sculkShriekVibration() throws Exception {
        assertEquals(new ParticleOptions.SculkCharge(0.5F), parse("sculk_charge 0.5"));
        assertEquals(new ParticleOptions.Shriek(7), parse("shriek 7"));
        assertEquals(ParticleOptions.Vibration.toBlock(1, -3, 3, 20), parse("vibration 1.5 -2.5 3 20"));
        invalid("sculk_charge");
        invalid("shriek 1.5");
        invalid("vibration 1 2 3");
    }

    @Test
    void blockStatesAndItems() throws Exception {
        var stone = (ParticleOptions.Block) parse("block stone");
        assertEquals("minecraft:block", stone.type());
        assertEquals(stone.blockState(), ((ParticleOptions.Block) parse("falling_dust minecraft:stone")).blockState());
        assertNotEquals(((ParticleOptions.Block) parse("block furnace[lit=true]")).blockState(),
                ((ParticleOptions.Block) parse("block furnace")).blockState());
        assertEquals("minecraft:item", parse("item apple").type());
        invalid("block");
        invalid("block minecraft:nope");
        invalid("block furnace[lit=maybe]");
        invalid("item");
    }

    @Test
    void writeToStringMatchesVanillaFormatAndReadsBack() throws Exception {
        for (String text : new String[] {"minecraft:smoke", "minecraft:dust 1.00 0.50 0.00 1.50",
                "minecraft:dust_color_transition 1.00 0.00 0.00 2.00 0.00 0.00 1.00", "minecraft:sculk_charge 0.50",
                "minecraft:shriek 7", "minecraft:vibration 1.50 2.50 3.50 20", "minecraft:block minecraft:stone", "minecraft:item minecraft:apple",
                "minecraft:item minecraft:apple{CustomModelData:3}"}) {
            assertEquals(text, ParticleArgument.writeToString(parse(text)));
        }
    }
}
