# ItemsAdder 4.0.17 기동 시험(2026-12-21)

- 필요한 것: ProtocolLib 5.4.0(최신 스냅샷은 더 새 Paper API 가 필요해 1.21.1 Paper 에서도 못 켜진다). Spigot 이름 NMS 플러그인이라 Spigot→Mojang 이름표가 있어야 한다
  (운영자 PC 는 자동으로 받는다. 클라우드는 hub.spigotmc.org 의 stash 가 Cloudflare 확인 때문에 막혀, Paper 가 만든 reobf 표에서 시험용 csrg 를 만들어 `plugins/.libraries/spigot-mappings/1.21.1/` 에 둠 — 커밋 안 함).
- Paper 1.21.1 에서는 켜지고 기본 콘텐츠 7개·리소스팩(105 KB)을 만든다. Furnace 에서 차례로 만난 막힘과 고친 것:
  1. `getVersion()` 이 `git-Furnace-…` 라 FastNbt `Version.get()` 이 null → Paper 와 같은 `<MC>-Furnace-<버전> (MC: <MC>)`.
  2. Bukkit 블록데이터 API `MultipleFacing`·`Attachable`·`type.{NoteBlock,Tripwire,Fire,Observer,Bed,Farmland}` 없음(NoClassDefFound) → 속성으로 붙는 인터페이스에 추가.
  3. `new Marker(type, null)`(GlowingEntities 가 모양만 보려고) → 월드 밖 엔티티 번호 발급이 level 을 역참조해 NPE → level 없으면 음수 번호.
  4. `new ClientboundSetPassengersPacket(FriendlyByteBuf)`(플러그인이 리플렉션으로) → 서버→클라이언트 play 패킷 shim 전부에 FriendlyByteBuf 생성자(서버 코덱으로 본문을 읽음, `ChunkInternals.decodeClientboundBody`).
  5. `MinecraftServer.registries()`(LayeredRegistryAccess·RegistryLayer) 와 `HolderSet.Named.contents` 필드(리플렉션 읽기).
- 남은 막힘(켜지긴 하나 콘텐츠 읽기 작업이 멈춤): `PlayerList.players` 필드(필드 리다이렉트 명세 + 잠금 재생성 필요), `SynchedEntityData$Builder`(GlowingEntities),
  그 뒤로도 NMS 기호 약 1,290개가 "아직 없음"(`extends BodyRotationControl`·`TargetGoal` 등 상속 포함).
