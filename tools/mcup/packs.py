"""판을 올릴 때의 작업 묶음: 바닐라 클래스가 어느 묶음의 일인지. 묶음마다 스레드 하나가 맡고, 고치는 Furnace 파일이 되도록 겹치지 않게 나눴다.

위에서부터 처음 맞는 묶음이다. 이름은 `tools/ci/known-failures/<모듈>/<이름>.txt` 의 파일 이름과 같다. 설명: docs/roadmap/version-1.21.4-packs-2026-12-26.md
묶음 수는 그 판에서 바뀐 양에 맞춘다(1.21.3 은 메서드 6,600개를 아홉으로, 1.21.4 는 900개를 넷으로 나눴다).
"""
import re

PACKS = (
    ("block", r"creaking|Creaking|HangingMoss|MossyCarpet|PaleOak|PaleGarden|PaleMoss|ClientboundExplodePacket"),
    # 아이템·구성 요소·창 + 조합법·전리품
    ("item", r"/item/crafting/|^stats/|^advancements/|/storage/loot/|Recipe|^data/|^recipebook/|placeRecipe|StackedContents|StackedItemContents|SelectBundleItemPacket"),
    # 엔티티 공통·플레이어·투사체 + 몹과 인공지능
    ("entity", r"Clientbound(TeleportEntity|EntityPositionSync|PlayerPosition|PlayerRotation)Packet|ServerboundPlayerInputPacket|/portal/(Teleport|Dimension)Transition"),
    # 접속·패킷·글 구성 요소 + 명령·데이터팩·서버·옛 월드 변환
    ("network", r"^network/|^server/network/|^server/level/(ServerEntity|ServerPlayerGameMode|ChunkTrackingView)|^server/players/|^util/datafix"),
    # 블록·블록 엔티티 + 청크·지형·저장
    ("block", r"^world/level/|^world/ticks/|^server/level/(Chunk|Distance|Ticket|WorldGen|Generation|Thr|Section|Loading|PlayerMap|Region)|^util/worldupdate"),
    ("item", r"^world/item/|^world/inventory/|^core/component/|^server/Bootstrap"
             r"|^world/(Container|SimpleContainer|Lock|Menu|Compound|InteractionResult|Item|RandomizableContainer|WorldlyC)"),
    ("entity", r"^world/(entity|effect|damagesource|food)/|^server/level/(ServerPlayer|Player)"),
    ("block", r"^core/dispenser/|^server/level/"),
    ("network", r""),
)
NAMES = list(dict.fromkeys(n for n, _ in PACKS))


def pack(owner):
    path = owner.replace("net/minecraft/", "", 1)
    return next(name for name, pattern in PACKS if re.search(pattern, path))
