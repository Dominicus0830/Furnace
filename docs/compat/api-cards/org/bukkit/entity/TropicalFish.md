# org.bukkit.entity.TropicalFish

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getBodyColor()Lorg/bukkit/DyeColor;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTropicalFish`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTropicalFish.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/TropicalFish.getPackedVariant()I` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/TropicalFish;
4: invokevirtual #45                 // Method net/minecraft/world/entity/animal/TropicalFish.getPackedVariant:()I
7: invokestatic  #69                 // Method getBodyColor:(I)Lorg/bukkit/DyeColor;
10: areturn
```

## getPattern()Lorg/bukkit/entity/TropicalFish$Pattern;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTropicalFish`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTropicalFish.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/TropicalFish.getPackedVariant()I` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/TropicalFish;
4: invokevirtual #45                 // Method net/minecraft/world/entity/animal/TropicalFish.getPackedVariant:()I
7: invokestatic  #75                 // Method getPattern:(I)Lorg/bukkit/entity/TropicalFish$Pattern;
10: areturn
```

## getPatternColor()Lorg/bukkit/DyeColor;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTropicalFish`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTropicalFish.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/TropicalFish.getPackedVariant()I` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/TropicalFish;
4: invokevirtual #45                 // Method net/minecraft/world/entity/animal/TropicalFish.getPackedVariant:()I
7: invokestatic  #48                 // Method getPatternColor:(I)Lorg/bukkit/DyeColor;
10: areturn
```

## setBodyColor(Lorg/bukkit/DyeColor;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTropicalFish`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTropicalFish.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/TropicalFish.setPackedVariant(I)V` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/TropicalFish;
4: aload_0
5: invokevirtual #72                 // Method getPatternColor:()Lorg/bukkit/DyeColor;
8: aload_1
9: aload_0
10: invokevirtual #57                 // Method getPattern:()Lorg/bukkit/entity/TropicalFish$Pattern;
13: invokestatic  #61                 // Method getData:(Lorg/bukkit/DyeColor;Lorg/bukkit/DyeColor;Lorg/bukkit/entity/TropicalFish$Pattern;)I
16: invokevirtual #65                 // Method net/minecraft/world/entity/animal/TropicalFish.setPackedVariant:(I)V
19: return
```

## setPattern(Lorg/bukkit/entity/TropicalFish$Pattern;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTropicalFish`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTropicalFish.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/TropicalFish.setPackedVariant(I)V` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/TropicalFish;
4: aload_0
5: invokevirtual #72                 // Method getPatternColor:()Lorg/bukkit/DyeColor;
8: aload_0
9: invokevirtual #53                 // Method getBodyColor:()Lorg/bukkit/DyeColor;
12: aload_1
13: invokestatic  #61                 // Method getData:(Lorg/bukkit/DyeColor;Lorg/bukkit/DyeColor;Lorg/bukkit/entity/TropicalFish$Pattern;)I
16: invokevirtual #65                 // Method net/minecraft/world/entity/animal/TropicalFish.setPackedVariant:(I)V
19: return
```

## setPatternColor(Lorg/bukkit/DyeColor;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTropicalFish`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTropicalFish.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/TropicalFish.setPackedVariant(I)V` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/TropicalFish;
4: aload_1
5: aload_0
6: invokevirtual #53                 // Method getBodyColor:()Lorg/bukkit/DyeColor;
9: aload_0
10: invokevirtual #57                 // Method getPattern:()Lorg/bukkit/entity/TropicalFish$Pattern;
13: invokestatic  #61                 // Method getData:(Lorg/bukkit/DyeColor;Lorg/bukkit/DyeColor;Lorg/bukkit/entity/TropicalFish$Pattern;)I
16: invokevirtual #65                 // Method net/minecraft/world/entity/animal/TropicalFish.setPackedVariant:(I)V
19: return
```

