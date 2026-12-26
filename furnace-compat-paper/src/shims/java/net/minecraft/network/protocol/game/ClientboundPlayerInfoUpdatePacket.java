package net.minecraft.network.protocol.game;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.RemoteChatSession;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.compat.nms.NmsPacket;

/**
 * 탭 목록 갱신 shim(Mojang 이름, T-181). 바닐라 1.21.1 과 같은 모양: 동작 집합(actions)과 항목 목록(entries), 항목의 프로필은 authlib GameProfile.
 * <p>안쪽 클래스 순서가 바닐라 jar 와 같아야 한다: {@code getClasses()} 가 {@code [Entry, Action]} — ProtocolLib 은 항목 클래스를
 * {@code getClasses()[0]}, 동작 enum 을 {@code getClasses()[1]} 로 찾는다. javac 는 InnerClasses 를 <b>상수 풀에서 처음 참조된 순서</b>로 적고
 * 참조되지 않은 멤버만 선언의 거꾸로 붙인다. 이 파일에서는 첫 생성자의 {@code Entry::new} 가 {@code Action} 보다 먼저 참조돼 {@code [Entry, Action]} 이 된다
 * — 선언 순서만으로 정해지지 않으니 참조 순서를 바꾸는 수정 뒤에는 시험 PlayerInfoShimTest 로 확인한다(PR #390 검토 R3).
 */
class ClientboundPlayerInfoUpdatePacket implements NmsPacket {

    /** 본문 코덱: 서버 코덱 다리(칸 읽기·쓰기 몸통이 손 shim 이라 Paper 몸통이 돌 수 없다). */
    public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, ClientboundPlayerInfoUpdatePacket> STREAM_CODEC =
            org.domi.furnace.compat.nms.NmsPacketCodecs.bridge("game/clientbound/player_info_update");

    private final EnumSet<Action> actions;
    private final List<Entry> entries;

    /** 바닐라: 접속한 플레이어들의 항목을 이 동작으로. */
    public ClientboundPlayerInfoUpdatePacket(EnumSet<Action> actions, Collection<ServerPlayer> players) {
        this.actions = actions;
        this.entries = players.stream().map(Entry::new).toList();
    }

    /** 바닐라: 플레이어 한 명, 동작 하나. */
    public ClientboundPlayerInfoUpdatePacket(Action action, ServerPlayer player) {
        this.actions = EnumSet.of(action);
        this.entries = List.of(new Entry(player));
    }

    /** 항목을 그대로(ProtocolLib 이 빈 패킷을 만들 때도 쓴다 — 필드는 그 뒤 라이브러리가 채운다). */
    public ClientboundPlayerInfoUpdatePacket(EnumSet<Action> actions, List<Entry> entries) {
        this.actions = actions == null ? EnumSet.noneOf(Action.class) : actions;
        this.entries = entries == null ? List.of() : entries;
    }

    /** Paper: 항목 하나(TAB 이 탭 이름·지연을 바꿔 보낼 때 쓴다). */
    public ClientboundPlayerInfoUpdatePacket(EnumSet<Action> actions, Entry entry) {
        this.actions = actions;
        this.entries = List.of(entry);
    }

    /** Paper 비공개 생성자: 본문을 동작 비트와 항목 목록으로 읽는다. */
    private ClientboundPlayerInfoUpdatePacket(RegistryFriendlyByteBuf buf) {
        int bits = buf.readUnsignedByte();   // 바닐라 writeEnumSet: 여섯 비트라 한 바이트
        this.actions = EnumSet.noneOf(Action.class);
        for (Action action : Action.values()) if ((bits & 1 << action.ordinal()) != 0) this.actions.add(action);
        this.entries = buf.readList(in -> {
            EntryBuilder builder = new EntryBuilder(in.readUUID());
            for (Action action : this.actions) action.reader.read(builder, (RegistryFriendlyByteBuf) in);
            return builder.build();
        });
    }

    /** Paper 비공개 {@code write}: 서버 코덱(STREAM_CODEC)과 같은 바이트다(PlayerInfoWireTest). */
    private void write(RegistryFriendlyByteBuf buf) {
        int bits = 0;
        for (Action action : this.actions) bits |= 1 << action.ordinal();
        buf.writeByte(bits);
        buf.writeCollection(this.entries, (out, entry) -> {
            out.writeUUID(entry.profileId());
            for (Action action : this.actions) action.writer.write((RegistryFriendlyByteBuf) out, entry);
        });
    }

    /** 이 모듈 전용: 동작·항목으로 만든다(Furnace 패킷에서 되돌릴 때). */
    public static ClientboundPlayerInfoUpdatePacket of(EnumSet<Action> actions, List<Entry> entries) {
        return new ClientboundPlayerInfoUpdatePacket(actions, entries);
    }

    /** 바닐라: 새로 들어온 플레이어들을 모든 동작으로(접속 때 서버가 보내는 것). */
    public static ClientboundPlayerInfoUpdatePacket createPlayerInitializing(Collection<ServerPlayer> players) {
        return new ClientboundPlayerInfoUpdatePacket(EnumSet.of(Action.ADD_PLAYER, Action.INITIALIZE_CHAT, Action.UPDATE_GAME_MODE, Action.UPDATE_LISTED,
                Action.UPDATE_LATENCY, Action.UPDATE_DISPLAY_NAME, Action.UPDATE_LIST_ORDER), players);
    }

    public EnumSet<Action> actions() { return actions; }

    public List<Entry> entries() { return entries; }

    /** ADD_PLAYER 동작이 있을 때만 항목 전체(바닐라: 새로 보이는 플레이어 목록). */
    public List<Entry> newEntries() { return actions.contains(Action.ADD_PLAYER) ? entries : List.of(); }

    @Override
    public ClientboundPacket toFurnace() { return org.domi.furnace.compat.nms.PlayerInfoBridge.toFurnace(this); }

    @Override
    public String toString() { return "ClientboundPlayerInfoUpdatePacket{actions=" + actions + ", entries=" + entries + "}"; }

    // 안쪽 클래스 순서는 상수 풀 첫 참조 순서다(위 설명) — PlayerInfoShimTest 가 [Entry, Action] 을 지킨다

    /** 바닐라: 동작(와이어 비트 순서). 상수마다 항목의 그 칸을 읽고 쓰는 함수를 가진다. */
    public enum Action {
        ADD_PLAYER((builder, buf) -> builder.profile = read(builder, buf, "ADD_PLAYER").profile(), (buf, entry) -> write(buf, entry, "ADD_PLAYER")),
        INITIALIZE_CHAT((builder, buf) -> builder.chatSession = read(builder, buf, "INITIALIZE_CHAT").chatSession(), Action::writeChat),
        UPDATE_GAME_MODE((builder, buf) -> builder.gameMode = read(builder, buf, "UPDATE_GAME_MODE").gameMode(),
                (buf, entry) -> write(buf, entry, "UPDATE_GAME_MODE")),
        UPDATE_LISTED((builder, buf) -> builder.listed = read(builder, buf, "UPDATE_LISTED").listed(), (buf, entry) -> write(buf, entry, "UPDATE_LISTED")),
        UPDATE_LATENCY((builder, buf) -> builder.latency = read(builder, buf, "UPDATE_LATENCY").latency(), (buf, entry) -> write(buf, entry, "UPDATE_LATENCY")),
        UPDATE_DISPLAY_NAME((builder, buf) -> builder.displayName = read(builder, buf, "UPDATE_DISPLAY_NAME").displayName(),
                (buf, entry) -> write(buf, entry, "UPDATE_DISPLAY_NAME")),
        UPDATE_LIST_ORDER((builder, buf) -> builder.listOrder = read(builder, buf, "UPDATE_LIST_ORDER").listOrder(),
                (buf, entry) -> write(buf, entry, "UPDATE_LIST_ORDER")),
        UPDATE_HAT((builder, buf) -> builder.showHat = read(builder, buf, "UPDATE_HAT").showHat(), (buf, entry) -> write(buf, entry, "UPDATE_HAT"));

        final Action.Reader reader;
        final Action.Writer writer;

        Action(Action.Reader reader, Action.Writer writer) {
            this.reader = reader;
            this.writer = writer;
        }

        // 칸 하나의 바이트는 서버 코덱이 낸 것 그대로다(PlayerInfoBridge) — 여기서 선 위 형식을 다시 적지 않는다
        private static Entry read(EntryBuilder builder, RegistryFriendlyByteBuf buf, String action) {
            return org.domi.furnace.compat.nms.PlayerInfoBridge.readField(buf, Action.valueOf(action), builder.profileId);
        }

        private static void write(RegistryFriendlyByteBuf buf, Entry entry, String action) {
            org.domi.furnace.compat.nms.PlayerInfoBridge.writeField(buf, Action.valueOf(action), entry);
        }

        /** Paper: 공개 키가 만료된 세션은 없는 것으로 쓴다. */
        private static void writeChat(RegistryFriendlyByteBuf buf, Entry entry) {
            RemoteChatSession.Data session = entry.chatSession();
            if (session != null && session.profilePublicKey().hasExpired()) {
                entry = new Entry(entry.profileId(), entry.profile(), entry.listed(), entry.latency(), entry.gameMode(), entry.displayName(),
                        entry.showHat(), entry.listOrder(), null);
            }
            write(buf, entry, "INITIALIZE_CHAT");
        }

        public interface Reader {
            void read(EntryBuilder builder, RegistryFriendlyByteBuf buf);
        }

        public interface Writer {
            void write(RegistryFriendlyByteBuf buf, Entry entry);
        }
    }

    /** Paper: 읽는 동안 항목을 모으는 객체. */
    static class EntryBuilder {
        final UUID profileId;
        com.mojang.authlib.GameProfile profile;
        boolean listed;
        int latency;
        GameType gameMode = GameType.DEFAULT_MODE;
        Component displayName;
        boolean showHat;
        int listOrder;
        RemoteChatSession.Data chatSession;

        EntryBuilder(UUID profileId) { this.profileId = profileId; }

        Entry build() { return new Entry(profileId, profile, listed, latency, gameMode, displayName, showHat, listOrder, chatSession); }
    }

    /**
     * 바닐라: 항목 하나. profile 은 ADD_PLAYER 때 이름·속성(스킨)을 싣는다(authlib 이 없으면 null), chatSession 은 INITIALIZE_CHAT(없으면 null).
     */
    public record Entry(UUID profileId, com.mojang.authlib.GameProfile profile, boolean listed, int latency, GameType gameMode, Component displayName,
                        boolean showHat, int listOrder, RemoteChatSession.Data chatSession) {

        /** 바닐라: 접속한 플레이어의 지금 값. 채팅 세션은 Furnace 플레이어 API 로 읽지 못해 null 이다. */
        Entry(ServerPlayer player) {
            this(player.getUUID(), player.getGameProfile(), true, player.getBukkitEntity().furnaceHandle().ping(),
                    GameType.valueOf(player.getBukkitEntity().furnaceHandle().gameMode().name()), null,
                    (player.getBukkitEntity().furnaceHandle().skinParts() & 0x40) != 0, player.getTabListOrder(), null);
        }
    }
}
