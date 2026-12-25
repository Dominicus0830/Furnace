package io.papermc.paper.registry.data;

import io.papermc.paper.registry.RegistryBuilder;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Art;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/** Paper API: 그림 변종 레지스트리 항목의 데이터. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public interface PaintingVariantRegistryEntry {

    /** 너비(블록, 1~16). */
    int width();

    /** 높이(블록, 1~16). */
    int height();

    /** 아이템 설명의 제목. 없으면 null. */
    @Nullable Component title();

    /** 아이템 설명의 작가. 없으면 null. */
    @Nullable Component author();

    /** 그림 텍스처 키. */
    Key assetId();

    /** 그림 변종 항목 빌더. width·height·assetId 를 설정하지 않고 읽거나 만들면 IllegalStateException. */
    @ApiStatus.Experimental
    @ApiStatus.NonExtendable
    interface Builder extends PaintingVariantRegistryEntry, RegistryBuilder<Art> {

        Builder width(int width);

        Builder height(int height);

        Builder title(@Nullable Component title);

        Builder author(@Nullable Component author);

        Builder assetId(Key assetId);
    }
}
