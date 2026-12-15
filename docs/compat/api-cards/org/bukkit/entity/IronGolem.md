# org.bukkit.entity.IronGolem

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isPlayerCreated()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftIronGolem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftIronGolem.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/IronGolem.isPlayerCreated()Z` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/IronGolem;
4: invokevirtual #37                 // Method net/minecraft/world/entity/animal/IronGolem.isPlayerCreated:()Z
7: ireturn
```

## setPlayerCreated(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftIronGolem`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftIronGolem.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/IronGolem.setPlayerCreated(Z)V` — 없음

```
0: aload_0
1: invokevirtual #35                 // Method getHandle:()Lnet/minecraft/world/entity/animal/IronGolem;
4: iload_1
5: invokevirtual #41                 // Method net/minecraft/world/entity/animal/IronGolem.setPlayerCreated:(Z)V
8: return
```

