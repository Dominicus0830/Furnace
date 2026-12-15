# org.bukkit.entity.Shulker

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAttachedFace()Lorg/bukkit/block/BlockFace;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Shulker.getAttachFace()Lnet/minecraft/core/Direction;` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Shulker;
4: invokevirtual #109                // Method net/minecraft/world/entity/monster/Shulker.getAttachFace:()Lnet/minecraft/core/Direction;
7: invokestatic  #115                // Method org/bukkit/craftbukkit/block/CraftBlock.notchToBlockFace:(Lnet/minecraft/core/Direction;)Lorg/bukkit/block/BlockFace;
10: areturn
```

## getPeek()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Shulker.getRawPeekAmount()I` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Shulker;
4: invokevirtual #86                 // Method net/minecraft/world/entity/monster/Shulker.getRawPeekAmount:()I
7: i2f
8: ldc           #87                 // float 100.0f
10: fdiv
11: freturn
```

## setAttachedFace(Lorg/bukkit/block/BlockFace;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Shulker.setAttachFace(Lnet/minecraft/core/Direction;)V` — 없음

```
0: aload_1
1: ldc           #119                // String face cannot be null
3: invokestatic  #123                // Method com/google/common/base/Preconditions.checkNotNull:(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
6: pop
7: aload_1
8: invokevirtual #129                // Method org/bukkit/block/BlockFace.isCartesian:()Z
11: ldc           #131                // String %s is not a valid block face to attach a shulker to, a cartesian block face is expected
13: aload_1
14: invokestatic  #134                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
17: aload_0
18: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Shulker;
21: aload_1
22: invokestatic  #138                // Method org/bukkit/craftbukkit/block/CraftBlock.blockFaceToNotch:(Lorg/bukkit/block/BlockFace;)Lnet/minecraft/core/Direction;
25: invokevirtual #142                // Method net/minecraft/world/entity/monster/Shulker.setAttachFace:(Lnet/minecraft/core/Direction;)V
28: return
```

## setPeek(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftShulker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftShulker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Shulker.setRawPeekAmount(I)V` — 없음

```
0: fload_1
1: fconst_0
2: fcmpl
3: iflt          16
6: fload_1
7: fconst_1
8: fcmpg
9: ifgt          16
12: iconst_1
13: goto          17
16: iconst_0
17: ldc           #91                 // String value needs to be in between or equal to 0 and 1
19: invokestatic  #97                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
22: aload_0
23: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Shulker;
26: fload_1
27: ldc           #87                 // float 100.0f
29: fmul
30: f2i
31: invokevirtual #101                // Method net/minecraft/world/entity/monster/Shulker.setRawPeekAmount:(I)V
34: return
```

