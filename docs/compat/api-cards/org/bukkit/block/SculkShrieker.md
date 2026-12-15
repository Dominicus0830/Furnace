# org.bukkit.block.SculkShrieker

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getWarningLevel()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkShrieker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkShrieker.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/SculkShriekerBlockEntity
7: getfield      #38                 // Field net/minecraft/world/level/block/entity/SculkShriekerBlockEntity.warningLevel:I
10: ireturn
```

## setWarningLevel(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkShrieker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkShrieker.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #32                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #34                 // class net/minecraft/world/level/block/entity/SculkShriekerBlockEntity
7: iload_1
8: putfield      #38                 // Field net/minecraft/world/level/block/entity/SculkShriekerBlockEntity.warningLevel:I
11: return
```

## tryShriek(Lorg/bukkit/entity/Player;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkShrieker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkShrieker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SculkShriekerBlockEntity.tryShriek(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;)V` — 없음

```
0: aload_0
1: invokevirtual #47                 // Method requirePlaced:()V
4: aload_1
5: ifnonnull     12
8: aconst_null
9: goto          19
12: aload_1
13: checkcast     #49                 // class org/bukkit/craftbukkit/entity/CraftPlayer
16: invokevirtual #53                 // Method org/bukkit/craftbukkit/entity/CraftPlayer.getHandle:()Lnet/minecraft/server/level/ServerPlayer;
19: astore_2
20: aload_0
21: invokevirtual #58                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
24: checkcast     #34                 // class net/minecraft/world/level/block/entity/SculkShriekerBlockEntity
27: aload_0
28: getfield      #63                 // Field org/bukkit/craftbukkit/block/CraftBlockState.world:Lorg/bukkit/craftbukkit/CraftWorld;
31: invokevirtual #68                 // Method org/bukkit/craftbukkit/CraftWorld.getHandle:()Lnet/minecraft/server/level/ServerLevel;
34: aload_2
35: invokevirtual #71                 // Method net/minecraft/world/level/block/entity/SculkShriekerBlockEntity.tryShriek:(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/server/level/ServerPlayer;)V
38: return
```

