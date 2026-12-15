# org.bukkit.entity.minecart.ExplosiveMinecart

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## explode()V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartTNT`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartTNT.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartTNT.getDeltaMovement()Lnet/minecraft/world/phys/Vec3;` — 없음
  - `net/minecraft/world/phys/Vec3.horizontalDistanceSqr()D` — 구현
  - `net/minecraft/world/entity/vehicle/MinecartTNT.explode(D)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartTNT;
4: aload_0
5: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartTNT;
8: invokevirtual #51                 // Method net/minecraft/world/entity/vehicle/MinecartTNT.getDeltaMovement:()Lnet/minecraft/world/phys/Vec3;
11: invokevirtual #57                 // Method net/minecraft/world/phys/Vec3.horizontalDistanceSqr:()D
14: invokevirtual #60                 // Method net/minecraft/world/entity/vehicle/MinecartTNT.explode:(D)V
17: return
```

## explode(D)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartTNT`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartTNT.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartTNT.explode(D)V` — 없음

```
0: dconst_0
1: dload_1
2: dcmpg
3: ifgt          18
6: dload_1
7: ldc2_w        #61                 // double 5.0d
10: dcmpg
11: ifgt          18
14: iconst_1
15: goto          19
18: iconst_0
19: ldc           #64                 // String Power must be in range [0, 5] (got %s)
21: dload_1
22: invokestatic  #70                 // Method java/lang/Double.valueOf:(D)Ljava/lang/Double;
25: invokestatic  #76                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
28: aload_0
29: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartTNT;
32: dload_1
33: invokevirtual #60                 // Method net/minecraft/world/entity/vehicle/MinecartTNT.explode:(D)V
36: return
```

## getFuseTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartTNT`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartTNT.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartTNT.getFuse()I` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartTNT;
4: invokevirtual #36                 // Method net/minecraft/world/entity/vehicle/MinecartTNT.getFuse:()I
7: ireturn
```

## ignite()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartTNT`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartTNT.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartTNT.primeFuse()V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartTNT;
4: invokevirtual #41                 // Method net/minecraft/world/entity/vehicle/MinecartTNT.primeFuse:()V
7: return
```

## isIgnited()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartTNT`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartTNT.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/vehicle/MinecartTNT.isPrimed()Z` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartTNT;
4: invokevirtual #46                 // Method net/minecraft/world/entity/vehicle/MinecartTNT.isPrimed:()Z
7: ireturn
```

## setFuseTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartTNT`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartTNT.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartTNT;
4: iload_1
5: putfield      #30                 // Field net/minecraft/world/entity/vehicle/MinecartTNT.fuse:I
8: return
```

