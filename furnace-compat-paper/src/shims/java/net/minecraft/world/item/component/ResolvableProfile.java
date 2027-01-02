package net.minecraft.world.item.component;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.datafixers.util.Either;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.server.players.ProfileResolver;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * 머리 아이템·머리 블록·마네킹이 들고 다니는 프로필(Mojang 이름 shim). 1.21.9 부터 레코드가 아니라 두 갈래다: 내용이 정해진 {@link Static} 과
 * 이름이나 UUID 하나만 있어 볼 때마다 찾는 {@link Dynamic}. 스킨 덮어쓰기({@link PlayerSkin.Patch})가 함께 다닌다.
 * {@code CODEC}·{@code STREAM_CODEC} 은 두지 않았다(부르면 없는 멤버).
 */
class ResolvableProfile {

    protected final GameProfile partialProfile;
    protected final PlayerSkin.Patch skinPatch;

    protected ResolvableProfile(GameProfile partialProfile, PlayerSkin.Patch skinPatch) {
        this.partialProfile = partialProfile;
        this.skinPatch = skinPatch;
    }

    public static ResolvableProfile createResolved(GameProfile profile) { return new Static(Either.left(profile), PlayerSkin.Patch.EMPTY); }

    public static ResolvableProfile createUnresolved(String name) { return new Dynamic(Either.left(name), PlayerSkin.Patch.EMPTY); }

    public static ResolvableProfile createUnresolved(UUID id) { return new Dynamic(Either.right(id), PlayerSkin.Patch.EMPTY); }

    public abstract Either<GameProfile, Partial> unpack();

    public abstract CompletableFuture<GameProfile> resolveProfile(ProfileResolver resolver);

    public abstract Optional<String> name();

    public GameProfile partialProfile() { return partialProfile; }

    public PlayerSkin.Patch skinPatch() { return skinPatch; }

    static GameProfile createPartialProfile(Optional<String> name, Optional<UUID> id, PropertyMap properties) {
        String n = name.orElse("");
        UUID uuid = id.orElseGet(() -> name.map(s -> UUID.nameUUIDFromBytes(("OfflinePlayer:" + s).getBytes(java.nio.charset.StandardCharsets.UTF_8))).orElse(Util.NIL_UUID));
        return new GameProfile(uuid, n, properties);
    }

    /** 이름·UUID·속성 가운데 아는 것만. */
    public record Partial(Optional<String> name, Optional<UUID> id, PropertyMap properties) {
        public static final Partial EMPTY = new Partial(Optional.empty(), Optional.empty(), PropertyMap.EMPTY);

        private GameProfile createProfile() { return createPartialProfile(name, id, properties); }
    }

    /** 더 찾지 않는 프로필. */
    public static final class Static extends ResolvableProfile {
        public static final Static EMPTY = new Static(Either.right(Partial.EMPTY), PlayerSkin.Patch.EMPTY);

        private final Either<GameProfile, Partial> contents;

        public Static(Either<GameProfile, Partial> contents, PlayerSkin.Patch skinPatch) {
            super(contents.map(p -> p, Partial::createProfile), skinPatch);
            this.contents = contents;
        }

        @Override
        public CompletableFuture<GameProfile> resolveProfile(ProfileResolver resolver) { return CompletableFuture.completedFuture(partialProfile); }

        @Override
        public Either<GameProfile, Partial> unpack() { return contents; }

        @Override
        public Optional<String> name() { return contents.map(p -> Optional.of(p.name()), Partial::name); }

        @Override
        public boolean equals(Object o) { return this == o || o instanceof Static s && contents.equals(s.contents) && skinPatch.equals(s.skinPatch); }

        @Override
        public int hashCode() {
            int result = 31 + contents.hashCode();
            return 31 * result + skinPatch.hashCode();
        }
    }

    /** 이름이나 UUID 하나로 그때그때 찾는 프로필. */
    public static final class Dynamic extends ResolvableProfile {
        private final Either<String, UUID> nameOrId;

        public Dynamic(Either<String, UUID> nameOrId, PlayerSkin.Patch skinPatch) {
            super(createPartialProfile(nameOrId.left(), nameOrId.right(), PropertyMap.EMPTY), skinPatch);
            this.nameOrId = nameOrId;
        }

        @Override
        public Optional<String> name() { return nameOrId.left(); }

        @Override
        public Either<GameProfile, Partial> unpack() { return Either.right(new Partial(nameOrId.left(), nameOrId.right(), PropertyMap.EMPTY)); }

        @Override
        public CompletableFuture<GameProfile> resolveProfile(ProfileResolver resolver) {
            return CompletableFuture.supplyAsync(() -> resolver.fetchByNameOrId(nameOrId).orElse(partialProfile), Util.nonCriticalIoPool());
        }

        @Override
        public boolean equals(Object o) { return this == o || o instanceof Dynamic d && nameOrId.equals(d.nameOrId) && skinPatch.equals(d.skinPatch); }

        @Override
        public int hashCode() {
            int result = 31 + nameOrId.hashCode();
            return 31 * result + skinPatch.hashCode();
        }
    }
}
