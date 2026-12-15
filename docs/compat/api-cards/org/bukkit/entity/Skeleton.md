# org.bukkit.entity.Skeleton

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getConversionTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeleton`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeleton.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #36                 // Method isConverting:()Z
4: ldc           #38                 // String Entity is not converting
6: invokestatic  #44                 // Method com/google/common/base/Preconditions.checkState:(ZLjava/lang/Object;)V
9: aload_0
10: invokevirtual #27                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Skeleton;
13: getfield      #48                 // Field net/minecraft/world/entity/monster/Skeleton.conversionTime:I
16: ireturn
```

## inPowderedSnowTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeleton`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeleton.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #27                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Skeleton;
4: getfield      #93                 // Field net/minecraft/world/entity/monster/Skeleton.inPowderSnowTime:I
7: ireturn
```

## isConverting()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeleton`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeleton.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Skeleton.isFreezeConverting()Z` — 없음

```
0: aload_0
1: invokevirtual #27                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Skeleton;
4: invokevirtual #32                 // Method net/minecraft/world/entity/monster/Skeleton.isFreezeConverting:()Z
7: ireturn
```

## setConversionTime(I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeleton`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeleton.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Skeleton.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현
  - `net/minecraft/world/entity/monster/Skeleton.startFreezeConversion(I)V` — 없음

```
0: iload_1
1: ifge          32
4: aload_0
5: invokevirtual #27                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Skeleton;
8: iconst_m1
9: putfield      #48                 // Field net/minecraft/world/entity/monster/Skeleton.conversionTime:I
12: aload_0
13: invokevirtual #27                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Skeleton;
16: invokevirtual #54                 // Method net/minecraft/world/entity/monster/Skeleton.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
19: getstatic     #58                 // Field net/minecraft/world/entity/monster/Skeleton.DATA_STRAY_CONVERSION_ID:Lnet/minecraft/network/syncher/EntityDataAccessor;
22: iconst_0
23: invokestatic  #64                 // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
26: invokevirtual #70                 // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
29: goto          40
32: aload_0
33: invokevirtual #27                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Skeleton;
36: iload_1
37: invokevirtual #73                 // Method net/minecraft/world/entity/monster/Skeleton.startFreezeConversion:(I)V
40: return
```

