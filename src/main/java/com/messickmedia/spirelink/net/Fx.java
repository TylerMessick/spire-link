package com.messickmedia.spirelink.net;

import com.messickmedia.spirelink.SpireLink;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * One 3D effect, drawn by FxClient. Parameters per kind (all floats):
 * SLASH     cx cy cz yawDeg pitchDeg rollDeg radius arcDeg life     crescent ribbon of light swept along an arc
 * THRUST    ax ay az bx by bz width life                           a spear of light with a ring at the tip
 * RING      x y z radius life                                       expanding ground shockwave
 * BURST     x y z spread count                                      tumbling glowing shards
 * PILLAR    x y z radius height life                                column of light (gates, arrivals)
 * TELEGRAPH x y z radius yawDeg arcDeg life                        red danger zone on the ground (circle or cone)
 * SHATTER   x y z                                                   a player breaking into polygon shards
 * DAMAGE    x y z amount crit                                       floating damage number
 * AFTERIMAGE ax ay az bx by bz life                                 dash streak between two points
 * CHARGE    entityId ticks                                          weapon gathers light before a sword skill
 */
public record Fx(int kind, int color, float[] f) implements CustomPacketPayload {
    public static final int SLASH = 0, THRUST = 1, RING = 2, BURST = 3, PILLAR = 4, TELEGRAPH = 5, SHATTER = 6, DAMAGE = 7, AFTERIMAGE = 8, CHARGE = 9;

    public static final Type<Fx> TYPE = new Type<>(SpireLink.id("fx"));
    public static final StreamCodec<ByteBuf, Fx> CODEC = StreamCodec.of((buf, p) -> {
        VarInt.write(buf, p.kind);
        buf.writeInt(p.color);
        VarInt.write(buf, p.f.length);
        for (float v : p.f) buf.writeFloat(v);
    }, buf -> {
        int kind = VarInt.read(buf), color = buf.readInt(), n = Math.min(32, VarInt.read(buf));
        float[] f = new float[n];
        for (int i = 0; i < n; i++) f[i] = buf.readFloat();
        return new Fx(kind, color, f);
    });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void send(ServerLevel level, int kind, int color, float... f) {
        double x = kind == CHARGE ? 0 : f[0], y = kind == CHARGE ? 0 : f[1], z = kind == CHARGE ? 0 : f[2];
        if (kind == CHARGE) {
            net.minecraft.world.entity.Entity e = level.getEntity((int) f[0]);
            if (e == null) return;
            x = e.getX(); y = e.getY(); z = e.getZ();
        }
        PacketDistributor.sendToPlayersNear(level, null, x, y, z, 96, new Fx(kind, color, f));
    }
}
