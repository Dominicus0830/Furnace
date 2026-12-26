package org.domi.furnace.compat.shimgen.o3;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URL;
import java.net.URLClassLoader;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 전체 껍데기 위에서 바닐라 명령 관리자: 함수 관리자({@code ServerFunctionManager#getDispatcher})·명령 출처({@code CommandSourceStack#dispatcher})의
 * Paper 몸통이 {@code MinecraftServer#getCommands} 의 거울 디스패처를 그대로 보고, Paper 정적 몸통({@code Commands.literal})이 돌며, 서버 명령을 실행한다.
 */
@Tag("full-shells")
class NmsCommandsShellTest {

    private interface Body { void run(Class<?> probe) throws Exception; }

    /** 서버처럼 Brigadier {@code CommandNode} 에 Paper 가 더한 멤버를 넣어 올린다. */
    private static final class Patched extends URLClassLoader {
        Patched(URL[] urls) { super("shim", urls, ClassLoader.getPlatformClassLoader()); }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            if (!name.equals("com.mojang.brigadier.tree.CommandNode")) return super.findClass(name);
            try (var in = getResourceAsStream(name.replace('.', '/') + ".class")) {
                byte[] b = new org.domi.furnace.compat.command.BrigadierPatch().apply(in.readAllBytes());
                return defineClass(name, b, 0, b.length);
            } catch (java.io.IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }
    }

    private static void withProbe(Body body) throws Exception {
        try (URLClassLoader shim = new Patched(ShimLoaderUrls.urls().toArray(URL[]::new))) {
            Class<?> p = Class.forName(ShimNmsCommandsProbe.class.getName(), true, shim);
            ClassLoader old = Thread.currentThread().getContextClassLoader();
            Thread.currentThread().setContextClassLoader(shim);
            try {
                p.getMethod("init").invoke(null);
                try {
                    body.run(p);
                } finally {
                    p.getMethod("close").invoke(null);
                }
            } finally {
                Thread.currentThread().setContextClassLoader(old);
            }
        }
    }

    @Test
    void paperBodiesSeeTheMirrorDispatcher() throws Exception {
        withProbe(p -> {
            assertEquals("functions=true;vanilla=true;nodes=true;blank=0", p.getMethod("dispatcherIdentity").invoke(null));
            assertEquals("literal=abc;say=say:0:true", p.getMethod("shapes").invoke(null));
            assertEquals(1, p.getMethod("executeSay").invoke(null));
        });
    }

    @Test
    void paperConstructorRegistersVanillaCommandsAgain() throws Exception {
        withProbe(p -> assertEquals("roots=true;can=true;run=1", p.getMethod("vanillaRegistry").invoke(null)));
    }

    @Test
    void paperEntityArgumentHelpersReadServerSelectors() throws Exception {
        withProbe(p -> {
            p.getMethod("join", String.class).invoke(null, "Ana");
            p.getMethod("join", String.class).invoke(null, "Bo");
            assertEquals("players=[Ana, Bo];entity=Ana;missing=No player was found;many=Only one entity is allowed, but the provided selector allows more than one;max=3;uses=true",
                    p.getMethod("selectors").invoke(null));
        });
    }

    @Test
    void paperArgumentHelpersReadTheRemainingVanillaArguments() throws Exception {
        withProbe(p -> {
            p.getMethod("join", String.class).invoke(null, "Ana");
            assertEquals("profile=[Ana];profiles=[Ana];profileErr=Unknown selector type '@x' at position 1: @<--[HERE];dimension=world;message=hi Ana and a@b"
                    + ";anchor=EYES;anchorErr=Invalid entity anchor position nose at position 0: <--[HERE];time=72000,30;timeErr=Invalid unit at position 2: 5x<--[HERE]"
                    + ";timeMin=Tick count must not be less than 100, found 1 at position 2: 1t<--[HERE]", p.getMethod("arguments").invoke(null));
        });
    }

    @Test
    void paperPrivateCommandBodiesRun() throws Exception {
        withProbe(p -> {
            p.getMethod("join", String.class).invoke(null, "Ana");
            assertEquals("filled=true;null=UnsupportedOperationException;found=1;found=2", p.getMethod("internals").invoke(null));
        });
    }
}
