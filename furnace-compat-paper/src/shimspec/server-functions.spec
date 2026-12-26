# 서버 함수(2026-12-18): MinecraftServer.functionManager 는 서버 함수 관리자를 비추는 NmsFunctions.Manager, 라이브러리는 NmsFunctions.Library,
# 함수 하나는 NmsFunctions.Function(항목 하나가 서버에 그 함수를 돌리게 한다). 덮는 메서드와 생성자를 틀에 적는다(나머지는 Paper 몸통 그대로).
ref net.minecraft.server.ServerFunctionManager
  <init>
  execute(Lnet/minecraft/commands/CommandFunction;Lnet/minecraft/commands/CommandSourceStack;)I
  execute(Lnet/minecraft/commands/CommandFunction;Lnet/minecraft/commands/CommandSourceStack;Lnet/minecraft/server/ServerFunctionManager$TraceCallbacks;)I
ref net.minecraft.server.ServerFunctionLibrary
  <init>
  getFunction
  getFunctions
  getTag
  getAvailableTags
ref net.minecraft.commands.CommandFunction
  <init>
  getId
  getEntries
ref net.minecraft.commands.CommandFunction$Entry
  execute
ref net.minecraft.server.ServerFunctionManager$QueuedCommand
ref net.minecraft.server.ServerFunctionManager$TraceCallbacks
