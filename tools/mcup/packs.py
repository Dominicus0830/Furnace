"""판을 올릴 때의 작업 묶음: 바닐라 클래스가 어느 묶음의 일인지. 묶음마다 스레드 하나가 맡고, 고치는 Furnace 파일이 되도록 겹치지 않게 나눴다.

위에서부터 처음 맞는 묶음이다. 이름은 `tools/ci/known-failures/<모듈>/<이름>.txt` 의 파일 이름과 같다. 설명: docs/roadmap/version-1.21.3-packs-2026-12-25.md
"""
import re

PACKS = (
    # 데이터팩으로 켜는 실험 기능: 창백한 정원, 새 광산 수레, 새 레드스톤
    ("experimental", r"creaking|Creaking|HangingMoss|MossyCarpet|PaleOak|PaleGarden|PaleMoss|NewMinecart|MoveMinecart|ExperimentalRedstone|RedstoneWireOrient"),
    ("recipe-loot", r"/item/crafting/|^stats/|^advancements/|/storage/loot/|Recipe|^data/|^recipebook/|placeRecipe|StackedContents|StackedItemContents"),
    # 패킷이지만 내용이 다른 묶음의 규칙인 것
    ("entity", r"Clientbound(TeleportEntity|EntityPositionSync|PlayerPosition|PlayerRotation)Packet|ServerboundPlayerInputPacket|/portal/(Teleport|Dimension)Transition"),
    ("item", r"SelectBundleItemPacket"),
    ("block", r"ClientboundExplodePacket"),
    ("network", r"^network/|^server/network/|^server/level/(ServerEntity|ServerPlayerGameMode|ChunkTrackingView)|^server/players/"),
    ("world", r"^world/level/(levelgen|biome|chunk|lighting|dimension|storage|portal|saveddata|entity|pathfinder)/|^world/ticks/"
              r"|^server/level/(Chunk|Distance|Ticket|WorldGen|Generation|Thr|Section|Loading|PlayerMap|Region)|^util/(worldupdate|datafix)"
              r"|^world/level/(StructureManager|LevelSettings|ChunkPos|NoiseColumn|WorldGenLevel|NaturalSpawner)"),
    ("item", r"^world/item/|^world/inventory/|^core/component/|^server/Bootstrap"
             r"|^world/(Container|SimpleContainer|Lock|Menu|Compound|InteractionResult|Item|RandomizableContainer|WorldlyC)"),
    ("mob", r"^world/entity/(ai|animal|monster|npc|raid|boss|ambient|schedule|variant)/"
            r"|^world/entity/(Mob|PathfinderMob|AgeableMob|NeutralMob|Leashable|SpawnPlacement|VariantHolder|Shearable|TamableAnimal|ConversionParams|ConversionType)"),
    ("entity", r"^world/(entity|effect|damagesource|food)/|^server/level/(ServerPlayer|Player)"),
    ("block", r"^world/level/|^core/dispenser/|^server/level/"),
    ("command-server", r""),
)
NAMES = list(dict.fromkeys(n for n, _ in PACKS))


def pack(owner):
    path = owner.replace("net/minecraft/", "", 1)
    return next(name for name, pattern in PACKS if re.search(pattern, path))
