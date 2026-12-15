# org.bukkit.block.SculkSensor

빠진 추상 멤버 4개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getLastVibrationFrequency()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkSensor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkSensor.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SculkSensorBlockEntity.getLastVibrationFrequency()I` — 없음

```
0: aload_0
1: invokevirtual #41                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #43                 // class net/minecraft/world/level/block/entity/SculkSensorBlockEntity
7: invokevirtual #45                 // Method net/minecraft/world/level/block/entity/SculkSensorBlockEntity.getLastVibrationFrequency:()I
10: ireturn
```

## getListenerRange()I

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkSensor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkSensor.java`
- 부르는 NMS 메서드 (shim 상태):
  - `net/minecraft/world/level/block/entity/SculkSensorBlockEntity.getListener()Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem$Listener;` — 없음
  - `net/minecraft/world/level/gameevent/vibrations/VibrationSystem$Listener.getListenerRadius()I` — 클래스 없음

```
0: aload_0
1: invokevirtual #41                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
4: checkcast     #43                 // class net/minecraft/world/level/block/entity/SculkSensorBlockEntity
7: invokevirtual #71                 // Method net/minecraft/world/level/block/entity/SculkSensorBlockEntity.getListener:()Lnet/minecraft/world/level/gameevent/vibrations/VibrationSystem$Listener;
10: invokevirtual #74                 // Method net/minecraft/world/level/gameevent/vibrations/VibrationSystem$Listener.getListenerRadius:()I
13: ireturn
```

## setLastVibrationFrequency(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkSensor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkSensor.java`
- 부르는 NMS 메서드: 없음

```
0: iconst_0
1: iload_1
2: if_icmpgt     15
5: iload_1
6: bipush        15
8: if_icmpgt     15
11: iconst_1
12: goto          16
15: iconst_0
16: ldc           #49                 // String Vibration frequency must be between 0-15
18: invokestatic  #55                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
21: aload_0
22: invokevirtual #41                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
25: checkcast     #43                 // class net/minecraft/world/level/block/entity/SculkSensorBlockEntity
28: iload_1
29: putfield      #59                 // Field net/minecraft/world/level/block/entity/SculkSensorBlockEntity.lastVibrationFrequency:I
32: return
```

## setListenerRange(I)V

- 분류: **틀로 됨**
- Paper 구현: `org.bukkit.craftbukkit.block.CraftSculkSensor`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/block/CraftSculkSensor.java`
- 부르는 NMS 메서드: 없음

```
0: iload_1
1: ifle          8
4: iconst_1
5: goto          9
8: iconst_0
9: ldc           #77                 // String Vibration listener range must be greater than 0
11: invokestatic  #55                 // Method com/google/common/base/Preconditions.checkArgument:(ZLjava/lang/Object;)V
14: aload_0
15: invokevirtual #41                 // Method getSnapshot:()Lnet/minecraft/world/level/block/entity/BlockEntity;
18: checkcast     #43                 // class net/minecraft/world/level/block/entity/SculkSensorBlockEntity
21: iload_1
22: invokestatic  #83                 // Method java/lang/Integer.valueOf:(I)Ljava/lang/Integer;
25: putfield      #87                 // Field net/minecraft/world/level/block/entity/SculkSensorBlockEntity.rangeOverride:Ljava/lang/Integer;
28: return
```

