# org.bukkit.entity.Item

빠진 추상 멤버 14개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## canMobPickup()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: getfield      #96                 // Field net/minecraft/world/entity/item/ItemEntity.canMobPickup:Z
7: ireturn
```

## canPlayerPickup()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: getfield      #66                 // Field net/minecraft/world/entity/item/ItemEntity.pickupDelay:I
7: sipush        32767
10: if_icmpeq     17
13: iconst_1
14: goto          18
17: iconst_0
18: ireturn
```

## getHealth()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: getfield      #123                // Field net/minecraft/world/entity/item/ItemEntity.health:I
7: ireturn
```

## getOwner()Ljava/util/UUID;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: getfield      #150                // Field net/minecraft/world/entity/item/ItemEntity.target:Ljava/util/UUID;
7: areturn
```

## getThrower()Ljava/util/UUID;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: getfield      #154                // Field net/minecraft/world/entity/item/ItemEntity.thrower:Ljava/util/UUID;
7: areturn
```

## isUnlimitedLifetime()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: getfield      #80                 // Field net/minecraft/world/entity/item/ItemEntity.age:I
7: sipush        -32768
10: if_icmpne     17
13: iconst_1
14: goto          18
17: iconst_0
18: ireturn
```

## setCanMobPickup(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: iload_1
5: putfield      #96                 // Field net/minecraft/world/entity/item/ItemEntity.canMobPickup:Z
8: return
```

## setCanPlayerPickup(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: iload_1
5: ifeq          12
8: iconst_0
9: goto          15
12: sipush        32767
15: putfield      #66                 // Field net/minecraft/world/entity/item/ItemEntity.pickupDelay:I
18: return
```

## setHealth(I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/item/ItemEntity.getItem()Lnet/minecraft/world/item/ItemStack;` — 구현
  - `net/minecraft/world/item/ItemStack.onDestroyed(Lnet/minecraft/world/entity/item/ItemEntity;)V` — 없음
  - `net/minecraft/world/entity/item/ItemEntity.discard(Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;)V` — 없음

```
0: iload_1
1: ifgt          31
4: aload_0
5: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
8: invokevirtual #43                 // Method net/minecraft/world/entity/item/ItemEntity.getItem:()Lnet/minecraft/world/item/ItemStack;
11: aload_0
12: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
15: invokevirtual #130                // Method net/minecraft/world/item/ItemStack.onDestroyed:(Lnet/minecraft/world/entity/item/ItemEntity;)V
18: aload_0
19: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
22: getstatic     #134                // Field org/bukkit/event/entity/EntityRemoveEvent$Cause.PLUGIN:Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;
25: invokevirtual #138                // Method net/minecraft/world/entity/item/ItemEntity.discard:(Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;)V
28: goto          39
31: aload_0
32: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
35: iload_1
36: putfield      #123                // Field net/minecraft/world/entity/item/ItemEntity.health:I
39: return
```

## setOwner(Ljava/util/UUID;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/item/ItemEntity.setTarget(Ljava/util/UUID;)V` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: aload_1
5: invokevirtual #143                // Method net/minecraft/world/entity/item/ItemEntity.setTarget:(Ljava/util/UUID;)V
8: return
```

## setThrower(Ljava/util/UUID;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: aload_1
5: putfield      #154                // Field net/minecraft/world/entity/item/ItemEntity.thrower:Ljava/util/UUID;
8: return
```

## setUnlimitedLifetime(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: ifeq          17
4: aload_0
5: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
8: sipush        -32768
11: putfield      #80                 // Field net/minecraft/world/entity/item/ItemEntity.age:I
14: goto          28
17: aload_0
18: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
21: aload_0
22: invokevirtual #83                 // Method getTicksLived:()I
25: putfield      #80                 // Field net/minecraft/world/entity/item/ItemEntity.age:I
28: return
```

## setWillAge(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: iload_1
5: ifeq          12
8: iconst_0
9: goto          15
12: sipush        -32768
15: putfield      #80                 // Field net/minecraft/world/entity/item/ItemEntity.age:I
18: return
```

## willAge()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftItem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftItem.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/item/ItemEntity;
4: getfield      #80                 // Field net/minecraft/world/entity/item/ItemEntity.age:I
7: sipush        -32768
10: if_icmpeq     17
13: iconst_1
14: goto          18
17: iconst_0
18: ireturn
```

