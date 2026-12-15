# org.bukkit.entity.LivingEntity

빠진 추상 멤버 63개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## broadcastSlotBreak(Lorg/bukkit/inventory/EquipmentSlot;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/entity/LivingEntity.entityEventForEquipmentBreak(Lnet/minecraft/world/entity/EquipmentSlot;)B` — 없음
  - `net/minecraft/world/level/Level.broadcastEntityEvent(Lnet/minecraft/world/entity/Entity;B)V` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1179               // Method net/minecraft/world/entity/LivingEntity.level:()Lnet/minecraft/world/level/Level;
7: aload_0
8: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
11: aload_1
12: invokestatic  #1635               // Method org/bukkit/craftbukkit/CraftEquipmentSlot.getNMS:(Lorg/bukkit/inventory/EquipmentSlot;)Lnet/minecraft/world/entity/EquipmentSlot;
15: invokestatic  #1639               // Method net/minecraft/world/entity/LivingEntity.entityEventForEquipmentBreak:(Lnet/minecraft/world/entity/EquipmentSlot;)B
18: invokevirtual #1643               // Method net/minecraft/world/level/Level.broadcastEntityEvent:(Lnet/minecraft/world/entity/Entity;B)V
21: return
```

## broadcastSlotBreak(Lorg/bukkit/inventory/EquipmentSlot;Ljava/util/Collection;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.entityEventForEquipmentBreak(Lnet/minecraft/world/entity/EquipmentSlot;)B` — 없음
  - `net/minecraft/network/protocol/game/ClientboundEntityEventPacket.<init>(Lnet/minecraft/world/entity/Entity;B)V` — 구현

```
0: aload_2
1: invokeinterface #1647,  1         // InterfaceMethod java/util/Collection.isEmpty:()Z
6: ifeq          10
9: return
10: new           #1649               // class net/minecraft/network/protocol/game/ClientboundEntityEventPacket
13: dup
14: aload_0
15: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
18: aload_1
19: invokestatic  #1635               // Method org/bukkit/craftbukkit/CraftEquipmentSlot.getNMS:(Lorg/bukkit/inventory/EquipmentSlot;)Lnet/minecraft/world/entity/EquipmentSlot;
22: invokestatic  #1639               // Method net/minecraft/world/entity/LivingEntity.entityEventForEquipmentBreak:(Lnet/minecraft/world/entity/EquipmentSlot;)B
25: invokespecial #1651               // Method net/minecraft/network/protocol/game/ClientboundEntityEventPacket."<init>":(Lnet/minecraft/world/entity/Entity;B)V
28: astore_3
29: aload_2
30: aload_3
31: invokedynamic #1661,  0           // InvokeDynamic #3:accept:(Lnet/minecraft/network/protocol/game/ClientboundEntityEventPacket;)Ljava/util/function/Consumer;
36: invokeinterface #1665,  2         // InterfaceMethod java/util/Collection.forEach:(Ljava/util/function/Consumer;)V
41: return
```

## canUseEquipmentSlot(Lorg/bukkit/inventory/EquipmentSlot;)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.canUseSlot(Lnet/minecraft/world/entity/EquipmentSlot;)Z` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: aload_1
5: invokestatic  #1635               // Method org/bukkit/craftbukkit/CraftEquipmentSlot.getNMS:(Lorg/bukkit/inventory/EquipmentSlot;)Lnet/minecraft/world/entity/EquipmentSlot;
8: invokevirtual #1724               // Method net/minecraft/world/entity/LivingEntity.canUseSlot:(Lnet/minecraft/world/entity/EquipmentSlot;)Z
11: ireturn
```

## clearActiveItem()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.stopUsingItem()V` — 구현

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1557               // Method net/minecraft/world/entity/LivingEntity.stopUsingItem:()V
7: return
```

## completeUsingActiveItem()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.completeUsingItem()V` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1549               // Method net/minecraft/world/entity/LivingEntity.completeUsingItem:()V
7: return
```

## damageItemStack(Lorg/bukkit/inventory/EquipmentSlot;I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;` — 던짐

```
0: aload_1
1: invokestatic  #1635               // Method org/bukkit/craftbukkit/CraftEquipmentSlot.getNMS:(Lorg/bukkit/inventory/EquipmentSlot;)Lnet/minecraft/world/entity/EquipmentSlot;
4: astore_3
5: aload_0
6: aload_0
7: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
10: aload_3
11: invokevirtual #1685               // Method net/minecraft/world/entity/LivingEntity.getItemBySlot:(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;
14: iload_2
15: aload_3
16: invokevirtual #1676               // Method damageItemStack0:(Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/world/entity/EquipmentSlot;)V
19: return
```

## damageItemStack(Lorg/bukkit/inventory/ItemStack;I)Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현

```
0: aload_1
1: instanceof    #533                // class org/bukkit/craftbukkit/inventory/CraftItemStack
4: ifeq          43
7: aload_1
8: checkcast     #533                // class org/bukkit/craftbukkit/inventory/CraftItemStack
11: astore        4
13: aload         4
15: getfield      #1672               // Field org/bukkit/craftbukkit/inventory/CraftItemStack.handle:Lnet/minecraft/world/item/ItemStack;
18: ifnull        32
21: aload         4
23: getfield      #1672               // Field org/bukkit/craftbukkit/inventory/CraftItemStack.handle:Lnet/minecraft/world/item/ItemStack;
26: invokevirtual #531                // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
29: ifeq          34
32: aload_1
33: areturn
34: aload         4
36: getfield      #1672               // Field org/bukkit/craftbukkit/inventory/CraftItemStack.handle:Lnet/minecraft/world/item/ItemStack;
39: astore_3
40: goto          53
43: aload_1
44: invokestatic  #962                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
47: astore_3
48: aload_3
49: invokestatic  #537                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asCraftMirror:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/craftbukkit/inventory/CraftItemStack;
52: astore_1
53: aload_0
54: aload_3
55: iload_2
56: aconst_null
57: invokevirtual #1676               // Method damageItemStack0:(Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/world/entity/EquipmentSlot;)V
60: aload_1
61: areturn
```

## getActiveItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getUseItem()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/item/ItemStack.asBukkitMirror()Lorg/bukkit/inventory/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #526                // Method net/minecraft/world/entity/LivingEntity.getUseItem:()Lnet/minecraft/world/item/ItemStack;
7: invokevirtual #1553               // Method net/minecraft/world/item/ItemStack.asBukkitMirror:()Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## getActiveItemHand()Lorg/bukkit/inventory/EquipmentSlot;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getUsedItemHand()Lnet/minecraft/world/InteractionHand;` — 구현

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1579               // Method net/minecraft/world/entity/LivingEntity.getUsedItemHand:()Lnet/minecraft/world/InteractionHand;
7: invokestatic  #1585               // Method org/bukkit/craftbukkit/CraftEquipmentSlot.getHand:(Lnet/minecraft/world/InteractionHand;)Lorg/bukkit/inventory/EquipmentSlot;
10: areturn
```

## getActiveItemRemainingTime()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getUseItemRemainingTicks()I` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #545                // Method net/minecraft/world/entity/LivingEntity.getUseItemRemainingTicks:()I
7: ireturn
```

## getActiveItemUsedTime()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getTicksUsingItem()I` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1569               // Method net/minecraft/world/entity/LivingEntity.getTicksUsingItem:()I
7: ireturn
```

## getArrowCooldown()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: getfield      #553                // Field net/minecraft/world/entity/LivingEntity.removeArrowTime:I
7: ireturn
```

## getArrowsInBody()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getArrowCount()I` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #558                // Method net/minecraft/world/entity/LivingEntity.getArrowCount:()I
7: ireturn
```

## getArrowsStuck()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getArrowCount()I` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #558                // Method net/minecraft/world/entity/LivingEntity.getArrowCount:()I
7: ireturn
```

## getBeeStingerCooldown()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: getfield      #590                // Field net/minecraft/world/entity/LivingEntity.removeStingerTime:I
7: ireturn
```

## getBeeStingersInBody()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getStingerCount()I` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #599                // Method net/minecraft/world/entity/LivingEntity.getStingerCount:()I
7: ireturn
```

## getBodyYaw()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getVisualRotationYInDegrees()F` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1713               // Method net/minecraft/world/entity/LivingEntity.getVisualRotationYInDegrees:()F
7: freturn
```

## getCategory()Lorg/bukkit/entity/EntityCategory;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: new           #1490               // class java/lang/UnsupportedOperationException
3: dup
4: ldc_w         #1492               // String Method no longer applicable. Use Tags instead.
7: invokespecial #1493               // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
10: athrow
```

## getCollidableExemptions()Ljava/util/Set;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: getfield      #1366               // Field net/minecraft/world/entity/LivingEntity.collidableExemptions:Ljava/util/Set;
7: areturn
```

## getDeathSound()Lorg/bukkit/Sound;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getDeathSound0()Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1450               // Method net/minecraft/world/entity/LivingEntity.getDeathSound0:()Lnet/minecraft/sounds/SoundEvent;
7: astore_1
8: aload_1
9: ifnull        19
12: aload_1
13: invokestatic  #1439               // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
16: goto          20
19: aconst_null
20: areturn
```

## getDrinkingSound(Lorg/bukkit/inventory/ItemStack;)Lorg/bukkit/Sound;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getDrinkingSound0(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1473               // String itemStack must not be null
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
19: aload_1
20: invokestatic  #962                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
23: invokevirtual #1477               // Method net/minecraft/world/entity/LivingEntity.getDrinkingSound0:(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/sounds/SoundEvent;
26: invokestatic  #1439               // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
29: areturn
```

## getEatingSound(Lorg/bukkit/inventory/ItemStack;)Lorg/bukkit/Sound;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getEatingSound0(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1473               // String itemStack must not be null
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
19: aload_1
20: invokestatic  #962                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
23: invokevirtual #1483               // Method net/minecraft/world/entity/LivingEntity.getEatingSound0:(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/sounds/SoundEvent;
26: invokestatic  #1439               // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
29: areturn
```

## getFallDamageSound(I)Lorg/bukkit/Sound;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getFallDamageSound0(I)Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: iload_1
5: invokevirtual #1456               // Method net/minecraft/world/entity/LivingEntity.getFallDamageSound0:(I)Lnet/minecraft/sounds/SoundEvent;
8: invokestatic  #1439               // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
11: areturn
```

## getFallDamageSoundBig()Lorg/bukkit/Sound;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getFallSounds()Lnet/minecraft/world/entity/LivingEntity$Fallsounds;` — 없음
  - `net/minecraft/world/entity/LivingEntity$Fallsounds.big()Lnet/minecraft/sounds/SoundEvent;` — 클래스 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1462               // Method net/minecraft/world/entity/LivingEntity.getFallSounds:()Lnet/minecraft/world/entity/LivingEntity$Fallsounds;
7: invokevirtual #1469               // Method net/minecraft/world/entity/LivingEntity$Fallsounds.big:()Lnet/minecraft/sounds/SoundEvent;
10: invokestatic  #1439               // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
13: areturn
```

## getFallDamageSoundSmall()Lorg/bukkit/Sound;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getFallSounds()Lnet/minecraft/world/entity/LivingEntity$Fallsounds;` — 없음
  - `net/minecraft/world/entity/LivingEntity$Fallsounds.small()Lnet/minecraft/sounds/SoundEvent;` — 클래스 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1462               // Method net/minecraft/world/entity/LivingEntity.getFallSounds:()Lnet/minecraft/world/entity/LivingEntity$Fallsounds;
7: invokevirtual #1465               // Method net/minecraft/world/entity/LivingEntity$Fallsounds.small:()Lnet/minecraft/sounds/SoundEvent;
10: invokestatic  #1439               // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
13: areturn
```

## getForwardsMovement()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: getfield      #1508               // Field net/minecraft/world/entity/LivingEntity.zza:F
7: freturn
```

## getHurtDirection()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getHurtDir()F` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1618               // Method net/minecraft/world/entity/LivingEntity.getHurtDir:()F
7: freturn
```

## getHurtSound()Lorg/bukkit/Sound;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.damageSources()Lnet/minecraft/world/damagesource/DamageSources;` — 없음
  - `net/minecraft/world/damagesource/DamageSources.generic()Lnet/minecraft/world/damagesource/DamageSource;` — 구현
  - `net/minecraft/world/entity/LivingEntity.getHurtSound0(Lnet/minecraft/world/damagesource/DamageSource;)Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: aload_0
5: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
8: invokevirtual #178                // Method net/minecraft/world/entity/LivingEntity.damageSources:()Lnet/minecraft/world/damagesource/DamageSources;
11: invokevirtual #184                // Method net/minecraft/world/damagesource/DamageSources.generic:()Lnet/minecraft/world/damagesource/DamageSource;
14: invokevirtual #1433               // Method net/minecraft/world/entity/LivingEntity.getHurtSound0:(Lnet/minecraft/world/damagesource/DamageSource;)Lnet/minecraft/sounds/SoundEvent;
17: astore_1
18: aload_1
19: ifnull        29
22: aload_1
23: invokestatic  #1439               // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
26: goto          30
29: aconst_null
30: areturn
```

## getItemInUse()Lorg/bukkit/inventory/ItemStack;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getUseItem()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/item/ItemStack.isEmpty()Z` — 구현

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #526                // Method net/minecraft/world/entity/LivingEntity.getUseItem:()Lnet/minecraft/world/item/ItemStack;
7: astore_1
8: aload_1
9: invokevirtual #531                // Method net/minecraft/world/item/ItemStack.isEmpty:()Z
12: ifeq          19
15: aconst_null
16: goto          23
19: aload_1
20: invokestatic  #537                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asCraftMirror:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/craftbukkit/inventory/CraftItemStack;
23: areturn
```

## getItemInUseTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getUseItemRemainingTicks()I` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #545                // Method net/minecraft/world/entity/LivingEntity.getUseItemRemainingTicks:()I
7: ireturn
```

## getLastTwoTargetBlocks(Ljava/util/Set;I)Ljava/util/List;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: iconst_2
4: invokevirtual #339                // Method getLineOfSight:(Ljava/util/Set;II)Ljava/util/List;
7: areturn
```

## getLineOfSight(Ljava/util/Set;I)Ljava/util/List;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: iconst_0
4: invokevirtual #339                // Method getLineOfSight:(Ljava/util/Set;II)Ljava/util/List;
7: areturn
```

## getMemory(Lorg/bukkit/entity/memory/MemoryKey;)Ljava/lang/Object;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getBrain()Lnet/minecraft/world/entity/ai/Brain;` — 구현
  - `net/minecraft/world/entity/ai/Brain.getMemory(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;)Ljava/util/Optional;` — 구현

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1373               // Method net/minecraft/world/entity/LivingEntity.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
7: aload_1
8: invokestatic  #1379               // Method org/bukkit/craftbukkit/entity/memory/CraftMemoryKey.bukkitToMinecraft:(Lorg/bukkit/entity/memory/MemoryKey;)Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
11: invokevirtual #1384               // Method net/minecraft/world/entity/ai/Brain.getMemory:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;)Ljava/util/Optional;
14: invokedynamic #1403,  0           // InvokeDynamic #2:apply:()Ljava/util/function/Function;
19: invokevirtual #1409               // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
22: aconst_null
23: invokevirtual #1412               // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
26: areturn
```

## getNextArrowRemoval()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: getfield      #553                // Field net/minecraft/world/entity/LivingEntity.removeArrowTime:I
7: ireturn
```

## getNextBeeStingerRemoval()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: getfield      #590                // Field net/minecraft/world/entity/LivingEntity.removeStingerTime:I
7: ireturn
```

## getNoActionTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getNoActionTime()I` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #681                // Method net/minecraft/world/entity/LivingEntity.getNoActionTime:()I
7: ireturn
```

## getSidewaysMovement()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: getfield      #1504               // Field net/minecraft/world/entity/LivingEntity.xxa:F
7: freturn
```

## getTargetBlock(Ljava/util/Set;I)Lorg/bukkit/block/Block;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iload_2
3: iconst_1
4: invokevirtual #339                // Method getLineOfSight:(Ljava/util/Set;II)Ljava/util/List;
7: astore_3
8: aload_3
9: iconst_0
10: invokeinterface #347,  2          // InterfaceMethod java/util/List.get:(I)Ljava/lang/Object;
15: checkcast     #299                // class org/bukkit/block/Block
18: areturn
```

## getTargetEntity(IZ)Lorg/bukkit/entity/Entity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/phys/EntityHitResult.getEntity()Lnet/minecraft/world/entity/Entity;` — 클래스 없음
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: iload_1
2: iload_2
3: invokevirtual #394                // Method rayTraceEntity:(IZ)Lnet/minecraft/world/phys/EntityHitResult;
6: astore_3
7: aload_3
8: ifnonnull     15
11: aconst_null
12: goto          22
15: aload_3
16: invokevirtual #400                // Method net/minecraft/world/phys/EntityHitResult.getEntity:()Lnet/minecraft/world/entity/Entity;
19: invokevirtual #404                // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
22: areturn
```

## getTargetEntityInfo(IZ)Lcom/destroystokyo/paper/entity/TargetEntityInfo;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/phys/EntityHitResult.getEntity()Lnet/minecraft/world/entity/Entity;` — 클래스 없음
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현
  - `net/minecraft/world/phys/EntityHitResult.getLocation()Lnet/minecraft/world/phys/Vec3;` — 클래스 없음

```
0: aload_0
1: iload_1
2: iload_2
3: invokevirtual #394                // Method rayTraceEntity:(IZ)Lnet/minecraft/world/phys/EntityHitResult;
6: astore_3
7: aload_3
8: ifnonnull     15
11: aconst_null
12: goto          57
15: new           #413                // class com/destroystokyo/paper/entity/TargetEntityInfo
18: dup
19: aload_3
20: invokevirtual #400                // Method net/minecraft/world/phys/EntityHitResult.getEntity:()Lnet/minecraft/world/entity/Entity;
23: invokevirtual #404                // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
26: new           #415                // class org/bukkit/util/Vector
29: dup
30: aload_3
31: invokevirtual #419                // Method net/minecraft/world/phys/EntityHitResult.getLocation:()Lnet/minecraft/world/phys/Vec3;
34: getfield      #424                // Field net/minecraft/world/phys/Vec3.x:D
37: aload_3
38: invokevirtual #419                // Method net/minecraft/world/phys/EntityHitResult.getLocation:()Lnet/minecraft/world/phys/Vec3;
41: getfield      #427                // Field net/minecraft/world/phys/Vec3.y:D
44: aload_3
45: invokevirtual #419                // Method net/minecraft/world/phys/EntityHitResult.getLocation:()Lnet/minecraft/world/phys/Vec3;
48: getfield      #430                // Field net/minecraft/world/phys/Vec3.z:D
51: invokespecial #433                // Method org/bukkit/util/Vector."<init>":(DDD)V
54: invokespecial #436                // Method com/destroystokyo/paper/entity/TargetEntityInfo."<init>":(Lorg/bukkit/entity/Entity;Lorg/bukkit/util/Vector;)V
57: areturn
```

## getUpwardsMovement()F

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: getfield      #1512               // Field net/minecraft/world/entity/LivingEntity.yya:F
7: freturn
```

## hasActiveItem()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.isUsingItem()Z` — 구현

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1573               // Method net/minecraft/world/entity/LivingEntity.isUsingItem:()Z
7: ireturn
```

## isLeashed()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: ireturn
```

## isRiptiding()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.isAutoSpinAttack()Z` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1264               // Method net/minecraft/world/entity/LivingEntity.isAutoSpinAttack:()Z
7: ireturn
```

## knockback(DDD)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.knockback(DDD)V` — 없음

```
0: dload_1
1: dconst_0
2: dcmpl
3: ifle          10
6: iconst_1
7: goto          11
10: iconst_0
11: ldc_w         #1625               // String Knockback strength must be > 0
14: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
17: aload_0
18: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
21: dload_1
22: dload_3
23: dload         5
25: invokevirtual #1627               // Method net/minecraft/world/entity/LivingEntity.knockback:(DDD)V
28: return
```

## playPickupItemAnimation(Lorg/bukkit/entity/Item;I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.take(Lnet/minecraft/world/entity/Entity;I)V` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: aload_1
5: checkcast     #1605               // class org/bukkit/craftbukkit/entity/CraftItem
8: invokevirtual #1608               // Method org/bukkit/craftbukkit/entity/CraftItem.getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
11: iload_2
12: invokevirtual #1612               // Method net/minecraft/world/entity/LivingEntity.take:(Lnet/minecraft/world/entity/Entity;I)V
15: return
```

## rayTraceEntities(IZ)Lorg/bukkit/util/RayTraceResult;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/phys/EntityHitResult.getLocation()Lnet/minecraft/world/phys/Vec3;` — 클래스 없음
  - `net/minecraft/world/phys/EntityHitResult.getEntity()Lnet/minecraft/world/entity/Entity;` — 클래스 없음
  - `net/minecraft/world/entity/Entity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: iload_1
2: iload_2
3: invokevirtual #394                // Method rayTraceEntity:(IZ)Lnet/minecraft/world/phys/EntityHitResult;
6: astore_3
7: aload_3
8: ifnonnull     15
11: aconst_null
12: goto          36
15: new           #371                // class org/bukkit/util/RayTraceResult
18: dup
19: aload_3
20: invokevirtual #419                // Method net/minecraft/world/phys/EntityHitResult.getLocation:()Lnet/minecraft/world/phys/Vec3;
23: invokestatic  #444                // Method org/bukkit/craftbukkit/util/CraftVector.toBukkit:(Lnet/minecraft/world/phys/Vec3;)Lorg/bukkit/util/Vector;
26: aload_3
27: invokevirtual #400                // Method net/minecraft/world/phys/EntityHitResult.getEntity:()Lnet/minecraft/world/entity/Entity;
30: invokevirtual #404                // Method net/minecraft/world/entity/Entity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
33: invokespecial #447                // Method org/bukkit/util/RayTraceResult."<init>":(Lorg/bukkit/util/Vector;Lorg/bukkit/entity/Entity;)V
36: areturn
```

## setActiveItemRemainingTime(I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getUseItem()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/item/ItemStack.getUseDuration(Lnet/minecraft/world/entity/LivingEntity;)I` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #684                // String ticks must be >= 0
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: iload_1
16: aload_0
17: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
20: invokevirtual #526                // Method net/minecraft/world/entity/LivingEntity.getUseItem:()Lnet/minecraft/world/item/ItemStack;
23: aload_0
24: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
27: invokevirtual #1563               // Method net/minecraft/world/item/ItemStack.getUseDuration:(Lnet/minecraft/world/entity/LivingEntity;)I
30: if_icmpgt     37
33: iconst_1
34: goto          38
37: iconst_0
38: ldc_w         #1565               // String ticks must be <= item use duration
41: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
44: aload_0
45: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
48: iload_1
49: putfield      #549                // Field net/minecraft/world/entity/LivingEntity.useItemRemaining:I
52: return
```

## setArrowCooldown(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: iload_1
5: putfield      #553                // Field net/minecraft/world/entity/LivingEntity.removeArrowTime:I
8: return
```

## setArrowsInBody(IZ)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현
  - `net/minecraft/world/entity/LivingEntity.setArrowCount(I)V` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #562                // String New arrow amount must be >= 0
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: iload_2
16: ifne          39
19: aload_0
20: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
23: invokevirtual #566                // Method net/minecraft/world/entity/LivingEntity.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
26: getstatic     #570                // Field net/minecraft/world/entity/LivingEntity.DATA_ARROW_COUNT_ID:Lnet/minecraft/network/syncher/EntityDataAccessor;
29: iload_1
30: invokestatic  #575                // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
33: invokevirtual #581                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
36: goto          47
39: aload_0
40: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
43: iload_1
44: invokevirtual #584                // Method net/minecraft/world/entity/LivingEntity.setArrowCount:(I)V
47: return
```

## setArrowsStuck(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.setArrowCount(I)V` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: iload_1
5: invokevirtual #584                // Method net/minecraft/world/entity/LivingEntity.setArrowCount:(I)V
8: return
```

## setBeeStingerCooldown(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: iload_1
5: putfield      #590                // Field net/minecraft/world/entity/LivingEntity.removeStingerTime:I
8: return
```

## setBeeStingersInBody(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.setStingerCount(I)V` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #602                // String New bee stinger amount must be >= 0
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
19: iload_1
20: invokevirtual #605                // Method net/minecraft/world/entity/LivingEntity.setStingerCount:(I)V
23: return
```

## setBodyYaw(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.setYBodyRot(F)V` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: fload_1
5: invokevirtual #1717               // Method net/minecraft/world/entity/LivingEntity.setYBodyRot:(F)V
8: return
```

## setHurtDirection(F)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHumanEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHumanEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #108                // Method getHandle:()Lnet/minecraft/world/entity/player/Player;
4: fload_1
5: putfield      #182                // Field net/minecraft/world/entity/player/Player.hurtDir:F
8: return
```

## setItemInUseTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: iload_1
5: putfield      #549                // Field net/minecraft/world/entity/LivingEntity.useItemRemaining:I
8: return
```

## setLeashHolder(Lorg/bukkit/entity/Entity;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: ireturn
```

## setMemory(Lorg/bukkit/entity/memory/MemoryKey;Ljava/lang/Object;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getBrain()Lnet/minecraft/world/entity/ai/Brain;` — 구현
  - `net/minecraft/world/entity/ai/Brain.setMemory(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: invokevirtual #1373               // Method net/minecraft/world/entity/LivingEntity.getBrain:()Lnet/minecraft/world/entity/ai/Brain;
7: aload_1
8: invokestatic  #1379               // Method org/bukkit/craftbukkit/entity/memory/CraftMemoryKey.bukkitToMinecraft:(Lorg/bukkit/entity/memory/MemoryKey;)Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;
11: aload_2
12: invokestatic  #1421               // Method org/bukkit/craftbukkit/entity/memory/CraftMemoryMapper.toNms:(Ljava/lang/Object;)Ljava/lang/Object;
15: invokevirtual #1424               // Method net/minecraft/world/entity/ai/Brain.setMemory:(Lnet/minecraft/world/entity/ai/memory/MemoryModuleType;Ljava/lang/Object;)V
18: return
```

## setNextArrowRemoval(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #593                // String New amount of ticks before next arrow removal must be >= 0
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
19: iload_1
20: putfield      #553                // Field net/minecraft/world/entity/LivingEntity.removeArrowTime:I
23: return
```

## setNextBeeStingerRemoval(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #608                // String New amount of ticks before next bee stinger removal must be >= 0
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
19: iload_1
20: putfield      #590                // Field net/minecraft/world/entity/LivingEntity.removeStingerTime:I
23: return
```

## setNoActionTicks(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.setNoActionTime(I)V` — 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #684                // String ticks must be >= 0
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: aload_0
16: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
19: iload_1
20: invokevirtual #687                // Method net/minecraft/world/entity/LivingEntity.setNoActionTime:(I)V
23: return
```

## setRiptiding(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.setLivingEntityFlag(IZ)V` — 없음

```
0: aload_0
1: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
4: iconst_4
5: iload_1
6: invokevirtual #1268               // Method net/minecraft/world/entity/LivingEntity.setLivingEntityFlag:(IZ)V
9: return
```

## startUsingItem(Lorg/bukkit/inventory/EquipmentSlot;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLivingEntity`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLivingEntity.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.startUsingItem(Lnet/minecraft/world/InteractionHand;)V` — 구현

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc_w         #1526               // String hand must not be null
12: invokestatic  #211                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
15: getstatic     #1530               // Field org/bukkit/craftbukkit/entity/CraftLivingEntity$1.$SwitchMap$org$bukkit$inventory$EquipmentSlot:[I
18: aload_1
19: invokevirtual #1535               // Method org/bukkit/inventory/EquipmentSlot.ordinal:()I
22: iaload
23: lookupswitch  { // 2
1: 48
2: 61
48: aload_0
49: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
52: getstatic     #1323               // Field net/minecraft/world/InteractionHand.MAIN_HAND:Lnet/minecraft/world/InteractionHand;
55: invokevirtual #1538               // Method net/minecraft/world/entity/LivingEntity.startUsingItem:(Lnet/minecraft/world/InteractionHand;)V
58: goto          85
61: aload_0
62: invokevirtual #90                 // Method getHandle:()Lnet/minecraft/world/entity/LivingEntity;
65: getstatic     #1331               // Field net/minecraft/world/InteractionHand.OFF_HAND:Lnet/minecraft/world/InteractionHand;
68: invokevirtual #1538               // Method net/minecraft/world/entity/LivingEntity.startUsingItem:(Lnet/minecraft/world/InteractionHand;)V
71: goto          85
74: new           #1540               // class java/lang/IllegalArgumentException
77: dup
78: ldc_w         #1542               // String hand may only be HAND or OFF_HAND
81: invokespecial #1543               // Method java/lang/IllegalArgumentException."<init>":(Ljava/lang/String;)V
84: athrow
85: return
```

