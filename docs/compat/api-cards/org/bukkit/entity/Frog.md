# org.bukkit.entity.Frog

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getTongueTarget()Lorg/bukkit/entity/Entity;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFrog`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFrog.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/frog/Frog.getTongueTarget()Ljava/util/Optional;` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Frog;
4: invokevirtual #49                 // Method net/minecraft/world/entity/animal/frog/Frog.getTongueTarget:()Ljava/util/Optional;
7: invokedynamic #71,  0             // InvokeDynamic #0:apply:()Ljava/util/function/Function;
12: invokevirtual #77                 // Method java/util/Optional.map:(Ljava/util/function/Function;)Ljava/util/Optional;
15: aconst_null
16: invokevirtual #80                 // Method java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;
19: checkcast     #82                 // class org/bukkit/entity/Entity
22: areturn
```

## getVariant()Lorg/bukkit/entity/Frog$Variant;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFrog`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFrog.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/frog/Frog.getVariant()Lnet/minecraft/core/Holder;` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Frog;
4: invokevirtual #101                // Method net/minecraft/world/entity/animal/frog/Frog.getVariant:()Lnet/minecraft/core/Holder;
7: invokestatic  #105                // Method org/bukkit/craftbukkit/entity/CraftFrog$CraftVariant.minecraftHolderToBukkit:(Lnet/minecraft/core/Holder;)Lorg/bukkit/entity/Frog$Variant;
10: areturn
```

## setTongueTarget(Lorg/bukkit/entity/Entity;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFrog`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFrog.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/frog/Frog.eraseTongueTarget()V` — 없음
  - `net/minecraft/world/entity/animal/frog/Frog.setTongueTarget(Lnet/minecraft/world/entity/Entity;)V` — 없음

```
0: aload_1
1: ifnonnull     14
4: aload_0
5: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Frog;
8: invokevirtual #88                 // Method net/minecraft/world/entity/animal/frog/Frog.eraseTongueTarget:()V
11: goto          28
14: aload_0
15: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Frog;
18: aload_1
19: checkcast     #33                 // class org/bukkit/craftbukkit/entity/CraftEntity
22: invokevirtual #91                 // Method org/bukkit/craftbukkit/entity/CraftEntity.getHandle:()Lnet/minecraft/world/entity/Entity;
25: invokevirtual #94                 // Method net/minecraft/world/entity/animal/frog/Frog.setTongueTarget:(Lnet/minecraft/world/entity/Entity;)V
28: return
```

## setVariant(Lorg/bukkit/entity/Frog$Variant;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftFrog`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftFrog.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/frog/Frog.setVariant(Lnet/minecraft/core/Holder;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #109                // String variant
11: invokestatic  #115                // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Frog;
18: aload_1
19: invokestatic  #119                // Method org/bukkit/craftbukkit/entity/CraftFrog$CraftVariant.bukkitToMinecraftHolder:(Lorg/bukkit/entity/Frog$Variant;)Lnet/minecraft/core/Holder;
22: invokevirtual #122                // Method net/minecraft/world/entity/animal/frog/Frog.setVariant:(Lnet/minecraft/core/Holder;)V
25: return
```

