# org.bukkit.entity.Evoker

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getCurrentSpell()Lorg/bukkit/entity/Evoker$Spell;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEvoker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEvoker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Evoker.getCurrentSpell()Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;` — 없음
  - `net/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell.ordinal()I` — 없음

```
0: invokestatic  #43                 // Method org/bukkit/entity/Evoker$Spell.values:()[Lorg/bukkit/entity/Evoker$Spell;
3: aload_0
4: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Evoker;
7: invokevirtual #48                 // Method net/minecraft/world/entity/monster/Evoker.getCurrentSpell:()Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;
10: invokevirtual #52                 // Method net/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell.ordinal:()I
13: aaload
14: areturn
```

## getWololoTarget()Lorg/bukkit/entity/Sheep;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEvoker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEvoker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Evoker.getWololoTarget()Lnet/minecraft/world/entity/animal/Sheep;` — 없음
  - `net/minecraft/world/entity/animal/Sheep.getBukkitEntity()Lorg/bukkit/craftbukkit/entity/CraftEntity;` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Evoker;
4: invokevirtual #74                 // Method net/minecraft/world/entity/monster/Evoker.getWololoTarget:()Lnet/minecraft/world/entity/animal/Sheep;
7: astore_1
8: aload_1
9: ifnonnull     16
12: aconst_null
13: goto          23
16: aload_1
17: invokevirtual #80                 // Method net/minecraft/world/entity/animal/Sheep.getBukkitEntity:()Lorg/bukkit/craftbukkit/entity/CraftEntity;
20: checkcast     #82                 // class org/bukkit/entity/Sheep
23: areturn
```

## setCurrentSpell(Lorg/bukkit/entity/Evoker$Spell;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEvoker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEvoker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell.byId(I)Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;` — 없음
  - `net/minecraft/world/entity/monster/Evoker.setIsCastingSpell(Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;)V` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Evoker;
4: aload_1
5: ifnonnull     14
8: getstatic     #58                 // Field net/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell.NONE:Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;
11: goto          21
14: aload_1
15: invokevirtual #59                 // Method org/bukkit/entity/Evoker$Spell.ordinal:()I
18: invokestatic  #63                 // Method net/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell.byId:(I)Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;
21: invokevirtual #67                 // Method net/minecraft/world/entity/monster/Evoker.setIsCastingSpell:(Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;)V
24: return
```

## setWololoTarget(Lorg/bukkit/entity/Sheep;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftEvoker`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftEvoker.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/Evoker.setWololoTarget(Lnet/minecraft/world/entity/animal/Sheep;)V` — 없음

```
0: aload_0
1: invokevirtual #45                 // Method getHandle:()Lnet/minecraft/world/entity/monster/Evoker;
4: aload_1
5: ifnonnull     12
8: aconst_null
9: goto          19
12: aload_1
13: checkcast     #88                 // class org/bukkit/craftbukkit/entity/CraftSheep
16: invokevirtual #90                 // Method org/bukkit/craftbukkit/entity/CraftSheep.getHandle:()Lnet/minecraft/world/entity/animal/Sheep;
19: invokevirtual #93                 // Method net/minecraft/world/entity/monster/Evoker.setWololoTarget:(Lnet/minecraft/world/entity/animal/Sheep;)V
22: return
```

