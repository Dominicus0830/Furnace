# 데이터 팩 저장소(2026-12-18): MinecraftServer.packRepository 는 서버 저장소를 비추는 NmsPackRepository(PackRepository 하위).
# 덮는 메서드와 생성자를 틀에 적는다(displayPackList 등 나머지는 Paper 몸통 그대로).
ref net.minecraft.server.packs.repository.PackRepository
  <init>
  reload()V
  reload(Z)V
  setSelected
  addPack
  removePack
  getAvailableIds
  getAvailablePacks()Ljava/util/Collection;
  getSelectedIds
  getRequestedFeatureFlags
  getSelectedPacks
  getPack
  isAvailable
  openAllSelected
# 플러그인이 만든 저장소의 팩 찾기(NmsPackDiscovery)가 부르는 Paper 몸통
ref net.minecraft.server.packs.repository.FolderRepositorySource
  loadPacks
ref net.minecraft.server.packs.repository.FolderRepositorySource$FolderPackDetector
  <init>
ref net.minecraft.server.packs.repository.PackDetector
  detectPackResources
ref net.minecraft.world.level.validation.ContentValidationException
  getMessage(Ljava/nio/file/Path;Ljava/util/List;)
ref net.minecraft.world.level.validation.ForbiddenSymlinkInfo
