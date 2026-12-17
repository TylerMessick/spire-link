package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.entity.BeastKind;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/** One look for a floor: ground, stone, town masonry, trees, light and the monsters that roam it. */
public record Theme(String id, int color, Block top, Block sub, Block stone, Block path, Block brick, Block brickAlt, Block accent,
                    Block log, Block planks, Block leaves, Block roof, Block glow, List<Block> flora, Tree tree,
                    List<java.util.function.Supplier<? extends EntityType<?>>> mobs, String boss) {

    public enum Tree { BROAD, PALM, CONIFER, FUNGUS, BLOSSOM }

    public static final List<Theme> ALL = List.of(
            new Theme("verdant", 0x7BD66A, Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.STONE, Blocks.DIRT_PATH, Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS,
                    Blocks.CHISELED_STONE_BRICKS, Blocks.OAK_LOG, Blocks.SPRUCE_PLANKS, Blocks.OAK_LEAVES, Blocks.DARK_OAK_SLAB, Blocks.SEA_LANTERN,
                    List.of(Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY),
                    Tree.BROAD, beasts(BeastKind.GNAT_SWARMER, BeastKind.HOLLOW_CRAWLER, BeastKind.THORN_CRAWLER, BeastKind.BONE_HOUND, BeastKind.PALE_LURKER), "thornhide"),
            new Theme("dunescar", 0xE8C46A, Blocks.SAND, Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.SANDSTONE,
                    Blocks.CHISELED_SANDSTONE, Blocks.JUNGLE_LOG, Blocks.JUNGLE_PLANKS, Blocks.JUNGLE_LEAVES, Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.OCHRE_FROGLIGHT,
                    List.of(Blocks.DEAD_BUSH, Blocks.DEAD_BUSH, Blocks.SHORT_GRASS),
                    Tree.PALM, beasts(BeastKind.DUNE_STALKER, BeastKind.SAND_HOUND, BeastKind.ROTMAW, BeastKind.HOLLOW_CRAWLER, BeastKind.GNAT_SWARMER), "sunscale"),
            new Theme("rimefrost", 0x9FDCFF, Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.STONE, Blocks.PACKED_ICE, Blocks.POLISHED_DIORITE, Blocks.CALCITE,
                    Blocks.BLUE_ICE, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LEAVES, Blocks.SPRUCE_SLAB, Blocks.SEA_LANTERN,
                    List.of(Blocks.SHORT_GRASS),
                    Tree.CONIFER, beasts(BeastKind.FROST_HOUND, BeastKind.RIME_HULK, BeastKind.RIME_GAZER, BeastKind.PALE_LURKER, BeastKind.BONE_HOUND), "rimecrown"),
            new Theme("cinderdeep", 0xFF7A3A, Blocks.BLACKSTONE, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS,
                    Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.GILDED_BLACKSTONE, Blocks.CRIMSON_STEM, Blocks.CRIMSON_PLANKS, Blocks.NETHER_WART_BLOCK,
                    Blocks.CRIMSON_SLAB, Blocks.SHROOMLIGHT, List.of(Blocks.CRIMSON_ROOTS, Blocks.CRIMSON_FUNGUS),
                    Tree.FUNGUS, beasts(BeastKind.EMBER_SWARM, BeastKind.CINDER_HULK, BeastKind.VOID_GAZER, BeastKind.SAND_HOUND, BeastKind.WEEPING_HULK), "ashmaw"),
            new Theme("gloamspire", 0xC58BFF, Blocks.MOSS_BLOCK, Blocks.DEEPSLATE, Blocks.DEEPSLATE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS,
                    Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.AMETHYST_BLOCK, Blocks.CHERRY_LOG, Blocks.CHERRY_PLANKS, Blocks.CHERRY_LEAVES,
                    Blocks.DEEPSLATE_TILE_SLAB, Blocks.PEARLESCENT_FROGLIGHT, List.of(Blocks.PINK_PETALS, Blocks.SHORT_GRASS, Blocks.AZURE_BLUET),
                    Tree.BLOSSOM, beasts(BeastKind.GLOAM_MAW, BeastKind.PALE_LURKER, BeastKind.GAZER_CLUSTER, BeastKind.WEEPING_HULK, BeastKind.THORN_CRAWLER), "nightglass"));

    @SafeVarargs
    private static List<java.util.function.Supplier<? extends EntityType<?>>> beasts(BeastKind... ks) {
        List<java.util.function.Supplier<? extends EntityType<?>>> out = new java.util.ArrayList<>();
        for (BeastKind k : ks) out.add(() -> com.messickmedia.spirelink.registry.ModRegistries.beast(k));
        return List.copyOf(out);
    }

    /** 1-4 Verdant, 5-7 Dunescar, 8-10 Gloamspire (Kaos), 11-14 Rimefrost, 15-20 Cinderdeep (Rhazul). */
    public static Theme of(int floor) {
        if (floor <= 4) return ALL.get(0);
        if (floor <= 7) return ALL.get(1);
        if (floor <= 10) return ALL.get(4);
        if (floor <= 14) return ALL.get(2);
        return ALL.get(3);
    }
}
