package com.messickmedia.spirelink.combat;

import com.messickmedia.spirelink.Linker;
import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.world.Floors;
import com.messickmedia.spirelink.world.Spire;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Levels: experience from kills in the Spire, shared with party members nearby; each level adds health. */
public final class Progress {
    private Progress() {}

    public static final int MAX_LEVEL = 99;

    public static void onKill(ServerPlayer killer, LivingEntity victim) {
        if (!SpireLink.inSpire(killer.level())) return;
        int floor = Math.max(1, Floors.floorAt(victim.getX()));
        long xp = Math.round(victim.getMaxHealth() * (0.9 + floor * 0.25));
        java.util.List<ServerPlayer> share = new java.util.ArrayList<>();
        for (ServerPlayer m : Party.members(killer)) if (m == killer || m.distanceToSqr(killer) < 48 * 48) share.add(m);
        long each = share.size() <= 1 ? xp : Math.round(xp * 1.2 / share.size());
        for (ServerPlayer m : share) addXp(m, each);
    }

    public static void addXp(ServerPlayer p, long amount) {
        Linker d = Spire.data(p);
        if (d.level >= MAX_LEVEL) return;
        d.xp += amount;
        boolean up = false;
        while (d.level < MAX_LEVEL && d.xp >= Linker.xpFor(d.level)) {
            d.xp -= Linker.xpFor(d.level);
            d.level++;
            up = true;
        }
        if (up) {
            applyStats(p);
            p.setHealth(p.getMaxHealth());
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9F, 1.3F);
            Fx.send(p.serverLevel(), Fx.PILLAR, 0xFFE27A, (float) p.getX(), (float) p.getY(), (float) p.getZ(), 0.9F, 3.2F, 30);
            Fx.send(p.serverLevel(), Fx.RING, 0xFFE27A, (float) p.getX(), (float) p.getY() + 0.1F, (float) p.getZ(), 2.4F, 20);
            p.displayClientMessage(Component.translatable("message.spirelink.level_up", d.level).withStyle(ChatFormatting.GOLD), true);
        }
        Net.sync(p);
    }

    /** +1.5 max health per level (rounded to half hearts) and a little toughness every ten levels. */
    public static void applyStats(ServerPlayer p) {
        Linker d = Spire.data(p);
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.addOrUpdateTransientModifier(new AttributeModifier(SpireLink.id("level_health"), Math.floor((d.level - 1) * 1.5), AttributeModifier.Operation.ADD_VALUE));
        AttributeInstance tough = p.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (tough != null) tough.addOrUpdateTransientModifier(new AttributeModifier(SpireLink.id("level_toughness"), (d.level / 10) * 1.0, AttributeModifier.Operation.ADD_VALUE));
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }
}
