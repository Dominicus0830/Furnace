# 플러그인 비교 4차 (2026-12-22)

대상: GrimAC 2.3.74, JustTPA, BlueMap 5.16, squaremap 1.3.2, ClearLag, ChunkyBorder, Multiverse Portals/Inventories, SkBee 3.13.3, SayanVanish 1.7.2, ProVanish, SimpleVanish, LagFixer 1.7.2, ViaVersion 5.13.2, ItemEdit, PlugManX. 각본은 `tools/plugin-compare/scenarios/`.

## 고친 것
비동기 블록 읽기(게시 조각), 설정 객체 가시성, 새 월드 스폰 청크, 플레이어 `setCollidable`, adventure 옛 직렬화의 참·거짓 값, 전역 region 스케줄러 작업의 주 스레드 표시, 사라진 엔티티 NMS 설정은 조용히, 떨어진 아이템 이름, 빈 마법 부여 칸, PacketEvents 접속 오류, SQLite·MySQL 라이브러리, PlugManX 용 `pluginInit` 칸.

## 기록만 (고치지 않음)
- squaremap 지도 그리기: moonrise `ChunkSystem` 이 껍데기만이라 실패. 청크 시스템 내부라 설계 필요. → 고침: [2026-12-22-chunk-stage-loads.md](2026-12-22-chunk-stage-loads.md)
- ViaVersion: `ChannelInitializeListenerHolder` 가 껍데기만. netty 파이프라인 다리(PR 1415 계열) 몫.
- BlueMap: 네더·엔드 지도 이름이 `dim_1`·`dim1`(월드 폴더 배치가 바닐라식). Paper 는 `world_nether`·`world_the_end`.
- GrimAC: 끌 때 `CommandNode.removeCommand`(Paper 가 고친 brigadier)·`ServerConnectionListener` 채널 목록이 비어 오류. 기능에는 영향 없음.
- `/msg` 자동완성: 서버 `EntityArgument` 에 제안이 없다. 실제 클라이언트는 스스로 계산하므로 봇·서버 쪽 조회에서만 보인다.
- LagFixer 비동기 작업이 스폰 직후 엔티티의 목표를 읽으면 "entity is gone" 경고가 날 수 있다(세계에 들어가기 전).
- SkBee: Paper 에서도 꺼진다(Skript 오류).
