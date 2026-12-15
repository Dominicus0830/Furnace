# org.bukkit.entity.minecart.PoweredMinecart

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getFuel()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartFurnace.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartFurnace;
4: getfield      #35                 // Field net/minecraft/world/entity/vehicle/MinecartFurnace.fuel:I
7: ireturn
```

## getPushX()D

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartFurnace.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartFurnace;
4: getfield      #51                 // Field net/minecraft/world/entity/vehicle/MinecartFurnace.xPush:D
7: dreturn
```

## getPushZ()D

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartFurnace.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartFurnace;
4: getfield      #55                 // Field net/minecraft/world/entity/vehicle/MinecartFurnace.zPush:D
7: dreturn
```

## setFuel(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartFurnace.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #39                 // String ticks cannot be negative
11: invokestatic  #45                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartFurnace;
18: iload_1
19: putfield      #35                 // Field net/minecraft/world/entity/vehicle/MinecartFurnace.fuel:I
22: return
```

## setPushX(D)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartFurnace.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartFurnace;
4: dload_1
5: putfield      #51                 // Field net/minecraft/world/entity/vehicle/MinecartFurnace.xPush:D
8: return
```

## setPushZ(D)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMinecartFurnace`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMinecartFurnace.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #31                 // Method getHandle:()Lnet/minecraft/world/entity/vehicle/MinecartFurnace;
4: dload_1
5: putfield      #55                 // Field net/minecraft/world/entity/vehicle/MinecartFurnace.zPush:D
8: return
```

