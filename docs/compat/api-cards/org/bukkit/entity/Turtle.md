# org.bukkit.entity.Turtle

빠진 추상 멤버 7개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getHome()Lorg/bukkit/Location;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTurtle`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTurtle.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Turtle.level()Lnet/minecraft/world/level/Level;` — 없음
  - `net/minecraft/world/entity/animal/Turtle.getHomePos()Lnet/minecraft/core/BlockPos;` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Turtle;
4: invokevirtual #44                 // Method net/minecraft/world/entity/animal/Turtle.level:()Lnet/minecraft/world/level/Level;
7: aload_0
8: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Turtle;
11: invokevirtual #48                 // Method net/minecraft/world/entity/animal/Turtle.getHomePos:()Lnet/minecraft/core/BlockPos;
14: invokestatic  #54                 // Method io/papermc/paper/util/MCUtil.toLocation:(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lorg/bukkit/Location;
17: areturn
```

## hasEgg()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTurtle`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTurtle.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Turtle.hasEgg()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Turtle;
4: invokevirtual #35                 // Method net/minecraft/world/entity/animal/Turtle.hasEgg:()Z
7: ireturn
```

## isDigging()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTurtle`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTurtle.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Turtle.isLayingEgg()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Turtle;
4: invokevirtual #38                 // Method net/minecraft/world/entity/animal/Turtle.isLayingEgg:()Z
7: ireturn
```

## isGoingHome()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTurtle`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTurtle.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Turtle.isGoingHome()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Turtle;
4: invokevirtual #69                 // Method net/minecraft/world/entity/animal/Turtle.isGoingHome:()Z
7: ireturn
```

## isLayingEgg()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTurtle`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTurtle.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Turtle.isLayingEgg()Z` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Turtle;
4: invokevirtual #38                 // Method net/minecraft/world/entity/animal/Turtle.isLayingEgg:()Z
7: ireturn
```

## setHasEgg(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTurtle`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTurtle.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Turtle.setHasEgg(Z)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Turtle;
4: iload_1
5: invokevirtual #74                 // Method net/minecraft/world/entity/animal/Turtle.setHasEgg:(Z)V
8: return
```

## setHome(Lorg/bukkit/Location;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTurtle`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTurtle.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/Turtle.setHomePos(Lnet/minecraft/core/BlockPos;)V` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/animal/Turtle;
4: aload_1
5: invokestatic  #60                 // Method io/papermc/paper/util/MCUtil.toBlockPosition:(Lorg/bukkit/Location;)Lnet/minecraft/core/BlockPos;
8: invokevirtual #64                 // Method net/minecraft/world/entity/animal/Turtle.setHomePos:(Lnet/minecraft/core/BlockPos;)V
11: return
```

