# org.bukkit.entity.Zombie

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getVillagerProfession()Lorg/bukkit/entity/Villager$Profession;

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillagerZombie`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillagerZombie.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/ZombieVillager.getVillagerData()Lnet/minecraft/world/entity/npc/VillagerData;` — 없음
  - `net/minecraft/world/entity/npc/VillagerData.getProfession()Lnet/minecraft/world/entity/npc/VillagerProfession;` — 구현

```
0: aload_0
1: invokevirtual #54                 // Method getHandle:()Lnet/minecraft/world/entity/monster/ZombieVillager;
4: invokevirtual #58                 // Method net/minecraft/world/entity/monster/ZombieVillager.getVillagerData:()Lnet/minecraft/world/entity/npc/VillagerData;
7: invokevirtual #64                 // Method net/minecraft/world/entity/npc/VillagerData.getProfession:()Lnet/minecraft/world/entity/npc/VillagerProfession;
10: invokestatic  #68                 // Method org/bukkit/craftbukkit/entity/CraftVillager$CraftProfession.minecraftToBukkit:(Lnet/minecraft/world/entity/npc/VillagerProfession;)Lorg/bukkit/entity/Villager$Profession;
13: areturn
```

## setVillagerProfession(Lorg/bukkit/entity/Villager$Profession;)V

- 분류: **손으로**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftVillagerZombie`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftVillagerZombie.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/ZombieVillager.getVillagerData()Lnet/minecraft/world/entity/npc/VillagerData;` — 없음
  - `net/minecraft/world/entity/npc/VillagerData.setProfession(Lnet/minecraft/world/entity/npc/VillagerProfession;)Lnet/minecraft/world/entity/npc/VillagerData;` — 구현
  - `net/minecraft/world/entity/monster/ZombieVillager.setVillagerData(Lnet/minecraft/world/entity/npc/VillagerData;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #72                 // String Villager.Profession cannot be null
11: invokestatic  #78                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #54                 // Method getHandle:()Lnet/minecraft/world/entity/monster/ZombieVillager;
18: aload_0
19: invokevirtual #54                 // Method getHandle:()Lnet/minecraft/world/entity/monster/ZombieVillager;
22: invokevirtual #58                 // Method net/minecraft/world/entity/monster/ZombieVillager.getVillagerData:()Lnet/minecraft/world/entity/npc/VillagerData;
25: aload_1
26: invokestatic  #82                 // Method org/bukkit/craftbukkit/entity/CraftVillager$CraftProfession.bukkitToMinecraft:(Lorg/bukkit/entity/Villager$Profession;)Lnet/minecraft/world/entity/npc/VillagerProfession;
29: invokevirtual #86                 // Method net/minecraft/world/entity/npc/VillagerData.setProfession:(Lnet/minecraft/world/entity/npc/VillagerProfession;)Lnet/minecraft/world/entity/npc/VillagerData;
32: invokevirtual #90                 // Method net/minecraft/world/entity/monster/ZombieVillager.setVillagerData:(Lnet/minecraft/world/entity/npc/VillagerData;)V
35: return
```

