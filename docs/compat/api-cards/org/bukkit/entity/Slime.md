# org.bukkit.entity.Slime

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## canWander()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSlime`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSlime.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Slime.canWander()Z` — 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Slime;
4: invokevirtual #53                 // Method net/minecraft/world/entity/monster/Slime.canWander:()Z
7: ireturn
```

## getSize()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSlime`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSlime.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Slime.getSize()I` — 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Slime;
4: invokevirtual #30                 // Method net/minecraft/world/entity/monster/Slime.getSize:()I
7: ireturn
```

## setSize(I)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSlime`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSlime.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Slime.isAlive()Z` — 없음
  - `net/minecraft/world/entity/monster/Slime.setSize(IZ)V` — 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Slime;
4: iload_1
5: aload_0
6: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Slime;
9: invokevirtual #36                 // Method net/minecraft/world/entity/monster/Slime.isAlive:()Z
12: invokevirtual #39                 // Method net/minecraft/world/entity/monster/Slime.setSize:(IZ)V
15: return
```

## setWander(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSlime`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSlime.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Slime.setWander(Z)V` — 없음

```
0: aload_0
1: invokevirtual #26                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Slime;
4: iload_1
5: invokevirtual #57                 // Method net/minecraft/world/entity/monster/Slime.setWander:(Z)V
8: return
```

