# 구역 최댓값·LogUtils·청크 시험 (2026-12-26)

- `CollisionLevel#moonrise$getMaxSection` 은 가장 높은 구역을 **포함**한다(보통 월드 19). 바닐라 1.21.1 `getMaxSection` 은 포함하지 않아 20 이다. Paper 는 `WorldUtil.getMaxSection` 값을 담아 둔다(바이트코드로 확인).
- Paper 는 Mojang `LogUtils` 에 `getClassLogger()`(부른 클래스의 짧은 이름)를 더해 서버 jar 에 싣는다. Mojang 저장소에서 받는 원본에는 없어 `LogUtilsPatch` 가 클래스를 정의할 때 넣는다. 고칠 라이브러리 클래스가 더 생기면 `CompatPackages.libraryPatchClass` 에 한 줄 더한다.
- `NmsChunkLoadsTest` 는 씨앗이 무작위인 평지 월드라 마을이 시험 청크에 걸리면 실패했다. 건물 생성을 껐다.
- 1.21.3 으로 올릴 때: `Level.java` 의 `moonrise$getMinSection`·`getMaxSection` 과 `NmsSpigotWorldConfigTest.moonriseCollisionLevelSectionsFollowTheBuildHeight` 는 충돌하면 **1.21.3 쪽(없음)** 을 고른다. 1.21.3 의 Paper 에는 그 메서드가 없다. 나머지는 저절로 합쳐진다.
