# org.bukkit.entity.Guardian

빠진 추상 멤버 8개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getLaserDuration()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGuardian`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGuardian.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Guardian.getAttackDuration()I` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Guardian;
4: invokevirtual #70                 // Method net/minecraft/world/entity/monster/Guardian.getAttackDuration:()I
7: ireturn
```

## getLaserTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGuardian`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGuardian.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Guardian;
4: getfield      #83                 // Field net/minecraft/world/entity/monster/Guardian.guardianAttackGoal:Lnet/minecraft/world/entity/monster/Guardian$GuardianAttackGoal;
7: astore_1
8: aload_1
9: ifnull        19
12: aload_1
13: getfield      #86                 // Field net/minecraft/world/entity/monster/Guardian$GuardianAttackGoal.attackTime:I
16: goto          21
19: bipush        -10
21: ireturn
```

## hasLaser()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGuardian`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGuardian.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Guardian.hasActiveAttackTarget()Z` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Guardian;
4: invokevirtual #66                 // Method net/minecraft/world/entity/monster/Guardian.hasActiveAttackTarget:()Z
7: ireturn
```

## isElder()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftElderGuardian`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftElderGuardian.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_1
1: ireturn
```

## isMoving()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGuardian`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGuardian.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Guardian.isMoving()Z` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Guardian;
4: invokevirtual #103                // Method net/minecraft/world/entity/monster/Guardian.isMoving:()Z
7: ireturn
```

## setElder(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGuardian`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGuardian.java`
- 부르는 NMS 메서드: 없음

```
0: new           #94                 // class java/lang/UnsupportedOperationException
3: dup
4: ldc           #96                 // String Not supported.
6: invokespecial #99                 // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
9: athrow
```

## setLaser(Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGuardian`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGuardian.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Guardian.setActiveAttackTarget(I)V` — 없음

```
0: iload_1
1: ifeq          31
4: aload_0
5: invokevirtual #53                 // Method getTarget:()Lorg/bukkit/craftbukkit/entity/CraftLivingEntity;
8: astore_2
9: aload_2
10: ifnonnull     15
13: iconst_0
14: ireturn
15: aload_0
16: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Guardian;
19: aload_2
20: invokeinterface #59,  1           // InterfaceMethod org/bukkit/entity/LivingEntity.getEntityId:()I
25: invokevirtual #45                 // Method net/minecraft/world/entity/monster/Guardian.setActiveAttackTarget:(I)V
28: goto          39
31: aload_0
32: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Guardian;
35: iconst_0
36: invokevirtual #45                 // Method net/minecraft/world/entity/monster/Guardian.setActiveAttackTarget:(I)V
39: iconst_1
40: ireturn
```

## setLaserTicks(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGuardian`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGuardian.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: bipush        -10
3: if_icmplt     10
6: iconst_1
7: goto          11
10: iconst_0
11: ldc           #73                 // String ticks must be >= %s. Given %s
13: bipush        -10
15: iload_1
16: invokestatic  #79                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;II)V
19: aload_0
20: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Guardian;
23: getfield      #83                 // Field net/minecraft/world/entity/monster/Guardian.guardianAttackGoal:Lnet/minecraft/world/entity/monster/Guardian$GuardianAttackGoal;
26: astore_2
27: aload_2
28: ifnull        36
31: aload_2
32: iload_1
33: putfield      #86                 // Field net/minecraft/world/entity/monster/Guardian$GuardianAttackGoal.attackTime:I
36: return
```

