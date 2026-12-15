# org.bukkit.entity.EnderSignal

빠진 추상 멤버 9개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDespawnTimer()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
4: getfield      #144                // Field net/minecraft/world/entity/projectile/EyeOfEnder.life:I
7: ireturn
```

## getDropItem()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
4: getfield      #98                 // Field net/minecraft/world/entity/projectile/EyeOfEnder.surviveAfterDeath:Z
7: ireturn
```

## getItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/EyeOfEnder.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
4: invokevirtual #106                // Method net/minecraft/world/entity/projectile/EyeOfEnder.getItem:()Lnet/minecraft/world/item/ItemStack;
7: invokestatic  #112                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## getTargetLocation()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/EyeOfEnder.getYRot()F` — 없음
  - `net/minecraft/world/entity/projectile/EyeOfEnder.getXRot()F` — 없음

```
0: new           #33                 // class org/bukkit/Location
3: dup
4: aload_0
5: invokevirtual #37                 // Method getWorld:()Lorg/bukkit/World;
8: aload_0
9: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
12: getfield      #43                 // Field net/minecraft/world/entity/projectile/EyeOfEnder.tx:D
15: aload_0
16: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
19: getfield      #46                 // Field net/minecraft/world/entity/projectile/EyeOfEnder.ty:D
22: aload_0
23: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
26: getfield      #49                 // Field net/minecraft/world/entity/projectile/EyeOfEnder.tz:D
29: aload_0
30: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
33: invokevirtual #53                 // Method net/minecraft/world/entity/projectile/EyeOfEnder.getYRot:()F
36: aload_0
37: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
40: invokevirtual #56                 // Method net/minecraft/world/entity/projectile/EyeOfEnder.getXRot:()F
43: invokespecial #59                 // Method org/bukkit/Location."<init>":(Lorg/bukkit/World;DDDFF)V
46: areturn
```

## setDespawnTimer(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
4: iload_1
5: putfield      #144                // Field net/minecraft/world/entity/projectile/EyeOfEnder.life:I
8: return
```

## setDropItem(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
4: iload_1
5: putfield      #98                 // Field net/minecraft/world/entity/projectile/EyeOfEnder.surviveAfterDeath:Z
8: return
```

## setItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/Item.getDefaultInstance()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/entity/projectile/EyeOfEnder.setItem(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
4: aload_1
5: ifnull        15
8: aload_1
9: invokestatic  #118                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
12: goto          21
15: getstatic     #124                // Field net/minecraft/world/item/Items.ENDER_EYE:Lnet/minecraft/world/item/Item;
18: invokevirtual #129                // Method net/minecraft/world/item/Item.getDefaultInstance:()Lnet/minecraft/world/item/ItemStack;
21: invokevirtual #136                // Method net/minecraft/world/entity/projectile/EyeOfEnder.setItem:(Lnet/minecraft/world/item/ItemStack;)V
24: return
```

## setTargetLocation(Lorg/bukkit/Location;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iconst_1
3: invokevirtual #64                 // Method setTargetLocation:(Lorg/bukkit/Location;Z)V
6: return
```

## setTargetLocation(Lorg/bukkit/Location;Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEnderSignal`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEnderSignal.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/EyeOfEnder.signalTo(Lnet/minecraft/core/BlockPos;Z)V` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getWorld:()Lorg/bukkit/World;
4: aload_1
5: invokevirtual #67                 // Method org/bukkit/Location.getWorld:()Lorg/bukkit/World;
8: invokeinterface #73,  2           // InterfaceMethod org/bukkit/World.equals:(Ljava/lang/Object;)Z
13: ldc           #75                 // String Cannot target EnderSignal across worlds
15: invokestatic  #81                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
18: aload_0
19: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/EyeOfEnder;
22: aload_1
23: invokestatic  #87                 // Method org/bukkit/craftbukkit/util/CraftLocation.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
26: iload_2
27: invokevirtual #91                 // Method net/minecraft/world/entity/projectile/EyeOfEnder.signalTo:(Lnet/minecraft/core/BlockPos;Z)V
30: return
```

