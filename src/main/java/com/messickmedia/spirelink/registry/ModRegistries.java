package com.messickmedia.spirelink.registry;

import com.messickmedia.spirelink.Linker;
import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Kaos;
import com.messickmedia.spirelink.item.CrystalItem;
import com.messickmedia.spirelink.item.LinkVisorItem;
import com.messickmedia.spirelink.item.SpireWeapon;
import com.messickmedia.spirelink.item.WeaponSpec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModRegistries {
    private ModRegistries() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SpireLink.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, SpireLink.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SpireLink.MODID);
    public static final DeferredRegister<net.minecraft.world.item.ArmorMaterial> ARMOR = DeferredRegister.create(Registries.ARMOR_MATERIAL, SpireLink.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SpireLink.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Linker>> LINKER =
            ATTACHMENTS.register("linker", () -> AttachmentType.serializable(Linker::new).copyOnDeath().build());

    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Folk>> FOLK = ENTITIES.register("folk",
            () -> EntityType.Builder.<com.messickmedia.spirelink.entity.Folk>of(com.messickmedia.spirelink.entity.Folk::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F).clientTrackingRange(10).build("folk"));
    public static final DeferredHolder<EntityType<?>, EntityType<Kaos>> KAOS = ENTITIES.register("kaos",
            () -> EntityType.Builder.<Kaos>of(Kaos::new, MobCategory.MONSTER).sized(1.8F, 4.4F).eyeHeight(3.9F)
                    .clientTrackingRange(12).fireImmune().build("kaos"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Rhazul>> RHAZUL = ENTITIES.register("rhazul",
            () -> EntityType.Builder.<com.messickmedia.spirelink.entity.Rhazul>of(com.messickmedia.spirelink.entity.Rhazul::new, MobCategory.MONSTER).sized(3.2F, 3.6F).eyeHeight(2.8F)
                    .clientTrackingRange(12).fireImmune().build("rhazul"));

    /** Starter leathers (registered as linkweave for old saves): a little better than vanilla leather, meant to be replaced. */
    public static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> LINKWEAVE = ARMOR.register("linkweave",
            () -> new net.minecraft.world.item.ArmorMaterial(
                    net.minecraft.Util.make(new java.util.EnumMap<>(net.minecraft.world.item.ArmorItem.Type.class), m -> {
                        m.put(net.minecraft.world.item.ArmorItem.Type.HELMET, 1);
                        m.put(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 4);
                        m.put(net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 3);
                        m.put(net.minecraft.world.item.ArmorItem.Type.BOOTS, 2);
                        m.put(net.minecraft.world.item.ArmorItem.Type.BODY, 7);
                    }),
                    15, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.world.item.Items.LEATHER),
                    java.util.List.of(new net.minecraft.world.item.ArmorMaterial.Layer(SpireLink.id("linkweave"))),
                    0F, 0F));

    private static DeferredItem<Item> armor(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ITEMS.register(id, () -> new com.messickmedia.spirelink.item.LinkweaveArmor(LINKWEAVE, type,
                new Item.Properties().durability(type.getDurability(22))));
    }

    public static final DeferredItem<Item> LINKWEAVE_CIRCLET = armor("linkweave_circlet", net.minecraft.world.item.ArmorItem.Type.HELMET);
    public static final DeferredItem<Item> LINKWEAVE_COAT = armor("linkweave_coat", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> LINKWEAVE_GREAVES = armor("linkweave_greaves", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<Item> LINKWEAVE_BOOTS = armor("linkweave_boots", net.minecraft.world.item.ArmorItem.Type.BOOTS);
    public static final DeferredItem<Item> WAYFARER_BLADE = ITEMS.register("wayfarer_blade", () -> new SpireWeapon(new WeaponSpec("wayfarer_blade",
            com.messickmedia.spirelink.combat.WeaponClass.ONE_HANDED, 6, -2.4F, 0, 1200)));

    // ---------------------------------------------------------------- beasts and fiends from Tyler's other mods
    public static final Map<com.messickmedia.spirelink.entity.BeastKind, DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Beast>>> BEASTS = new java.util.EnumMap<>(com.messickmedia.spirelink.entity.BeastKind.class);
    static {
        for (com.messickmedia.spirelink.entity.BeastKind k : com.messickmedia.spirelink.entity.BeastKind.values()) {
            BEASTS.put(k, ENTITIES.register(k.id, () -> EntityType.Builder.<com.messickmedia.spirelink.entity.Beast>of((t, l) -> new com.messickmedia.spirelink.entity.Beast(t, l, k), MobCategory.MONSTER)
                    .sized(k.width(), k.height()).clientTrackingRange(10).build(k.id)));
        }
    }

    public static EntityType<com.messickmedia.spirelink.entity.Beast> beast(com.messickmedia.spirelink.entity.BeastKind k) {
        return BEASTS.get(k).get();
    }

    private static <T extends net.minecraft.world.entity.Mob> DeferredHolder<EntityType<?>, EntityType<T>> fiend(String id, EntityType.EntityFactory<T> f, float w, float h) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(f, MobCategory.MONSTER).sized(w, h).clientTrackingRange(10).build(id));
    }

    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Fiends.HollowGhoul>> HOLLOW_GHOUL = fiend("hollow_ghoul", com.messickmedia.spirelink.entity.Fiends.HollowGhoul::new, 0.6F, 1.95F);
    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Fiends.GraveCaller>> GRAVE_CALLER = fiend("grave_caller", com.messickmedia.spirelink.entity.Fiends.GraveCaller::new, 0.6F, 1.95F);
    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Fiends.SilkStalker>> SILK_STALKER = fiend("silk_stalker", com.messickmedia.spirelink.entity.Fiends.SilkStalker::new, 1.4F, 0.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Fiends.HollowArcher>> HOLLOW_ARCHER = fiend("hollow_archer", com.messickmedia.spirelink.entity.Fiends.HollowArcher::new, 0.6F, 1.99F);
    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Fiends.EmberFuse>> EMBER_FUSE = fiend("ember_fuse", com.messickmedia.spirelink.entity.Fiends.EmberFuse::new, 0.6F, 1.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Fiends.DuskWraith>> DUSK_WRAITH = fiend("dusk_wraith", com.messickmedia.spirelink.entity.Fiends.DuskWraith::new, 0.9F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Fiends.HexVessel>> HEX_VESSEL = fiend("hex_vessel", com.messickmedia.spirelink.entity.Fiends.HexVessel::new, 0.6F, 1.95F);
    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Fiends.TollingRavager>> TOLLING_RAVAGER = fiend("tolling_ravager", com.messickmedia.spirelink.entity.Fiends.TollingRavager::new, 1.95F, 2.2F);

    public static final DeferredItem<Item> LINK_VISOR = ITEMS.register("link_visor", LinkVisorItem::new);
    public static final DeferredItem<Item> MEND_CRYSTAL = ITEMS.register("mend_crystal", () -> new CrystalItem(CrystalItem.Kind.MEND));
    public static final DeferredItem<Item> RECALL_CRYSTAL = ITEMS.register("recall_crystal", () -> new CrystalItem(CrystalItem.Kind.RECALL));

    public static final Map<String, DeferredItem<Item>> WEAPONS = new LinkedHashMap<>();
    static {
        for (WeaponSpec s : WeaponSpec.ALL) WEAPONS.put(s.id(), ITEMS.register(s.id(), () -> new SpireWeapon(s)));
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.spirelink"))
            .icon(() -> new ItemStack(LINK_VISOR.get()))
            .displayItems((params, out) -> {
                for (DeferredHolder<Item, ? extends Item> h : ITEMS.getEntries()) out.accept(h.get());
            }).build());

    public static void attributes(EntityAttributeCreationEvent e) {
        e.put(KAOS.get(), Kaos.attributes().build());
        e.put(FOLK.get(), com.messickmedia.spirelink.entity.Folk.attributes().build());
        e.put(RHAZUL.get(), com.messickmedia.spirelink.entity.Rhazul.attributes().build());
        for (var en : BEASTS.entrySet()) e.put(en.getValue().get(), com.messickmedia.spirelink.entity.Beast.attributes(en.getKey()).build());
        e.put(HOLLOW_GHOUL.get(), net.minecraft.world.entity.monster.Zombie.createAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.28).build());
        e.put(GRAVE_CALLER.get(), net.minecraft.world.entity.monster.Zombie.createAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 34).build());
        e.put(SILK_STALKER.get(), net.minecraft.world.entity.monster.Spider.createAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 28).build());
        e.put(HOLLOW_ARCHER.get(), net.minecraft.world.entity.monster.AbstractSkeleton.createAttributes().build());
        e.put(EMBER_FUSE.get(), net.minecraft.world.entity.monster.Creeper.createAttributes().build());
        e.put(DUSK_WRAITH.get(), net.minecraft.world.entity.monster.Monster.createMonsterAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 24).build());
        e.put(HEX_VESSEL.get(), net.minecraft.world.entity.monster.Witch.createAttributes().build());
        e.put(TOLLING_RAVAGER.get(), net.minecraft.world.entity.monster.Ravager.createAttributes().build());
    }

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
        ARMOR.register(bus);
        ENTITIES.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }
}
