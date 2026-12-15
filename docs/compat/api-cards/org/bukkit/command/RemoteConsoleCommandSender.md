# org.bukkit.command.RemoteConsoleCommandSender

빠진 추상 멤버 1개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).

## getAddress()Ljava/net/SocketAddress;

- 분류: **넘기기만 함**
- Paper 구현: `org.bukkit.craftbukkit.command.CraftRemoteConsoleCommandSender`
- 고칠 파일: `furnace-compat-paper/src/main/java/org/bukkit/craftbukkit/command/CraftRemoteConsoleCommandSender.java`
- 부르는 NMS 메서드: 없음

```
0: aload_0
1: getfield      #26                 // Field listener:Lnet/minecraft/server/rcon/RconConsoleSource;
4: getfield      #38                 // Field net/minecraft/server/rcon/RconConsoleSource.socketAddress:Ljava/net/SocketAddress;
7: areturn
```

