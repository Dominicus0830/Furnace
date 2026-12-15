# org.bukkit.entity.AbstractArrow

빠진 추상 멤버 25개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAttachedBlock()Lorg/bukkit/block/Block;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.blockPosition()Lnet/minecraft/core/BlockPos;` — 없음
  - `net/minecraft/core/BlockPos.getX()I` — 구현
  - `net/minecraft/core/BlockPos.getY()I` — 구현
  - `net/minecraft/core/BlockPos.getZ()I` — 구현

```
0: aload_0
1: invokevirtual #96                 // Method isInBlock:()Z
4: ifne          9
7: aconst_null
8: areturn
9: aload_0
10: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
13: invokevirtual #100                // Method net/minecraft/world/entity/projectile/AbstractArrow.blockPosition:()Lnet/minecraft/core/BlockPos;
16: astore_1
17: aload_0
18: invokevirtual #104                // Method getWorld:()Lorg/bukkit/World;
21: aload_1
22: invokevirtual #109                // Method net/minecraft/core/BlockPos.getX:()I
25: aload_1
26: invokevirtual #112                // Method net/minecraft/core/BlockPos.getY:()I
29: aload_1
30: invokevirtual #115                // Method net/minecraft/core/BlockPos.getZ:()I
33: invokeinterface #121,  4          // InterfaceMethod org/bukkit/World.getBlockAt:(III)Lorg/bukkit/block/Block;
38: areturn
```

## getDamage()D

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.getBaseDamage()D` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: invokevirtual #41                 // Method net/minecraft/world/entity/projectile/AbstractArrow.getBaseDamage:()D
7: dreturn
```

## getHitSound()Lorg/bukkit/Sound;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: getfield      #226                // Field net/minecraft/world/entity/projectile/AbstractArrow.soundEvent:Lnet/minecraft/sounds/SoundEvent;
7: invokestatic  #232                // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
10: areturn
```

## getItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: getfield      #168                // Field net/minecraft/world/entity/projectile/AbstractArrow.pickupItemStack:Lnet/minecraft/world/item/ItemStack;
7: invokestatic  #174                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## getItemStack()Lorg/bukkit/inventory/ItemStack;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #266                // Method getItemStack:()Lorg/bukkit/craftbukkit/inventory/CraftItemStack;
4: areturn
```

## getKnockbackStrength()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: ireturn
```

## getLifetimeTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: getfield      #156                // Field net/minecraft/world/entity/projectile/AbstractArrow.life:I
7: ireturn
```

## getPickupStatus()Lorg/bukkit/entity/AbstractArrow$PickupStatus;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow$Pickup.ordinal()I` — 클래스 없음

```
0: invokestatic  #129                // Method org/bukkit/entity/AbstractArrow$PickupStatus.values:()[Lorg/bukkit/entity/AbstractArrow$PickupStatus;
3: aload_0
4: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
7: getfield      #133                // Field net/minecraft/world/entity/projectile/AbstractArrow.pickup:Lnet/minecraft/world/entity/projectile/AbstractArrow$Pickup;
10: invokevirtual #136                // Method net/minecraft/world/entity/projectile/AbstractArrow$Pickup.ordinal:()I
13: aaload
14: areturn
```

## getPierceLevel()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.getPierceLevel()B` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: invokevirtual #66                 // Method net/minecraft/world/entity/projectile/AbstractArrow.getPierceLevel:()B
7: ireturn
```

## getWeapon()Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.getWeaponItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: invokevirtual #189                // Method net/minecraft/world/entity/projectile/AbstractArrow.getWeaponItem:()Lnet/minecraft/world/item/ItemStack;
7: ifnonnull     12
10: aconst_null
11: areturn
12: aload_0
13: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
16: invokevirtual #189                // Method net/minecraft/world/entity/projectile/AbstractArrow.getWeaponItem:()Lnet/minecraft/world/item/ItemStack;
19: invokestatic  #174                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
22: areturn
```

## isCritical()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.isCritArrow()Z` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: invokevirtual #81                 // Method net/minecraft/world/entity/projectile/AbstractArrow.isCritArrow:()Z
7: ireturn
```

## isInBlock()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: getfield      #92                 // Field net/minecraft/world/entity/projectile/AbstractArrow.inGround:Z
7: ireturn
```

## isShotFromCrossbow()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.shotFromCrossbow()Z` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: invokevirtual #161                // Method net/minecraft/world/entity/projectile/AbstractArrow.shotFromCrossbow:()Z
7: ireturn
```

## setCritical(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.setCritArrow(Z)V` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: iload_1
5: invokevirtual #86                 // Method net/minecraft/world/entity/projectile/AbstractArrow.setCritArrow:(Z)V
8: return
```

## setDamage(D)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.setBaseDamage(D)V` — 없음

```
0: dload_1
1: dconst_0
2: dcmpl
3: iflt          10
6: iconst_1
7: goto          11
10: iconst_0
11: ldc           #45                 // String Damage value (%s) must be positive
13: dload_1
14: invokestatic  #51                 // Method java/lang/Double.valueOf:(D)Ljava/lang/Double;
17: invokestatic  #57                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
20: aload_0
21: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
24: dload_1
25: invokevirtual #60                 // Method net/minecraft/world/entity/projectile/AbstractArrow.setBaseDamage:(D)V
28: return
```

## setHitSound(Lorg/bukkit/Sound;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.setSoundEvent(Lnet/minecraft/sounds/SoundEvent;)V` — 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: aload_1
5: invokestatic  #238                // Method org/bukkit/craftbukkit/CraftSound.bukkitToMinecraft:(Lorg/bukkit/Sound;)Lnet/minecraft/sounds/SoundEvent;
8: invokevirtual #242                // Method net/minecraft/world/entity/projectile/AbstractArrow.setSoundEvent:(Lnet/minecraft/sounds/SoundEvent;)V
11: return
```

## setItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #178                // String ItemStack cannot be null
11: invokestatic  #143                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
18: aload_1
19: invokestatic  #182                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
22: putfield      #168                // Field net/minecraft/world/entity/projectile/AbstractArrow.pickupItemStack:Lnet/minecraft/world/item/ItemStack;
25: return
```

## setItemStack(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.setPickupItemStack(Lnet/minecraft/world/item/ItemStack;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #178                // String ItemStack cannot be null
11: invokestatic  #143                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
18: aload_1
19: invokestatic  #182                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
22: invokevirtual #216                // Method net/minecraft/world/entity/projectile/AbstractArrow.setPickupItemStack:(Lnet/minecraft/world/item/ItemStack;)V
25: return
```

## setKnockbackStrength(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: return
```

## setLifetimeTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
4: iload_1
5: putfield      #156                // Field net/minecraft/world/entity/projectile/AbstractArrow.life:I
8: return
```

## setPickupStatus(Lorg/bukkit/entity/AbstractArrow$PickupStatus;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow$Pickup.byOrdinal(I)Lnet/minecraft/world/entity/projectile/AbstractArrow$Pickup;` — 클래스 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #140                // String PickupStatus cannot be null
11: invokestatic  #143                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
18: aload_1
19: invokevirtual #144                // Method org/bukkit/entity/AbstractArrow$PickupStatus.ordinal:()I
22: invokestatic  #148                // Method net/minecraft/world/entity/projectile/AbstractArrow$Pickup.byOrdinal:(I)Lnet/minecraft/world/entity/projectile/AbstractArrow$Pickup;
25: putfield      #133                // Field net/minecraft/world/entity/projectile/AbstractArrow.pickup:Lnet/minecraft/world/entity/projectile/AbstractArrow$Pickup;
28: return
```

## setPierceLevel(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.setPierceLevel(B)V` — 없음

```
0: iconst_0
1: iload_1
2: if_icmpgt     15
5: iload_1
6: bipush        127
8: if_icmpgt     15
11: iconst_1
12: goto          16
15: iconst_0
16: ldc           #69                 // String Pierce level (%s) out of range, expected 0 < level < 127
18: iload_1
19: invokestatic  #72                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;I)V
22: aload_0
23: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
26: iload_1
27: i2b
28: invokevirtual #75                 // Method net/minecraft/world/entity/projectile/AbstractArrow.setPierceLevel:(B)V
31: return
```

## setShooter(Lorg/bukkit/projectiles/ProjectileSource;Z)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/AbstractArrow.setOwner(Lnet/minecraft/world/entity/Entity;Z)V` — 없음

```
0: aload_1
1: instanceof    #195                // class org/bukkit/craftbukkit/entity/CraftEntity
4: ifeq          27
7: aload_1
8: checkcast     #195                // class org/bukkit/craftbukkit/entity/CraftEntity
11: astore_3
12: aload_0
13: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
16: aload_3
17: invokevirtual #249                // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
20: iload_2
21: invokevirtual #253                // Method net/minecraft/world/entity/projectile/AbstractArrow.setOwner:(Lnet/minecraft/world/entity/Entity;Z)V
24: goto          36
27: aload_0
28: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
31: aconst_null
32: iload_2
33: invokevirtual #253                // Method net/minecraft/world/entity/projectile/AbstractArrow.setOwner:(Lnet/minecraft/world/entity/Entity;Z)V
36: aload_0
37: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
40: aload_1
41: putfield      #259                // Field net/minecraft/world/entity/Entity.projectileSource:Lorg/bukkit/projectiles/ProjectileSource;
44: return
```

## setShotFromCrossbow(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: return
```

## setWeapon(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractArrow`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractArrow.java`
- 부르는 NMS 메서드: 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #178                // String ItemStack cannot be null
11: invokestatic  #143                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #38                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/AbstractArrow;
18: aload_1
19: invokestatic  #182                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
22: putfield      #193                // Field net/minecraft/world/entity/projectile/AbstractArrow.firedFromWeapon:Lnet/minecraft/world/item/ItemStack;
25: return
```

