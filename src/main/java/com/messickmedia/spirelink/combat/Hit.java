package com.messickmedia.spirelink.combat;

import com.messickmedia.spirelink.net.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/** Geometry and damage for sword skills: arcs, lines, rings, dashes, and the numbers that pop out of what you hit. */
public final class Hit {
    private Hit() {}

    public static Vec3 flat(ServerPlayer p) {
        float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
    }

    public static Vec3 chest(Entity e) {
        return e.position().add(0, e.getBbHeight() * 0.55, 0);
    }

    public static boolean valid(ServerPlayer p, Entity e) {
        if (!(e instanceof LivingEntity le) || e == p || !le.isAlive() || e instanceof ArmorStand) return false;
        if (e instanceof Player) return false; // sword skills never hit players
        return !(e instanceof net.minecraft.world.entity.TamableAnimal t && t.isOwnedBy(p));
    }

    /** Targets in front of the player within an arc (degrees, horizontal) and radius. */
    public static List<LivingEntity> arc(ServerPlayer p, double radius, double arcDeg) {
        return arc(p, p.position(), flat(p), radius, arcDeg);
    }

    public static List<LivingEntity> arc(ServerPlayer p, Vec3 from, Vec3 dir, double radius, double arcDeg) {
        List<LivingEntity> out = new ArrayList<>();
        AABB box = new AABB(from, from).inflate(radius + 1, 3, radius + 1);
        double cos = Math.cos(Math.toRadians(arcDeg / 2));
        for (Entity e : p.level().getEntities(p, box)) {
            if (!valid(p, e)) continue;
            Vec3 to = e.position().subtract(from);
            Vec3 h = new Vec3(to.x, 0, to.z);
            double dist = h.length() - e.getBbWidth() / 2;
            if (dist > radius || Math.abs(to.y) > 3.2) continue;
            if (arcDeg < 360 && h.lengthSqr() > 0.04 && h.normalize().dot(dir) < cos) continue;
            out.add((LivingEntity) e);
        }
        return out;
    }

    /** Targets along a line of the given width. */
    public static List<LivingEntity> line(ServerPlayer p, Vec3 a, Vec3 b, double width) {
        List<LivingEntity> out = new ArrayList<>();
        AABB box = new AABB(a, b).inflate(width + 1);
        Vec3 ab = b.subtract(a);
        double len2 = Math.max(1e-4, ab.lengthSqr());
        for (Entity e : p.level().getEntities(p, box)) {
            if (!valid(p, e)) continue;
            Vec3 c = chest(e);
            double t = Mth.clamp(c.subtract(a).dot(ab) / len2, 0, 1);
            Vec3 near = a.add(ab.scale(t));
            if (near.distanceTo(c) <= width + e.getBbWidth() / 2) out.add((LivingEntity) e);
        }
        return out;
    }

    public static List<LivingEntity> ring(ServerPlayer p, Vec3 c, double radius) {
        return arc(p, c, flat(p), radius, 360);
    }

    public static LivingEntity nearest(ServerPlayer p, double range) {
        return arc(p, range, 360).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    /** One hit of a sword skill. Damage grows with the weapon, the skill's multiplier and the player's level. */
    public static boolean strike(ServerPlayer p, LivingEntity target, float mult, int color) {
        double base = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        var data = com.messickmedia.spirelink.world.Spire.data(p);
        int level = data.level;
        boolean crit = p.getRandom().nextFloat() < 0.12F;
        float amount = (float) (base * mult * data.chargeMult * (1 + 0.025 * (level - 1)) * (crit ? 1.5 : 1));
        target.invulnerableTime = 0;
        boolean hurt = target.hurt(p.damageSources().playerAttack(p), amount);
        if (hurt) {
            Vec3 c = chest(target);
            ServerLevel lvl = p.serverLevel();
            Fx.send(lvl, Fx.DAMAGE, crit ? 0xFFE45C : 0xFFFFFF, (float) c.x, (float) c.y + 0.6F, (float) c.z, amount, crit ? 1 : 0);
            Fx.send(lvl, Fx.BURST, color, (float) c.x, (float) c.y, (float) c.z, 0.5F, crit ? 14 : 8);
        }
        return hurt;
    }

    public static void strikeAll(ServerPlayer p, List<LivingEntity> targets, float mult, int color, Set<LivingEntity> seen) {
        for (LivingEntity t : targets) {
            strike(p, t, mult, color);
            if (seen != null) seen.add(t);
        }
    }

    public static void knock(LivingEntity t, Vec3 from, double strength, double up) {
        Vec3 d = t.position().subtract(from);
        d = new Vec3(d.x, 0, d.z);
        if (d.lengthSqr() < 1e-4) d = new Vec3(0, 0, 1);
        d = d.normalize().scale(strength);
        t.setDeltaMovement(t.getDeltaMovement().add(d.x, up, d.z));
        t.hurtMarked = true;
    }

    /** Moves the player forward step by step until something solid is in the way; returns where they ended up. */
    public static Vec3 dash(ServerPlayer p, Vec3 dir, double dist) {
        Vec3 start = p.position();
        Vec3 at = start;
        double step = 0.4;
        for (double s = step; s <= dist; s += step) {
            Vec3 next = start.add(dir.scale(s));
            AABB box = p.getBoundingBox().move(next.subtract(p.position()));
            if (!p.level().noCollision(p, box)) {
                AABB up = box.move(0, 1.05, 0);
                if (p.level().noCollision(p, up)) { next = next.add(0, 1, 0); start = start.add(0, 1, 0); }
                else break;
            }
            at = next;
        }
        // keep the feet on the ground if there is ground just below
        for (int k = 0; k < 3; k++) {
            AABB below = p.getBoundingBox().move(at.subtract(p.position())).move(0, -0.6, 0);
            if (!p.level().noCollision(p, below)) break;
            at = at.add(0, -0.5, 0);
        }
        p.teleportTo(at.x, at.y, at.z);
        p.fallDistance = 0;
        return at;
    }

    public static Vec3 eyeFront(ServerPlayer p, double ahead) {
        return p.position().add(0, 1.1, 0).add(flat(p).scale(ahead));
    }
}
