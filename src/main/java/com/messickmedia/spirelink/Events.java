package com.messickmedia.spirelink;

import com.messickmedia.spirelink.combat.Defense;
import com.messickmedia.spirelink.combat.Party;
import com.messickmedia.spirelink.combat.Progress;
import com.messickmedia.spirelink.combat.Scheduler;
import com.messickmedia.spirelink.combat.Skills;
import com.messickmedia.spirelink.entity.Kaos;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.registry.ModRegistries;
import com.messickmedia.spirelink.world.Floors;
import com.messickmedia.spirelink.world.Spire;
import com.messickmedia.spirelink.world.SpireState;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class Events {
    private Events() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        Scheduler.tick(e.getServer());
        Spire.tick(e.getServer());
        SelfTest.tick(e.getServer());
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        if (Boolean.getBoolean("spirelink.selftest")) SelfTest.begin(e.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        Scheduler.clear();
        Spire.clear();
        Party.clear();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Linker d = Spire.data(p);
        d.resetLive();
        Progress.applyStats(p);
        starterKit(p);
        if (d.shattered && Config.permadeath()) {
            if (Config.kick()) { p.connection.disconnect(Component.translatable("message.spirelink.shattered_kick")); return; }
            p.setGameMode(GameType.SPECTATOR);
        }
        Net.sync(p);
    }

    /** Everyone's first join: a Link Visor, the Linkweave set (worn), a Wayfarer Blade and a few crystals. Once per player. */
    private static void starterKit(ServerPlayer p) {
        var tag = p.getPersistentData();
        if (tag.getBoolean("spirelink_starter")) return;
        tag.putBoolean("spirelink_starter", true);
        var inv = p.getInventory();
        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        net.minecraft.world.item.Item[] armour = {ModRegistries.LINKWEAVE_CIRCLET.get(), ModRegistries.LINKWEAVE_COAT.get(),
                ModRegistries.LINKWEAVE_GREAVES.get(), ModRegistries.LINKWEAVE_BOOTS.get()};
        for (int i = 0; i < 4; i++) {
            net.minecraft.world.item.ItemStack piece = new net.minecraft.world.item.ItemStack(armour[i]);
            if (p.getItemBySlot(slots[i]).isEmpty()) p.setItemSlot(slots[i], piece);
            else inv.placeItemBackInInventory(piece);
        }
        inv.placeItemBackInInventory(new net.minecraft.world.item.ItemStack(ModRegistries.WAYFARER_BLADE.get()));
        inv.placeItemBackInInventory(new net.minecraft.world.item.ItemStack(ModRegistries.LINK_VISOR.get()));
        inv.placeItemBackInInventory(new net.minecraft.world.item.ItemStack(ModRegistries.MEND_CRYSTAL.get(), 3));
        inv.placeItemBackInInventory(new net.minecraft.world.item.ItemStack(ModRegistries.RECALL_CRYSTAL.get(), 2));
        p.sendSystemMessage(Component.translatable("message.spirelink.starter").withStyle(ChatFormatting.AQUA));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) Party.leave(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Linker d = Spire.data(p);
        d.resetLive();
        Progress.applyStats(p);
        p.setHealth(p.getMaxHealth());
        if (d.shattered && Config.permadeath()) {
            if (Config.kick()) p.connection.disconnect(Component.translatable("message.spirelink.shattered_kick"));
            else p.setGameMode(GameType.SPECTATOR);
        } else if (d.linked && d.floor >= 1) {
            // without permadeath you wake in the town of the floor you fell on
            int f = d.floor;
            Spire.sendTo(p, f);
        }
        Net.sync(p);
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { Spire.data(p).zone = -2; Net.sync(p); }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Linker d = Spire.data(p);
        Skills.tick(p, d);
        Defense.tick(d);
        if (SpireLink.inSpire(p.level())) {
            // no hunger in the Spire: health and skills are the whole game
            p.getFoodData().setFoodLevel(20);
            if (p.tickCount % 20 == 0 && !p.isSpectator()) Net.sync(p);
        }
        if (p.tickCount % 10 == 0 && !Party.members(p).isEmpty() && Party.members(p).size() > 1) Net.sync(p);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide) return;
        if (victim instanceof ServerPlayer p) {
            int zone = SpireLink.inSpire(p.level()) ? Floors.zone(p.getX(), p.getY(), p.getZ()) : Floors.NONE;
            if (zone == Floors.TOWN && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) { e.setCanceled(true); return; }
            if (Defense.onIncoming(p, e.getSource())) { e.setCanceled(true); return; }
            if (e.getSource().getEntity() instanceof LivingEntity attacker && Skills.riposte(p, attacker)) { e.setCanceled(true); return; }
        }
        // damage numbers for hits players land with normal swings
        if (e.getSource().getEntity() instanceof ServerPlayer attacker && victim != attacker && SpireLink.inSpire(victim.level())
                && e.getSource().getDirectEntity() == attacker && victim.invulnerableTime <= 10) {
            Vec3 c = victim.position().add(0, victim.getBbHeight() + 0.3, 0);
            Fx.send((ServerLevel) victim.level(), Fx.DAMAGE, 0xEDEDED, (float) c.x, (float) c.y, (float) c.z, e.getAmount(), 0);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide) return;
        Entity killer = e.getSource().getEntity();
        if (killer instanceof ServerPlayer p && p != victim && !(victim instanceof Kaos)) Progress.onKill(p, victim);
        if (victim instanceof ServerPlayer dead && SpireLink.inSpire(dead.level())) shatter(dead);
        if (victim.level() instanceof ServerLevel sl && com.messickmedia.spirelink.world.Elite.isElite(victim))
            com.messickmedia.spirelink.world.Elite.onDeath(sl, victim, killer instanceof ServerPlayer sp ? sp : null);
        if (victim instanceof Kaos k && killer instanceof ServerPlayer) {
            for (ServerPlayer p : ((ServerLevel) k.level()).players()) if (p.distanceToSqr(k) < 40 * 40) Progress.addXp(p, 0);
        }
    }

    /** Death in the Spire: the avatar breaks into light. With permadeath on, that's the end of this player's run. */
    private static void shatter(ServerPlayer p) {
        Linker d = Spire.data(p);
        ServerLevel lvl = p.serverLevel();
        Fx.send(lvl, Fx.SHATTER, 0x9FE6FF, (float) p.getX(), (float) p.getY() + 1, (float) p.getZ());
        lvl.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1.5F, 0.7F);
        if (!d.linked || !Config.permadeath()) return;
        d.shattered = true;
        d.linked = false;
        Component msg = Component.translatable("message.spirelink.shattered", p.getDisplayName(), Math.max(1, d.floor)).withStyle(ChatFormatting.DARK_RED);
        for (ServerPlayer o : lvl.getServer().getPlayerList().getPlayers()) o.sendSystemMessage(msg);
    }

    // ------------------------------------------------------------------ commands

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("spire")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("unlink").executes(c -> Spire.unlink(c.getSource().getPlayerOrException(), false) ? 1 : 0))
                .then(Commands.literal("warp").then(Commands.argument("floor", IntegerArgumentType.integer(1, Floors.MAX))
                        .executes(c -> Spire.warp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "floor")) ? 1 : 0)))
                .then(Commands.literal("party")
                        .then(Commands.literal("invite").then(Commands.argument("player", StringArgumentType.word())
                                .executes(c -> { Party.invite(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "player")); return 1; })))
                        .then(Commands.literal("accept").executes(c -> { Party.accept(c.getSource().getPlayerOrException()); return 1; }))
                        .then(Commands.literal("leave").executes(c -> { Party.leave(c.getSource().getPlayerOrException()); return 1; }))));

        e.getDispatcher().register(Commands.literal("spireadmin").requires(s -> s.hasPermission(2))
                .then(Commands.literal("floor").then(Commands.argument("floor", IntegerArgumentType.integer(1, Floors.MAX)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int f = IntegerArgumentType.getInteger(c, "floor");
                    Linker d = Spire.data(p);
                    if (!d.linked) { d.linked = true; d.returnDim = p.level().dimension().location().toString(); d.rx = p.getX(); d.ry = p.getY(); d.rz = p.getZ(); }
                    d.highestFloor = Math.max(d.highestFloor, f);
                    Spire.sendTo(p, f);
                    return Command.SINGLE_SUCCESS;
                })))
                .then(Commands.literal("clear").then(Commands.argument("floor", IntegerArgumentType.integer(1, Floors.MAX)).executes(c -> {
                    SpireState st = SpireState.get(c.getSource().getServer());
                    int f = IntegerArgumentType.getInteger(c, "floor");
                    for (int i = 1; i <= f; i++) st.cleared.set(i);
                    st.setDirty();
                    return Command.SINGLE_SUCCESS;
                })))
                .then(Commands.literal("level").then(Commands.argument("level", IntegerArgumentType.integer(1, Progress.MAX_LEVEL)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Spire.data(p).level = IntegerArgumentType.getInteger(c, "level");
                    Spire.data(p).xp = 0;
                    Progress.applyStats(p);
                    Net.sync(p);
                    return Command.SINGLE_SUCCESS;
                })))
                .then(Commands.literal("revive").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    Linker d = Spire.data(p);
                    d.shattered = false;
                    p.setGameMode(GameType.SURVIVAL);
                    Net.sync(p);
                    c.getSource().sendSuccess(() -> Component.translatable("message.spirelink.revived", p.getDisplayName()), true);
                    return Command.SINGLE_SUCCESS;
                })))
                .then(Commands.literal("kaos").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Kaos k = ModRegistries.KAOS.get().create(p.level());
                    if (k == null) return 0;
                    k.setup(Math.max(1, Floors.floorAt(p.getX())));
                    Vec3 at = p.position().add(p.getLookAngle().multiply(6, 0, 6));
                    k.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
                    p.level().addFreshEntity(k);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("visor").executes(c -> {
                    c.getSource().getPlayerOrException().getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(ModRegistries.LINK_VISOR.get()));
                    return Command.SINGLE_SUCCESS;
                })));
    }

    private static int status(CommandSourceStack src) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        Linker d = Spire.data(p);
        SpireState st = SpireState.get(src.getServer());
        src.sendSuccess(() -> Component.translatable("message.spirelink.status", d.level, d.highestFloor, st.frontier(),
                Component.translatable(d.shattered ? "status.spirelink.shattered" : d.linked ? "status.spirelink.linked" : "status.spirelink.offline")).withStyle(ChatFormatting.AQUA), false);
        return Command.SINGLE_SUCCESS;
    }

    /** Server-side smoke test (CI runs the dev server with -Dspirelink.selftest=true). */
    static final class SelfTest {
        private static int stage = -1, wait;
        private static Kaos kaos;

        static void begin(MinecraftServer server) {
            stage = 0;
            SpireLink.LOG.info("SPIRELINK SELFTEST begin");
        }

        static void tick(MinecraftServer server) {
            if (stage < 0) return;
            ServerLevel lvl = Spire.level(server);
            if (lvl == null) { SpireLink.LOG.error("SPIRELINK SELFTEST FAIL no spire dimension"); stage = -1; return; }
            switch (stage) {
                case 0 -> { Spire.requestBuild(server, 1); Spire.requestBuild(server, 4); stage = 1; }
                case 1 -> {
                    if (Spire.isBuilt(server, 1) && Spire.isBuilt(server, 4)) {
                        SpireLink.LOG.info("SPIRELINK SELFTEST floors built: crystal block {}", lvl.getBlockState(Floors.crystal(1).above(3)));
                        stage = 2;
                    } else if (++wait > 20 * 120) { SpireLink.LOG.error("SPIRELINK SELFTEST FAIL floor build timeout"); stage = -1; }
                }
                case 2 -> {
                    kaos = ModRegistries.KAOS.get().create(lvl);
                    Vec3 g = Floors.gate(4);
                    kaos.setup(4);
                    kaos.moveTo(g.x - 1, Floors.Y + 2, g.z, 90, 0);
                    lvl.addFreshEntity(kaos);
                    wait = 0;
                    stage = 3;
                }
                case 3 -> {
                    if (++wait == 100) {
                        SpireLink.LOG.info("SPIRELINK SELFTEST kaos alive={} hp={}/{} skills={} weapons={}", kaos.isAlive(), kaos.getHealth(), kaos.getMaxHealth(),
                                Skills.ALL.size(), ModRegistries.WEAPONS.size());
                        kaos.discard();
                        SpireLink.LOG.info("SPIRELINK SELFTEST OK");
                        stage = -1;
                    }
                }
                default -> stage = -1;
            }
        }
    }
}
