package com.messickmedia.spirelink.entity;

/** The Spire's beasts: cube-rig monsters carried over from Tyler's Jujutsu Craft creature set, renamed for the Spire. */
public enum BeastKind {
    GNAT_SWARMER("gnat_swarmer", Rig.FLOATER, 0.55F, 10, 2, 0.28, 0, F.SWARM),
    HOLLOW_CRAWLER("hollow_crawler", Rig.QUADRUPED, 0.9F, 16, 3, 0.32, 0, 0),
    PALE_LURKER("pale_lurker", Rig.BIPED, 1.1F, 26, 5, 0.3, 2, F.AMBUSH),
    ROTMAW("rotmaw", Rig.FLOATER, 1.0F, 22, 4, 0.24, 0, F.SPIT),
    BONE_HOUND("bone_hound", Rig.QUADRUPED, 1.3F, 34, 6, 0.36, 4, F.LEAP),
    WEEPING_HULK("weeping_hulk", Rig.BIPED, 1.7F, 60, 9, 0.25, 6, F.SLAM),
    GAZER_CLUSTER("gazer_cluster", Rig.FLOATER, 1.2F, 48, 5, 0.24, 4, F.BEAM);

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

    public final String id;
    public final Rig rig;
    public final float scale, health, damage;
    public final double speed, armor;
    public final int flags;

    BeastKind(String id, Rig rig, float scale, float health, float damage, double speed, double armor, int flags) {
        this.id = id; this.rig = rig; this.scale = scale; this.health = health; this.damage = damage; this.speed = speed; this.armor = armor; this.flags = flags;
    }

    public float width() { return Math.max(0.3F, rig.w * scale); }
    public float height() { return Math.max(0.3F, rig.h * scale); }
    public boolean has(int f) { return (flags & f) != 0; }
}
