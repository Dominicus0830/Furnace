# org.bukkit.block.Lectern

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getPage()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftLectern`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftLectern.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/LecternBlockEntity.getPage()I` — 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/LecternBlockEntity
7: invokevirtual #36                 // Method net/minecraft/world/level/block/entity/LecternBlockEntity.getPage:()I
10: ireturn
```

## setPage(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftLectern`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftLectern.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/LecternBlockEntity.setPage(I)V` — 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/LecternBlockEntity
7: iload_1
8: invokevirtual #40                 // Method net/minecraft/world/level/block/entity/LecternBlockEntity.setPage:(I)V
11: return
```

