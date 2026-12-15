# org.bukkit.entity.Mob

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAmbientSound()Lorg/bukkit/Sound;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMob`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMob.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Mob.getAmbientSound0()Lnet/minecraft/sounds/SoundEvent;` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Mob;
4: invokevirtual #89                 // Method net/minecraft/world/entity/Mob.getAmbientSound0:()Lnet/minecraft/sounds/SoundEvent;
7: astore_1
8: aload_1
9: ifnull        19
12: aload_1
13: invokestatic  #95                 // Method org/bukkit/craftbukkit/CraftSound.minecraftToBukkit:(Lnet/minecraft/sounds/SoundEvent;)Lorg/bukkit/Sound;
16: goto          20
19: aconst_null
20: areturn
```

## getPathfinder()Lcom/destroystokyo/paper/entity/Pathfinder;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftMob`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftMob.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #28                 // Field paperPathfinder:Lcom/destroystokyo/paper/entity/PaperPathfinder;
4: areturn
```

