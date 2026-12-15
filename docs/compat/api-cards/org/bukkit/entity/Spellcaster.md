# org.bukkit.entity.Spellcaster

빠진 추상 멤버 2개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getSpell()Lorg/bukkit/entity/Spellcaster$Spell;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSpellcaster`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSpellcaster.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/SpellcasterIllager.getCurrentSpell()Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;` — 없음

```
0: aload_0
1: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/monster/SpellcasterIllager;
4: invokevirtual #43                 // Method net/minecraft/world/entity/monster/SpellcasterIllager.getCurrentSpell:()Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;
7: invokestatic  #47                 // Method toBukkitSpell:(Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;)Lorg/bukkit/entity/Spellcaster$Spell;
10: areturn
```

## setSpell(Lorg/bukkit/entity/Spellcaster$Spell;)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftSpellcaster`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftSpellcaster.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/monster/SpellcasterIllager.setIsCastingSpell(Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;)V` — 없음

```
0: aload_1
1: ifnull        8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #51                 // String Use Spell.NONE
11: invokestatic  #57                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #39                 // Method getHandle:()Lnet/minecraft/world/entity/monster/SpellcasterIllager;
18: aload_1
19: invokestatic  #61                 // Method toNMSSpell:(Lorg/bukkit/entity/Spellcaster$Spell;)Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;
22: invokevirtual #65                 // Method net/minecraft/world/entity/monster/SpellcasterIllager.setIsCastingSpell:(Lnet/minecraft/world/entity/monster/SpellcasterIllager$IllagerSpell;)V
25: return
```

