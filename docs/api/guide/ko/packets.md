+++
title = "패킷과 연결"
description = "패킷 보내기·넣기·가로채기, 이름 붙은 필드로 다루는 범용 패킷, 엔티티 메타데이터, 번들, 구성 단계의 리소스 팩·쿠키·서버 옮기기."
+++

ProtocolLib 으로 하던 일을 공식 API 로 합니다. 패킷 번호나 바이트 배치는 드러나지 않고, 값은 이름 기반 불변 레코드(`BlockData`, `"minecraft:zombie"`, `Text`)입니다. 서버의 버전별 변환 계층이 실제 형식과 서로 변환해 주므로, 마인크래프트 버전이 바뀌어도 플러그인 코드는 그대로 쓸 수 있습니다.

화면만 바꾸는 일이라면 먼저 [플레이어별 화면](api:views)을 보세요. 가상 블록·가상 엔티티·NPC·변장은 패킷을 직접 만들지 않아도 됩니다.

## 보내기와 가로채기

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.clientbound.ClientboundBlockUpdatePacket;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public final class PacketTricks extends FurnacePlugin {

    @Override
    public void onEnable() {
        var packets = server().packets();

        // 나가는 시스템 채팅 앞에 꼬리표 붙이기
        packets.listen(this, PacketTypes.Clientbound.SYSTEM_CHAT, e ->
                e.setPacket(e.packet().withMessage(Text.text("[서버] ").append(e.packet().message()))));

        // 비 시작 알림 숨기기. 타입 래퍼가 없는 종류는 바닐라 필드 이름으로 읽는다
        packets.listen(this, PacketTypes.Clientbound.GAME_EVENT, e -> {
            if (Integer.valueOf(1).equals(e.packet().get("event"))) e.setCancelled(true);
        });

        // 클라이언트가 보낸 클릭 보기
        packets.listen(this, PacketTypes.Serverbound.INTERACT, e ->
                logger().fine(e.player().name() + " → 엔티티 " + e.packet().entityId()));
    }

    void showFakeDiamond(Player player) {
        // 이 사람 화면에만 다이아 블록. 서버 월드는 그대로다
        player.sendPacket(new ClientboundBlockUpdatePacket(new BlockPos(0, 70, 0), BlockData.of("minecraft:diamond_block")));
    }

    void lookThrough(Player player, int entityId) {
        player.sendPacket(GenericPacket.of(PacketTypes.Clientbound.SET_CAMERA).with("camera_id", entityId));
    }
}
```

| 이름 | 뜻 |
|---|---|
| `PacketTypes.Clientbound.*`·`Serverbound.*` | play 단계 전체(서버→클라이언트 124종, 클라이언트→서버 55종). 각 패킷의 역할은 [패킷 목록](api:packet-list)에 있습니다 |
| 타입 래퍼 | `ClientboundSystemChatPacket` 처럼 자주 쓰는 종류의 레코드. Mojang 매핑 이름과 같습니다 |
| `GenericPacket` | 나머지 종류. 바닐라 필드 이름(snake_case)으로 `get`·`with` 합니다. `server().packets().fields(type)` 가 필드 목록을 줍니다 |
| `PacketEvent` | `player()`·`packet()`·`setPacket()`·`setCancelled()`·`isPluginPacket()` |

## 보내기와 넣기

| 메서드 | 리스너를 거치나 | 용도 |
|---|---|---|
| `send(player, p)`·`player.sendPacket(p)` | 거칩니다 | 보통 보내기 |
| `sendSilently(player, p)` | 거치지 않습니다 | 다른 플러그인이 건드리면 안 되는 패킷 |
| `broadcast(p)` | 거칩니다 | 모든 접속자. 바이트는 한 번만 만듭니다 |
| `sendBundle(player, list)`·`player.sendPacketBundle(…)` | 하나씩 거칩니다 | 여러 패킷을 한 프레임에 |
| `receive(player, p)`·`receiveSilently` | 거칩니다 / 거치지 않습니다 | 클라이언트가 보낸 것처럼 서버에 넣기. 진짜 패킷과 같은 검사를 거칩니다 |

보내는 패킷은 서버 상태를 바꾸지 않습니다. 진짜로 바꾸려면 월드·엔티티 API 를 씁니다. 서버 엔티티와 겹치지 않는 번호가 필요하면 `nextEntityId()` 를 씁니다.

**번들**은 엔티티 생성·메타데이터·장비를 한 프레임에 보냅니다. 그러면 엔티티가 깜박임 없이 처음부터 완전한 모습으로 나타납니다.

- 다른 스레드가 같은 플레이어에게 보낸 패킷이 번들 사이에 끼지 않습니다.
- 패킷 하나라도 인코딩하지 못하면 아무것도 보내지 않습니다.

## 엔티티 메타데이터

엔티티 모습(불 붙음·발광·이름표·자세 등)은 인덱스 번호 대신 이름이 붙은 상수 `EntityDataKeys` 로 다룹니다. 바닐라 1.21.1 의 모든 항목이 들어 있습니다.

```java
import java.util.List;
import java.util.UUID;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.entity.data.EntityDataKeys;
import org.domi.furnace.api.entity.data.EntityFlags;
import org.domi.furnace.api.packet.clientbound.ClientboundAddEntityPacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSetEntityDataPacket;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class GhostZombie extends FurnacePlugin {

    void show(Player player, double x, double y, double z) {
        int id = server().packets().nextEntityId();
        server().packets().sendBundle(player, List.of(
                ClientboundAddEntityPacket.of(id, UUID.randomUUID(), "minecraft:zombie", x, y, z, 0, 0),
                ClientboundSetEntityDataPacket.builder(id)
                        .set(EntityDataKeys.Entity.SHARED_FLAGS, EntityFlags.of(EntityFlags.GLOWING))
                        .build()));
    }
}
```

## 스레드와 순서

- `PacketService` 의 메서드는 아무 스레드에서 불러도 됩니다. 값은 호출한 자리에서 인코딩되므로, 존재하지 않는 블록·엔티티 종류 같은 오류는 그 자리에서 `IllegalArgumentException` 으로 납니다.
- 리스너는 해당 플레이어 연결의 네트워크 스레드에서 패킷 순서대로 호출됩니다. 파일·DB·월드 변경처럼 오래 걸리는 작업은 스케줄러로 넘기세요.
- 우선순위는 이벤트와 같고, `MONITOR` 리스너가 패킷을 바꾸거나 취소하면 `IllegalStateException` 입니다.
- 리스너가 없는 패킷 종류는 부담이 거의 없습니다. 리스너가 있는 종류는 패킷마다 한 번 디코드하고, 바꾸지 않으면 원래 바이트를 그대로 보냅니다.
- 채팅 내용을 바꾸려면 서명이 맞지 않게 되므로 패킷 대신 `AsyncChatEvent` 를 씁니다.

## 접속 중 주고받기

`PlayerConnection` 은 접속 하나입니다. 접속 단계 이벤트가 모두 같은 객체를 넘겨주므로, 단계가 달라도 같은 접속을 이어서 다룰 수 있습니다([이벤트](api:events#접속-단계-이벤트)). `AsyncPlayerConfigureEvent` 에서는 구성 단계를 멈춰 둔 채 클라이언트와 패킷을 주고받을 수 있습니다. 이 스레드는 접속마다 따로 있으므로, 기다려도 다른 접속이 지연되지 않습니다.

```java
import java.util.UUID;
import org.domi.furnace.api.event.Listener;
import org.domi.furnace.api.event.Subscribe;
import org.domi.furnace.api.event.player.AsyncPlayerConfigureEvent;
import org.domi.furnace.api.net.ResourcePack;
import org.domi.furnace.api.net.ResourcePackStatus;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class PackGate extends FurnacePlugin implements Listener {

    static final ResourcePack PACK = new ResourcePack(UUID.nameUUIDFromBytes("pack".getBytes()),
            "https://example.com/pack.zip", "0123456789abcdef0123456789abcdef01234567", true, Text.text("이 서버는 리소스 팩이 필요합니다"));

    @Override
    public void onEnable() {
        server().events().register(this, this);
    }

    @Subscribe
    public void onConfigure(AsyncPlayerConfigureEvent e) {
        var conn = e.connection();
        ResourcePackStatus status = conn.sendResourcePack(PACK).join();   // 접속 전용 스레드라 기다려도 된다
        if (status != ResourcePackStatus.SUCCESSFULLY_LOADED) {
            conn.disconnect(Text.text("리소스 팩을 받아야 들어올 수 있습니다"));
        }
    }
}
```

| 메서드 | 하는 일 |
|---|---|
| `sendResourcePack(pack)`·`removeResourcePack(id)` | 리소스 팩을 보내거나 제거하고 최종 응답(적용·거절·실패)을 future 로 받습니다 |
| `requestCookie(key)`·`storeCookie(key, value)` | 클라이언트에 저장된 쿠키를 읽고 씁니다(구성 단계) |
| `transfer(host, port)` | 플레이어를 다른 서버로 보냅니다 |
| `hostname()`·`protocolVersion()`·`isTransferred()` | 접속 주소, 프로토콜 버전, 다른 서버에서 넘어온 접속인지 여부 |
| `quitReason()` | 끊긴 이유(스스로 나감·킥·시간 초과·잘못된 패킷·서버 종료) |

## 패킷의 공통 형식

모든 패킷은 `Packet` 이며, 방향에 따라 `ClientboundPacket`·`ServerboundPacket` 입니다(`PacketDirection`). 종류는 `PacketType` 상수(`PacketTypes`)로 나타내고, 같은 종류는 항상 같은 객체입니다. 필드를 여러 곳에서 읽는다면 `PacketField` 키를 상수로 두면 편합니다. 안에 들어 있는 묶음은 `PacketStruct`, 리스너의 타입은 `PacketListener` 입니다. 타입 래퍼 중 `GenericPacket` 과 같은 필드 모양을 쓰는 것은 `FieldBacked` 를 구현합니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketField;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class CameraPackets extends FurnacePlugin {

    static final PacketField<Integer> CAMERA_ID = PacketField.of("camera_id", Integer.class);

    void follow(Player player, int entityId) {
        player.sendPacket(GenericPacket.of(PacketTypes.Clientbound.SET_CAMERA).with(CAMERA_ID, entityId));
    }
}
```

`org.domi.furnace.api.packet.schema` 패키지(`PacketSchema`·`ProtocolIds`·`PacketDef`·`FieldDef`·`StructDef`·`TypeDecl`·`TypeRef`·`PacketLayoutLock`)는 버전별 패킷 모양과 번호를 담은 표를 읽는 도구입니다. 호환 계층과 서버가 사용하며, 일반 플러그인은 필요하지 않습니다.

## 관련 레퍼런스

- [패킷 목록](api:packet-list) — 모든 패킷이 언제 오가고 무엇을 하는지
- [패킷](ref:packet) — `PacketService`·`PacketTypes`·`GenericPacket`·`PacketEvent`·모든 타입 래퍼
- [연결](ref:net) — `PlayerConnection`·`ResourcePack`·`ResourcePackStatus`·`QuitReason`
- [엔티티](ref:entity) — `EntityDataKeys`·`EntityFlags`
