# org.bukkit.entity.Firework

빠진 추상 멤버 19개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## detonate()V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_0
2: invokevirtual #170                // Method getMaxLife:()I
5: iconst_1
6: iadd
7: invokevirtual #172                // Method setLife:(I)Z
10: pop
11: return
```

## getAttachedTo()Lorg/bukkit/entity/LivingEntity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/LivingEntity.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 구현

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: getfield      #119                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.attachedToEntity:Lnet/minecraft/world/entity/LivingEntity;
7: astore_1
8: aload_1
9: ifnull        22
12: aload_1
13: invokevirtual #148                // Method net/minecraft/world/entity/LivingEntity.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
16: checkcast     #113                // class org/bukkit/entity/LivingEntity
19: goto          23
22: aconst_null
23: areturn
```

## getFireworkMeta()Lorg/bukkit/inventory/meta/FireworkMeta;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.get(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;` — 구현

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: invokevirtual #53                 // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
7: getstatic     #57                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.DATA_ID_FIREWORKS_ITEM:Lnet/minecraft/network/syncher/EntityDataAccessor;
10: invokevirtual #63                 // Method net/minecraft/network/syncher/SynchedEntityData.get:(Lnet/minecraft/network/syncher/EntityDataAccessor;)Ljava/lang/Object;
13: checkcast     #65                 // class net/minecraft/world/item/ItemStack
16: getstatic     #69                 // Field org/bukkit/inventory/ItemType.FIREWORK_ROCKET:Lorg/bukkit/inventory/ItemType$Typed;
19: invokestatic  #75                 // Method org/bukkit/craftbukkit/inventory/CraftItemStack.getItemMeta:(Lnet/minecraft/world/item/ItemStack;Lorg/bukkit/inventory/ItemType;)Lorg/bukkit/inventory/meta/ItemMeta;
22: checkcast     #77                 // class org/bukkit/inventory/meta/FireworkMeta
25: areturn
```

## getItem()Lorg/bukkit/inventory/ItemStack;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.getItem()Lnet/minecraft/world/item/ItemStack;` — 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: invokevirtual #199                // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.getItem:()Lnet/minecraft/world/item/ItemStack;
7: invokestatic  #203                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asBukkitCopy:(Lnet/minecraft/world/item/ItemStack;)Lorg/bukkit/inventory/ItemStack;
10: areturn
```

## getLife()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: getfield      #161                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.life:I
7: ireturn
```

## getMaxLife()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: getfield      #94                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.lifetime:I
7: ireturn
```

## getSpawningEntity()Ljava/util/UUID;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: getfield      #194                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.spawningEntity:Ljava/util/UUID;
7: areturn
```

## getTicksFlown()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: getfield      #161                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.life:I
7: ireturn
```

## getTicksToDetonate()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: getfield      #94                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.lifetime:I
7: ireturn
```

## isDetonated()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: getfield      #161                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.life:I
7: aload_0
8: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
11: getfield      #94                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.lifetime:I
14: if_icmple     21
17: iconst_1
18: goto          22
21: iconst_0
22: ireturn
```

## isShotAtAngle()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.isShotAtAngle()Z` — 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: invokevirtual #175                // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.isShotAtAngle:()Z
7: ireturn
```

## setAttachedTo(Lorg/bukkit/entity/LivingEntity;)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #106                // Method isDetonated:()Z
4: ifeq          9
7: iconst_0
8: ireturn
9: aload_0
10: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
13: aload_1
14: ifnull        27
17: aload_1
18: checkcast     #108                // class org/bukkit/craftbukkit/entity/CraftLivingEntity
21: invokevirtual #111                // Method org/bukkit/craftbukkit/entity/CraftLivingEntity.getHandle:()Lnet/minecraft/world/entity/LivingEntity;
24: goto          28
27: aconst_null
28: putfield      #119                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.attachedToEntity:Lnet/minecraft/world/entity/LivingEntity;
31: aload_0
32: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
35: invokevirtual #53                 // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
38: getstatic     #122                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.DATA_ATTACHED_TO_TARGET:Lnet/minecraft/network/syncher/EntityDataAccessor;
41: aload_1
42: ifnull        57
45: aload_1
46: invokeinterface #125,  1          // InterfaceMethod org/bukkit/entity/LivingEntity.getEntityId:()I
51: invokestatic  #131                // Method java/util/OptionalInt.of:(I)Ljava/util/OptionalInt;
54: goto          60
57: invokestatic  #137                // Method java/util/OptionalInt.empty:()Ljava/util/OptionalInt;
60: invokevirtual #141                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
63: iconst_1
64: ireturn
```

## setFireworkMeta(Lorg/bukkit/inventory/meta/FireworkMeta;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.markDirty(Lnet/minecraft/network/syncher/EntityDataAccessor;)V` — 없음

```
0: aload_0
1: aload_1
2: invokevirtual #82                 // Method applyFireworkEffect:(Lorg/bukkit/inventory/meta/FireworkMeta;)V
5: aload_0
6: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
9: bipush        10
11: iconst_1
12: aload_1
13: invokeinterface #86,  1           // InterfaceMethod org/bukkit/inventory/meta/FireworkMeta.getPower:()I
18: iadd
19: imul
20: aload_0
21: getfield      #26                 // Field random:Ljava/util/Random;
24: bipush        6
26: invokevirtual #90                 // Method java/util/Random.nextInt:(I)I
29: iadd
30: aload_0
31: getfield      #26                 // Field random:Ljava/util/Random;
34: bipush        7
36: invokevirtual #90                 // Method java/util/Random.nextInt:(I)I
39: iadd
40: putfield      #94                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.lifetime:I
43: aload_0
44: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
47: invokevirtual #53                 // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
50: getstatic     #57                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.DATA_ID_FIREWORKS_ITEM:Lnet/minecraft/network/syncher/EntityDataAccessor;
53: invokevirtual #98                 // Method net/minecraft/network/syncher/SynchedEntityData.markDirty:(Lnet/minecraft/network/syncher/EntityDataAccessor;)V
56: return
```

## setItem(Lorg/bukkit/inventory/ItemStack;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.getDefaultItem()Lnet/minecraft/world/item/ItemStack;` — 없음
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #207                // Method getFireworkMeta:()Lorg/bukkit/inventory/meta/FireworkMeta;
4: astore_2
5: aload_1
6: ifnonnull     15
9: invokestatic  #210                // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.getDefaultItem:()Lnet/minecraft/world/item/ItemStack;
12: goto          19
15: aload_1
16: invokestatic  #214                // Method org/bukkit/craftbukkit/inventory/CraftItemStack.asNMSCopy:(Lorg/bukkit/inventory/ItemStack;)Lnet/minecraft/world/item/ItemStack;
19: astore_3
20: aload_0
21: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
24: invokevirtual #53                 // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
27: getstatic     #57                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.DATA_ID_FIREWORKS_ITEM:Lnet/minecraft/network/syncher/EntityDataAccessor;
30: aload_3
31: invokevirtual #141                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
34: aload_0
35: aload_2
36: invokevirtual #82                 // Method applyFireworkEffect:(Lorg/bukkit/inventory/meta/FireworkMeta;)V
39: return
```

## setLife(I)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: iflt          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #152                // String ticks must be greater than or equal to 0
11: invokestatic  #158                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #106                // Method isDetonated:()Z
18: ifeq          23
21: iconst_0
22: ireturn
23: aload_0
24: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
27: iload_1
28: putfield      #161                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.life:I
31: iconst_1
32: ireturn
```

## setMaxLife(I)Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: ifle          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #166                // String ticks must be greater than 0
11: invokestatic  #158                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #106                // Method isDetonated:()Z
18: ifeq          23
21: iconst_0
22: ireturn
23: aload_0
24: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
27: iload_1
28: putfield      #94                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.lifetime:I
31: iconst_1
32: ireturn
```

## setShotAtAngle(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData()Lnet/minecraft/network/syncher/SynchedEntityData;` — 없음
  - `net/minecraft/network/syncher/SynchedEntityData.set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V` — 구현

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: invokevirtual #53                 // Method net/minecraft/world/entity/projectile/FireworkRocketEntity.getEntityData:()Lnet/minecraft/network/syncher/SynchedEntityData;
7: getstatic     #180                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.DATA_SHOT_AT_ANGLE:Lnet/minecraft/network/syncher/EntityDataAccessor;
10: iload_1
11: invokestatic  #186                // Method java/lang/Boolean.valueOf:(Z)Ljava/lang/Boolean;
14: invokevirtual #141                // Method net/minecraft/network/syncher/SynchedEntityData.set:(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;)V
17: return
```

## setTicksFlown(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: iload_1
5: putfield      #161                // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.life:I
8: return
```

## setTicksToDetonate(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFirework`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFirework.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #49                 // Method getHandle:()Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;
4: iload_1
5: putfield      #94                 // Field net/minecraft/world/entity/projectile/FireworkRocketEntity.lifetime:I
8: return
```

