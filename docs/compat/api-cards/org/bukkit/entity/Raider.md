# org.bukkit.entity.Raider

빠진 추상 멤버 15개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCelebrationSound()Lorg/bukkit/Sound;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.getCelebrateSound()Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: invokevirtual #153                // Method net/minecraft/world/entity/raid/Raider.getCelebrateSound:()Lnet/minecraft/sounds/SoundEvent;
7: invokestatic  #159                // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
10: areturn
```

## getPatrolTarget()Lorg/bukkit/block/Block;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.getPatrolTarget()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/world/entity/raid/Raider.level()Lnet/minecraft/world/level/Level;` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: invokevirtual #78                 // Method net/minecraft/world/entity/raid/Raider.getPatrolTarget:()Lnet/minecraft/core/BlockPos;
7: ifnonnull     14
10: aconst_null
11: goto          31
14: aload_0
15: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
18: invokevirtual #82                 // Method net/minecraft/world/entity/raid/Raider.level:()Lnet/minecraft/world/level/Level;
21: aload_0
22: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
25: invokevirtual #78                 // Method net/minecraft/world/entity/raid/Raider.getPatrolTarget:()Lnet/minecraft/core/BlockPos;
28: invokestatic  #88                 // Method org/bukkit/craftbukkit/block/CraftBlock.at:(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lorg/bukkit/craftbukkit/block/CraftBlock;
31: areturn
```

## getRaid()Lorg/bukkit/Raid;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.getCurrentRaid()Lnet/minecraft/world/entity/raid/Raid;` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: invokevirtual #53                 // Method net/minecraft/world/entity/raid/Raider.getCurrentRaid:()Lnet/minecraft/world/entity/raid/Raid;
7: ifnonnull     14
10: aconst_null
11: goto          28
14: new           #35                 // class org/bukkit/craftbukkit/CraftRaid
17: dup
18: aload_0
19: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
22: invokevirtual #53                 // Method net/minecraft/world/entity/raid/Raider.getCurrentRaid:()Lnet/minecraft/world/entity/raid/Raid;
25: invokespecial #55                 // Method org/bukkit/craftbukkit/CraftRaid."<init>":(Lnet/minecraft/world/entity/raid/Raid;)V
28: areturn
```

## getTicksOutsideRaid()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.getTicksOutsideRaid()I` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: invokevirtual #141                // Method net/minecraft/world/entity/raid/Raider.getTicksOutsideRaid:()I
7: ireturn
```

## getWave()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.getWave()I` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: invokevirtual #73                 // Method net/minecraft/world/entity/raid/Raider.getWave:()I
7: ireturn
```

## isCanJoinRaid()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.canJoinRaid()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: invokevirtual #127                // Method net/minecraft/world/entity/raid/Raider.canJoinRaid:()Z
7: ireturn
```

## isCelebrating()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.isCelebrating()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: invokevirtual #134                // Method net/minecraft/world/entity/raid/Raider.isCelebrating:()Z
7: ireturn
```

## isPatrolLeader()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.isPatrolLeader()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: invokevirtual #117                // Method net/minecraft/world/entity/raid/Raider.isPatrolLeader:()Z
7: ireturn
```

## setCanJoinRaid(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.setCanJoinRaid(Z)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: iload_1
5: invokevirtual #130                // Method net/minecraft/world/entity/raid/Raider.setCanJoinRaid:(Z)V
8: return
```

## setCelebrating(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.setCelebrating(Z)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: iload_1
5: invokevirtual #137                // Method net/minecraft/world/entity/raid/Raider.setCelebrating:(Z)V
8: return
```

## setPatrolLeader(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.setPatrolLeader(Z)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: iload_1
5: invokevirtual #121                // Method net/minecraft/world/entity/raid/Raider.setPatrolLeader:(Z)V
8: return
```

## setPatrolTarget(Lorg/bukkit/block/Block;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.setPatrolTarget(Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_1
1: ifnonnull     15
4: aload_0
5: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
8: aconst_null
9: invokevirtual #95                 // Method net/minecraft/world/entity/raid/Raider.setPatrolTarget:(Lnet/minecraft/core/BlockPos;)V
12: goto          49
15: aload_1
16: invokeinterface #99,  1           // InterfaceMethod org/bukkit/block/Block.getWorld:()Lorg/bukkit/World;
21: aload_0
22: invokevirtual #100                // Method getWorld:()Lorg/bukkit/World;
25: invokeinterface #106,  2          // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
30: ldc           #108                // String Block must be in same world
32: invokestatic  #65                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
35: aload_0
36: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
39: aload_1
40: checkcast     #84                 // class org/bukkit/craftbukkit/block/CraftBlock
43: invokevirtual #111                // Method org/bukkit/craftbukkit/block/CraftBlock.getPosition:()Lnet/minecraft/core/BlockPos;
46: invokevirtual #95                 // Method net/minecraft/world/entity/raid/Raider.setPatrolTarget:(Lnet/minecraft/core/BlockPos;)V
49: return
```

## setRaid(Lorg/bukkit/Raid;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.setCurrentRaid(Lnet/minecraft/world/entity/raid/Raid;)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
4: aload_1
5: ifnull        18
8: aload_1
9: checkcast     #35                 // class org/bukkit/craftbukkit/CraftRaid
12: invokevirtual #38                 // Method org/bukkit/craftbukkit/CraftRaid.getHandle:()Lnet/minecraft/world/entity/raid/Raid;
15: goto          19
18: aconst_null
19: invokevirtual #46                 // Method net/minecraft/world/entity/raid/Raider.setCurrentRaid:(Lnet/minecraft/world/entity/raid/Raid;)V
22: return
```

## setTicksOutsideRaid(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.setTicksOutsideRaid(I)V` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #144                // String ticks must be >= 0
11: invokestatic  #65                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
18: iload_1
19: invokevirtual #146                // Method net/minecraft/world/entity/raid/Raider.setTicksOutsideRaid:(I)V
22: return
```

## setWave(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRaider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRaider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/raid/Raider.setWave(I)V` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #59                 // String wave must be >= 0
11: invokestatic  #65                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/raid/Raider;
18: iload_1
19: invokevirtual #67                 // Method net/minecraft/world/entity/raid/Raider.setWave:(I)V
22: return
```

