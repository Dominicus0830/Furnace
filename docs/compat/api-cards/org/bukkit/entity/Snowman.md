# org.bukkit.entity.Snowman

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isDerp()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSnowman`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSnowman.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/SnowGolem.hasPumpkin()Z` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/animal/SnowGolem;
4: invokevirtual #34                 // Method net/minecraft/world/entity/animal/SnowGolem.hasPumpkin:()Z
7: ifne          14
10: iconst_1
11: goto          15
14: iconst_0
15: ireturn
```

## setDerp(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSnowman`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSnowman.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/SnowGolem.setPumpkin(Z)V` — 없음

```
0: aload_0
1: invokevirtual #29                 // Method getHandle:()Lnet/minecraft/world/entity/animal/SnowGolem;
4: iload_1
5: ifne          12
8: iconst_1
9: goto          13
12: iconst_0
13: invokevirtual #39                 // Method net/minecraft/world/entity/animal/SnowGolem.setPumpkin:(Z)V
16: return
```

