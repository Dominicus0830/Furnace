# org.bukkit.entity.FishHook

빠진 추상 멤버 31개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getApplyLure()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #152                // Field net/minecraft/world/entity/projectile/FishingHook.applyLure:Z
7: ireturn
```

## getBiteChance()D

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FishingHook.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/entity/projectile/FishingHook.position()Lnet/minecraft/world/phys/Vec3;` — 없음
  - `net/minecraft/core/BlockPos.containing(Lnet/minecraft/core/Position;)Lnet/minecraft/core/BlockPos;` — 구현
  - `net/minecraft/core/BlockPos.offset(III)Lnet/minecraft/core/BlockPos;` — 구현
  - `net/minecraft/world/level/Level.isRainingAt(Lnet/minecraft/core/BlockPos;)Z` — 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: astore_1
5: aload_0
6: getfield      #26                 // Field biteChance:D
9: ldc2_w        #23                 // double -1.0d
12: dcmpl
13: ifne          47
16: aload_1
17: invokevirtual #159                // Method net/minecraft/world/entity/projectile/FishingHook.level:()Lnet/minecraft/world/level/Level;
20: aload_1
21: invokevirtual #163                // Method net/minecraft/world/entity/projectile/FishingHook.position:()Lnet/minecraft/world/phys/Vec3;
24: invokestatic  #169                // Method net/minecraft/core/BlockPos.containing:(Lnet/minecraft/core/Position;)Lnet/minecraft/core/BlockPos;
27: iconst_0
28: iconst_1
29: iconst_0
30: invokevirtual #173                // Method net/minecraft/core/BlockPos.offset:(III)Lnet/minecraft/core/BlockPos;
33: invokevirtual #179                // Method net/minecraft/world/level/Level.isRainingAt:(Lnet/minecraft/core/BlockPos;)Z
36: ifeq          43
39: ldc2_w        #180                // double 0.0033333333333333335d
42: dreturn
43: ldc2_w        #182                // double 0.002d
46: dreturn
47: aload_0
48: getfield      #26                 // Field biteChance:D
51: dreturn
```

## getHookedEntity()Lorg/bukkit/entity/Entity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #204                // Field net/minecraft/world/entity/projectile/FishingHook.hookedIn:Lnet/minecraft/world/entity/Entity;
7: astore_1
8: aload_1
9: ifnull        19
12: aload_1
13: invokevirtual #210                // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
16: goto          20
19: aconst_null
20: areturn
```

## getMaxLureAngle()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #128                // Field net/minecraft/world/entity/projectile/FishingHook.maxLureAngle:F
7: freturn
```

## getMaxLureTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #95                 // Field net/minecraft/world/entity/projectile/FishingHook.maxLureTime:I
7: ireturn
```

## getMaxWaitTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #68                 // Field net/minecraft/world/entity/projectile/FishingHook.maxWaitTime:I
7: ireturn
```

## getMinLureAngle()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #109                // Field net/minecraft/world/entity/projectile/FishingHook.minLureAngle:F
7: freturn
```

## getMinLureTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #86                 // Field net/minecraft/world/entity/projectile/FishingHook.minLureTime:I
7: ireturn
```

## getMinWaitTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #51                 // Field net/minecraft/world/entity/projectile/FishingHook.minWaitTime:I
7: ireturn
```

## getState()Lorg/bukkit/entity/FishHook$HookState;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FishingHook$FishHookState.ordinal()I` — 없음

```
0: invokestatic  #254                // Method org/bukkit/entity/FishHook$HookState.values:()[Lorg/bukkit/entity/FishHook$HookState;
3: aload_0
4: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
7: getfield      #258                // Field net/minecraft/world/entity/projectile/FishingHook.currentState:Lnet/minecraft/world/entity/projectile/FishingHook$FishHookState;
10: invokevirtual #261                // Method net/minecraft/world/entity/projectile/FishingHook$FishHookState.ordinal:()I
13: aaload
14: areturn
```

## getTimeUntilBite()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #270                // Field net/minecraft/world/entity/projectile/FishingHook.timeUntilHooked:I
7: ireturn
```

## getWaitTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #265                // Field net/minecraft/world/entity/projectile/FishingHook.timeUntilLured:I
7: ireturn
```

## isInOpenWater()Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FishingHook.blockPosition()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/world/entity/projectile/FishingHook.calculateOpenWater(Lnet/minecraft/core/BlockPos;)Z` — 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #192                // Field net/minecraft/world/entity/projectile/FishingHook.outOfWaterTime:I
7: bipush        10
9: if_icmpge     33
12: aload_0
13: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
16: aload_0
17: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
20: invokevirtual #196                // Method net/minecraft/world/entity/projectile/FishingHook.blockPosition:()Lnet/minecraft/core/BlockPos;
23: invokevirtual #199                // Method net/minecraft/world/entity/projectile/FishingHook.calculateOpenWater:(Lnet/minecraft/core/BlockPos;)Z
26: ifeq          33
29: iconst_1
30: goto          34
33: iconst_0
34: ireturn
```

## isRainInfluenced()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #147                // Field net/minecraft/world/entity/projectile/FishingHook.rainInfluenced:Z
7: ireturn
```

## isSkyInfluenced()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: getfield      #141                // Field net/minecraft/world/entity/projectile/FishingHook.skyInfluenced:Z
7: ireturn
```

## pullHookedEntity()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FishingHook.pullEntity(Lnet/minecraft/world/entity/Entity;)V` — 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: astore_1
5: aload_1
6: getfield      #204                // Field net/minecraft/world/entity/projectile/FishingHook.hookedIn:Lnet/minecraft/world/entity/Entity;
9: ifnonnull     14
12: iconst_0
13: ireturn
14: aload_1
15: aload_1
16: getfield      #204                // Field net/minecraft/world/entity/projectile/FishingHook.hookedIn:Lnet/minecraft/world/entity/Entity;
19: invokevirtual #248                // Method net/minecraft/world/entity/projectile/FishingHook.pullEntity:(Lnet/minecraft/world/entity/Entity;)V
22: iconst_1
23: ireturn
```

## resetFishingState()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FishingHook.resetTimeUntilLured()V` — 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: astore_1
5: aload_1
6: invokevirtual #295                // Method net/minecraft/world/entity/projectile/FishingHook.resetTimeUntilLured:()V
9: aload_1
10: iconst_0
11: putfield      #270                // Field net/minecraft/world/entity/projectile/FishingHook.timeUntilHooked:I
14: return
```

## setApplyLure(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: iload_1
5: putfield      #152                // Field net/minecraft/world/entity/projectile/FishingHook.applyLure:Z
8: return
```

## setHookedEntity(Lorg/bukkit/entity/Entity;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FishingHook.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/world/entity/Entity.getId()I` — 구현
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: astore_2
5: aload_2
6: aload_1
7: ifnull        20
10: aload_1
11: checkcast     #36                 // class org/bukkit/craftbukkit/entity/CraftEntity
14: invokevirtual #218                // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
17: goto          21
20: aconst_null
21: putfield      #204                // Field net/minecraft/world/entity/projectile/FishingHook.hookedIn:Lnet/minecraft/world/entity/Entity;
24: aload_2
25: invokevirtual #222                // Method net/minecraft/world/entity/projectile/FishingHook.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
28: getstatic     #226                // Field net/minecraft/world/entity/projectile/FishingHook.DATA_HOOKED_ENTITY:Lnet/minecraft/network/syncher/EntityDataAccessor;
31: aload_2
32: getfield      #204                // Field net/minecraft/world/entity/projectile/FishingHook.hookedIn:Lnet/minecraft/world/entity/Entity;
35: ifnull        50
38: aload_2
39: getfield      #204                // Field net/minecraft/world/entity/projectile/FishingHook.hookedIn:Lnet/minecraft/world/entity/Entity;
42: invokevirtual #229                // Method net/minecraft/world/entity/Entity.getId:()I
45: iconst_1
46: iadd
47: goto          51
50: iconst_0
51: invokestatic  #238                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
54: invokevirtual #242                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
57: return
```

## setLureAngle(FF)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: fload_1
1: fload_2
2: fcmpg
3: ifgt          10
6: iconst_1
7: goto          11
10: iconst_0
11: ldc           #135                // String The minimum lure (%s) angle should be less than the maximum lure angle (%s)
13: fload_1
14: invokestatic  #122                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
17: fload_2
18: invokestatic  #122                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
21: invokestatic  #125                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V
24: aload_0
25: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
28: fload_1
29: putfield      #109                // Field net/minecraft/world/entity/projectile/FishingHook.minLureAngle:F
32: aload_0
33: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
36: fload_2
37: putfield      #128                // Field net/minecraft/world/entity/projectile/FishingHook.maxLureAngle:F
40: return
```

## setLureTime(II)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          17
4: iload_2
5: iflt          17
8: iload_1
9: iload_2
10: if_icmpgt     17
13: iconst_1
14: goto          18
17: iconst_0
18: ldc           #103                // String The minimum/maximum lure time should be higher than or equal to 0 and the minimum wait time.
20: invokestatic  #80                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
23: aload_0
24: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
27: iload_1
28: putfield      #86                 // Field net/minecraft/world/entity/projectile/FishingHook.minLureTime:I
31: aload_0
32: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
35: iload_2
36: putfield      #95                 // Field net/minecraft/world/entity/projectile/FishingHook.maxLureTime:I
39: return
```

## setMaxLureAngle(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: fload_1
1: aload_0
2: invokevirtual #131                // Method getMinLureAngle:()F
5: fcmpl
6: iflt          13
9: iconst_1
10: goto          14
13: iconst_0
14: ldc           #116                // String The minimum lure angle (%s) should be less than %s (the maximum lure angle)
16: fload_1
17: invokestatic  #122                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
20: aload_0
21: invokevirtual #131                // Method getMinLureAngle:()F
24: invokestatic  #122                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
27: invokestatic  #125                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V
30: aload_0
31: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
34: fload_1
35: putfield      #128                // Field net/minecraft/world/entity/projectile/FishingHook.maxLureAngle:F
38: return
```

## setMaxLureTime(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          16
4: iload_1
5: aload_0
6: invokevirtual #98                 // Method getMinLureTime:()I
9: if_icmplt     16
12: iconst_1
13: goto          17
16: iconst_0
17: ldc           #100                // String The maximum lure time (%s) should be higher than or equal to 0 and %s (the minimum wait time)
19: iload_1
20: aload_0
21: invokevirtual #98                 // Method getMinLureTime:()I
24: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;II)V
27: aload_0
28: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
31: iload_1
32: putfield      #95                 // Field net/minecraft/world/entity/projectile/FishingHook.maxLureTime:I
35: return
```

## setMaxWaitTime(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          16
4: iload_1
5: aload_0
6: invokevirtual #71                 // Method getMinWaitTime:()I
9: if_icmplt     16
12: iconst_1
13: goto          17
16: iconst_0
17: ldc           #73                 // String The maximum wait time should be between %s and %s (the minimum wait time)
19: iconst_0
20: aload_0
21: invokevirtual #71                 // Method getMinWaitTime:()I
24: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;II)V
27: aload_0
28: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
31: astore_2
32: aload_2
33: iload_1
34: putfield      #68                 // Field net/minecraft/world/entity/projectile/FishingHook.maxWaitTime:I
37: return
```

## setMinLureAngle(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: fload_1
1: aload_0
2: invokevirtual #114                // Method getMaxLureAngle:()F
5: fcmpg
6: ifgt          13
9: iconst_1
10: goto          14
13: iconst_0
14: ldc           #116                // String The minimum lure angle (%s) should be less than %s (the maximum lure angle)
16: fload_1
17: invokestatic  #122                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
20: aload_0
21: invokevirtual #114                // Method getMaxLureAngle:()F
24: invokestatic  #122                // Method java/lang/Float.valueOf:(F)Ljava/lang/Float;
27: invokestatic  #125                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;)V
30: aload_0
31: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
34: fload_1
35: putfield      #109                // Field net/minecraft/world/entity/projectile/FishingHook.minLureAngle:F
38: return
```

## setMinLureTime(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          16
4: iload_1
5: aload_0
6: invokevirtual #90                 // Method getMaxLureTime:()I
9: if_icmpgt     16
12: iconst_1
13: goto          17
16: iconst_0
17: ldc           #92                 // String The minimum lure time (%s) should be between 0 and %s (the maximum wait time)
19: iload_1
20: aload_0
21: invokevirtual #90                 // Method getMaxLureTime:()I
24: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;II)V
27: aload_0
28: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
31: iload_1
32: putfield      #86                 // Field net/minecraft/world/entity/projectile/FishingHook.minLureTime:I
35: return
```

## setMinWaitTime(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          16
4: iload_1
5: aload_0
6: invokevirtual #56                 // Method getMaxWaitTime:()I
9: if_icmpgt     16
12: iconst_1
13: goto          17
16: iconst_0
17: ldc           #58                 // String The minimum wait time should be between %s and %s (the maximum wait time)
19: iconst_0
20: aload_0
21: invokevirtual #56                 // Method getMaxWaitTime:()I
24: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;II)V
27: aload_0
28: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
31: astore_2
32: aload_2
33: iload_1
34: putfield      #51                 // Field net/minecraft/world/entity/projectile/FishingHook.minWaitTime:I
37: return
```

## setRainInfluenced(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: iload_1
5: putfield      #147                // Field net/minecraft/world/entity/projectile/FishingHook.rainInfluenced:Z
8: return
```

## setSkyInfluenced(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: iload_1
5: putfield      #141                // Field net/minecraft/world/entity/projectile/FishingHook.skyInfluenced:Z
8: return
```

## setWaitTime(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
4: iload_1
5: putfield      #265                // Field net/minecraft/world/entity/projectile/FishingHook.timeUntilLured:I
8: return
```

## setWaitTime(II)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFishHook`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFishHook.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          17
4: iload_2
5: iflt          17
8: iload_1
9: iload_2
10: if_icmpgt     17
13: iconst_1
14: goto          18
17: iconst_0
18: ldc           #77                 // String The minimum/maximum wait time should be higher than or equal to 0 and the minimum wait time
20: invokestatic  #80                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
23: aload_0
24: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
27: iload_1
28: putfield      #51                 // Field net/minecraft/world/entity/projectile/FishingHook.minWaitTime:I
31: aload_0
32: invokevirtual #47                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FishingHook;
35: iload_2
36: putfield      #68                 // Field net/minecraft/world/entity/projectile/FishingHook.maxWaitTime:I
39: return
```

