# 블록 모양·구조물·바이옴 원천 (2026-12-23)

- **손 shim 안의 이름 없는 클래스가 Paper 의 `X$1` 을 가린다.** `VoxelShape` 의 상자 모양을 이름 없는 클래스로 두었더니 Paper `VoxelShape$1` 을 읽는 몸통 수백 개가 함께 막혔다. 같은 꾸러미의 이름 있는 클래스로 둔다.
- **손 몸통과 Paper 몸통이 서로를 부르면 끝없이 돈다.** 손 `CollisionUtil.collideX(VoxelShape, …)` 는 `VoxelShape.collide` 를 불렀고 Paper 의 `VoxelShape.collide` 는 다시 `collideX` 를 불렀다. 한쪽을 Paper 로 넘기면 그 짝도 넘긴다.
- **묶이지 않은 손잡이는 묶이지 않았다고 답해야 한다.** 밀도 함수는 다른 밀도 함수를 이름으로 가리키고, 읽는 동안 `Holder.isBound()` 로 값이 있는지 묻는다. 주인 없는 서버 손잡이는 늘 묶였다고 답하므로, 이름부터 넣고 나중에 채우는 자리에는 주인이 있는 손잡이(`createStandAlone`)를 쓴다.
- **레지스트리가 서로를 읽으며 만들어지면 자물쇠 하나를 쓴다.** 구조물 → 조각 목록 → 지형지물, 구조물 묶음 → 구조물 차례로 읽는다. 자물쇠가 둘이면 두 스레드가 엇갈려 멈춘다.
- **바이옴 원천의 답은 묻는 차례에 달린 칸이 있다**(바닐라 `Climate.RTree` 는 같은 거리면 그 스레드의 마지막 결과를 남긴다). 128곳 가운데 5곳의 요새 자리가 한 청크씩 달라져서 드러났다. 월드의 표본기로 묻는 것은 서버 값으로 답한다.
- **`-> @bound` 줄이 있는 클래스의 상위 손 조각에는 `ShimCtor` 생성자가 붙는다.** 그러면 상위의 인스턴스 필드를 읽는 몸통이 "감싸개 필드"로 막힌다. 객체를 바닐라 생성자로 만드는 클래스면 `@NmsFrameCtorOnly` 를 붙인다.
- 시험 도우미가 메서드를 이름과 인자 수로만 고르면 `getDeclaredMethods` 차례가 바뀔 때 가끔 떨어진다(`OctahedralGroup.rotate`). 인자 형까지 본다.
- **모양은 Paper 와 바닐라가 두 곳에서 다르다**(Paper jar 를 직접 불러 확인). `Shapes.create` 는 1/8 칸에 맞는 상자도 `ArrayVoxelShape` 로 만든다. 위 끝이 1보다 낮은 모양의 윗면(`getFaceShape(UP)`)은 바닐라가 격자 밖 칸을 읽어 엉뚱한 상자를 주지만 Paper 는 빈 면을 준다. shim 은 Paper 를 따르고, 바닐라와 견주는 `ShapeTableOracleTest` 는 이 두 규칙만 바꿔 견준다.
