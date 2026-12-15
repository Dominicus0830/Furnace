# org.bukkit.entity.Strider

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isShivering()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftStrider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftStrider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Strider.isSuffocating()Z` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Strider;
4: invokevirtual #29                 // Method net/minecraft/world/entity/monster/Strider.isSuffocating:()Z
7: ireturn
```

## setShivering(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftStrider`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftStrider.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Strider.setSuffocating(Z)V` — 없음

```
0: aload_0
1: invokevirtual #24                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Strider;
4: iload_1
5: invokevirtual #34                 // Method net/minecraft/world/entity/monster/Strider.setSuffocating:(Z)V
8: return
```

