"""판을 올릴 때의 작업 묶음: 바닐라 클래스가 어느 묶음의 일인지. 묶음마다 스레드 하나가 맡고, 고치는 Furnace 파일이 되도록 겹치지 않게 나눴다.

위에서부터 처음 맞는 묶음이다. 이름은 `tools/ci/known-failures/<모듈>/<이름>.txt` 의 파일 이름과 같다. 설명: docs/roadmap/version-1.21.10-packs-2027-01-02.md
묶음 수는 그 판에서 바뀐 양에 맞춘다(1.21.3 은 메서드 6,600개를 아홉으로, 1.21.4 는 900개를 넷으로, 1.21.8 은 7,600개를 열로, 1.21.10 은 4,100개를 아홉으로 나눴다).
"""
import re

PACKS = (
    # 새 기능은 여러 꾸러미에 흩어져 있어 이름으로 먼저 거른다
    ("management", r"^server/(jsonrpc|notifications)/"),
    ("debug", r"^util/debug|^network/protocol/common/custom/|[dD]ebug(Packet|Subscription|BlockValue|ChunkValue|EntityValue|Event|Sample|Payload)|GameTestHighlightPos|^server/network/DebugPackets"),
    ("copper", r"[cC]opper|[sS]helf|SideChain|SelectableSlot|ListBacked|Weathering|LightningRod|TransportItems|^world/level/block/(entity/)?Chest|^world/level/block/(Carved)?PumpkinBlock|^world/(Item|Container)"),
    ("profile", r"^server/players/|Profile|^world/entity/(Avatar|ItemOwner)|^world/entity/decoration/Mannequin|^world/entity/player/|^network/chat/|^core/ClientAsset|^world/level/block/(entity/)?(Skull|PlayerHead|PlayerWallHead)"),
    ("world", r"^world/level/(levelgen|biome|chunk|lighting|dimension|portal|saveddata|entity|border|gameevent|timers)/|^world/level/storage/(?!loot)|^world/(ticks|level/material)/"
              r"|^server/level/(Chunk|Distance|Ticket|WorldGen|Generation|Thr|Section|Loading|PlayerMap|Region|PlayerSpawnFinder|progress/|ServerLevel|ServerChunkCache)|^server/network/config/PrepareSpawn"
              r"|^util/(worldupdate|datafix|random|valueproviders|thread)|^world/level/(StructureManager|LevelSettings|ChunkPos|NoiseColumn|WorldGenLevel|TicketStorage|Level$|Level\$)"),
    ("data", r"/item/crafting/|^stats/|^advancements/|/storage/loot/|Recipe|^data/|^core/component/predicates/|^server/(ServerAdvancement|packs/)|^tags/|^commands/arguments/|^util/InclusiveRange"),
    ("entity", r"^world/(entity|effect|damagesource|food|phys)/|^world/level/(pathfinder/|NaturalSpawner)|^server/level/(ServerPlayer|Player)"),
    ("block", r"^world/|^core/(component|dispenser|particles)/|^server/Bootstrap"),
    ("server", r""),
)
NAMES = list(dict.fromkeys(n for n, _ in PACKS))


def pack(owner):
    path = owner.replace("net/minecraft/", "", 1)
    return next(name for name, pattern in PACKS if re.search(pattern, path))
