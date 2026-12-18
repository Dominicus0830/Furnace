# 서버 함수(2026-12-18): MinecraftServer.functionManager 는 서버 함수 관리자를 비추는 NmsFunctions.Manager, 라이브러리는 NmsFunctions.Library,
# 함수 하나는 NmsFunctions.Function(인스턴스화하면 서버가 그 출처·인자로 돌린다). 덮는 메서드와 생성자를 틀에 적는다(나머지는 Paper 몸통 그대로).
ref net.minecraft.server.ServerFunctionManager
  <init>
  execute
ref net.minecraft.server.ServerFunctionLibrary
  <init>
  getFunction
  getFunctions
  getTag
  getAvailableTags
ref net.minecraft.commands.functions.CommandFunction
  id
  instantiate
ref net.minecraft.commands.functions.InstantiatedFunction
  id
  entries
ref net.minecraft.commands.execution.UnboundEntryAction
  execute
ref net.minecraft.commands.execution.ExecutionContext
  close
ref net.minecraft.commands.execution.Frame
ref net.minecraft.commands.execution.Frame$FrameControl
