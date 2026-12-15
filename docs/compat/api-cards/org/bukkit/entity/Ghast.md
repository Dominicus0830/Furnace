# org.bukkit.entity.Ghast

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getExplosionPower()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGhast`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGhast.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Ghast.getExplosionPower()I` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ghast;
4: invokevirtual #49                 // Method net/minecraft/world/entity/monster/Ghast.getExplosionPower:()I
7: ireturn
```

## isCharging()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGhast`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGhast.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Ghast.isCharging()Z` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ghast;
4: invokevirtual #39                 // Method net/minecraft/world/entity/monster/Ghast.isCharging:()Z
7: ireturn
```

## setCharging(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGhast`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGhast.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Ghast.setCharging(Z)V` — 없음

```
0: aload_0
1: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ghast;
4: iload_1
5: invokevirtual #43                 // Method net/minecraft/world/entity/monster/Ghast.setCharging:(Z)V
8: return
```

## setExplosionPower(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftGhast`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftGhast.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Ghast.setExplosionPower(I)V` — 없음

```
0: iload_1
1: iflt          14
4: iload_1
5: bipush        127
7: if_icmpgt     14
10: iconst_1
11: goto          15
14: iconst_0
15: ldc           #53                 // String The explosion power has to be between 0 and 127
17: invokestatic  #59                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
20: aload_0
21: invokevirtual #37                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ghast;
24: iload_1
25: invokevirtual #61                 // Method net/minecraft/world/entity/monster/Ghast.setExplosionPower:(I)V
28: return
```

