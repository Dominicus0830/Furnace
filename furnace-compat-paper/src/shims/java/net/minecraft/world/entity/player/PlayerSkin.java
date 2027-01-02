package net.minecraft.world.entity.player;

import java.util.Optional;
import net.minecraft.core.ClientAsset;

/** 스킨·망토·겉날개 그림과 모델 모양 shim(1.21.9). 코덱은 두지 않았다. */
record PlayerSkin {

    public static PlayerSkin insecure(ClientAsset.Texture body, ClientAsset.Texture cape, ClientAsset.Texture elytra, PlayerModelType model) {
        return new PlayerSkin(body, cape, elytra, model, false);
    }

    public PlayerSkin with(Patch patch) {
        if (patch.equals(Patch.EMPTY)) return this;
        return insecure(pick(patch.body(), body), pick(patch.cape(), cape), pick(patch.elytra(), elytra), patch.model().orElse(model));
    }

    private static ClientAsset.Texture pick(Optional<ClientAsset.ResourceTexture> over, ClientAsset.Texture base) { return over.isPresent() ? over.get() : base; }

    /** 프로필 스킨 위에 덮는 그림들. */
    public record Patch(Optional<ClientAsset.ResourceTexture> body, Optional<ClientAsset.ResourceTexture> cape,
                        Optional<ClientAsset.ResourceTexture> elytra, Optional<PlayerModelType> model) {
        public static final Patch EMPTY = new Patch(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());

        /** 모두 비었으면 늘 같은 {@link #EMPTY}. */
        public static Patch create(Optional<ClientAsset.ResourceTexture> body, Optional<ClientAsset.ResourceTexture> cape,
                                   Optional<ClientAsset.ResourceTexture> elytra, Optional<PlayerModelType> model) {
            return body.isEmpty() && cape.isEmpty() && elytra.isEmpty() && model.isEmpty() ? EMPTY : new Patch(body, cape, elytra, model);
        }
    }
}
