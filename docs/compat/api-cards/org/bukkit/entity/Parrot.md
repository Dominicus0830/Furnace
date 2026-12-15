# org.bukkit.entity.Parrot

빠진 추상 멤버 3개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getVariant()Lorg/bukkit/entity/Parrot$Variant;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftParrot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftParrot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Parrot.getVariant()Lnet/minecraft/world/entity/animal/Parrot$Variant;` — 없음
  - `net/minecraft/world/entity/animal/Parrot$Variant.ordinal()I` — 클래스 없음

```
0: invokestatic  #39                 // Method org/bukkit/entity/Parrot$Variant.values:()[Lorg/bukkit/entity/Parrot$Variant;
3: aload_0
4: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Parrot;
7: invokevirtual #44                 // Method net/minecraft/world/entity/animal/Parrot.getVariant:()Lnet/minecraft/world/entity/animal/Parrot$Variant;
10: invokevirtual #48                 // Method net/minecraft/world/entity/animal/Parrot$Variant.ordinal:()I
13: aaload
14: areturn
```

## isDancing()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftParrot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftParrot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Parrot.isPartyParrot()Z` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Parrot;
4: invokevirtual #76                 // Method net/minecraft/world/entity/animal/Parrot.isPartyParrot:()Z
7: ireturn
```

## setVariant(Lorg/bukkit/entity/Parrot$Variant;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftParrot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftParrot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Parrot$Variant.byId(I)Lnet/minecraft/world/entity/animal/Parrot$Variant;` — 클래스 없음
  - `net/minecraft/world/entity/animal/Parrot.setVariant(Lnet/minecraft/world/entity/animal/Parrot$Variant;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #52                 // String variant
11: invokestatic  #58                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #41                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Parrot;
18: aload_1
19: invokevirtual #59                 // Method org/bukkit/entity/Parrot$Variant.ordinal:()I
22: invokestatic  #63                 // Method net/minecraft/world/entity/animal/Parrot$Variant.byId:(I)Lnet/minecraft/world/entity/animal/Parrot$Variant;
25: invokevirtual #66                 // Method net/minecraft/world/entity/animal/Parrot.setVariant:(Lnet/minecraft/world/entity/animal/Parrot$Variant;)V
28: return
```

