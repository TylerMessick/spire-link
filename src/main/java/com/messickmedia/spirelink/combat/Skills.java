package com.messickmedia.spirelink.combat;

import com.messickmedia.spirelink.Linker;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.world.Spire;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sword skills. Each one: the blade gathers light (charge), the system takes over the body for the strikes,
 * then a short freeze (post-motion delay) that leaves you open. Skills unlock by level per weapon class.
 */
public final class Skills {
    private Skills() {}

    public static final Map<String, SkillDef> ALL = new LinkedHashMap<>();

    private static void def(String id, WeaponClass c, int level, int charge, int cd, int post, int hits, float power, int color) {
        ALL.put(id, new SkillDef(id, c, level, charge, cd, post, hits, power, color));
    }

    static {
        WeaponClass O = WeaponClass.ONE_HANDED, R = WeaponClass.RAPIER, K = WeaponClass.KATANA, G = WeaponClass.GREATSWORD, D = WeaponClass.DAGGER, S = WeaponClass.SPEAR;
        def("rising_arc", O, 1, 6, 60, 10, 1, 1.8F, 0x7FD8FF);
        def("cross_bloom", O, 3, 7, 90, 12, 3, 3.2F, 0x9FE6FF);
        def("comet_lunge", O, 6, 9, 140, 14, 1, 2.2F, 0x5FC0FF);
        def("ninefold_gale", O, 14, 12, 320, 30, 10, 6.2F, 0xB8F1FF);
        def("needle_step", R, 1, 5, 55, 8, 1, 2.0F, 0xFFD36A);
        def("star_pin", R, 4, 7, 110, 14, 6, 4.5F, 0xFFE59A);
        def("flash_riposte", R, 9, 4, 200, 6, 1, 3.0F, 0xFFF4C8);
        def("iai_crescent", K, 1, 8, 70, 10, 1, 2.0F, 0xFF5A6E);
        def("severing_moon", K, 5, 8, 120, 16, 3, 3.8F, 0xFF7A8A);
        def("hollow_step", K, 10, 10, 220, 18, 1, 2.4F, 0xFF3048);
        def("cleaver_drop", G, 1, 10, 80, 16, 1, 2.6F, 0xFFA040);
        def("whirlwind_mill", G, 5, 10, 150, 22, 3, 2.7F, 0xFFB868);
        def("earthsplitter", G, 12, 14, 260, 26, 6, 1.8F, 0xFF8420);
        def("viper_fang", D, 1, 4, 50, 6, 2, 1.8F, 0x8CFF7A);
        def("shadow_weave", D, 6, 6, 160, 10, 1, 2.8F, 0x5DE86A);
        def("pierce_line", S, 1, 7, 65, 10, 1, 2.0F, 0xB48CFF);
        def("skyhook_vault", S, 6, 8, 170, 18, 1, 2.4F, 0xC9A8FF);
        def("hundred_rain", S, 12, 10, 240, 20, 7, 5.4F, 0x9A6CFF);
    }

    public static List<SkillDef> forClass(WeaponClass c) {
        List<SkillDef> out = new ArrayList<>();
        for (SkillDef s : ALL.values()) if (s.cls() == c) out.add(s);
        return out;
    }

    /** What's in slot i for the weapon in hand: the player's choice if it fits, else the i-th unlocked skill. */
    @Nullable
    public static SkillDef slot(ServerPlayer p, Linker d, int i) {
        WeaponClass c = WeaponClass.of(p.getMainHandItem());
        if (c == null) return null;
        boolean all = p.getAbilities().instabuild;
        SkillDef chosen = ALL.get(d.slots[i]);
        if (chosen != null && chosen.cls() == c && (all || chosen.level() <= d.level)) return chosen;
        List<SkillDef> un = new ArrayList<>();
        for (SkillDef s : forClass(c)) if (all || s.level() <= d.level) un.add(s);
        // skip skills the player put in another slot
        List<SkillDef> free = new ArrayList<>(un);
        for (int k = 0; k < 3; k++) { if (k == i) continue; final String taken = d.slots[k]; free.removeIf(s -> s.id().equals(taken)); }
        if (i < free.size()) return free.get(i);
        return null;
    }

    public static void assign(ServerPlayer p, int slot, String id) {
        if (slot < 0 || slot > 2) return;
        Linker d = Spire.data(p);
        SkillDef s = ALL.get(id);
        if (s == null && !id.isEmpty()) return;
        for (int k = 0; k < 3; k++) if (d.slots[k].equals(id)) d.slots[k] = "";
        d.slots[slot] = id;
    }

    public static void tick(ServerPlayer p, Linker d) {
        boolean changed = false;
        for (int i = 0; i < 3; i++) if (d.cooldown[i] > 0) { d.cooldown[i]--; if (d.cooldown[i] % 5 == 0) changed = true; }
        if (d.chargeSlot >= 0) changed |= tickCharge(p, d);
        if (d.freezeTicks > 0 && --d.freezeTicks == 0) changed = true;
        if (d.counterTicks > 0) d.counterTicks--;
        if (changed) Net.sync(p);
    }

    /** Longest a sword skill can be held: 30 seconds. Holding past the wind-up builds damage (x1 to x3) and light. */
    public static final int MAX_CHARGE = 20 * 30;
    public static final float MAX_MULT = 3.0F;

    public static float multFor(int held, int min) {
        float k = Math.max(0, Math.min(1, (held - min) / (float) Math.max(1, MAX_CHARGE - min)));
        return 1 + (MAX_MULT - 1) * k;
    }

    /** Key pressed: start gathering. The skill fires when the key is released (never before its wind-up) or at 30 s. */
    public static void use(ServerPlayer p, int slot) {
        Linker d = Spire.data(p);
        ServerLevel lvl = p.serverLevel();
        SkillDef s = slot(p, d, slot);
        if (s == null || d.chargeSlot >= 0 || d.freezeTicks > 0 || !d.activeSkill.isEmpty()) return;
        if (d.cooldown[slot] > 0) {
            lvl.playSound(null, p.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.4F, 1.6F);
            return;
        }
        d.chargeTicks = 0;
        d.chargeMin = s.charge();
        d.chargeHeld = true;
        d.chargeSlot = slot;
        d.activeSkill = s.id();
        d.chargeMult = 1;
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1, false, false, false));
        Fx.send(lvl, Fx.CHARGE, s.color(), p.getId(), s.charge(), MAX_CHARGE);
        sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 0.8F);
        sound(p, SoundEvents.BEACON_POWER_SELECT, 0.35F, 2.0F);
        Net.sync(p);
    }

    /** Key released. */
    public static void release(ServerPlayer p, int slot) {
        Linker d = Spire.data(p);
        if (d.chargeSlot == slot) d.chargeHeld = false;
    }

    private static boolean tickCharge(ServerPlayer p, Linker d) {
        int slot = d.chargeSlot;
        SkillDef s = ALL.get(d.activeSkill);
        if (s == null) { d.chargeSlot = -1; d.activeSkill = ""; return true; }
        d.chargeTicks++;
        if (d.chargeTicks % 10 == 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1, false, false, false));
        int over = d.chargeTicks - d.chargeMin;
        // the hum climbs as the blade fills with light; a bell at each third of the way, a peal at full
        if (over > 0 && over % 20 == 0) sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.25F + 0.5F * (d.chargeTicks / (float) MAX_CHARGE), 0.7F + 1.1F * (d.chargeTicks / (float) MAX_CHARGE));
        int third = (MAX_CHARGE - d.chargeMin) / 3;
        if (over > 0 && third > 0 && over % third == 0) {
            sound(p, SoundEvents.BELL_BLOCK, 0.7F, 0.8F + 0.3F * (over / third));
            Fx.send(p.serverLevel(), Fx.RING, s.color(), (float) p.getX(), (float) p.getY() + 0.1F, (float) p.getZ(), 1.5F + over / third, 14);
        }
        if ((d.chargeHeld && d.chargeTicks < MAX_CHARGE) || d.chargeTicks < d.chargeMin) return false;
        fire(p, d, slot, s);
        return true;
    }

    private static void fire(ServerPlayer p, Linker d, int slot, SkillDef s) {
        d.chargeSlot = -1;
        d.chargeHeld = false;
        if (!p.isAlive() || p.isRemoved() || WeaponClass.of(p.getMainHandItem()) != s.cls()) {
            d.activeSkill = "";
            Fx.send(p.serverLevel(), Fx.CHARGE, s.color(), p.getId(), 0, 1);
            Net.sync(p);
            return;
        }
        d.chargeMult = multFor(d.chargeTicks, d.chargeMin);
        if (d.chargeMult > 1.05F) {
            Vec3 c = p.position().add(0, 1, 0);
            Fx.send(p.serverLevel(), Fx.BURST, s.color(), (float) c.x, (float) c.y, (float) c.z, 0.6F + d.chargeMult * 0.5F, Math.round(10 + 12 * d.chargeMult));
            if (d.chargeMult >= MAX_MULT - 0.01F) {
                Fx.send(p.serverLevel(), Fx.PILLAR, s.color(), (float) p.getX(), (float) p.getY(), (float) p.getZ(), 1.2F, 7F, 22);
                sound(p, SoundEvents.TRIDENT_THUNDER.value(), 0.6F, 1.6F);
            }
        }
        int duration = run(p, s);
        Fx.send(p.serverLevel(), Fx.CHARGE, s.color(), p.getId(), 0, duration);
        Scheduler.schedule(Math.max(1, duration), () -> {
            d.activeSkill = "";
            d.chargeMult = 1;
            d.freezeTicks = s.post();
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, s.post(), 5, false, false, false));
            d.cooldown[slot] = s.cooldown();
            d.cooldownMax[slot] = s.cooldown();
            Net.sync(p);
        });
    }

    private static void sound(ServerPlayer p, SoundEvent e, float vol, float pitch) {
        p.level().playSound(null, p.blockPosition(), e, SoundSource.PLAYERS, vol, pitch);
    }

    private static void swish(ServerPlayer p, float pitch) {
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, pitch);
    }

    /** Slash effect in front of the player. roll: 0 = flat sweep, 90 = vertical, between = diagonals. */
    private static void slashFx(ServerPlayer p, int color, float yawOff, float roll, float radius, float arc, int life) {
        Vec3 c = p.position().add(0, 1.15, 0);
        Fx.send(p.serverLevel(), Fx.SLASH, color, (float) c.x, (float) c.y, (float) c.z, p.getYRot() + yawOff, 0, roll, radius, arc, life);
    }

    /** Runs the strikes; returns how many ticks they last. */
    private static int run(ServerPlayer p, SkillDef s) {
        ServerLevel lvl = p.serverLevel();
        int col = s.color();
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        switch (s.id()) {
            // ---------------------------------------------------------------- one-handed
            case "rising_arc" -> {
                slashFx(p, col, 0, 90, 3.2F, 150, 8);
                swish(p, 1.3F);
                for (LivingEntity t : Hit.arc(p, 3.2, 110)) { Hit.strike(p, t, 1.8F, col); Hit.knock(t, p.position(), 0.2, 0.65); }
                return 4;
            }
            case "cross_bloom" -> {
                Set<LivingEntity> first = new HashSet<>();
                slashFx(p, col, 0, 45, 3.0F, 150, 9);
                swish(p, 1.2F);
                Hit.strikeAll(p, Hit.arc(p, 3.0, 120), 1.3F, col, first);
                Scheduler.schedule(4, () -> {
                    slashFx(p, col, 0, -45, 3.0F, 150, 9);
                    swish(p, 1.4F);
                    for (LivingEntity t : Hit.arc(p, 3.0, 120)) {
                        Hit.strike(p, t, 1.3F, col);
                        if (first.contains(t)) Scheduler.schedule(2, () -> {
                            Hit.strike(p, t, 0.6F, 0xFFFFFF);
                            Vec3 c = Hit.chest(t);
                            Fx.send(lvl, Fx.BURST, col, (float) c.x, (float) c.y, (float) c.z, 0.9F, 18);
                        });
                    }
                });
                return 8;
            }
            case "comet_lunge" -> {
                Vec3 a = p.position();
                Vec3 end = Hit.dash(p, Hit.flat(p), 7.5);
                Fx.send(lvl, Fx.AFTERIMAGE, col, (float) a.x, (float) a.y + 1, (float) a.z, (float) end.x, (float) end.y + 1, (float) end.z, 10);
                Vec3 tip = end.add(Hit.flat(p).scale(1.8)).add(0, 1.1, 0);
                Fx.send(lvl, Fx.THRUST, col, (float) end.x, (float) end.y + 1.1F, (float) end.z, (float) tip.x, (float) tip.y, (float) tip.z, 0.5F, 8);
                swish(p, 0.8F);
                sound(p, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7F, 1.4F);
                for (LivingEntity t : Hit.line(p, a.add(0, 1, 0), tip, 1.4)) { Hit.strike(p, t, 2.2F, col); Hit.knock(t, a, 0.7, 0.2); }
                return 3;
            }
            case "ninefold_gale" -> {
                float[] rolls = {20, -30, 60, -60, 0, 80, -80, 35, -15};
                for (int i = 0; i < 9; i++) {
                    final int k = i;
                    Scheduler.schedule(1 + i * 2, () -> {
                        slashFx(p, col, (k % 2 == 0 ? -12 : 12), rolls[k], 3.4F, 140, 7);
                        swish(p, 1.0F + k * 0.08F);
                        if (k % 3 == 2) Hit.dash(p, Hit.flat(p), 0.8);
                        for (LivingEntity t : Hit.arc(p, 3.4, 140)) Hit.strike(p, t, 0.55F, col);
                    });
                }
                Scheduler.schedule(21, () -> {
                    slashFx(p, 0xFFFFFF, 0, 0, 4.4F, 220, 12);
                    sound(p, SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 0.6F);
                    for (LivingEntity t : Hit.arc(p, 4.4, 220)) { Hit.strike(p, t, 1.2F, col); Hit.knock(t, p.position(), 0.9, 0.3); }
                });
                return 23;
            }
            // ---------------------------------------------------------------- rapier
            case "needle_step" -> {
                Vec3 a = p.position();
                Vec3 end = Hit.dash(p, Hit.flat(p), 4);
                Vec3 from = end.add(0, 1.2, 0), tip = from.add(Hit.flat(p).scale(5));
                Fx.send(lvl, Fx.AFTERIMAGE, col, (float) a.x, (float) a.y + 1, (float) a.z, (float) end.x, (float) end.y + 1, (float) end.z, 8);
                Fx.send(lvl, Fx.THRUST, col, (float) from.x, (float) from.y, (float) from.z, (float) tip.x, (float) tip.y, (float) tip.z, 0.3F, 7);
                swish(p, 1.8F);
                Hit.strikeAll(p, Hit.line(p, from, tip, 0.9), 2.0F, col, null);
                return 3;
            }
            case "star_pin" -> {
                float[] offs = {0, -14, 14, -7, 7};
                float[] ups = {0, 0.5F, 0.5F, -0.5F, -0.5F};
                for (int i = 0; i < 5; i++) {
                    final int k = i;
                    Scheduler.schedule(1 + i * 2, () -> {
                        float yaw = (p.getYRot() + offs[k]) * (float) Math.PI / 180;
                        Vec3 dir = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
                        Vec3 from = p.position().add(0, 1.2 + ups[k] * 0.3, 0), tip = from.add(dir.scale(4.2)).add(0, ups[k], 0);
                        Fx.send(lvl, Fx.THRUST, col, (float) from.x, (float) from.y, (float) from.z, (float) tip.x, (float) tip.y, (float) tip.z, 0.22F, 6);
                        swish(p, 1.7F + k * 0.05F);
                        Hit.strikeAll(p, Hit.line(p, from, tip, 0.8), 0.7F, col, null);
                    });
                }
                Scheduler.schedule(12, () -> {
                    Vec3 from = p.position().add(0, 1.2, 0), tip = from.add(Hit.flat(p).scale(5));
                    Fx.send(lvl, Fx.THRUST, 0xFFFFFF, (float) from.x, (float) from.y, (float) from.z, (float) tip.x, (float) tip.y, (float) tip.z, 0.45F, 10);
                    Fx.send(lvl, Fx.RING, col, (float) tip.x, (float) tip.y, (float) tip.z, 1.6F, 10);
                    sound(p, SoundEvents.AMETHYST_BLOCK_BREAK, 1.0F, 1.6F);
                    for (LivingEntity t : Hit.line(p, from, tip, 1.0)) { Hit.strike(p, t, 1.0F, col); Hit.knock(t, p.position(), 0.6, 0.15); }
                });
                return 13;
            }
            case "flash_riposte" -> {
                Spire.data(p).counterTicks = 30;
                Fx.send(lvl, Fx.RING, col, (float) p.getX(), (float) p.getY() + 0.1F, (float) p.getZ(), 1.3F, 30);
                sound(p, SoundEvents.ARMOR_EQUIP_GOLD.value(), 1.0F, 1.5F);
                return 30;
            }
            // ---------------------------------------------------------------- katana
            case "iai_crescent" -> {
                slashFx(p, col, 0, 6, 4.2F, 210, 10);
                swish(p, 0.7F);
                sound(p, SoundEvents.TRIDENT_THROW.value(), 0.8F, 1.6F);
                for (LivingEntity t : Hit.arc(p, 4.2, 200)) {
                    Hit.strike(p, t, 2.0F, col);
                    Scheduler.repeat(3, 10, k -> { if (t.isAlive()) Hit.strike(p, t, 0.15F, 0xAA1030); });
                }
                return 4;
            }
            case "severing_moon" -> {
                slashFx(p, col, 0, 0, 3.6F, 170, 8);
                swish(p, 0.9F);
                Hit.strikeAll(p, Hit.arc(p, 3.6, 160), 1.1F, col, null);
                Scheduler.schedule(5, () -> {
                    slashFx(p, col, 0, -55, 3.6F, 170, 8);
                    swish(p, 1.1F);
                    Hit.strikeAll(p, Hit.arc(p, 3.6, 150), 1.1F, col, null);
                });
                Scheduler.schedule(11, () -> {
                    slashFx(p, 0xFFFFFF, 0, 90, 4.0F, 180, 12);
                    sound(p, SoundEvents.TRIDENT_THROW.value(), 1.0F, 0.9F);
                    for (LivingEntity t : Hit.arc(p, 4.0, 90)) { Hit.strike(p, t, 1.6F, col); Hit.knock(t, p.position(), 0.3, -0.4); }
                });
                return 12;
            }
            case "hollow_step" -> {
                Vec3 a = p.position().add(0, 1, 0);
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 8, 0, false, false, false));
                Vec3 end = Hit.dash(p, Hit.flat(p), 8);
                Vec3 b = end.add(0, 1, 0);
                Fx.send(lvl, Fx.AFTERIMAGE, col, (float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y, (float) b.z, 12);
                List<LivingEntity> cut = Hit.line(p, a, b, 1.5);
                sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6F, 1.8F);
                Scheduler.schedule(7, () -> {
                    sound(p, SoundEvents.TRIDENT_THROW.value(), 1.0F, 1.2F);
                    for (LivingEntity t : cut) {
                        if (!t.isAlive()) continue;
                        Vec3 c = Hit.chest(t);
                        Fx.send(lvl, Fx.SLASH, col, (float) c.x, (float) c.y, (float) c.z, p.getYRot() + 90, 0, 35, 1.4F, 200, 10);
                        Hit.strike(p, t, 2.4F, col);
                    }
                });
                return 8;
            }
            // ---------------------------------------------------------------- greatsword
            case "cleaver_drop" -> {
                p.setDeltaMovement(p.getDeltaMovement().add(Hit.flat(p).scale(0.35)).add(0, 0.55, 0));
                p.hurtMarked = true;
                Scheduler.schedule(9, () -> {
                    Vec3 c = p.position().add(Hit.flat(p).scale(1.5));
                    slashFx(p, col, 0, 90, 3.0F, 120, 8);
                    Fx.send(lvl, Fx.RING, col, (float) c.x, (float) p.getY() + 0.1F, (float) c.z, 4.5F, 14);
                    Fx.send(lvl, Fx.BURST, 0x8A7560, (float) c.x, (float) p.getY() + 0.3F, (float) c.z, 1.6F, 26);
                    sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 1.3F);
                    p.fallDistance = 0;
                    for (LivingEntity t : Hit.ring(p, c, 4.5)) { Hit.strike(p, t, 2.6F, col); Hit.knock(t, c, 0.8, 0.45); }
                });
                return 10;
            }
            case "whirlwind_mill" -> {
                for (int i = 0; i < 3; i++) {
                    final int k = i;
                    Scheduler.schedule(1 + i * 6, () -> {
                        slashFx(p, k == 2 ? 0xFFFFFF : col, k * 120, 4, 4.0F, 360, 8);
                        swish(p, 0.7F + k * 0.1F);
                        for (LivingEntity t : Hit.arc(p, 4.0, 360)) {
                            Hit.strike(p, t, 0.9F, col);
                            Hit.knock(t, p.position(), k == 2 ? 1.0 : -0.25, 0.1);
                        }
                    });
                }
                return 14;
            }
            case "earthsplitter" -> {
                Vec3 dir = Hit.flat(p), start = p.position().add(dir.scale(1.5));
                slashFx(p, col, 0, 90, 3.0F, 120, 8);
                sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 0.8F);
                Set<LivingEntity> hit = new HashSet<>();
                for (int i = 0; i < 6; i++) {
                    final int k = i;
                    Scheduler.schedule(1 + i * 2, () -> {
                        Vec3 c = start.add(dir.scale(k * 2.2));
                        int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(c.x), (int) Math.floor(c.z));
                        if (Math.abs(y - p.getY()) < 4) c = new Vec3(c.x, y, c.z);
                        Fx.send(lvl, Fx.RING, col, (float) c.x, (float) c.y + 0.1F, (float) c.z, 1.8F, 10);
                        Fx.send(lvl, Fx.BURST, 0x7A6A58, (float) c.x, (float) c.y + 0.2F, (float) c.z, 1.0F, 14);
                        lvl.playSound(null, net.minecraft.core.BlockPos.containing(c), SoundEvents.DRIPSTONE_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
                        for (LivingEntity t : Hit.ring(p, c, 2.0)) {
                            if (!hit.add(t)) continue;
                            Hit.strike(p, t, 1.8F, col);
                            Hit.knock(t, c, 0.2, 0.7);
                        }
                    });
                }
                return 12;
            }
            // ---------------------------------------------------------------- dagger
            case "viper_fang" -> {
                for (int i = 0; i < 2; i++) {
                    final int k = i;
                    Scheduler.schedule(1 + i * 3, () -> {
                        Vec3 from = p.position().add(0, 1.1, 0), tip = from.add(Hit.flat(p).scale(2.8));
                        Fx.send(lvl, Fx.THRUST, col, (float) from.x, (float) from.y + (k == 0 ? 0.15F : -0.15F), (float) from.z, (float) tip.x, (float) tip.y, (float) tip.z, 0.18F, 5);
                        swish(p, 1.9F);
                        for (LivingEntity t : Hit.line(p, from, tip, 0.9)) {
                            Hit.strike(p, t, 0.9F, col);
                            t.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
                        }
                    });
                }
                return 5;
            }
            case "shadow_weave" -> {
                LivingEntity t = Hit.nearest(p, 8);
                if (t == null) return 1;
                Vec3 a = p.position().add(0, 1, 0);
                Vec3 behind = t.position().add(t.getLookAngle().multiply(1, 0, 1).normalize().scale(-1.3));
                p.teleportTo(behind.x, t.getY(), behind.z);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Hit.chest(t));
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 10, 0, false, false, false));
                Fx.send(lvl, Fx.AFTERIMAGE, col, (float) a.x, (float) a.y, (float) a.z, (float) behind.x, (float) t.getY() + 1, (float) behind.z, 10);
                sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6F, 2.0F);
                Scheduler.schedule(2, () -> {
                    Vec3 c = Hit.chest(t);
                    Fx.send(lvl, Fx.SLASH, col, (float) c.x, (float) c.y, (float) c.z, p.getYRot(), 0, -40, 1.2F, 180, 8);
                    Hit.strike(p, t, 2.8F, col);
                });
                return 3;
            }
            // ---------------------------------------------------------------- spear
            case "pierce_line" -> {
                Vec3 from = p.position().add(0, 1.2, 0), tip = from.add(Hit.flat(p).scale(7));
                Fx.send(lvl, Fx.THRUST, col, (float) from.x, (float) from.y, (float) from.z, (float) tip.x, (float) tip.y, (float) tip.z, 0.4F, 9);
                swish(p, 0.9F);
                sound(p, SoundEvents.TRIDENT_THROW.value(), 0.9F, 1.1F);
                for (LivingEntity t : Hit.line(p, from, tip, 1.0)) { Hit.strike(p, t, 2.0F, col); Hit.knock(t, p.position(), 0.5, 0.1); }
                return 3;
            }
            case "skyhook_vault" -> {
                p.setDeltaMovement(new Vec3(0, 1.15, 0));
                p.hurtMarked = true;
                sound(p, SoundEvents.TRIDENT_RIPTIDE_2.value(), 0.8F, 1.3F);
                Scheduler.schedule(11, () -> {
                    Vec3 dive = p.getLookAngle();
                    if (dive.y > -0.4) dive = new Vec3(dive.x, -0.9, dive.z);
                    p.setDeltaMovement(dive.normalize().scale(1.9));
                    p.hurtMarked = true;
                });
                Scheduler.schedule(17, () -> {
                    p.fallDistance = 0;
                    Vec3 c = p.position();
                    Fx.send(lvl, Fx.RING, col, (float) c.x, (float) c.y + 0.1F, (float) c.z, 3.8F, 14);
                    Fx.send(lvl, Fx.PILLAR, col, (float) c.x, (float) c.y, (float) c.z, 0.5F, 4F, 10);
                    sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 1.5F);
                    for (LivingEntity t : Hit.ring(p, c, 3.8)) { Hit.strike(p, t, 2.4F, col); Hit.knock(t, c, 0.7, 0.4); }
                });
                Scheduler.schedule(20, () -> p.fallDistance = 0);
                return 18;
            }
            case "hundred_rain" -> {
                for (int i = 0; i < 7; i++) {
                    final int k = i;
                    Scheduler.schedule(1 + i * 2, () -> {
                        float off = (k - 3) * 8;
                        float yaw = (p.getYRot() + off) * (float) Math.PI / 180;
                        Vec3 dir = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
                        Vec3 from = p.position().add(0, 1.2, 0), tip = from.add(dir.scale(5.5)).add(0, (k % 2) * 0.4 - 0.2, 0);
                        Fx.send(lvl, Fx.THRUST, k == 6 ? 0xFFFFFF : col, (float) from.x, (float) from.y, (float) from.z, (float) tip.x, (float) tip.y, (float) tip.z, k == 6 ? 0.5F : 0.25F, 6);
                        swish(p, 1.2F + k * 0.07F);
                        Hit.strikeAll(p, Hit.line(p, from, tip, 0.9), k == 6 ? 1.2F : 0.6F, col, null);
                    });
                }
                return 14;
            }
            default -> { return 1; }
        }
    }

    /** Flash Riposte: an attack during the stance is turned aside and answered from behind. */
    public static boolean riposte(ServerPlayer p, LivingEntity attacker) {
        Linker d = Spire.data(p);
        if (d.counterTicks <= 0 || attacker == null) return false;
        d.counterTicks = 0;
        int col = ALL.get("flash_riposte").color();
        Vec3 a = p.position().add(0, 1, 0);
        Vec3 behind = attacker.position().add(attacker.getLookAngle().multiply(1, 0, 1).normalize().scale(-1.4));
        p.teleportTo(behind.x, attacker.getY(), behind.z);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Hit.chest(attacker));
        ServerLevel lvl = p.serverLevel();
        Fx.send(lvl, Fx.AFTERIMAGE, col, (float) a.x, (float) a.y, (float) a.z, (float) behind.x, (float) attacker.getY() + 1, (float) behind.z, 8);
        Vec3 from = p.position().add(0, 1.2, 0), tip = Hit.chest(attacker).add(Hit.flat(p).scale(1.5));
        Fx.send(lvl, Fx.THRUST, 0xFFFFFF, (float) from.x, (float) from.y, (float) from.z, (float) tip.x, (float) tip.y, (float) tip.z, 0.45F, 10);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 2.0F);
        Hit.strike(p, attacker, 3.0F, col);
        return true;
    }
}
