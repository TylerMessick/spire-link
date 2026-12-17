package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.Linker;
import com.messickmedia.spirelink.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;

/** Points: the Spire's currency. Bosses, mini-bosses and cleared hordes pay out; village merchants take them. */
public final class Points {
    private Points() {}

    public static void award(ServerPlayer p, int amount, Component source) {
        if (amount <= 0) return;
        Linker d = Spire.data(p);
        d.points += amount;
        p.sendSystemMessage(Component.translatable("message.spirelink.points", amount, source, d.points).withStyle(ChatFormatting.GOLD));
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.4F, 1.3F);
        PacketDistributor.sendToPlayer(p, new Net.Gain(amount, source.getString()));
        Net.sync(p);
    }

    public static boolean spend(ServerPlayer p, int amount) {
        Linker d = Spire.data(p);
        if (p.getAbilities().instabuild) return true;
        if (d.points < amount) return false;
        d.points -= amount;
        return true;
    }
}
