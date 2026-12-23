package net.minecraft.world.level.validation;

import java.nio.file.PathMatcher;

/** 월드 폴더 안 심볼릭 링크 검사(Mojang 이름). 살피는 몸통은 Paper 것이 돈다. */
class DirectoryValidator {

    private final PathMatcher symlinkTargetAllowList;

    public DirectoryValidator(PathMatcher symlinkMatcher) { this.symlinkTargetAllowList = symlinkMatcher; }
}
