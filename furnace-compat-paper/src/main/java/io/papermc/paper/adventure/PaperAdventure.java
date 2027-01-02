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

    /** Paper: 콘솔에 색을 넣어 찍을 때 쓰는 직렬기. */
    public static final net.kyori.adventure.text.serializer.ansi.ANSIComponentSerializer ANSI_SERIALIZER =
            net.kyori.adventure.text.serializer.ansi.ANSIComponentSerializer.builder().flattener(FLATTENER).build();

    /** NMS 태그 ↔ 글(SNBT). */
    private static final net.kyori.adventure.util.Codec<net.minecraft.nbt.CompoundTag, String, java.io.IOException, java.io.IOException> NBT_CODEC =
            net.kyori.adventure.util.Codec.codec(encoded -> Lib.parseTag(encoded), net.minecraft.nbt.Tag::toString);

    /** Brigadier 오류 형을 잡는 몸통 — 그 라이브러리가 없어도 이 클래스가 링크되게 뗐다(NBT 글을 읽을 때만 올라간다). */
    private static final class Lib {
        static net.minecraft.nbt.CompoundTag parseTag(final String encoded) throws java.io.IOException {
            try {
                return net.minecraft.nbt.TagParser.parseCompoundFully(encoded);
            } catch (final com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new java.io.IOException(e);
            }
        }
    }

    /** Paper: 아이템 태그를 어드벤처 hover 글이 담는 꼴로(없으면 null). */
    public static net.kyori.adventure.nbt.api.@Nullable BinaryTagHolder asBinaryTagHolder(final net.minecraft.nbt.@Nullable CompoundTag tag) {
        if (tag == null) return null;
        try {
            return net.kyori.adventure.nbt.api.BinaryTagHolder.encode(tag, NBT_CODEC);
        } catch (final java.io.IOException e) {
            return null;
        }
    }

    private PaperAdventure() {}

    /** Paper: 어드벤처 글 ↔ NMS 글 직렬기(AdventureComponent 감싸개가 늦게 옮길 때 쓴다). 여기선 AdventureBridge 로 옮긴다. */
    public static final net.kyori.adventure.text.serializer.ComponentSerializer<Component, Component, net.minecraft.network.chat.Component> WRAPPER_AWARE_SERIALIZER =
            new WrapperAwareSerializer(PaperAdventure::noJavaOps);

    /**
     * Paper 는 여기에 자바 값 형식의 연산을 넘긴다. Furnace 의 직렬기는 글을 바로 옮겨 쓰지 않지만, Paper 생성자에서 옮겨 오는 칸이
     * 이 공급자를 쥐므로 null 이면 만들 때 NullPointerException 이 난다. 부르는 곳이 생기면 조용히 넘기지 않고 알린다.
     */
    private static net.minecraft.resources.RegistryOps<Object> noJavaOps() {
        throw new UnsupportedOperationException("Furnace converts components directly and has no java-value RegistryOps here");
    }

    /** Paper: 색 값이 같은 옛 색 코드(16색이 아닌 색은 null). */
    public static net.minecraft.ChatFormatting asVanilla(final net.kyori.adventure.text.format.TextColor color) {
        return net.minecraft.ChatFormatting.getByHexValue(color.value());
    }

    public static net.kyori.adventure.text.format.TextColor asAdventure(final net.minecraft.ChatFormatting formatting) {
        final Integer color = formatting.getColor();
        if (color == null) throw new IllegalArgumentException("Not a valid color");
        return net.kyori.adventure.text.format.TextColor.color(color);
    }

    public static net.minecraft.resources.ResourceLocation asVanilla(final net.kyori.adventure.key.Key key) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(key.namespace(), key.value());
    }

    public static net.minecraft.resources.ResourceLocation asVanillaNullable(final net.kyori.adventure.key.Key key) {
        if (key == null) return null;
        return asVanilla(key);
    }

    private static final java.util.Map<java.util.Locale, com.mojang.serialization.Codec<Component>> LOCALIZED_CODECS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Paper: adventure 글의 코덱. 언어가 있으면 부호화할 때 그 언어로 번역한다(읽을 때는 그대로). */
    public static com.mojang.serialization.Codec<Component> localizedCodec(final java.util.Locale locale) {
        final com.mojang.serialization.Codec<Component> plain = net.minecraft.network.chat.ComponentSerialization.CODEC
                .xmap(PaperAdventure::asAdventure, PaperAdventure::asVanilla);
        if (locale == null) return plain;
        return LOCALIZED_CODECS.computeIfAbsent(locale, key -> plain.xmap(java.util.function.Function.identity(),
                component -> net.kyori.adventure.translation.GlobalTranslator.render(component, key)));
    }

    /** Paper: 전역 번역기에 번역이 하나라도 있는가(번역 원본이 알 수 없다고 하면 있다고 본다). */
    public static boolean hasAnyTranslations() {
        for (var translator : net.kyori.adventure.translation.GlobalTranslator.translator().sources()) {
            if (translator.hasAnyTranslations().toBooleanOrElse(true)) return true;
        }
        return false;
    }

    /** null 은 빈 글. 글은 JSON 을 거쳐 옮긴다(AdventureBridge). Paper 는 거울 감싸개(AdventureComponent)로 늦게 옮기지만 값은 같다. */
    public static Component asAdventure(final net.minecraft.network.chat.Component component) {
        return component == null ? Component.empty() : org.domi.furnace.compat.paper.AdventureBridge.component(net.minecraft.network.chat.Component.furnace(component));
    }

    public static java.util.ArrayList<Component> asAdventure(final List<? extends net.minecraft.network.chat.Component> vanillas) {
        final java.util.ArrayList<Component> adventures = new java.util.ArrayList<>(vanillas.size());
        for (final net.minecraft.network.chat.Component vanilla : vanillas) {
            adventures.add(asAdventure(vanilla));
        }
        return adventures;
    }

    public static java.util.ArrayList<Component> asAdventureFromJson(final List<String> jsonStrings) {
        final java.util.ArrayList<Component> adventures = new java.util.ArrayList<>(jsonStrings.size());
        for (final String json : jsonStrings) {
            adventures.add(net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(json));
        }
        return adventures;
    }

    public static List<String> asJson(final List<? extends Component> adventures) {
        final List<String> jsons = new java.util.ArrayList<>(adventures.size());
        for (final Component component : adventures) {
            jsons.add(net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(component));
        }
        return jsons;
    }

    /** Paper: 보내는 쪽의 명령 소스로 글을 풀어 쓴다(ComponentUtils.updateForEntity). 몸통은 CompatSelectors. */
    public static Component resolveWithContext(final Component component, final org.bukkit.command.CommandSender context,
                                               final org.bukkit.entity.Entity scoreboardSubject, final boolean bypassPermissions) throws java.io.IOException {
        return org.domi.furnace.compat.paper.CompatSelectors.resolveText(component, context, scoreboardSubject, bypassPermissions);
    }

    public static net.minecraft.network.chat.Component asVanillaNullToEmpty(final Component component) {
        if (component == null) return net.minecraft.network.chat.CommonComponents.EMPTY;
        return asVanilla(component);
    }

    public static net.minecraft.network.chat.Component asVanilla(final Component component) {
        if (component == null) return null;
        return net.minecraft.network.chat.Component.fromFurnace(org.domi.furnace.compat.paper.AdventureBridge.text(component));
    }

    public static List<net.minecraft.network.chat.Component> asVanilla(final List<? extends Component> adventures) {
        final List<net.minecraft.network.chat.Component> vanillas = new java.util.ArrayList<>(adventures.size());
        for (final Component adventure : adventures) {
            vanillas.add(asVanilla(adventure));
        }
        return vanillas;
    }

    // 보스바: 두 쪽 열거형 상수 이름이 같다(PINK…WHITE, PROGRESS·NOTCHED_6…20) — Paper 는 switch 로 짝지을 뿐이다
    public static net.minecraft.world.BossEvent.BossBarColor asVanilla(final net.kyori.adventure.bossbar.BossBar.Color color) {
        return net.minecraft.world.BossEvent.BossBarColor.valueOf(color.name());
    }

    public static net.kyori.adventure.bossbar.BossBar.Color asAdventure(final net.minecraft.world.BossEvent.BossBarColor color) {
        return net.kyori.adventure.bossbar.BossBar.Color.valueOf(color.name());
    }

    public static net.minecraft.world.BossEvent.BossBarOverlay asVanilla(final net.kyori.adventure.bossbar.BossBar.Overlay overlay) {
        return net.minecraft.world.BossEvent.BossBarOverlay.valueOf(overlay.name());
    }

    public static net.kyori.adventure.bossbar.BossBar.Overlay asAdventure(final net.minecraft.world.BossEvent.BossBarOverlay overlay) {
        return net.kyori.adventure.bossbar.BossBar.Overlay.valueOf(overlay.name());
    }

    public static void setFlag(final net.kyori.adventure.bossbar.BossBar bar, final net.kyori.adventure.bossbar.BossBar.Flag flag, final boolean value) {
        if (value) {
            bar.addFlag(flag);
        } else {
            bar.removeFlag(flag);
        }
    }

    public static net.minecraft.sounds.SoundSource asVanilla(final net.kyori.adventure.sound.Sound.Source source) {
        return switch (source) {
            case MASTER -> net.minecraft.sounds.SoundSource.MASTER;
            case MUSIC -> net.minecraft.sounds.SoundSource.MUSIC;
            case RECORD -> net.minecraft.sounds.SoundSource.RECORDS;
            case WEATHER -> net.minecraft.sounds.SoundSource.WEATHER;
            case BLOCK -> net.minecraft.sounds.SoundSource.BLOCKS;
            case HOSTILE -> net.minecraft.sounds.SoundSource.HOSTILE;
            case NEUTRAL -> net.minecraft.sounds.SoundSource.NEUTRAL;
            case PLAYER -> net.minecraft.sounds.SoundSource.PLAYERS;
            case AMBIENT -> net.minecraft.sounds.SoundSource.AMBIENT;
            case VOICE -> net.minecraft.sounds.SoundSource.VOICE;
            case UI -> net.minecraft.sounds.SoundSource.UI;
        };
    }

    public static net.minecraft.sounds.SoundSource asVanillaNullable(final net.kyori.adventure.sound.Sound.Source source) {
        if (source == null) return null;
        return asVanilla(source);
    }
}
