# org.bukkit.entity.Horse

빠진 추상 멤버 7개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getColor()Lorg/bukkit/entity/Horse$Color;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Horse.getVariant()Lnet/minecraft/world/entity/animal/horse/Variant;` — 없음
  - `net/minecraft/world/entity/animal/horse/Variant.getId()I` — 클래스 없음

```
0: invokestatic  #51                 // Method org/bukkit/entity/Horse$Color.values:()[Lorg/bukkit/entity/Horse$Color;
3: aload_0
4: invokevirtual #53                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Horse;
7: invokevirtual #56                 // Method net/minecraft/world/entity/animal/horse/Horse.getVariant:()Lnet/minecraft/world/entity/animal/horse/Variant;
10: invokevirtual #62                 // Method net/minecraft/world/entity/animal/horse/Variant.getId:()I
13: aaload
14: areturn
```

## getInventory()Lorg/bukkit/inventory/HorseInventory;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Horse.getBodyArmorAccess()Lnet/minecraft/world/Container;` — 없음

```
0: new           #124                // class org/bukkit/craftbukkit/inventory/CraftInventoryHorse
3: dup
4: aload_0
5: invokevirtual #53                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Horse;
8: getfield      #130                // Field net/minecraft/world/entity/animal/horse/AbstractHorse.inventory:Lnet/minecraft/world/SimpleContainer;
11: aload_0
12: invokevirtual #53                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Horse;
15: invokevirtual #134                // Method net/minecraft/world/entity/animal/horse/Horse.getBodyArmorAccess:()Lnet/minecraft/world/Container;
18: invokespecial #137                // Method org/bukkit/craftbukkit/inventory/CraftInventoryHorse."<init>":(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;)V
21: areturn
```

## getStyle()Lorg/bukkit/entity/Horse$Style;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Horse.getMarkings()Lnet/minecraft/world/entity/animal/horse/Markings;` — 없음
  - `net/minecraft/world/entity/animal/horse/Markings.getId()I` — 클래스 없음

```
0: invokestatic  #94                 // Method org/bukkit/entity/Horse$Style.values:()[Lorg/bukkit/entity/Horse$Style;
3: aload_0
4: invokevirtual #53                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Horse;
7: invokevirtual #83                 // Method net/minecraft/world/entity/animal/horse/Horse.getMarkings:()Lnet/minecraft/world/entity/animal/horse/Markings;
10: invokevirtual #97                 // Method net/minecraft/world/entity/animal/horse/Markings.getId:()I
13: aaload
14: areturn
```

## isCarryingChest()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHorse.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: ireturn
```

## setCarryingChest(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHorse.java`
- 부르는 NMS 메서드: 없음

```
0: new           #113                // class java/lang/UnsupportedOperationException
3: dup
4: ldc           #115                // String Not supported.
6: invokespecial #118                // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
9: athrow
```

## setColor(Lorg/bukkit/entity/Horse$Color;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Variant.byId(I)Lnet/minecraft/world/entity/animal/horse/Variant;` — 클래스 없음
  - `net/minecraft/world/entity/animal/horse/Horse.getMarkings()Lnet/minecraft/world/entity/animal/horse/Markings;` — 없음
  - `net/minecraft/world/entity/animal/horse/Horse.setVariantAndMarkings(Lnet/minecraft/world/entity/animal/horse/Variant;Lnet/minecraft/world/entity/animal/horse/Markings;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #66                 // String Color cannot be null
11: invokestatic  #72                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #53                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Horse;
18: aload_1
19: invokevirtual #75                 // Method org/bukkit/entity/Horse$Color.ordinal:()I
22: invokestatic  #79                 // Method net/minecraft/world/entity/animal/horse/Variant.byId:(I)Lnet/minecraft/world/entity/animal/horse/Variant;
25: aload_0
26: invokevirtual #53                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Horse;
29: invokevirtual #83                 // Method net/minecraft/world/entity/animal/horse/Horse.getMarkings:()Lnet/minecraft/world/entity/animal/horse/Markings;
32: invokevirtual #87                 // Method net/minecraft/world/entity/animal/horse/Horse.setVariantAndMarkings:(Lnet/minecraft/world/entity/animal/horse/Variant;Lnet/minecraft/world/entity/animal/horse/Markings;)V
35: return
```

## setStyle(Lorg/bukkit/entity/Horse$Style;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Horse.getVariant()Lnet/minecraft/world/entity/animal/horse/Variant;` — 없음
  - `net/minecraft/world/entity/animal/horse/Markings.byId(I)Lnet/minecraft/world/entity/animal/horse/Markings;` — 클래스 없음
  - `net/minecraft/world/entity/animal/horse/Horse.setVariantAndMarkings(Lnet/minecraft/world/entity/animal/horse/Variant;Lnet/minecraft/world/entity/animal/horse/Markings;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #101                // String Style cannot be null
11: invokestatic  #72                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #53                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Horse;
18: aload_0
19: invokevirtual #53                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Horse;
22: invokevirtual #56                 // Method net/minecraft/world/entity/animal/horse/Horse.getVariant:()Lnet/minecraft/world/entity/animal/horse/Variant;
25: aload_1
26: invokevirtual #102                // Method org/bukkit/entity/Horse$Style.ordinal:()I
29: invokestatic  #105                // Method net/minecraft/world/entity/animal/horse/Markings.byId:(I)Lnet/minecraft/world/entity/animal/horse/Markings;
32: invokevirtual #87                 // Method net/minecraft/world/entity/animal/horse/Horse.setVariantAndMarkings:(Lnet/minecraft/world/entity/animal/horse/Variant;Lnet/minecraft/world/entity/animal/horse/Markings;)V
35: return
```

