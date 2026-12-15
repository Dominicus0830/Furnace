# org.bukkit.entity.EnderDragon

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDeathAnimationTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderDragon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderDragon.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;
4: getfield      #161                // Field net/minecraft/world/entity/boss/enderdragon/EnderDragon.dragonDeathTime:I
7: ireturn
```

## getDragonBattle()Lorg/bukkit/boss/DragonBattle;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderDragon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderDragon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EnderDragon.getDragonFight()Lnet/minecraft/world/level/dimension/end/EndDragonFight;` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;
4: invokevirtual #151                // Method net/minecraft/world/entity/boss/enderdragon/EnderDragon.getDragonFight:()Lnet/minecraft/world/level/dimension/end/EndDragonFight;
7: ifnull        27
10: new           #153                // class org/bukkit/craftbukkit/boss/CraftDragonBattle
13: dup
14: aload_0
15: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;
18: invokevirtual #151                // Method net/minecraft/world/entity/boss/enderdragon/EnderDragon.getDragonFight:()Lnet/minecraft/world/level/dimension/end/EndDragonFight;
21: invokespecial #156                // Method org/bukkit/craftbukkit/boss/CraftDragonBattle."<init>":(Lnet/minecraft/world/level/dimension/end/EndDragonFight;)V
24: goto          28
27: aconst_null
28: areturn
```

## getPhase()Lorg/bukkit/entity/EnderDragon$Phase;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderDragon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderDragon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EnderDragon.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.get(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;` — 구현

```
0: invokestatic  #81                 // Method org/bukkit/entity/EnderDragon$Phase.values:()[Lorg/bukkit/entity/EnderDragon$Phase;
3: aload_0
4: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;
7: invokevirtual #85                 // Method net/minecraft/world/entity/boss/enderdragon/EnderDragon.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
10: getstatic     #89                 // Field net/minecraft/world/entity/boss/enderdragon/EnderDragon.DATA_PHASE:Lnet/minecraft/network/syncher/EntityDataAccessor;
13: invokevirtual #95                 // Method net/minecraft/network/syncher/SynchedEntityData.get:(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;
16: checkcast     #97                 // class java/lang/Integer
19: invokevirtual #101                // Method java/lang/Integer.intValue:()I
22: aaload
23: areturn
```

## getPodium()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderDragon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderDragon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EnderDragon.getPodium()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/core/BlockPos.getX()I` — 구현
  - `net/minecraft/core/BlockPos.getY()I` — 구현
  - `net/minecraft/core/BlockPos.getZ()I` — 구현

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;
4: invokevirtual #166                // Method net/minecraft/world/entity/boss/enderdragon/EnderDragon.getPodium:()Lnet/minecraft/core/BlockPos;
7: astore_1
8: new           #168                // class org/bukkit/Location
11: dup
12: aload_0
13: invokevirtual #172                // Method getWorld:()Lorg/bukkit/World;
16: aload_1
17: invokevirtual #177                // Method net/minecraft/core/BlockPos.getX:()I
20: i2d
21: aload_1
22: invokevirtual #180                // Method net/minecraft/core/BlockPos.getY:()I
25: i2d
26: aload_1
27: invokevirtual #183                // Method net/minecraft/core/BlockPos.getZ:()I
30: i2d
31: invokespecial #186                // Method org/bukkit/Location."<init>":(Lorg/bukkit/World;DDD)V
34: areturn
```

## setPhase(Lorg/bukkit/entity/EnderDragon$Phase;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderDragon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderDragon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EnderDragon.getPhaseManager()Lnet/minecraft/world/entity/boss/enderdragon/phases/EnderDragonPhaseManager;` — 없음
  - `net/minecraft/world/entity/boss/enderdragon/phases/EnderDragonPhaseManager.setPhase(Lnet/minecraft/world/entity/boss/enderdragon/phases/EnderDragonPhase;)V` — 클래스 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;
4: invokevirtual #107                // Method net/minecraft/world/entity/boss/enderdragon/EnderDragon.getPhaseManager:()Lnet/minecraft/world/entity/boss/enderdragon/phases/EnderDragonPhaseManager;
7: aload_1
8: invokestatic  #111                // Method getMinecraftPhase:(Lorg/bukkit/entity/EnderDragon$Phase;)Lnet/minecraft/world/entity/boss/enderdragon/phases/EnderDragonPhase;
11: invokevirtual #116                // Method net/minecraft/world/entity/boss/enderdragon/phases/EnderDragonPhaseManager.setPhase:(Lnet/minecraft/world/entity/boss/enderdragon/phases/EnderDragonPhase;)V
14: return
```

## setPodium(Lorg/bukkit/Location;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderDragon`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderDragon.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/boss/enderdragon/EnderDragon.setPodium(Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_1
1: ifnonnull     15
4: aload_0
5: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;
8: aconst_null
9: invokevirtual #193                // Method net/minecraft/world/entity/boss/enderdragon/EnderDragon.setPodium:(Lnet/minecraft/core/BlockPos;)V
12: goto          59
15: aload_1
16: invokevirtual #194                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
19: ifnull        38
22: aload_1
23: invokevirtual #194                // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
26: aload_0
27: invokevirtual #172                // Method getWorld:()Lorg/bukkit/World;
30: invokeinterface #200,  2          // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
35: ifeq          42
38: iconst_1
39: goto          43
42: iconst_0
43: ldc           #202                // String You cannot set a podium in a different world to where the dragon is
45: invokestatic  #208                // Method org/apache/commons/lang/Validate.isTrue:(ZLjava/lang/String;)V
48: aload_0
49: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;
52: aload_1
53: invokestatic  #214                // Method io/papermc/paper/util/MCUtil.toBlockPos:(Lio/papermc/paper/math/Position;)Lnet/minecraft/core/BlockPos;
56: invokevirtual #193                // Method net/minecraft/world/entity/boss/enderdragon/EnderDragon.setPodium:(Lnet/minecraft/core/BlockPos;)V
59: return
```

