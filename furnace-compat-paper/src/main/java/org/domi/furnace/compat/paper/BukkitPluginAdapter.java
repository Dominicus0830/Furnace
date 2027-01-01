// Bukkit JavaPlugin 하나를 Furnace 플러그인으로 감싼다. Furnace 는 이것을 다른 플러그인처럼 init·onLoad·onEnable·onDisable 로 다루고,
// 꺼질 때 구독·예약 작업·명령·권한 첨부를 알아서 정리한다(Bukkit 처리기 목록은 여기서 비운다).
package org.domi.furnace.compat.paper;

import org.domi.furnace.compat.i18n.CompatLang;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.command.Command;
import org.bukkit.command.PluginCommandYamlParser;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.java.JavaPlugin;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class BukkitPluginAdapter extends FurnacePlugin implements org.domi.furnace.api.internal.OverridesVanillaCommands {

    private final PluginDescriptionFile bukkitDescription;
    private volatile JavaPlugin plugin;
    /** 이미 Furnace 이벤트 버스에 구독한 (Bukkit 이벤트, 우선순위) 쌍. */
    private final Set<String> bridged = ConcurrentHashMap.newKeySet();

    BukkitPluginAdapter(PluginDescriptionFile bukkitDescription) { this.bukkitDescription = bukkitDescription; }

    void attach(JavaPlugin plugin) { this.plugin = plugin; }

    /** 이 껍데기가 감싼 Bukkit 플러그인. */
    public JavaPlugin javaPlugin() { return plugin; }

    public PluginDescriptionFile bukkitDescription() { return bukkitDescription; }

    boolean markBridged(String key) { return bridged.add(key); }

    @Override
    public void onLoad() {
        org.domi.furnace.compat.nms.NmsBootstrap.registries();   // 내장 레지스트리 shim 을 한 스레드에서 먼저(초기화 잠금 엇물림 방지)
        org.domi.furnace.compat.log.Log4jServerBridge.ensure();   // 나중에 올린 플러그인(PlugMan)이 log4j 묶음을 처음 올렸을 수도 있다
        if (org.bukkit.craftbukkit.util.ApiVersion.getOrCreateVersion(bukkitDescription.getAPIVersion()) == org.bukkit.craftbukkit.util.ApiVersion.NONE) {
            logger().warning(CompatLang.t("compat.no-api-version"));
        }
        try (var primary = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
            plugin.onLoad();
        }
    }

    /** Bukkit 처럼 켜기 직전에 plugin.yml 의 명령을 만들어 명령 지도에 올린다 — 그래서 onLoad 에서는 getCommand 가 null 이다. */
    @Override
    public void onEnable() {
        try {
            List<Command> declared = PluginCommandYamlParser.parse(plugin);
            if (!declared.isEmpty()) Compat.commandMap().registerAll(bukkitDescription.getName(), declared);
            EventBridge.watchDamage(this);   // Entity#getLastDamageCause 가 처리기 없이도 값을 갖게
            EventBridge.watchQuit(this);   // 이벤트를 안 듣는 플러그인도 퇴장 때 권한 구독이 걷히게
            // Paper 의 onEnable 은 주 스레드에서 돈다: 블록·엔티티를 곧바로 만지는 플러그인이 많다(월드 불러오기·청크 훑기) — 전역 스레드라면
            // 주 스레드 표시와 함께 region 빌림 구간을 열어, 만진 region 을 틱 사이에 빌려 와 바로 읽고 쓴다(PrimaryThread)
            try (var primary = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
                plugin.onEnable();
            } finally {
                org.domi.furnace.compat.lifecycle.PluginLifecycleManager.onEnableReturned(plugin);   // Paper: onEnable 뒤로는 수명주기 처리기를 못 건다
            }
        } finally {
            org.domi.furnace.compat.nms.NmsReflect.pluginEnabled(bukkitDescription.getName());   // 켜는 동안 찔러 본 NMS 클래스를 한 줄로
        }
        ProtocolLibBridge.pluginEnabled(this);   // ProtocolLib 이면 서버가 보내는 패킷을 리스너에 보이고, 아니면 그 리스너 목록을 다시 맞춘다
    }

    /** onDisable 이 도는 동안 참. */
    private volatile boolean disabling;

    /** Bukkit {@code Plugin#isEnabled}: Paper 는 onDisable 을 부르기 전에 꺼진 것으로 바꾼다(onDisable 안의 disablePlugin 이 다시 들어오지 않는다). */
    public boolean bukkitEnabled() { return isEnabled() && !disabling; }

    @Override
    public void onDisable() {
        disabling = true;
        try {
            runOnPrimary(plugin::onDisable);
        } finally {
            disabling = false;
            HandlerList.unregisterAll(plugin);
            org.domi.furnace.compat.lifecycle.LifecycleRunner.unregisterAllEventHandlersFor(plugin);   // Paper 처럼 이름으로 — 서버 명령은 서버가 내린다
            bridged.clear();
            EventBridge.unwatchQuit(this);
            EventBridge.unwatchDamage(this);
            ProtocolLibBridge.pluginDisabled(this);
            org.domi.furnace.compat.nms.NmsReflect.pluginDisabled(bukkitDescription.getName());   // 다시 켜면 다시 켜는 중으로 모은다
            org.domi.furnace.compat.nms.NmsTickets.pluginDisabled(this);   // NMS 로 건 청크 티켓은 서버가 풀었다 — 표의 항목도 지운다
        }
    }

    /** 종료 스레드가 전역 스레드에 onDisable 을 넘길 때 전역 스레드가 받기를 기다리는 한도. 받은 뒤로는 끝날 때까지 기다린다. */
    private static final long GLOBAL_TAKE_MILLIS = 10_000;

    /**
     * Paper 의 onDisable 은 주 스레드에서 돈다: 서버를 끌 때 엔티티·블록을 정리하는 플러그인이 많다(ClearLag 가 엔티티 PDC 를 읽는다, 2026-12-21).
     * 전역 스레드면 그대로, 서버 종료 단계(종료 스레드)에서 불리면 전역 스레드로 넘겨 주 스레드 표시·region 빌림 안에서 돌리고 끝날 때까지 기다린다.
     * 전역 스레드가 정해진 시간 안에 받지 않으면(멈춘 서버) 지금 스레드에서 돈다 — 끄기가 빠지지 않게.
     */
    private void runOnPrimary(Runnable body) {
        org.domi.furnace.api.Furnace server;
        try {
            server = org.domi.furnace.api.Furnace.server();
        } catch (IllegalStateException noServer) {
            server = null;
        }
        if (server == null || org.domi.furnace.compat.thread.PrimaryThread.isGlobalThread(server)) {
            try (var primary = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
                body.run();
            }
            return;
        }
        var claimed = new java.util.concurrent.atomic.AtomicBoolean();
        var taken = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CompletableFuture<Void> onGlobal;
        try {
            onGlobal = server.scheduler().global().execute(() -> {
                if (!claimed.compareAndSet(false, true)) return;   // 기다리다 지쳐 종료 스레드가 이미 돌렸다
                taken.countDown();
                try (var primary = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
                    body.run();
                }
            });
        } catch (RuntimeException rejected) {
            onGlobal = null;   // 전역 스케줄러가 이미 섰다
        }
        boolean waited = false;
        if (onGlobal != null) {
            try {
                waited = taken.await(GLOBAL_TAKE_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS) || onGlobal.isDone();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (!waited && claimed.compareAndSet(false, true)) {
            if (onGlobal != null) logger().warning(CompatLang.t("compat.disable-global-busy", bukkitDescription.getName(), GLOBAL_TAKE_MILLIS / 1000));
            try (var primary = org.domi.furnace.compat.thread.PrimaryThread.enter()) {
                body.run();
            }
            return;
        }
        try {
            onGlobal.join();
        } catch (java.util.concurrent.CompletionException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error err) throw err;
            throw e;
        }
    }
}
