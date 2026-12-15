# org.bukkit.entity.Painting

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getArt()Lorg/bukkit/Art;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPainting`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPainting.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/decoration/Painting.getVariant()Lnet/minecraft/core/Holder;` — 없음

```
0: getstatic     #31                 // Field org/bukkit/Registry.ART:Lorg/bukkit/Registry;
3: aload_0
4: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/Painting;
7: invokevirtual #41                 // Method net/minecraft/world/entity/decoration/Painting.getVariant:()Lnet/minecraft/core/Holder;
10: invokestatic  #47                 // Method org/bukkit/craftbukkit/CraftRegistry.unwrapAndConvertHolder:(Lorg/bukkit/Registry;Lnet/minecraft/core/Holder;)Ljava/util/Optional;
13: invokedynamic #66,  0             // InvokeDynamic #0:get:()Ljava/util/function/Supplier;
18: invokevirtual #72                 // Method java/util/Optional.orElseThrow:(Ljava/util/function/Supplier;)Ljava/lang/Object;
21: checkcast     #74                 // class org/bukkit/Art
24: areturn
```

## setArt(Lorg/bukkit/Art;)Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPainting`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPainting.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: aload_1
2: iconst_0
3: invokevirtual #79                 // Method setArt:(Lorg/bukkit/Art;Z)Z
6: ireturn
```

## setArt(Lorg/bukkit/Art;Z)Z

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftPainting`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftPainting.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/decoration/Painting.getVariant()Lnet/minecraft/core/Holder;` — 없음
  - `net/minecraft/world/entity/decoration/Painting.setVariant(Lnet/minecraft/core/Holder;)V` — 없음
  - `net/minecraft/world/entity/decoration/Painting.getDirection()Lnet/minecraft/core/Direction;` — 없음
  - `net/minecraft/world/entity/decoration/Painting.setDirection(Lnet/minecraft/core/Direction;)V` — 없음
  - `net/minecraft/world/entity/decoration/Painting.survives()Z` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/Painting;
4: astore_3
5: aload_3
6: invokevirtual #41                 // Method net/minecraft/world/entity/decoration/Painting.getVariant:()Lnet/minecraft/core/Holder;
9: astore        4
11: aload_3
12: aload_1
13: invokestatic  #87                 // Method org/bukkit/craftbukkit/CraftArt.bukkitToMinecraftHolder:(Lorg/bukkit/Art;)Lnet/minecraft/core/Holder;
16: invokevirtual #91                 // Method net/minecraft/world/entity/decoration/Painting.setVariant:(Lnet/minecraft/core/Holder;)V
19: aload_3
20: aload_3
21: invokevirtual #95                 // Method net/minecraft/world/entity/decoration/Painting.getDirection:()Lnet/minecraft/core/Direction;
24: invokevirtual #99                 // Method net/minecraft/world/entity/decoration/Painting.setDirection:(Lnet/minecraft/core/Direction;)V
27: iload_2
28: ifne          64
31: aload_0
32: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/decoration/Painting;
35: getfield      #105                // Field net/minecraft/world/entity/Entity.generation:Z
38: ifne          64
41: aload_3
42: invokevirtual #109                // Method net/minecraft/world/entity/decoration/Painting.survives:()Z
45: ifne          64
48: aload_3
49: aload         4
51: invokevirtual #91                 // Method net/minecraft/world/entity/decoration/Painting.setVariant:(Lnet/minecraft/core/Holder;)V
54: aload_3
55: aload_3
56: invokevirtual #95                 // Method net/minecraft/world/entity/decoration/Painting.getDirection:()Lnet/minecraft/core/Direction;
59: invokevirtual #99                 // Method net/minecraft/world/entity/decoration/Painting.setDirection:(Lnet/minecraft/core/Direction;)V
62: iconst_0
63: ireturn
64: iconst_1
65: ireturn
```

