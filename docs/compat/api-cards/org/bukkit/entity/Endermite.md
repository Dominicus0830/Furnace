# org.bukkit.entity.Endermite

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getLifetimeTicks()I

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEndermite`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEndermite.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Endermite;
4: getfield      #43                 // Field net/minecraft/world/entity/monster/Endermite.life:I
7: ireturn
```

## isPlayerSpawned()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEndermite`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEndermite.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: ireturn
```

## setLifetimeTicks(I)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEndermite`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEndermite.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Endermite;
4: iload_1
5: putfield      #43                 // Field net/minecraft/world/entity/monster/Endermite.life:I
8: return
```

## setPlayerSpawned(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEndermite`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEndermite.java`
- 부르는 NMS 메서드: 없음

```
0: return
```

