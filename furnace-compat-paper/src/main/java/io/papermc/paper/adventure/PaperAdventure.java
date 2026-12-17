package io.papermc.paper.adventure;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.flattener.ComponentFlattener;
import net.kyori.adventure.text.serializer.plain.PlainComponentSerializer;
import org.domi.furnace.api.text.Translators;
import org.jetbrains.annotations.Nullable;

/**
 * Paper 서버 {@code PaperAdventure} 중 플러그인이 {@code UnsafeValues} 로 받아 가는 두 값(평탄기·평문 직렬기). 번역 키는 Paper 처럼 서버 언어(en_us)로
 * 풀고, 없으면 대체 문구, 그것도 없으면 키 그대로 쓴다. 그 위에 나머지는 Adventure 기본 평탄기와 같다.
 */
public final class PaperAdventure {
    private static final Pattern LOCALIZATION_PATTERN = Pattern.compile("%(?:(\\d+)\\$)?s");

    public static final ComponentFlattener FLATTENER = ComponentFlattener.basic().toBuilder()
            .complexMapper(TranslatableComponent.class, (translatable, consumer) -> {
                final @Nullable String fallback = translatable.fallback();
                String translated = Translators.translate(translatable.key(), Locale.US);
                if (translated == null) translated = fallback != null ? fallback : translatable.key();

                final Matcher matcher = LOCALIZATION_PATTERN.matcher(translated);
                final List<TranslationArgument> args = translatable.arguments();
                int argPosition = 0;
                int lastIdx = 0;
                while (matcher.find()) {
                    if (lastIdx < matcher.start()) consumer.accept(Component.text(translated.substring(lastIdx, matcher.start())));
                    lastIdx = matcher.end();
                    final @Nullable String argIdx = matcher.group(1);
                    if (argIdx != null) {
                        try {
                            final int idx = Integer.parseInt(argIdx) - 1;
                            if (idx < args.size()) consumer.accept(args.get(idx).asComponent());
                        } catch (final NumberFormatException ex) {
                            // 자리 표시자를 버린다
                        }
                    } else {
                        final int idx = argPosition++;
                        if (idx < args.size()) consumer.accept(args.get(idx).asComponent());
                    }
                }
                if (lastIdx < translated.length()) consumer.accept(Component.text(translated.substring(lastIdx)));
            })
            .build();

    @Deprecated
    public static final PlainComponentSerializer PLAIN = PlainComponentSerializer.builder().flattener(FLATTENER).build();

    private PaperAdventure() {}
}
