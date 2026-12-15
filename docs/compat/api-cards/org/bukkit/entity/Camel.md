# org.bukkit.entity.Camel

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isDashing()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftCamel`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftCamel.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/camel/Camel.isDashing()Z` — 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/camel/Camel;
4: invokevirtual #46                 // Method net/minecraft/world/entity/animal/camel/Camel.isDashing:()Z
7: ireturn
```

## setDashing(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftCamel`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftCamel.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/animal/camel/Camel.setDashing(Z)V` — 없음

```
0: aload_0
1: invokevirtual #44                 // Method getHandle:()Lnet/minecraft/world/entity/animal/camel/Camel;
4: iload_1
5: invokevirtual #50                 // Method net/minecraft/world/entity/animal/camel/Camel.setDashing:(Z)V
8: return
```

