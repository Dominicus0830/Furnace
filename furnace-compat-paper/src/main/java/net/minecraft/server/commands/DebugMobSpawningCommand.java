package net.minecraft.server.commands;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.MobCategory;
import org.domi.furnace.compat.CompatInternals;

/** 바닐라 디버그 생성 명령의 일 부분. 등록 몸통은 전체 껍데기가 Paper 것을 넣는다. */
public class DebugMobSpawningCommand {

    /** 청크 시스템 대신 서버의 자연 생성기를 그 자리의 지역 스레드에서 부른다. */
    private static int spawnMobs(CommandSourceStack source, MobCategory group, BlockPos pos) {
        CompatInternals.get().spawnCategoryAt(source.getLevel().getWorld().furnaceHandle(), group.name(),
                new org.domi.furnace.api.world.BlockPos(pos.getX(), pos.getY(), pos.getZ()));
        return 1;
    }
}
