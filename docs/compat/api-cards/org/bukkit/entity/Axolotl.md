# org.bukkit.entity.Axolotl

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getVariant()Lorg/bukkit/entity/Axolotl$Variant;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAxolotl`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAxolotl.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/axolotl/Axolotl.getVariant()Lnet/minecraft/world/entity/animal/axolotl/Axolotl$Variant;` — 없음
  - `net/minecraft/world/entity/animal/axolotl/Axolotl$Variant.ordinal()I` — 클래스 없음

```
0: invokestatic  #54                 // Method org/bukkit/entity/Axolotl$Variant.values:()[Lorg/bukkit/entity/Axolotl$Variant;
3: aload_0
4: invokevirtual #40                 // Method getHandle:()Lnet/minecraft/world/entity/animal/axolotl/Axolotl;
7: invokevirtual #57                 // Method net/minecraft/world/entity/animal/axolotl/Axolotl.getVariant:()Lnet/minecraft/world/entity/animal/axolotl/Axolotl$Variant;
10: invokevirtual #61                 // Method net/minecraft/world/entity/animal/axolotl/Axolotl$Variant.ordinal:()I
13: aaload
14: areturn
```

## isPlayingDead()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAxolotl`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAxolotl.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/axolotl/Axolotl.isPlayingDead()Z` — 없음

```
0: aload_0
1: invokevirtual #40                 // Method getHandle:()Lnet/minecraft/world/entity/animal/axolotl/Axolotl;
4: invokevirtual #42                 // Method net/minecraft/world/entity/animal/axolotl/Axolotl.isPlayingDead:()Z
7: ireturn
```

## setPlayingDead(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAxolotl`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAxolotl.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/axolotl/Axolotl.setPlayingDead(Z)V` — 없음

```
0: aload_0
1: invokevirtual #40                 // Method getHandle:()Lnet/minecraft/world/entity/animal/axolotl/Axolotl;
4: iload_1
5: invokevirtual #46                 // Method net/minecraft/world/entity/animal/axolotl/Axolotl.setPlayingDead:(Z)V
8: return
```

## setVariant(Lorg/bukkit/entity/Axolotl$Variant;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftAxolotl`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftAxolotl.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/axolotl/Axolotl$Variant.byId(I)Lnet/minecraft/world/entity/animal/axolotl/Axolotl$Variant;` — 클래스 없음
  - `net/minecraft/world/entity/animal/axolotl/Axolotl.setVariant(Lnet/minecraft/world/entity/animal/axolotl/Axolotl$Variant;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #65                 // String variant
11: invokestatic  #71                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #40                 // Method getHandle:()Lnet/minecraft/world/entity/animal/axolotl/Axolotl;
18: aload_1
19: invokevirtual #72                 // Method org/bukkit/entity/Axolotl$Variant.ordinal:()I
22: invokestatic  #76                 // Method net/minecraft/world/entity/animal/axolotl/Axolotl$Variant.byId:(I)Lnet/minecraft/world/entity/animal/axolotl/Axolotl$Variant;
25: invokevirtual #79                 // Method net/minecraft/world/entity/animal/axolotl/Axolotl.setVariant:(Lnet/minecraft/world/entity/animal/axolotl/Axolotl$Variant;)V
28: return
```

