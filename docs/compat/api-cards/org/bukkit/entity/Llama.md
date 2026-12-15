# org.bukkit.entity.Llama

빠진 추상 멤버 11개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCaravanHead()Lorg/bukkit/entity/Llama;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.getCaravanHead()Lnet/minecraft/world/entity/animal/horse/Llama;` — 없음
  - `net/minecraft/world/entity/animal/horse/Llama.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
4: invokevirtual #139                // Method net/minecraft/world/entity/animal/horse/Llama.getCaravanHead:()Lnet/minecraft/world/entity/animal/horse/Llama;
7: ifnonnull     14
10: aconst_null
11: goto          27
14: aload_0
15: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
18: invokevirtual #139                // Method net/minecraft/world/entity/animal/horse/Llama.getCaravanHead:()Lnet/minecraft/world/entity/animal/horse/Llama;
21: invokevirtual #143                // Method net/minecraft/world/entity/animal/horse/Llama.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
24: checkcast     #7                  // class org/bukkit/entity/Llama
27: areturn
```

## getCaravanTail()Lorg/bukkit/entity/Llama;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
4: getfield      #147                // Field net/minecraft/world/entity/animal/horse/Llama.caravanTail:Lnet/minecraft/world/entity/animal/horse/Llama;
7: ifnonnull     14
10: aconst_null
11: goto          27
14: aload_0
15: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
18: getfield      #147                // Field net/minecraft/world/entity/animal/horse/Llama.caravanTail:Lnet/minecraft/world/entity/animal/horse/Llama;
21: invokevirtual #143                // Method net/minecraft/world/entity/animal/horse/Llama.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
24: checkcast     #7                  // class org/bukkit/entity/Llama
27: areturn
```

## getColor()Lorg/bukkit/entity/Llama$Color;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.getVariant()Lnet/minecraft/world/entity/animal/horse/Llama$Variant;` — 없음
  - `net/minecraft/world/entity/animal/horse/Llama$Variant.ordinal()I` — 클래스 없음

```
0: invokestatic  #44                 // Method org/bukkit/entity/Llama$Color.values:()[Lorg/bukkit/entity/Llama$Color;
3: aload_0
4: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
7: invokevirtual #50                 // Method net/minecraft/world/entity/animal/horse/Llama.getVariant:()Lnet/minecraft/world/entity/animal/horse/Llama$Variant;
10: invokevirtual #54                 // Method net/minecraft/world/entity/animal/horse/Llama$Variant.ordinal:()I
13: aaload
14: areturn
```

## getInventory()Lorg/bukkit/inventory/LlamaInventory;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.getBodyArmorAccess()Lnet/minecraft/world/Container;` — 없음

```
0: new           #78                 // class org/bukkit/craftbukkit/inventory/CraftInventoryLlama
3: dup
4: aload_0
5: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
8: getfield      #84                 // Field net/minecraft/world/entity/animal/horse/AbstractHorse.inventory:Lnet/minecraft/world/SimpleContainer;
11: aload_0
12: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
15: invokevirtual #88                 // Method net/minecraft/world/entity/animal/horse/Llama.getBodyArmorAccess:()Lnet/minecraft/world/Container;
18: invokespecial #91                 // Method org/bukkit/craftbukkit/inventory/CraftInventoryLlama."<init>":(Lnet/minecraft/world/Container;Lnet/minecraft/world/Container;)V
21: areturn
```

## getStrength()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.getStrength()I` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
4: invokevirtual #94                 // Method net/minecraft/world/entity/animal/horse/Llama.getStrength:()I
7: ireturn
```

## hasCaravanTail()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.hasCaravanTail()Z` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
4: invokevirtual #135                // Method net/minecraft/world/entity/animal/horse/Llama.hasCaravanTail:()Z
7: ireturn
```

## inCaravan()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.inCaravan()Z` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
4: invokevirtual #121                // Method net/minecraft/world/entity/animal/horse/Llama.inCaravan:()Z
7: ireturn
```

## joinCaravan(Lorg/bukkit/entity/Llama;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.joinCaravan(Lnet/minecraft/world/entity/animal/horse/Llama;)V` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
4: aload_1
5: checkcast     #2                  // class org/bukkit/craftbukkit/entity/CraftLlama
8: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
11: invokevirtual #127                // Method net/minecraft/world/entity/animal/horse/Llama.joinCaravan:(Lnet/minecraft/world/entity/animal/horse/Llama;)V
14: return
```

## leaveCaravan()V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.leaveCaravan()V` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
4: invokevirtual #132                // Method net/minecraft/world/entity/animal/horse/Llama.leaveCaravan:()V
7: return
```

## setColor(Lorg/bukkit/entity/Llama$Color;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama$Variant.byId(I)Lnet/minecraft/world/entity/animal/horse/Llama$Variant;` — 클래스 없음
  - `net/minecraft/world/entity/animal/horse/Llama.setVariant(Lnet/minecraft/world/entity/animal/horse/Llama$Variant;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #58                 // String color
11: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
18: aload_1
19: invokevirtual #65                 // Method org/bukkit/entity/Llama$Color.ordinal:()I
22: invokestatic  #69                 // Method net/minecraft/world/entity/animal/horse/Llama$Variant.byId:(I)Lnet/minecraft/world/entity/animal/horse/Llama$Variant;
25: invokevirtual #73                 // Method net/minecraft/world/entity/animal/horse/Llama.setVariant:(Lnet/minecraft/world/entity/animal/horse/Llama$Variant;)V
28: return
```

## setStrength(I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftLlama`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftLlama.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/Llama.setStrengthPublic(I)V` — 없음
  - `net/minecraft/world/entity/animal/horse/Llama.createInventory()V` — 없음

```
0: iconst_1
1: iload_1
2: if_icmpgt     14
5: iload_1
6: iconst_5
7: if_icmpgt     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #98                 // String strength must be [1,5]
17: invokestatic  #64                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
20: iload_1
21: aload_0
22: invokevirtual #99                 // Method getStrength:()I
25: if_icmpne     29
28: return
29: aload_0
30: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
33: iload_1
34: invokevirtual #102                // Method net/minecraft/world/entity/animal/horse/Llama.setStrengthPublic:(I)V
37: aload_0
38: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/Llama;
41: invokevirtual #106                // Method net/minecraft/world/entity/animal/horse/Llama.createInventory:()V
44: return
```

