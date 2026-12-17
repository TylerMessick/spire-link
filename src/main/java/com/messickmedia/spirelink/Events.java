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

    /** Everyone's first join: a Link Visor, the starter leathers (worn), a plain Wayfarer Blade and a few crystals. Once per player. */
    private static void starterKit(ServerPlayer p) {
        var tag = p.getPersistentData();
        if (tag.getBoolean("spirelink_starter")) return;
        tag.putBoolean("spirelink_starter", true);
        var inv = p.getInventory();
        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        net.minecraft.world.item.Item[] armour = {ModRegistries.LINKWEAVE_COAT.get(), ModRegistries.LINKWEAVE_GREAVES.get(), ModRegistries.LINKWEAVE_BOOTS.get()};
        for (int i = 0; i < 3; i++) {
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
        } else if (d.linked && d.floor >= 1 && p.getRespawnPosition() != null && p.getRespawnDimension() == SpireLink.SPIRE
                && SpireLink.inSpire(p.level()) && Floors.floorAt(p.getRespawnPosition().getX()) == d.floor) {
            // you have a bed in this floor's settlement: wake at home
            Net.sync(p);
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

    /** Building in the Spire: allowed on town and settlement grounds (not the waycrystal), nowhere else. */
    @SubscribeEvent
    public static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || p.isCreative() || !SpireLink.inSpire(p.level())) return;
        var b = e.getPos();
        if (Floors.buildable(b.getX() + 0.5, b.getY(), b.getZ() + 0.5)) return;
        e.setCanceled(true);
        p.displayClientMessage(Component.translatable("message.spirelink.no_build").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    public static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || !SpireLink.inSpire(p.level())) return;
        var b = e.getPos();
        if (Floors.buildable(b.getX() + 0.5, b.getY(), b.getZ() + 0.5)) return;
        e.setCanceled(true);
        p.displayClientMessage(Component.translatable("message.spirelink.no_build").withStyle(ChatFormatting.RED), true);
    }

    /** Buckets follow the same rule as blocks. */
    @SubscribeEvent
    public static void onBucket(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || !SpireLink.inSpire(p.level())) return;
        var item = e.getItemStack().getItem();
        if (!(item instanceof net.minecraft.world.item.BucketItem)) return;
        var b = e.getPos().relative(e.getFace() == null ? net.minecraft.core.Direction.UP : e.getFace());
        if (Floors.buildable(b.getX() + 0.5, b.getY(), b.getZ() + 0.5)) return;
        e.setCanceled(true);
        p.displayClientMessage(Component.translatable("message.spirelink.no_build").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncomingDamage(LivingIncomingDamageEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide) return;
        if (victim instanceof ServerPlayer p) {
            int zone = SpireLink.inSpire(p.level()) ? Floors.zone(p.getX(), p.getY(), p.getZ()) : Floors.NONE;
            if (Floors.safe(zone) && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) { e.setCanceled(true); return; }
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
        if (killer instanceof ServerPlayer p && p != victim && !(victim instanceof Kaos)) {
            Progress.onKill(p, victim);
        }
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
                .then(Commands.literal("stats").executes(c -> stats(c.getSource().getPlayerOrException())))
                .then(Commands.literal("skills").executes(c -> skills(c.getSource().getPlayerOrException())))
                .then(Commands.literal("where").executes(c -> where(c.getSource().getPlayerOrException())))
                .then(Commands.literal("reset").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.translatable("message.spirelink.reset_warn").withStyle(ChatFormatting.RED), false);
                    return 1;
                }).then(Commands.literal("confirm").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (Spire.data(p).shattered && Config.permadeath()) {
                        c.getSource().sendFailure(Component.translatable("message.spirelink.reset_shattered"));
                        return 0;
                    }
                    resetCharacter(p);
                    return 1;
                })))
                .then(Commands.literal("party")
                        .then(Commands.literal("list").executes(c -> partyList(c.getSource().getPlayerOrException())))
                        .then(Commands.literal("invite").then(Commands.argument("player", StringArgumentType.word())
                                .executes(c -> { Party.invite(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "player")); return 1; })))
                        .then(Commands.literal("accept").executes(c -> { Party.accept(c.getSource().getPlayerOrException()); return 1; }))
                        .then(Commands.literal("leave").executes(c -> { Party.leave(c.getSource().getPlayerOrException()); return 1; }))));

        registerAliases(e.getDispatcher());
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
                .then(Commands.literal("levelup").executes(c -> levelUp(c.getSource().getPlayerOrException(), 1))
                        .then(Commands.argument("levels", IntegerArgumentType.integer(1, Progress.MAX_LEVEL)).executes(c ->
                                levelUp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "levels")))))
                .then(Commands.literal("xp").then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(c -> {
                    Progress.addXp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "amount"));
                    return 1;
                })))
                .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    Spire.data(p).shattered = false;
                    p.setGameMode(GameType.SURVIVAL);
                    resetCharacter(p);
                    c.getSource().sendSuccess(() -> Component.translatable("message.spirelink.reset_other", p.getDisplayName()), true);
                    return 1;
                })))
                .then(Commands.literal("points").then(Commands.argument("amount", com.mojang.brigadier.arguments.IntegerArgumentType.integer(-100000, 100000)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "amount");
                    Linker d0 = Spire.data(p);
                    d0.points = Math.max(0, d0.points + n);
                    Net.sync(p);
                    c.getSource().sendSuccess(() -> Component.translatable("message.spirelink.points_set", d0.points), true);
                    return 1;
                })))
                .then(Commands.literal("village").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int f = Math.max(1, Floors.floorAt(p.getX()));
                    var fk = ModRegistries.FOLK.get().create(p.serverLevel());
                    if (fk != null) {
                        fk.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot() + 180, 0);
                        fk.setup(f, com.messickmedia.spirelink.entity.Folk.MERCHANT, 0, p.blockPosition(), 2);
                        p.serverLevel().addFreshEntity(fk);
                    }
                    return 1;
                }))
                .then(Commands.literal("heal").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.setHealth(p.getMaxHealth());
                    p.removeAllEffects();
                    p.clearFire();
                    return 1;
                }))
                .then(Commands.literal("cooldowns").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Linker d = Spire.data(p);
                    java.util.Arrays.fill(d.cooldown, 0);
                    d.freezeTicks = 0; d.rollCooldown = 0; d.parryCooldown = 0;
                    Net.sync(p);
                    return 1;
                }))
                .then(Commands.literal("starter").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    p.getPersistentData().putBoolean("spirelink_starter", false);
                    starterKit(p);
                    return 1;
                })))
                .then(Commands.literal("horde").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (!SpireLink.inSpire(p.level()) || Floors.floorAt(p.getX()) < 1) { c.getSource().sendFailure(Component.translatable("message.spirelink.need_floor")); return 0; }
                    com.messickmedia.spirelink.world.Horde.start(p.serverLevel(), p, Floors.floorAt(p.getX()));
                    return 1;
                }))
                .then(Commands.literal("elite").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int f = Math.max(1, Floors.floorAt(p.getX()));
                    Vec3 at = p.position().add(p.getLookAngle().multiply(6, 0, 6));
                    com.messickmedia.spirelink.world.Elite.spawn(p.serverLevel(), com.messickmedia.spirelink.world.Elite.Kind.forTheme(com.messickmedia.spirelink.world.Theme.of(f)), f, at, false);
                    return 1;
                }))
                .then(Commands.literal("rhazul").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    var r = ModRegistries.RHAZUL.get().create(p.level());
                    if (r == null) return 0;
                    r.setup(20);
                    Vec3 at = p.position().add(p.getLookAngle().multiply(9, 0, 9));
                    r.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
                    p.level().addFreshEntity(r);
                    return 1;
                }))
                .then(Commands.literal("build").then(Commands.argument("floor", IntegerArgumentType.integer(1, Floors.MAX)).executes(c -> {
                    Spire.requestBuild(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "floor"));
                    c.getSource().sendSuccess(() -> Component.translatable("message.spirelink.building"), false);
                    return 1;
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

    private static void registerAliases(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("levelup").requires(s -> s.hasPermission(2))
                .executes(c -> levelUp(c.getSource().getPlayerOrException(), 1))
                .then(Commands.argument("levels", IntegerArgumentType.integer(1, Progress.MAX_LEVEL)).executes(c ->
                        levelUp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "levels")))));
    }

    private static int levelUp(ServerPlayer p, int levels) {
        Linker d = Spire.data(p);
        int target = Math.min(Progress.MAX_LEVEL, d.level + levels);
        long need = 0;
        for (int l = d.level; l < target; l++) need += Linker.xpFor(l);
        Progress.addXp(p, Math.max(1, need - d.xp));
        return 1;
    }

    /** A fresh start: level 1, floor 1, no skills slotted, unlinked back home, and a new starter kit. */
    private static void resetCharacter(ServerPlayer p) {
        if (SpireLink.inSpire(p.level())) Spire.unlink(p, true);
        Linker d = Spire.data(p);
        d.level = 1; d.xp = 0; d.highestFloor = 1; d.linked = false; d.points = 0;
        java.util.Arrays.fill(d.slots, "");
        d.resetLive();
        Party.leave(p);
        Progress.applyStats(p);
        p.setHealth(p.getMaxHealth());
        p.getPersistentData().putBoolean("spirelink_starter", false);
        starterKit(p);
        p.sendSystemMessage(Component.translatable("message.spirelink.reset_done").withStyle(ChatFormatting.AQUA));
        Net.sync(p);
    }

    private static int stats(ServerPlayer p) {
        Linker d = Spire.data(p);
        SpireState st = SpireState.get(p.server);
        p.sendSystemMessage(Component.translatable("message.spirelink.stats_head").withStyle(ChatFormatting.AQUA));
        p.sendSystemMessage(Component.translatable("message.spirelink.stats_line", d.level, d.xp, Linker.xpFor(d.level), Math.round(p.getMaxHealth()),
                String.format("%.1f", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)),
                d.highestFloor, st.cleared.cardinality(), Floors.MAX).withStyle(ChatFormatting.GRAY));
        p.sendSystemMessage(Component.translatable("message.spirelink.stats_points", d.points).withStyle(ChatFormatting.GOLD));
        return 1;
    }

    private static int skills(ServerPlayer p) {
        var wc = com.messickmedia.spirelink.combat.WeaponClass.of(p.getMainHandItem());
        if (wc == null) { p.sendSystemMessage(Component.translatable("menu.spirelink.no_weapon").withStyle(ChatFormatting.GRAY)); return 0; }
        Linker d = Spire.data(p);
        for (var s : Skills.forClass(wc)) {
            boolean ok = s.level() <= d.level;
            p.sendSystemMessage(Component.translatable("skill.spirelink." + s.id()).withColor(ok ? s.color() : 0x6A7280)
                    .append(Component.literal(ok ? "  " : "  (lv " + s.level() + ")").withStyle(ChatFormatting.DARK_GRAY)));
        }
        return 1;
    }

    private static int where(ServerPlayer p) {
        if (!SpireLink.inSpire(p.level()) || Floors.floorAt(p.getX()) < 1) { p.sendSystemMessage(Component.translatable("message.spirelink.not_in_spire").withStyle(ChatFormatting.GRAY)); return 0; }
        int f = Floors.floorAt(p.getX());
        String zone = switch (Floors.zone(p.getX(), p.getY(), p.getZ())) { case Floors.TOWN -> "town"; case Floors.SETTLEMENT -> "settlement"; case Floors.LABYRINTH -> "labyrinth"; case Floors.CHAMBER -> "chamber"; default -> "field"; };
        p.sendSystemMessage(Component.translatable("message.spirelink.where", f, Component.translatable("theme.spirelink." + com.messickmedia.spirelink.world.Theme.of(f).id()),
                Component.translatable("zone.spirelink." + zone), Spire.guardianName(f),
                Component.translatable(SpireState.get(p.server).cleared.get(f) ? "message.spirelink.cleared_yes" : "message.spirelink.cleared_no")).withStyle(ChatFormatting.AQUA));
        return 1;
    }

    private static int partyList(ServerPlayer p) {
        var members = Party.members(p);
        if (members.size() <= 1) { p.sendSystemMessage(Component.translatable("menu.spirelink.party_alone").withStyle(ChatFormatting.GRAY)); return 0; }
        for (ServerPlayer m : members)
            p.sendSystemMessage(Component.literal(m.getGameProfile().getName() + "  LV " + Spire.data(m).level + "  " + Math.round(m.getHealth()) + "/" + Math.round(m.getMaxHealth())).withStyle(ChatFormatting.AQUA));
        return 1;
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
        /** One floor of each island shape and theme (ovals included), plus both boss floors. */
        private static final int[] TEST_FLOORS = {1, 2, 3, 4, 6, 10, 16, 20};
        private static int stage = -1, wait, mapsDone;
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
                case 0 -> { for (int f : TEST_FLOORS) Spire.requestBuild(server, f); stage = 1; }
                case 1 -> {
                    boolean all = true;
                    for (int f : TEST_FLOORS) all &= Spire.isBuilt(server, f);
                    // draw one floor's map every 40 ticks so chunk loads and saves stay spread out
                    if (all && mapsDone < TEST_FLOORS.length) {
                        if (++wait % 40 == 0) MapExport.write(lvl, TEST_FLOORS[mapsDone++]);
                    } else if (all) {
                        var town1 = Floors.town(1);
                        int folk = lvl.getEntitiesOfClass(com.messickmedia.spirelink.entity.Folk.class, new net.minecraft.world.phys.AABB(town1.x - 60, town1.y - 20, town1.z - 60, town1.x + 60, town1.y + 20, town1.z + 60)).size();
                        SpireLink.LOG.info("SPIRELINK SELFTEST village floor 1 folk={} radius={} offers={}", folk, Floors.layout(1).radius(), com.messickmedia.spirelink.world.Shop.offers(1).size());
                        SpireLink.LOG.info("SPIRELINK SELFTEST floors built: crystal block {}", lvl.getBlockState(Floors.crystal(1).above(3)));
                        stage = 2;
                    } else if (++wait > 20 * 1200) { SpireLink.LOG.error("SPIRELINK SELFTEST FAIL floor build timeout"); stage = -1; }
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
                        int spawned = 0;
                        for (var k : com.messickmedia.spirelink.entity.BeastKind.values()) {
                            var b = ModRegistries.beast(k).create(lvl);
                            if (b != null) { b.moveTo(Floors.town(1).x + 60, Floors.Y + 2, 20); lvl.addFreshEntity(b); b.discard(); spawned++; }
                        }
                        for (var t : java.util.List.of(ModRegistries.HOLLOW_GHOUL, ModRegistries.GRAVE_CALLER, ModRegistries.SILK_STALKER, ModRegistries.HOLLOW_ARCHER,
                                ModRegistries.EMBER_FUSE, ModRegistries.DUSK_WRAITH, ModRegistries.HEX_VESSEL, ModRegistries.TOLLING_RAVAGER)) {
                            var f = t.get().create(lvl);
                            if (f != null) { f.moveTo(Floors.town(1).x + 60, Floors.Y + 2, 20); lvl.addFreshEntity(f); f.discard(); spawned++; }
                        }
                        SpireLink.LOG.info("SPIRELINK SELFTEST enemies spawned={}", spawned);
                        SpireLink.LOG.info("SPIRELINK SELFTEST OK");
                        server.halt(false);   // done: stop instead of idling until CI's timeout
                        stage = -1;
                    }
                }
                default -> stage = -1;
            }
        }
    }
}
