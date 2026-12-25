package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

/** {@link NewKindCtorShellTest} 가 전체 껍데기 로더에서 부른다. 반사만 쓴다(얇은 껍데기의 ref 멤버는 일반 시험에서 던진다). */
public final class NewKindCtorProbe {
    private NewKindCtorProbe() {}

    static final String FROZEN = "This registry can't create intrusive holders";

    public static List<String> run(List<String> names) throws Exception {
        // 블록·아이템 표는 서버 블록 종류에서 만든다 — 시험 서버를 띄운다(ShimBlockProbe 와 같은 꼴)
        org.domi.furnace.test.FurnaceTestServer server = org.domi.furnace.test.FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true)
                .plugin(org.domi.furnace.compat.CompatTestPlugin.class).start();
        try {
            org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            server.tick(1);
            return check(names);
        } finally {
            server.close();
        }
    }

    private static List<String> check(List<String> names) throws Exception {
        List<String> out = new ArrayList<>();
        ClassLoader l = NewKindCtorProbe.class.getClassLoader();
        Class<?> item = Class.forName("net.minecraft.world.item.Item", true, l);
        Class<?> block = Class.forName("net.minecraft.world.level.block.Block", true, l);
        Class<?> itemProps = Class.forName("net.minecraft.world.item.Item$Properties", true, l);
        Class<?> blockProps = Class.forName("net.minecraft.world.level.block.state.BlockBehaviour$Properties", true, l);
        Object blocksStone = Class.forName("net.minecraft.world.level.block.Blocks", true, l).getField("STONE").get(null);
        Object iron = Class.forName("net.minecraft.world.item.ToolMaterial", true, l).getField("IRON").get(null);

        // Paper: Item(Properties) 은 맨 처음 얼린 ITEM 레지스트리에서 던진다 — 속성이 null 이어도 같다
        expectFrozen(out, "Item(null)", () -> item.getConstructor(itemProps).newInstance((Object) null));
        expectFrozen(out, "ArmorStandItem(null)", () -> ctor(l, "net.minecraft.world.item.ArmorStandItem", itemProps).newInstance((Object) null));
        // 하위 생성자 꼬리(필드 넣기)는 닿지 않는다 — BlockItem·StandingAndWallBlockItem·SwordItem 사슬
        expectFrozen(out, "BlockItem(stone, null)", () -> ctor(l, "net.minecraft.world.item.BlockItem", block, itemProps).newInstance(blocksStone, null));
        Object props = null;
        try {
            props = itemProps.getConstructor().newInstance();
        } catch (InvocationTargetException e) {
            out.add("Item.Properties() threw " + e.getCause());
        }
        if (props != null) {
            Object p = props;
            Class<?> material = Class.forName("net.minecraft.world.item.ToolMaterial", true, l);
            expectFrozen(out, "SwordItem(IRON, props)", () -> ctor(l, "net.minecraft.world.item.SwordItem", material, float.class, float.class, itemProps).newInstance(iron, 3.0F, -2.4F, p));
        }
        // 블록도 같은 길(손 Block(Properties) 는 속성 null 이면 Paper 처럼 먼저 NPE — BlockBehaviour 생성자가 속성을 읽는다)
        Object bp = blockProps.getMethod("of").invoke(null);
        expectFrozen(out, "Block(props)", () -> block.getConstructor(blockProps).newInstance(bp));
        expectFrozen(out, "SlabBlock(props)", () -> ctor(l, "net.minecraft.world.level.block.SlabBlock", blockProps).newInstance(bp));

        // 잘린 생성자가 있는 클래스(아이템·블록 하위 클래스)는 전부 검증을 지나야 한다
        int checked = 0;
        for (String n : names) {
            Class<?> c;
            try {
                c = Class.forName(n, false, l);
            } catch (LinkageError e) {
                continue;
            }
            if (!item.isAssignableFrom(c) && !block.isAssignableFrom(c)) continue;
            checked++;
            try {
                Class.forName(n, true, l);
                c.getDeclaredConstructors();
            } catch (VerifyError | ClassFormatError e) {
                out.add(n + ": " + e);
            } catch (Throwable ignored) {
                // 정적 초기화가 던지는 껍데기 등 — 검증과 무관
            }
        }
        if (checked < 300) out.add("too few item/block classes checked: " + checked);
        return out;
    }

    private static Constructor<?> ctor(ClassLoader l, String cls, Class<?>... args) throws Exception {
        return Class.forName(cls, true, l).getConstructor(args);
    }

    private interface Call { Object call() throws Exception; }

    private static void expectFrozen(List<String> out, String what, Call c) {
        try {
            c.call();
            out.add(what + ": made an object");
        } catch (InvocationTargetException e) {
            Throwable t = e.getCause();
            if (!(t instanceof IllegalStateException) || !FROZEN.equals(t.getMessage())) out.add(what + ": threw " + t);
        } catch (Exception e) {
            out.add(what + ": " + e);
        }
    }
}
