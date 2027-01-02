package org.bukkit.inventory;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.jetbrains.annotations.NotNull;

/**
 * Represents a smithing trim recipe.
 */
public class SmithingTrimRecipe extends SmithingRecipe implements ComplexRecipe {

    private final RecipeChoice template;
    private final TrimPattern pattern;

    /**
     * Create a smithing recipe to produce the specified result ItemStack.
     *
     * @param key The unique recipe key
     * @param template The template item ({@link RecipeChoice#empty()} can be used)
     * @param base The base ingredient ({@link RecipeChoice#empty()} can be used)
     * @param addition The addition ingredient ({@link RecipeChoice#empty()} can be used)
     * @deprecated use {@link #SmithingTrimRecipe(NamespacedKey, RecipeChoice, RecipeChoice, RecipeChoice, TrimPattern)}
     */
    @Deprecated
    public SmithingTrimRecipe(@NotNull NamespacedKey key, @NotNull RecipeChoice template, @NotNull RecipeChoice base, @NotNull RecipeChoice addition) {
        this(key, template, base, addition, patternFromTemplate(template));
    }

    /**
     * Create a smithing recipe to produce the specified result ItemStack.
     *
     * @param copyDataComponents whether to copy the data components from the input base item to the output
     * @deprecated use {@link #SmithingTrimRecipe(NamespacedKey, RecipeChoice, RecipeChoice, RecipeChoice, TrimPattern, boolean)}
     */
    @Deprecated
    public SmithingTrimRecipe(@NotNull NamespacedKey key, @NotNull RecipeChoice template, @NotNull RecipeChoice base, @NotNull RecipeChoice addition, boolean copyDataComponents) {
        this(key, template, base, addition, patternFromTemplate(template), copyDataComponents);
    }

    /**
     * Create a smithing recipe to produce the specified result ItemStack.
     *
     * @param pattern the trim pattern
     */
    public SmithingTrimRecipe(@NotNull NamespacedKey key, @NotNull RecipeChoice template, @NotNull RecipeChoice base, @NotNull RecipeChoice addition, @NotNull TrimPattern pattern) {
        super(key, new ItemStack(Material.AIR), base, addition);
        this.template = template == null ? RecipeChoice.empty() : template.validate(true).clone();
        this.pattern = pattern;
    }

    /**
     * Create a smithing recipe to produce the specified result ItemStack.
     *
     * @param pattern the trim pattern
     * @param copyDataComponents whether to copy the data components from the input base item to the output
     */
    public SmithingTrimRecipe(@NotNull NamespacedKey key, @NotNull RecipeChoice template, @NotNull RecipeChoice base, @NotNull RecipeChoice addition, @NotNull TrimPattern pattern, boolean copyDataComponents) {
        super(key, new ItemStack(Material.AIR), base, addition, copyDataComponents);
        this.template = template == null ? RecipeChoice.empty() : template.validate(true).clone();
        this.pattern = pattern;
    }

    /** Paper: 무늬를 주지 않는 옛 생성자는 형판 아이템에서 무늬를 고르고, 모르는 형판이면 BOLT 다. */
    private static TrimPattern patternFromTemplate(RecipeChoice template) {
        if (template instanceof RecipeChoice.ExactChoice exact) return patternFromMaterial(exact.getItemStack().getType());
        if (template instanceof RecipeChoice.MaterialChoice material) return patternFromMaterial(material.getItemStack().getType());
        return TrimPattern.BOLT;
    }

    private static TrimPattern patternFromMaterial(Material material) {
        return switch (material) {
            case BOLT_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.BOLT;
            case COAST_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.COAST;
            case DUNE_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.DUNE;
            case EYE_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.EYE;
            case FLOW_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.FLOW;
            case HOST_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.HOST;
            case RAISER_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.RAISER;
            case RIB_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.RIB;
            case SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.SENTRY;
            case SHAPER_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.SHAPER;
            case SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.SILENCE;
            case SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.SNOUT;
            case SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.SPIRE;
            case TIDE_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.TIDE;
            case VEX_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.VEX;
            case WARD_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.WARD;
            case WAYFINDER_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.WAYFINDER;
            case WILD_ARMOR_TRIM_SMITHING_TEMPLATE -> TrimPattern.WILD;
            default -> TrimPattern.BOLT;
        };
    }

    /**
     * Get the template recipe item.
     *
     * @return template choice
     */
    @NotNull // Paper - fix issues with recipe api - prevent null choices
    public RecipeChoice getTemplate() {
        return (template != null) ? template.clone() : null;
    }

    /**
     * Get the trim pattern.
     *
     * @return trim pattern
     */
    @NotNull
    public TrimPattern getTrimPattern() {
        return pattern;
    }
}
