package com.messickmedia.spirelink.net;

import com.messickmedia.spirelink.Linker;
import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.combat.Party;
import com.messickmedia.spirelink.combat.SkillDef;
import com.messickmedia.spirelink.combat.Skills;
import com.messickmedia.spirelink.combat.WeaponClass;
import com.messickmedia.spirelink.world.Spire;
import com.messickmedia.spirelink.world.SpireState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class Net {
    private Net() {}

    /** C2S: 0-2 sword skill pressed (R G V), 10-12 released, 3 menu gesture begins, 4 menu closed, 5 parry, 6-9 roll (forward, back, left, right). */
    public record Key(int key) implements CustomPacketPayload {
        public static final Type<Key> TYPE = new Type<>(SpireLink.id("key"));
        public static final StreamCodec<ByteBuf, Key> CODEC = ByteBufCodecs.VAR_INT.map(Key::new, Key::key);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** C2S menu actions: 0 unlink, 1 warp (arg floor), 2 set slot ("slot:skill"), 3 party invite (name), 4 accept, 5 leave. */
    public record Action(int action, String arg) implements CustomPacketPayload {
        public static final int UNLINK = 0, WARP = 1, SLOT = 2, INVITE = 3, ACCEPT = 4, LEAVE = 5, BUY = 6;
        public static final Type<Action> TYPE = new Type<>(SpireLink.id("action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::action, ByteBufCodecs.STRING_UTF8, Action::arg, Action::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Member(String name, float hp, float max, int level) {}

    /** S2C: everything the HUD and the link menu show for the local player. */
    public record Hud(boolean linked, boolean shattered, int level, long xp, long xpNext, int floor, int zone, int highest, int frontier,
                      long[] cleared, String[] slots, int[] cd, int chargeSlot, int freeze, String weaponClass, String[] unlocked,
                      List<Member> party, String invite, int points) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(SpireLink.id("hud"));
        public static final StreamCodec<FriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeBoolean(h.linked); b.writeBoolean(h.shattered); b.writeVarInt(h.level); b.writeVarLong(h.xp); b.writeVarLong(h.xpNext);
            b.writeVarInt(h.floor); b.writeVarInt(h.zone + 1); b.writeVarInt(h.highest); b.writeVarInt(h.frontier);
            b.writeLong(h.cleared[0]); b.writeLong(h.cleared[1]);
            for (int i = 0; i < 3; i++) { b.writeUtf(h.slots[i]); b.writeVarInt(h.cd[i]); }
            b.writeVarInt(h.chargeSlot + 1); b.writeVarInt(h.freeze); b.writeUtf(h.weaponClass);
            b.writeVarInt(h.unlocked.length);
            for (String s : h.unlocked) b.writeUtf(s);
            b.writeVarInt(h.party.size());
            for (Member m : h.party) { b.writeUtf(m.name); b.writeFloat(m.hp); b.writeFloat(m.max); b.writeVarInt(m.level); }
            b.writeUtf(h.invite); b.writeVarInt(h.points);
        }, b -> {
            boolean linked = b.readBoolean(), shattered = b.readBoolean();
            int level = b.readVarInt(); long xp = b.readVarLong(), next = b.readVarLong();
            int floor = b.readVarInt(), zone = b.readVarInt() - 1, highest = b.readVarInt(), frontier = b.readVarInt();
            long[] cl = {b.readLong(), b.readLong()};
            String[] slots = new String[3]; int[] cd = new int[3];
            for (int i = 0; i < 3; i++) { slots[i] = b.readUtf(); cd[i] = b.readVarInt(); }
            int charge = b.readVarInt() - 1, freeze = b.readVarInt(); String wc = b.readUtf();
            String[] un = new String[Math.min(32, b.readVarInt())];
            for (int i = 0; i < un.length; i++) un[i] = b.readUtf();
            int n = Math.min(8, b.readVarInt());
            List<Member> party = new ArrayList<>();
            for (int i = 0; i < n; i++) party.add(new Member(b.readUtf(), b.readFloat(), b.readFloat(), b.readVarInt()));
            String inv = b.readUtf();
            return new Hud(linked, shattered, level, xp, next, floor, zone, highest, frontier, cl, slots, cd, charge, freeze, wc, un, party, inv, b.readVarInt());
        });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** S2C: the Sovereign bar. phase counts down the four HP stacks; warning is a translated key shown flashing. */
    public record Boss(int entityId, int floor, float hp, float max, int phase, String warning, boolean active) implements CustomPacketPayload {
        public static final Type<Boss> TYPE = new Type<>(SpireLink.id("boss"));
        public static final StreamCodec<FriendlyByteBuf, Boss> CODEC = StreamCodec.of((b, s) -> {
            b.writeVarInt(s.entityId); b.writeVarInt(s.floor); b.writeFloat(s.hp); b.writeFloat(s.max); b.writeVarInt(s.phase); b.writeUtf(s.warning); b.writeBoolean(s.active);
        }, b -> new Boss(b.readVarInt(), b.readVarInt(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readUtf(), b.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** S2C: a player is (or stops) opening the link menu, so everyone draws the swipe and the floating panel. */
    public record Gesture(int entityId, boolean open) implements CustomPacketPayload {
        public static final Type<Gesture> TYPE = new Type<>(SpireLink.id("gesture"));
        public static final StreamCodec<ByteBuf, Gesture> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Gesture::entityId, ByteBufCodecs.BOOL, Gesture::open, Gesture::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** S2C: the link transition (white-out and rings) and the floor-building progress screen. */
    public record Screen(int mode, int floor, float progress) implements CustomPacketPayload {
        public static final int FLASH = 0, LOADING = 1;
        public static final Type<Screen> TYPE = new Type<>(SpireLink.id("screen"));
        public static final StreamCodec<ByteBuf, Screen> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Screen::mode, ByteBufCodecs.VAR_INT, Screen::floor, ByteBufCodecs.FLOAT, Screen::progress, Screen::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** S2C: a player rolls; yaw is the world direction of the roll in radians. */
    public record Roll(int entityId, float yaw) implements CustomPacketPayload {
        public static final Type<Roll> TYPE = new Type<>(SpireLink.id("roll"));
        public static final StreamCodec<ByteBuf, Roll> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Roll::entityId, ByteBufCodecs.FLOAT, Roll::yaw, Roll::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** S2C: a merchant's wares (items and point prices) and the buyer's balance; opens or refreshes the shop screen. */
    public record Shop(int floor, String merchant, List<net.minecraft.world.item.ItemStack> items, List<Integer> prices, int points) implements CustomPacketPayload {
        public static final Type<Shop> TYPE = new Type<>(SpireLink.id("shop"));
        public static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, Shop> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Shop::floor, ByteBufCodecs.STRING_UTF8, Shop::merchant,
                net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(32)), Shop::items,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(32)), Shop::prices, ByteBufCodecs.VAR_INT, Shop::points, Shop::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** S2C: points gained, for the HUD's floating "+N P" ticker. */
    public record Gain(int amount, String source) implements CustomPacketPayload {
        public static final Type<Gain> TYPE = new Type<>(SpireLink.id("gain"));
        public static final StreamCodec<ByteBuf, Gain> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Gain::amount, ByteBufCodecs.STRING_UTF8, Gain::source, Gain::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Indirection so common handlers never load client classes on a dedicated server. */
    public static final class Sink {
        public static Consumer<Hud> hud = h -> { };
        public static Consumer<Boss> boss = h -> { };
        public static Consumer<Fx> fx = h -> { };
        public static Consumer<Gesture> gesture = h -> { };
        public static Consumer<Screen> screen = h -> { };
        public static Consumer<Roll> roll = h -> { };
        public static Consumer<Shop> shop = h -> { };
        public static Consumer<Gain> gain = h -> { };
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToServer(Key.TYPE, Key.CODEC, Net::onKey);
        r.playToServer(Action.TYPE, Action.CODEC, Net::onAction);
        r.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> c.enqueueWork(() -> Sink.hud.accept(p)));
        r.playToClient(Boss.TYPE, Boss.CODEC, (p, c) -> c.enqueueWork(() -> Sink.boss.accept(p)));
        r.playToClient(Fx.TYPE, Fx.CODEC, (p, c) -> c.enqueueWork(() -> Sink.fx.accept(p)));
        r.playToClient(Gesture.TYPE, Gesture.CODEC, (p, c) -> c.enqueueWork(() -> Sink.gesture.accept(p)));
        r.playToClient(Screen.TYPE, Screen.CODEC, (p, c) -> c.enqueueWork(() -> Sink.screen.accept(p)));
        r.playToClient(Roll.TYPE, Roll.CODEC, (p, c) -> c.enqueueWork(() -> Sink.roll.accept(p)));
        r.playToClient(Shop.TYPE, Shop.CODEC, (p, c) -> c.enqueueWork(() -> Sink.shop.accept(p)));
        r.playToClient(Gain.TYPE, Gain.CODEC, (p, c) -> c.enqueueWork(() -> Sink.gain.accept(p)));
    }

    private static void onKey(Key p, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !player.isAlive()) return;
        int k = p.key();
        if (k >= 0 && k <= 2) Skills.use(player, k);
        else if (k == 3 || k == 4) PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new Gesture(player.getId(), k == 3));
        else if (k == 5) com.messickmedia.spirelink.combat.Defense.parry(player);
        else if (k >= 6 && k <= 9) com.messickmedia.spirelink.combat.Defense.roll(player, k - 6);
        else if (k >= 10 && k <= 12) Skills.release(player, k - 10);
        sync(player);
    }

    private static void onAction(Action a, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer p)) return;
        switch (a.action()) {
            case Action.UNLINK -> Spire.unlink(p, false);
            case Action.WARP -> {
                try { Spire.warp(p, Integer.parseInt(a.arg())); } catch (NumberFormatException ignored) { }
            }
            case Action.SLOT -> {
                String[] parts = a.arg().split(":", 2);
                if (parts.length == 2) {
                    try { Skills.assign(p, Integer.parseInt(parts[0]), parts[1]); } catch (NumberFormatException ignored) { }
                }
            }
            case Action.INVITE -> Party.invite(p, a.arg());
            case Action.ACCEPT -> Party.accept(p);
            case Action.LEAVE -> Party.leave(p);
            case Action.BUY -> {
                try { com.messickmedia.spirelink.world.Shop.buy(p, Integer.parseInt(a.arg())); } catch (NumberFormatException ignored) { }
            }
            default -> { }
        }
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        Linker d = Spire.data(p);
        SpireState st = SpireState.get(p.server);
        WeaponClass wc = WeaponClass.of(p.getMainHandItem());
        String[] slots = new String[3];
        int[] cd = new int[3];
        for (int i = 0; i < 3; i++) {
            SkillDef s = Skills.slot(p, d, i);
            slots[i] = s == null ? "" : s.id();
            cd[i] = d.cooldown[i] <= 0 ? 0 : Math.min(100, Math.round(100F * d.cooldown[i] / Math.max(1, d.cooldownMax[i])));
        }
        List<String> un = new ArrayList<>();
        if (wc != null) for (SkillDef s : Skills.forClass(wc)) if (s.level() <= d.level || p.getAbilities().instabuild) un.add(s.id());
        List<Member> party = new ArrayList<>();
        for (ServerPlayer m : Party.members(p)) {
            if (m == p) continue;
            party.add(new Member(m.getGameProfile().getName(), m.getHealth(), m.getMaxHealth(), Spire.data(m).level));
        }
        PacketDistributor.sendToPlayer(p, new Hud(d.linked, d.shattered, d.level, d.xp, Linker.xpFor(d.level), d.floor, SpireLink.inSpire(p.level()) ? d.zone : -1,
                d.highestFloor, st.frontier(), st.clearedBits(), slots, cd, d.chargeSlot, d.freezeTicks, wc == null ? "" : wc.id,
                un.toArray(new String[0]), party, Party.pendingFrom(p), d.points));
    }

    public static void linkFlash(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, new Screen(Screen.FLASH, 0, 0));
    }

    public static void loading(ServerPlayer p, int floor, float progress) {
        PacketDistributor.sendToPlayer(p, new Screen(Screen.LOADING, floor, progress));
    }

    public static void boss(Player p, Boss b) {
        if (p instanceof ServerPlayer sp) PacketDistributor.sendToPlayer(sp, b);
    }
}
