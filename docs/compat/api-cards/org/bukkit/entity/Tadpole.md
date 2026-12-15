# org.bukkit.entity.Tadpole

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAge()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTadpole`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTadpole.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Tadpole;
4: getfield      #39                 // Field net/minecraft/world/entity/animal/frog/Tadpole.age:I
7: ireturn
```

## getAgeLock()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTadpole`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTadpole.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Tadpole;
4: getfield      #47                 // Field net/minecraft/world/entity/animal/frog/Tadpole.ageLocked:Z
7: ireturn
```

## setAge(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTadpole`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTadpole.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Tadpole;
4: iload_1
5: putfield      #39                 // Field net/minecraft/world/entity/animal/frog/Tadpole.age:I
8: return
```

## setAgeLock(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftTadpole`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftTadpole.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/frog/Tadpole;
4: iload_1
5: putfield      #47                 // Field net/minecraft/world/entity/animal/frog/Tadpole.ageLocked:Z
8: return
```

