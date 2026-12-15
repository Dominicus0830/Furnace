# org.bukkit.entity.AbstractHorse

빠진 추상 멤버 17개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getDomestication()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.getTemper()I` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: invokevirtual #55                 // Method net/minecraft/world/entity/animal/horse/AbstractHorse.getTemper:()I
7: ireturn
```

## getInventory()Lorg/bukkit/inventory/AbstractHorseInventory;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.getBodyArmorAccess()Lnet/minecraft/world/Container;` — 없음

```
0: new           #188                // class org/bukkit/craftbukkit/inventory/CraftSaddledInventory
3: dup
4: aload_0
5: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
8: getfield      #192                // Field net/minecraft/world/entity/animal/horse/AbstractHorse.inventory:Lnet/minecraft/world/SimpleContainer;
11: aload_0
12: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
15: invokevirtual #196                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.getBodyArmorAccess:()Lnet/minecraft/world/Container;
18: invokespecial #199                // Method org/bukkit/craftbukkit/inventory/CraftSaddledInventory."<init>":(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;)V
21: areturn
```

## getJumpStrength()D

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.getAttributeValue(Lnet/minecraft/core/Holder;)D` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: getstatic     #99                 // Field net/minecraft/world/entity/ai/attributes/Attributes.JUMP_STRENGTH:Lnet/minecraft/core/Holder;
7: invokevirtual #103                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.getAttributeValue:(Lnet/minecraft/core/Holder;)D
10: dreturn
```

## getMaxDomestication()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.getMaxTemper()I` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: invokevirtual #82                 // Method net/minecraft/world/entity/animal/horse/AbstractHorse.getMaxTemper:()I
7: ireturn
```

## getVariant()Lorg/bukkit/entity/Horse$Variant;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftCamel`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftCamel.java`
- 부르는 NMS 메서드: 없음

```
0: getstatic     #40                 // Field org/bukkit/entity/Horse$Variant.CAMEL:Lorg/bukkit/entity/Horse$Variant;
3: areturn
```

## isEating()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.isMouthOpen()Z` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: invokevirtual #214                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.isMouthOpen:()Z
7: ireturn
```

## isEatingGrass()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.isEating()Z` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: invokevirtual #179                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.isEating:()Z
7: ireturn
```

## isEatingHaystack()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.isEating()Z` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: invokevirtual #179                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.isEating:()Z
7: ireturn
```

## isRearing()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.isStanding()Z` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: invokevirtual #206                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.isStanding:()Z
7: ireturn
```

## setDomestication(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.setTemper(I)V` — 없음

```
0: iload_1
1: iflt          16
4: iload_1
5: aload_0
6: invokevirtual #60                 // Method getMaxDomestication:()I
9: if_icmpgt     16
12: iconst_1
13: goto          17
16: iconst_0
17: ldc           #62                 // String Domestication level (%s) need to be between %s and %s (max domestication)
19: iload_1
20: invokestatic  #68                 // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
23: iconst_0
24: invokestatic  #68                 // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
27: aload_0
28: invokevirtual #60                 // Method getMaxDomestication:()I
31: invokestatic  #68                 // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
34: invokestatic  #74                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V
37: aload_0
38: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
41: iload_1
42: invokevirtual #77                 // Method net/minecraft/world/entity/animal/horse/AbstractHorse.setTemper:(I)V
45: return
```

## setEating(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.setMouthOpen(Z)V` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: iload_1
5: invokevirtual #217                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.setMouthOpen:(Z)V
8: return
```

## setEatingGrass(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.setEating(Z)V` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: iload_1
5: invokevirtual #183                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.setEating:(Z)V
8: return
```

## setEatingHaystack(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.setEating(Z)V` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: iload_1
5: invokevirtual #183                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.setEating:(Z)V
8: return
```

## setJumpStrength(D)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.getAttribute(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;` — 없음
  - `net/minecraft/world/entity/ai/attributes/AttributeInstance.setBaseValue(D)V` — 구현

```
0: dload_1
1: dconst_0
2: dcmpl
3: iflt          10
6: iconst_1
7: goto          11
10: iconst_0
11: ldc           #107                // String Jump strength (%s) cannot be less than zero
13: dload_1
14: invokestatic  #112                // Method java/lang/Double.valueOf:(D)Ljava/lang/Double;
17: invokestatic  #115                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;Ljava/lang/Object;)V
20: aload_0
21: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
24: getstatic     #99                 // Field net/minecraft/world/entity/ai/attributes/Attributes.JUMP_STRENGTH:Lnet/minecraft/core/Holder;
27: invokevirtual #119                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.getAttribute:(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;
30: dload_1
31: invokevirtual #124                // Method net/minecraft/world/entity/ai/attributes/AttributeInstance.setBaseValue:(D)V
34: return
```

## setMaxDomestication(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: ifle          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #85                 // String Max domestication (%s) cannot be zero or less
11: iload_1
12: invokestatic  #88                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/String;I)V
15: aload_0
16: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
19: iload_1
20: putfield      #91                 // Field net/minecraft/world/entity/animal/horse/AbstractHorse.maxDomestication:I
23: return
```

## setRearing(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/AbstractHorse.setForceStanding(Z)V` — 없음

```
0: aload_0
1: invokevirtual #52                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/AbstractHorse;
4: iload_1
5: invokevirtual #210                // Method net/minecraft/world/entity/animal/horse/AbstractHorse.setForceStanding:(Z)V
8: return
```

## setVariant(Lorg/bukkit/entity/Horse$Variant;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAbstractHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAbstractHorse.java`
- 부르는 NMS 메서드: 없음

```
0: new           #41                 // class java/lang/UnsupportedOperationException
3: dup
4: ldc           #43                 // String Not supported.
6: invokespecial #46                 // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
9: athrow
```

