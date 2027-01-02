"""판을 올릴 때의 작업 묶음: 바닐라 클래스가 어느 묶음의 일인지. 묶음마다 스레드 하나가 맡고, 고치는 Furnace 파일이 되도록 겹치지 않게 나눴다.

위에서부터 처음 맞는 묶음이다. 이름은 `tools/ci/known-failures/<모듈>/<이름>.txt` 의 파일 이름과 같다. 설명: docs/roadmap/version-1.21.8-packs-2027-01-02.md
묶음 수는 그 판에서 바뀐 양에 맞춘다(1.21.3 은 메서드 6,600개를 아홉으로, 1.21.4 는 900개를 넷으로, 1.21.8 은 7,600개를 아홉으로 나눴다).
"""
import re

PACKS = (
    # 패킷이지만 내용이 다른 묶음의 규칙인 것, 새 기능이 여러 꾸러미에 흩어진 것
    ("text", r"^server/dialog/|[dD]ialog|^nbt/|^util/parsing/|^network/chat/|^commands/arguments/(Component|Nbt|Compound|Style|Snbt|Resource)|^commands/arguments/(item|blocks)/"),
    ("data", r"/item/crafting/|^stats/|^advancements/|/storage/loot/|Recipe|^data/|^recipebook/|placeRecipe|StackedContents|StackedItemContents|^core/component/predicates/|^server/(ServerAdvancement|packs/)|^tags/"),
    ("animal", r"^world/entity/(animal|variant|ambient)/|^world/entity/(AgeableMob|Leashable|Shearable|TamableAnimal|PlayerRideable|HasCustomInventory)|DriedGhast|^world/entity/monster/(Ghast|Strider|ZombieHorse|Zoglin)"),
    ("mob", r"^world/entity/(ai|monster|npc|raid|boss|schedule)/|^world/entity/(Mob|PathfinderMob|NeutralMob|SpawnPlacement|ConversionParams|ConversionType|EntitySpawnReason)|^world/level/NaturalSpawner|^world/entity/.*Spawner"),
    ("network", r"^network/|^util/(HashOps|DelegatingOps|AbstractListBuilder|NullOps)|^server/network/|^server/level/(ServerEntity|ServerPlayerGameMode|ChunkTrackingView)|^server/(players|waypoints)/|^world/waypoints/"),
    ("world", r"^world/level/(levelgen|biome|chunk|lighting|dimension|storage|portal|saveddata|entity|pathfinder|border|gameevent|timers)/|^world/(ticks|level/material)/"
              r"|^server/level/(Chunk|Distance|Ticket|WorldGen|Generation|Thr|Section|Loading|PlayerMap|Region)|^util/(worldupdate|datafix|random|valueproviders|thread)"
              r"|^world/level/(StructureManager|LevelSettings|ChunkPos|NoiseColumn|WorldGenLevel|TicketStorage)"),
    ("item", r"^world/item/|^world/inventory/|^core/component/|^server/Bootstrap"
             r"|^world/(Container|SimpleContainer|Lock|Menu|Compound|InteractionResult|Item|RandomizableContainer|WorldlyC)"),
    ("entity", r"^world/(entity|effect|damagesource|food|phys)/|^server/level/(ServerPlayer|Player)"),
    ("block", r"^world/level/|^core/dispenser/|^server/level/"),
    ("command", r""),
)
NAMES = list(dict.fromkeys(n for n, _ in PACKS))


def pack(owner):
    path = owner.replace("net/minecraft/", "", 1)
    return next(name for name, pattern in PACKS if re.search(pattern, path))
