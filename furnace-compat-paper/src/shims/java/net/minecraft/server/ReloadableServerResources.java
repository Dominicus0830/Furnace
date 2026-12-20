package net.minecraft.server;

/**
 * 다시 읽히는 서버 관리자 묶음(Mojang 이름 shim, 2026-12-20): {@code MinecraftServer.resources.managers()}. 데이터 팩을 다시 읽을 때마다 새 묶음이
 * 생기는 것은 바닐라와 같다({@link org.domi.furnace.compat.nms.NmsServerResources}). 레시피·발전 과제 관리자는 서버 표를 비추는 하위 클래스,
 * 함수 라이브러리·명령·전리품 레지스트리는 서버 것을 비추는 기존 보기다. Paper 생성자는 명령 트리를 새로 만들고 관리자를 직접 채워
 * 넣으므로(서버 밖 거짓 상태) 두지 않는다.
 */
class ReloadableServerResources {

    /** Paper 가 공개한 명령 관리자 칸(바닐라 getCommands 와 같은 값 — 서버 명령 트리 거울). */
    public net.minecraft.commands.Commands commands;

    private final net.minecraft.server.ReloadableServerRegistries.Holder fullRegistryHolder;
    private final net.minecraft.world.item.crafting.RecipeManager recipes;
    private final net.minecraft.server.ServerAdvancementManager advancements;
    private final net.minecraft.server.ServerFunctionLibrary functionLibrary;

    /** 호환 모듈 전용 생성자: 서버를 비추는 관리자들로 묶음을 만든다. */
    public ReloadableServerResources(net.minecraft.commands.Commands commands, net.minecraft.server.ReloadableServerRegistries.Holder fullRegistryHolder,
                                     net.minecraft.world.item.crafting.RecipeManager recipes, net.minecraft.server.ServerAdvancementManager advancements,
                                     net.minecraft.server.ServerFunctionLibrary functionLibrary) {
        super();
        this.commands = commands;
        this.fullRegistryHolder = fullRegistryHolder;
        this.recipes = recipes;
        this.advancements = advancements;
        this.functionLibrary = functionLibrary;
    }

    public net.minecraft.server.ServerFunctionLibrary getFunctionLibrary() { return this.functionLibrary; }

    public net.minecraft.server.ReloadableServerRegistries.Holder fullRegistries() { return this.fullRegistryHolder; }

    public net.minecraft.world.item.crafting.RecipeManager getRecipeManager() { return this.recipes; }

    public net.minecraft.commands.Commands getCommands() { return this.commands; }

    public net.minecraft.server.ServerAdvancementManager getAdvancements() { return this.advancements; }
}
