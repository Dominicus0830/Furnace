# org.bukkit.entity.EvokerFangs

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAttackDelay()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEvokerFangs`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEvokerFangs.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EvokerFangs;
4: getfield      #62                 // Field net/minecraft/world/entity/projectile/EvokerFangs.warmupDelayTicks:I
7: ireturn
```

## getOwner()Lorg/bukkit/entity/LivingEntity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEvokerFangs`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEvokerFangs.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/EvokerFangs.getOwner()Lnet/minecraft/world/entity/LivingEntity;` — 없음
  - `net/minecraft/world/entity/LivingEntity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EvokerFangs;
4: invokevirtual #36                 // Method net/minecraft/world/entity/projectile/EvokerFangs.getOwner:()Lnet/minecraft/world/entity/LivingEntity;
7: astore_1
8: aload_1
9: ifnonnull     16
12: aconst_null
13: goto          23
16: aload_1
17: invokevirtual #42                 // Method net/minecraft/world/entity/LivingEntity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
20: checkcast     #44                 // class org/bukkit/entity/LivingEntity
23: areturn
```

## setAttackDelay(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEvokerFangs`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEvokerFangs.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #66                 // String Delay must be positive
11: invokestatic  #72                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EvokerFangs;
18: iload_1
19: putfield      #62                 // Field net/minecraft/world/entity/projectile/EvokerFangs.warmupDelayTicks:I
22: return
```

## setOwner(Lorg/bukkit/entity/LivingEntity;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEvokerFangs`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEvokerFangs.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/EvokerFangs.setOwner(Lnet/minecraft/world/entity/LivingEntity;)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EvokerFangs;
4: aload_1
5: ifnonnull     12
8: aconst_null
9: goto          19
12: aload_1
13: checkcast     #50                 // class org/bukkit/craftbukkit/entity/CraftLivingEntity
16: invokevirtual #52                 // Method org/bukkit/craftbukkit/entity/CraftLivingEntity.getHandle:()Lnet/minecraft/world/entity/LivingEntity;
19: invokevirtual #55                 // Method net/minecraft/world/entity/projectile/EvokerFangs.setOwner:(Lnet/minecraft/world/entity/LivingEntity;)V
22: return
```

