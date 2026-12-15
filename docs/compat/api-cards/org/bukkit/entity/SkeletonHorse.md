# org.bukkit.entity.SkeletonHorse

빠진 추상 멤버 6개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getTrapTime()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeletonHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeletonHorse.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/SkeletonHorse;
4: getfield      #62                 // Field net/minecraft/world/entity/animal/horse/SkeletonHorse.trapTime:I
7: ireturn
```

## isTrap()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeletonHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeletonHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/SkeletonHorse.isTrap()Z` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/SkeletonHorse;
4: invokevirtual #49                 // Method net/minecraft/world/entity/animal/horse/SkeletonHorse.isTrap:()Z
7: ireturn
```

## isTrapped()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeletonHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeletonHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/SkeletonHorse.isTrap()Z` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/SkeletonHorse;
4: invokevirtual #49                 // Method net/minecraft/world/entity/animal/horse/SkeletonHorse.isTrap:()Z
7: ireturn
```

## setTrap(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeletonHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeletonHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/SkeletonHorse.setTrap(Z)V` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/SkeletonHorse;
4: iload_1
5: invokevirtual #54                 // Method net/minecraft/world/entity/animal/horse/SkeletonHorse.setTrap:(Z)V
8: return
```

## setTrapTime(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeletonHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeletonHorse.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/SkeletonHorse;
4: iload_1
5: putfield      #62                 // Field net/minecraft/world/entity/animal/horse/SkeletonHorse.trapTime:I
8: return
```

## setTrapped(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSkeletonHorse`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSkeletonHorse.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/horse/SkeletonHorse.setTrap(Z)V` — 없음

```
0: aload_0
1: invokevirtual #46                 // Method getHandle:()Lnet/minecraft/world/entity/animal/horse/SkeletonHorse;
4: iload_1
5: invokevirtual #54                 // Method net/minecraft/world/entity/animal/horse/SkeletonHorse.setTrap:(Z)V
8: return
```

