package com.messickmedia.spirelink.entity;

/** The Spire's beasts: cube-rig monsters carried over from Tyler's Jujutsu Craft creature set, renamed for the Spire. */
public enum BeastKind {
    GNAT_SWARMER("gnat_swarmer", Rig.FLOATER, 0.55F, 10, 2, 0.28, 0, F.SWARM),
    HOLLOW_CRAWLER("hollow_crawler", Rig.QUADRUPED, 0.9F, 16, 3, 0.32, 0, 0),
    PALE_LURKER("pale_lurker", Rig.BIPED, 1.1F, 26, 5, 0.3, 2, F.AMBUSH),
    ROTMAW("rotmaw", Rig.FLOATER, 1.0F, 22, 4, 0.24, 0, F.SPIT),
    BONE_HOUND("bone_hound", Rig.QUADRUPED, 1.3F, 34, 6, 0.36, 4, F.LEAP),
    WEEPING_HULK("weeping_hulk", Rig.BIPED, 1.7F, 60, 9, 0.25, 6, F.SLAM),
    GAZER_CLUSTER("gazer_cluster", Rig.FLOATER, 1.2F, 48, 5, 0.24, 4, F.BEAM),
    // regional strains: the same rigs, bred by each floor's climate (own hides, own numbers)
    THORN_CRAWLER("thorn_crawler", "hollow_crawler", Rig.QUADRUPED, 1.0F, 22, 4, 0.33, 2, F.LEAP),
    DUNE_STALKER("dune_stalker", "pale_lurker", Rig.BIPED, 1.15F, 30, 5, 0.31, 2, F.AMBUSH),
    SAND_HOUND("sand_hound", "bone_hound", Rig.QUADRUPED, 1.25F, 32, 6, 0.37, 3, F.LEAP),
    GLOAM_MAW("gloam_maw", "rotmaw", Rig.FLOATER, 1.1F, 30, 5, 0.25, 2, F.SPIT),
    FROST_HOUND("frost_hound", "bone_hound", Rig.QUADRUPED, 1.35F, 40, 7, 0.36, 5, F.LEAP),
    RIME_HULK("rime_hulk", "weeping_hulk", Rig.BIPED, 1.75F, 70, 10, 0.24, 8, F.SLAM),
    RIME_GAZER("rime_gazer", "gazer_cluster", Rig.FLOATER, 1.25F, 52, 6, 0.24, 4, F.BEAM),
    EMBER_SWARM("ember_swarm", "gnat_swarmer", Rig.FLOATER, 0.6F, 14, 3, 0.3, 0, F.SWARM),
    CINDER_HULK("cinder_hulk", "weeping_hulk", Rig.BIPED, 1.8F, 80, 11, 0.25, 9, F.SLAM),
    VOID_GAZER("void_gazer", "gazer_cluster", Rig.FLOATER, 1.3F, 60, 7, 0.25, 5, F.BEAM);

    public enum Rig {
        QUADRUPED(0.8F, 1.0F, false), BIPED(0.6F, 1.9F, false), FLOATER(0.8F, 1.3F, true);
        public final float w, h;
        public final boolean flies;
        Rig(float w, float h, boolean flies) { this.w = w; this.h = h; this.flies = flies; }
    }

    public static final class F {
        public static final int SWARM = 1, AMBUSH = 2, SPIT = 4, LEAP = 8, SLAM = 16, BEAM = 32;
        private F() {}
    }

    public final String id, base;
    public final Rig rig;
    public final float scale, health, damage;
    public final double speed, armor;
    public final int flags;

    BeastKind(String id, Rig rig, float scale, float health, float damage, double speed, double armor, int flags) {
        this(id, id, rig, scale, health, damage, speed, armor, flags);
    }

    BeastKind(String id, String base, Rig rig, float scale, float health, float damage, double speed, double armor, int flags) {
        this.id = id; this.base = base; this.rig = rig; this.scale = scale; this.health = health; this.damage = damage; this.speed = speed; this.armor = armor; this.flags = flags;
    }

    public float width() { return Math.max(0.3F, rig.w * scale); }
    public float height() { return Math.max(0.3F, rig.h * scale); }
    public boolean has(int f) { return (flags & f) != 0; }
}
