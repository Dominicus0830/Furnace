# 오류 보고(CrashReport) 채우기 — Paper 와 다른 점(확인용, 결정 대기 없음)

- `CrashReport` 의 항목 추가(`addCategory`)·보고서 글(`getFriendlyReport`)·파일 저장(`saveToFile`)·시스템 보고를 Paper 1.21.1 바이트코드대로 옮겼다. `new SystemReport()` 는 Paper 처럼 생성자에서 만들지 않고 처음 쓸 때 만든다(비공개 필드라 겉으로 차이 없음).
- 보고서의 "CraftBukkit Information" 칸(`CraftCrashReport`)은 두 군데가 Paper 와 다르다. ① Furnace 에 `ServerBuildInfo` 가 없어 BrandInfo 줄을 `Bukkit.getName()`·`papermc:paper`·`Bukkit.getVersion()` 으로 채운다. ② `World.getPluginChunkTickets` 가 아직 없어 "Force Loaded Chunks" 의 플러그인별 청크 수는 비운다. 둘 다 API 갈래에서 채우면 줄이 바로 Paper 와 같아진다.
- `StacktraceDeobfuscator` 는 Furnace 가 Mojang 이름 실행이라(`MappingEnvironment.reobf()` 거짓) Paper 와 같이 입력을 그대로 돌려준다.
