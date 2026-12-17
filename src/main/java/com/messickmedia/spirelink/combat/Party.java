package com.messickmedia.spirelink.combat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Parties of up to six: shared experience, and each other's health bars on the HUD. Kept for the server session. */
public final class Party {
    private Party() {}

    public static final int MAX = 6;
    /** member -> leader (the leader maps to themself). */
    private static final Map<UUID, UUID> LEADER = new HashMap<>();
    /** invitee -> inviter. */
    private static final Map<UUID, UUID> INVITES = new HashMap<>();

    public static void clear() {
        LEADER.clear();
        INVITES.clear();
    }

    public static List<ServerPlayer> members(ServerPlayer p) {
        List<ServerPlayer> out = new ArrayList<>();
        UUID lead = LEADER.get(p.getUUID());
        if (lead == null) { out.add(p); return out; }
        for (Map.Entry<UUID, UUID> e : LEADER.entrySet()) {
            if (!e.getValue().equals(lead)) continue;
            ServerPlayer m = p.server.getPlayerList().getPlayer(e.getKey());
            if (m != null) out.add(m);
        }
        if (!out.contains(p)) out.add(0, p);
        return out;
    }

    public static boolean same(ServerPlayer a, ServerPlayer b) {
        UUID la = LEADER.get(a.getUUID());
        return la != null && la.equals(LEADER.get(b.getUUID()));
    }

    public static void invite(ServerPlayer from, String name) {
        ServerPlayer to = from.server.getPlayerList().getPlayerByName(name);
        if (to == null || to == from) {
            from.displayClientMessage(Component.translatable("message.spirelink.party_no_player", name).withStyle(ChatFormatting.RED), true);
            return;
        }
        if (members(from).size() >= MAX) return;
        INVITES.put(to.getUUID(), from.getUUID());
        to.sendSystemMessage(Component.translatable("message.spirelink.party_invited", from.getGameProfile().getName()).withStyle(ChatFormatting.AQUA));
        from.displayClientMessage(Component.translatable("message.spirelink.party_sent", to.getGameProfile().getName()).withStyle(ChatFormatting.AQUA), true);
        com.messickmedia.spirelink.net.Net.sync(to);
    }

    public static String pendingFrom(ServerPlayer p) {
        UUID from = INVITES.get(p.getUUID());
        if (from == null) return "";
        ServerPlayer s = p.server.getPlayerList().getPlayer(from);
        return s == null ? "" : s.getGameProfile().getName();
    }

    public static void accept(ServerPlayer p) {
        UUID from = INVITES.remove(p.getUUID());
        if (from == null) return;
        ServerPlayer inviter = p.server.getPlayerList().getPlayer(from);
        if (inviter == null) return;
        leave(p);
        UUID lead = LEADER.computeIfAbsent(from, k -> from);
        LEADER.put(p.getUUID(), lead);
        for (ServerPlayer m : members(p)) {
            m.sendSystemMessage(Component.translatable("message.spirelink.party_joined", p.getGameProfile().getName()).withStyle(ChatFormatting.AQUA));
            com.messickmedia.spirelink.net.Net.sync(m);
        }
    }

    public static void leave(ServerPlayer p) {
        UUID lead = LEADER.remove(p.getUUID());
        if (lead == null) return;
        List<UUID> rest = new ArrayList<>();
        for (Map.Entry<UUID, UUID> e : LEADER.entrySet()) if (e.getValue().equals(lead)) rest.add(e.getKey());
        if (rest.size() <= 1) rest.forEach(LEADER::remove);
        else if (lead.equals(p.getUUID())) {
            UUID next = rest.get(0);
            for (UUID u : rest) LEADER.put(u, next);
        }
        for (UUID u : rest) {
            ServerPlayer m = p.server.getPlayerList().getPlayer(u);
            if (m != null) com.messickmedia.spirelink.net.Net.sync(m);
        }
    }
}
