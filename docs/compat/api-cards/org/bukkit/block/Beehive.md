# org.bukkit.block.Beehive

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getFlower()Lorg/bukkit/Location;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeehive`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeehive.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #37                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #12                 // class net/minecraft/world/level/block/entity/BeehiveBlockEntity
7: getfield      #41                 // Field net/minecraft/world/level/block/entity/BeehiveBlockEntity.savedFlowerPos:Lnet/minecraft/core/BlockPos;
10: astore_1
11: aload_1
12: ifnonnull     19
15: aconst_null
16: goto          27
19: aload_1
20: aload_0
21: invokevirtual #47                 // Method getWorld:()Lorg/bukkit/World;
24: invokestatic  #53                 // Method org/bukkit/craftbukkit/util/CraftLocation.toBukkit:(Lnet/minecraft/core/BlockPos;Lorg/bukkit/World;)Lorg/bukkit/Location;
27: areturn
```

## isSedated()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeehive`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeehive.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/BeehiveBlockEntity.isSedated()Z` — 없음

```
0: aload_0
1: invokevirtual #85                 // Method isPlaced:()Z
4: ifeq          24
7: aload_0
8: invokevirtual #88                 // Method getTileEntity:()Lnet/minecraft/world/level/block/entity/BlockEntity;
11: checkcast     #12                 // class net/minecraft/world/level/block/entity/BeehiveBlockEntity
14: invokevirtual #90                 // Method net/minecraft/world/level/block/entity/BeehiveBlockEntity.isSedated:()Z
17: ifeq          24
20: iconst_1
21: goto          25
24: iconst_0
25: ireturn
```

## setFlower(Lorg/bukkit/Location;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftBeehive`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftBeehive.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        20
4: aload_0
5: invokevirtual #47                 // Method getWorld:()Lorg/bukkit/World;
8: aload_1
9: invokevirtual #59                 // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
12: invokeinterface #65,  2           // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
17: ifeq          24
20: iconst_1
21: goto          25
24: iconst_0
25: ldc           #67                 // String Flower must be in same world
27: invokestatic  #73                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
30: aload_0
31: invokevirtual #37                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
34: checkcast     #12                 // class net/minecraft/world/level/block/entity/BeehiveBlockEntity
37: aload_1
38: ifnonnull     45
41: aconst_null
42: goto          49
45: aload_1
46: invokestatic  #77                 // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
49: putfield      #41                 // Field net/minecraft/world/level/block/entity/BeehiveBlockEntity.savedFlowerPos:Lnet/minecraft/core/BlockPos;
52: return
```

