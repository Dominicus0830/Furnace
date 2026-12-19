# 구조 블록 값 필드 7개 (2026-12-19)

- 손 대상 `NmsStructureBlockFields` 로 structureSize(Vec3i)·structurePos(BlockPos)·structureName(ResourceLocation, 서버 필드 이름 `name`)·author·metaData·mode·rotation 을 서버 구조 블록 엔티티에 잇는다. mirror 는 Mirror 가 전체 껍데기뿐이라(손 shim 없음) 컴파일용 참조가 없어 뺐다.
- 서버 `NamedBlockEntityFields` 가 원시형·UUID 밖에 String·int[](사본)·서버 ResourceId(문자열)·열거형(상수 이름)도 읽고 쓴다.
- 서버 회전은 번호(바닐라 열거 순서)라 `Rotation.values()[번호]`.
- 시험: `PortBridgeLevelTest.structureBlockValueFieldsReachTheServerObject`.
