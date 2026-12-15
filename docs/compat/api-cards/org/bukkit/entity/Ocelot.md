# org.bukkit.entity.Ocelot

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCatType()Lorg/bukkit/entity/Ocelot$Type;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftOcelot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftOcelot.java`
- 부르는 NMS 메서드: 없음

```
0: getstatic     #49                 // Field org/bukkit/entity/Ocelot$Type.WILD_OCELOT:Lorg/bukkit/entity/Ocelot$Type;
3: areturn
```

## isTrusting()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftOcelot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftOcelot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Ocelot.isTrusting()Z` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Ocelot;
4: invokevirtual #37                 // Method net/minecraft/world/entity/animal/Ocelot.isTrusting:()Z
7: ireturn
```

## setCatType(Lorg/bukkit/entity/Ocelot$Type;)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftOcelot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftOcelot.java`
- 부르는 NMS 메서드: 없음

```
0: new           #53                 // class java/lang/UnsupportedOperationException
3: dup
4: ldc           #55                 // String Cats are now a different entity!
6: invokespecial #58                 // Method java/lang/UnsupportedOperationException."<init>":(Ljava/lang/String;)V
9: athrow
```

## setTrusting(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftOcelot`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftOcelot.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Ocelot.setTrusting(Z)V` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Ocelot;
4: iload_1
5: invokevirtual #41                 // Method net/minecraft/world/entity/animal/Ocelot.setTrusting:(Z)V
8: return
```

