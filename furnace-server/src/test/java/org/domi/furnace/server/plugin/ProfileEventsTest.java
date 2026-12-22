// 프로필 조회 둘레의 이벤트 넷(Paper PaperGameProfileRepository.findProfilesByNames·PaperMinecraftSessionService.fetchProfile).
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.entity.ProfileProperty;
import org.domi.furnace.api.event.server.FillProfileEvent;
import org.domi.furnace.api.event.server.LookupProfileEvent;
import org.domi.furnace.api.event.server.PreFillProfileEvent;
import org.domi.furnace.api.event.server.PreLookupProfileEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProfileEventsTest {

    private static final UUID ID = new UUID(1, 2), OTHER = new UUID(3, 4);
    private static final ProfileProperty SKIN = new ProfileProperty("textures", "v", "s");

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private PluginHost host;
    private ProfileEvents events;
    private final FurnacePlugin plugin = new FurnacePlugin() {};
    private final List<String> asked = new ArrayList<>();
    private Optional<GameProfile> answer = Optional.of(new GameProfile(ID, "Alex"));

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        var core = TestServers.core(tmp, sched);
        host = core.plugins();
        org.domi.furnace.server.TestPluginContexts.init(plugin, host, "prof", tmp);
        plugin.setEnabled(true);
        events = core.profileEvents();
    }

    @AfterEach
    void tearDown() {
        host.eventsImpl().unregisterAll(plugin);
        host.close();
        sched.close();
    }

    private Optional<GameProfile> lookup() {
        return events.lookup("alex", () -> {
            asked.add("alex");
            return CompletableFuture.completedFuture(answer);
        }).join();
    }

    private Optional<GameProfile> fill(GameProfile known) {
        return events.fill(known, p -> {
            asked.add(p.id().toString());
            return CompletableFuture.completedFuture(answer);
        }).join();
    }

    @Test
    void withoutListenersTheAnswerPassesThrough() {
        assertSame(answer, lookup());
        assertSame(answer, fill(new GameProfile(ID, "")));
        assertEquals(List.of("alex", ID.toString()), asked);
    }

    @Test
    void aChosenUuidSkipsTheLookup() {
        List<String> looked = new ArrayList<>();
        host.eventsImpl().subscribe(plugin, PreLookupProfileEvent.class, e -> {
            assertEquals("alex", e.name());
            assertTrue(Thread.currentThread().getName().startsWith(PluginHost.LOGIN_EVENT_THREAD_PREFIX));
            e.uniqueId(OTHER);
            e.properties(List.of(SKIN));
        });
        host.eventsImpl().subscribe(plugin, LookupProfileEvent.class, e -> looked.add(e.profile().name()));
        var found = lookup().orElseThrow();
        assertEquals(new GameProfile(OTHER, "alex", List.of(new GameProfile.Property("textures", "v", "s"))), found);
        assertEquals(List.of(), asked);
        assertEquals(List.of(), looked, "Paper: 플러그인이 정한 답에는 LookupProfileEvent 가 없다");
    }

    @Test
    void aFoundProfileCanGetPropertiesButAMissIsSilent() {
        List<String> looked = new ArrayList<>();
        host.eventsImpl().subscribe(plugin, LookupProfileEvent.class, e -> {
            looked.add(e.profile().name());
            e.properties(List.of(SKIN));
        });
        assertEquals(1, lookup().orElseThrow().properties().size());
        answer = Optional.empty();
        assertTrue(lookup().isEmpty());
        assertEquals(List.of("Alex"), looked);
    }

    @Test
    void headSkinsCanBeGivenBeforeOrAfterAsking() {
        ProfileData[] before = {null};
        host.eventsImpl().subscribe(plugin, PreFillProfileEvent.class, e -> { if (before[0] != null) e.profile(before[0]); });
        host.eventsImpl().subscribe(plugin, FillProfileEvent.class, e -> e.properties(List.of(SKIN)));
        assertEquals(1, fill(new GameProfile(ID, "Alex")).orElseThrow().properties().size());
        before[0] = new ProfileData(OTHER, "Alex");
        fill(new GameProfile(ID, "Alex"));
        before[0] = new ProfileData(ID, "Alex", List.of(SKIN));
        assertEquals("Alex", fill(new GameProfile(ID, "")).orElseThrow().name());
        assertEquals(List.of(ID.toString(), OTHER.toString()), asked, "textures 가 있으면 묻지 않는다");
    }

    @Test
    void aSkinlessChosenProfileGetsTheSkinOfItsUuid() {
        answer = Optional.of(new GameProfile(OTHER, "Real", List.of(new GameProfile.Property("textures", "v", "s"))));
        var nick = new GameProfile(OTHER, "Nick");
        java.util.function.Function<UUID, CompletableFuture<Optional<GameProfile>>> ask = id -> CompletableFuture.completedFuture(answer);
        var done = events.withSkin(nick, true, ask);
        assertEquals("Nick", done.name());
        assertEquals(1, done.properties().size());
        assertSame(nick, events.withSkin(nick, false, ask), "조회가 꺼진 서버는 묻지 않는다");
        answer = Optional.empty();
        assertSame(nick, events.withSkin(nick, true, ask));
    }
}
