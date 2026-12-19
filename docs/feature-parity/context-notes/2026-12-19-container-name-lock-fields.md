# 용기 name·lockKey 필드 (2026-12-19)

- Paper `BaseContainerBlockEntity.lockKey`(LockCode)·`name`(Component, 이름 없으면 null)를 `NmsContainerNameLock` 손 대상으로 서버 용기의 `lock`(String, 없으면 null)·`customName`(JSON)에 이었다. 읽기·쓰기 모두. 떨어진 것은 저장 꼴 `Lock`·`CustomName`.
- LockCode 는 paper-helpers.spec 의 `ref`(생성자·key()·NO_LOCK). 얇은 껍데기에서는 정적 NO_LOCK 이 비어 있어 같은 값(빈 열쇠)을 새로 만든다(전체 껍데기에서는 NO_LOCK 그대로).
- Paper 필드 대입은 껍데기 값 그대로라, 서버로 쓸 때 빈 열쇠는 null(바닐라 LockCode.fromTag 와 같은 뜻)로 둔다.
