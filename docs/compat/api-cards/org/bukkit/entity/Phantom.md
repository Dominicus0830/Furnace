# org.bukkit.entity.Phantom

빠진 추상 멤버 7개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAnchorLocation()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPhantom`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPhantom.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Phantom.level()Lnet/minecraft/world/level/Level;` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Phantom;
4: getfield      #64                 // Field net/minecraft/world/entity/monster/Phantom.anchorPoint:Lnet/minecraft/core/BlockPos;
7: astore_1
8: aload_0
9: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Phantom;
12: invokevirtual #68                 // Method net/minecraft/world/entity/monster/Phantom.level:()Lnet/minecraft/world/level/Level;
15: aload_1
16: invokestatic  #74                 // Method io/papermc/paper/util/MCUtil.toLocation:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lorg/bukkit/Location;
19: areturn
```

## getSize()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPhantom`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPhantom.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Phantom.getPhantomSize()I` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Phantom;
4: invokevirtual #34                 // Method net/minecraft/world/entity/monster/Phantom.getPhantomSize:()I
7: ireturn
```

## getSpawningEntity()Ljava/util/UUID;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPhantom`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPhantom.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Phantom.getSpawningEntity()Ljava/util/UUID;` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Phantom;
4: invokevirtual #49                 // Method net/minecraft/world/entity/monster/Phantom.getSpawningEntity:()Ljava/util/UUID;
7: areturn
```

## setAnchorLocation(Lorg/bukkit/Location;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPhantom`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPhantom.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #79                 // String location cannot be null
11: invokestatic  #85                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Phantom;
18: aload_1
19: invokestatic  #89                 // Method io/papermc/paper/util/MCUtil.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
22: putfield      #64                 // Field net/minecraft/world/entity/monster/Phantom.anchorPoint:Lnet/minecraft/core/BlockPos;
25: return
```

## setShouldBurnInDay(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPhantom`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPhantom.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Phantom.setShouldBurnInDay(Z)V` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Phantom;
4: iload_1
5: invokevirtual #57                 // Method net/minecraft/world/entity/monster/Phantom.setShouldBurnInDay:(Z)V
8: return
```

## setSize(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPhantom`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPhantom.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Phantom.setPhantomSize(I)V` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Phantom;
4: iload_1
5: invokevirtual #39                 // Method net/minecraft/world/entity/monster/Phantom.setPhantomSize:(I)V
8: return
```

## shouldBurnInDay()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPhantom`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPhantom.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Phantom.shouldBurnInDay()Z` — 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Phantom;
4: invokevirtual #53                 // Method net/minecraft/world/entity/monster/Phantom.shouldBurnInDay:()Z
7: ireturn
```

