# org.bukkit.entity.Ravager

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAttackTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRavager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRavager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Ravager.getAttackTick()I` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ravager;
4: invokevirtual #36                 // Method net/minecraft/world/entity/monster/Ravager.getAttackTick:()I
7: ireturn
```

## getRoarTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRavager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRavager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Ravager.getRoarTick()I` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ravager;
4: invokevirtual #55                 // Method net/minecraft/world/entity/monster/Ravager.getRoarTick:()I
7: ireturn
```

## getStunnedTicks()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRavager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRavager.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Ravager.getStunnedTick()I` — 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ravager;
4: invokevirtual #47                 // Method net/minecraft/world/entity/monster/Ravager.getStunnedTick:()I
7: ireturn
```

## setAttackTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRavager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRavager.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ravager;
4: iload_1
5: putfield      #42                 // Field net/minecraft/world/entity/monster/Ravager.attackTick:I
8: return
```

## setRoarTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRavager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRavager.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ravager;
4: iload_1
5: putfield      #59                 // Field net/minecraft/world/entity/monster/Ravager.roarTick:I
8: return
```

## setStunnedTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftRavager`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftRavager.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Ravager;
4: iload_1
5: putfield      #51                 // Field net/minecraft/world/entity/monster/Ravager.stunnedTick:I
8: return
```

