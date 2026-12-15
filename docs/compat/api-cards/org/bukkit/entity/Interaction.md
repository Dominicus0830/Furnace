# org.bukkit.entity.Interaction

빠진 추상 멤버 8개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getInteractionHeight()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftInteraction`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftInteraction.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Interaction.getHeight()F` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Interaction;
4: invokevirtual #56                 // Method net/minecraft/world/entity/Interaction.getHeight:()F
7: freturn
```

## getInteractionWidth()F

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftInteraction`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftInteraction.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Interaction.getWidth()F` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Interaction;
4: invokevirtual #45                 // Method net/minecraft/world/entity/Interaction.getWidth:()F
7: freturn
```

## getLastAttack()Lorg/bukkit/entity/Interaction$PreviousInteraction;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftInteraction`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftInteraction.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Interaction$PlayerAction.player()Ljava/util/UUID;` — 클래스 없음
  - `net/minecraft/world/entity/Interaction$PlayerAction.timestamp()J` — 클래스 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Interaction;
4: getfield      #79                 // Field net/minecraft/world/entity/Interaction.attack:Lnet/minecraft/world/entity/Interaction$PlayerAction;
7: astore_1
8: aload_1
9: ifnull        30
12: new           #9                  // class org/bukkit/craftbukkit/entity/CraftInteraction$CraftPreviousInteraction
15: dup
16: aload_1
17: invokevirtual #83                 // Method net/minecraft/world/entity/Interaction$PlayerAction.player:()Ljava/util/UUID;
20: aload_1
21: invokevirtual #87                 // Method net/minecraft/world/entity/Interaction$PlayerAction.timestamp:()J
24: invokespecial #90                 // Method org/bukkit/craftbukkit/entity/CraftInteraction$CraftPreviousInteraction."<init>":(Ljava/util/UUID;J)V
27: goto          31
30: aconst_null
31: areturn
```

## getLastInteraction()Lorg/bukkit/entity/Interaction$PreviousInteraction;

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftInteraction`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftInteraction.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Interaction$PlayerAction.player()Ljava/util/UUID;` — 클래스 없음
  - `net/minecraft/world/entity/Interaction$PlayerAction.timestamp()J` — 클래스 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Interaction;
4: getfield      #95                 // Field net/minecraft/world/entity/Interaction.interaction:Lnet/minecraft/world/entity/Interaction$PlayerAction;
7: astore_1
8: aload_1
9: ifnull        30
12: new           #9                  // class org/bukkit/craftbukkit/entity/CraftInteraction$CraftPreviousInteraction
15: dup
16: aload_1
17: invokevirtual #83                 // Method net/minecraft/world/entity/Interaction$PlayerAction.player:()Ljava/util/UUID;
20: aload_1
21: invokevirtual #87                 // Method net/minecraft/world/entity/Interaction$PlayerAction.timestamp:()J
24: invokespecial #90                 // Method org/bukkit/craftbukkit/entity/CraftInteraction$CraftPreviousInteraction."<init>":(Ljava/util/UUID;J)V
27: goto          31
30: aconst_null
31: areturn
```

## isResponsive()Z

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftInteraction`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftInteraction.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Interaction.getResponse()Z` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Interaction;
4: invokevirtual #66                 // Method net/minecraft/world/entity/Interaction.getResponse:()Z
7: ireturn
```

## setInteractionHeight(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftInteraction`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftInteraction.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Interaction.setHeight(F)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Interaction;
4: fload_1
5: invokevirtual #60                 // Method net/minecraft/world/entity/Interaction.setHeight:(F)V
8: return
```

## setInteractionWidth(F)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftInteraction`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftInteraction.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Interaction.setWidth(F)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Interaction;
4: fload_1
5: invokevirtual #50                 // Method net/minecraft/world/entity/Interaction.setWidth:(F)V
8: return
```

## setResponsive(Z)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.entity.CraftInteraction`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/entity/CraftInteraction.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/entity/Interaction.setResponse(Z)V` — 없음

```
0: aload_0
1: invokevirtual #42                 // Method getHandle:()Lnet/minecraft/world/entity/Interaction;
4: iload_1
5: invokevirtual #71                 // Method net/minecraft/world/entity/Interaction.setResponse:(Z)V
8: return
```

