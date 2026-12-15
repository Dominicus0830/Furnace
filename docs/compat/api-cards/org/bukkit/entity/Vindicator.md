# org.bukkit.entity.Vindicator

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## isJohnny()Z

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVindicator`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVindicator.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vindicator;
4: getfield      #36                 // Field net/minecraft/world/entity/monster/Vindicator.isJohnny:Z
7: ireturn
```

## setJohnny(Z)V

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVindicator`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVindicator.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: invokevirtual #33                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Vindicator;
4: iload_1
5: putfield      #36                 // Field net/minecraft/world/entity/monster/Vindicator.isJohnny:Z
8: return
```

