# org.bukkit.entity.Vex

빠진 추상 멤버 13개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getBound()Lorg/bukkit/Location;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Vex.getBoundOrigin()Lnet/minecraft/core/BlockPos;` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: invokevirtual #90                 // Method net/minecraft/world/entity/monster/Vex.getBoundOrigin:()Lnet/minecraft/core/BlockPos;
7: astore_1
8: aload_1
9: ifnonnull     16
12: aconst_null
13: goto          24
16: aload_1
17: aload_0
18: invokevirtual #96                 // Method getWorld:()Lorg/bukkit/World;
21: invokestatic  #102                // Method org/bukkit/craftbukkit/util/CraftLocation.toBukkit:(Lnet/minecraft/core/BlockPos;Lorg/bukkit/World;)Lorg/bukkit/Location;
24: areturn
```

## getLifeTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: getfield      #69                 // Field net/minecraft/world/entity/monster/Vex.limitedLifeTicks:I
7: ireturn
```

## getLimitedLifetimeTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: getfield      #69                 // Field net/minecraft/world/entity/monster/Vex.limitedLifeTicks:I
7: ireturn
```

## getSummoner()Lorg/bukkit/entity/Mob;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Vex.getOwner()Lnet/minecraft/world/entity/Mob;` — 없음
  - `net/minecraft/world/entity/Mob.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: invokevirtual #33                 // Method net/minecraft/world/entity/monster/Vex.getOwner:()Lnet/minecraft/world/entity/Mob;
7: astore_1
8: aload_1
9: ifnull        22
12: aload_1
13: invokevirtual #39                 // Method net/minecraft/world/entity/Mob.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
16: checkcast     #41                 // class org/bukkit/entity/Mob
19: goto          23
22: aconst_null
23: areturn
```

## hasLimitedLife()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: getfield      #61                 // Field net/minecraft/world/entity/monster/Vex.hasLimitedLife:Z
7: ireturn
```

## hasLimitedLifetime()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: getfield      #61                 // Field net/minecraft/world/entity/monster/Vex.hasLimitedLife:Z
7: ireturn
```

## isCharging()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Vex.isCharging()Z` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: invokevirtual #79                 // Method net/minecraft/world/entity/monster/Vex.isCharging:()Z
7: ireturn
```

## setBound(Lorg/bukkit/Location;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Vex.setBoundOrigin(Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_1
1: ifnonnull     15
4: aload_0
5: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
8: aconst_null
9: invokevirtual #112                // Method net/minecraft/world/entity/monster/Vex.setBoundOrigin:(Lnet/minecraft/core/BlockPos;)V
12: goto          44
15: aload_0
16: invokevirtual #96                 // Method getWorld:()Lorg/bukkit/World;
19: aload_1
20: invokevirtual #113                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
23: invokeinterface #119,  2          // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
28: ldc           #121                // String The bound world cannot be different to the entity\'s world.
30: invokestatic  #127                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
33: aload_0
34: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
37: aload_1
38: invokestatic  #131                // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
41: invokevirtual #112                // Method net/minecraft/world/entity/monster/Vex.setBoundOrigin:(Lnet/minecraft/core/BlockPos;)V
44: return
```

## setCharging(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Vex.setIsCharging(Z)V` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: iload_1
5: invokevirtual #83                 // Method net/minecraft/world/entity/monster/Vex.setIsCharging:(Z)V
8: return
```

## setLifeTicks(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Vex.setLimitedLife(I)V` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: iload_1
5: invokevirtual #138                // Method net/minecraft/world/entity/monster/Vex.setLimitedLife:(I)V
8: iload_1
9: ifge          20
12: aload_0
13: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
16: iconst_0
17: putfield      #61                 // Field net/minecraft/world/entity/monster/Vex.hasLimitedLife:Z
20: return
```

## setLimitedLifetime(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: iload_1
5: putfield      #61                 // Field net/minecraft/world/entity/monster/Vex.hasLimitedLife:Z
8: return
```

## setLimitedLifetimeTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: iload_1
5: putfield      #69                 // Field net/minecraft/world/entity/monster/Vex.limitedLifeTicks:I
8: return
```

## setSummoner(Lorg/bukkit/entity/Mob;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVex`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVex.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Vex.setOwner(Lnet/minecraft/world/entity/Mob;)V` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vex;
4: aload_1
5: ifnonnull     12
8: aconst_null
9: goto          19
12: aload_1
13: checkcast     #47                 // class org/bukkit/craftbukkit/entity/CraftMob
16: invokevirtual #49                 // Method org/bukkit/craftbukkit/entity/CraftMob.getHandle:()Lnet/minecraft/world/entity/Mob;
19: invokevirtual #53                 // Method net/minecraft/world/entity/monster/Vex.setOwner:(Lnet/minecraft/world/entity/Mob;)V
22: return
```

