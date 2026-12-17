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

    public static final DeferredHolder<EntityType<?>, EntityType<Kaos>> KAOS = ENTITIES.register("kaos",
            () -> EntityType.Builder.<Kaos>of(Kaos::new, MobCategory.MONSTER).sized(1.8F, 4.4F).eyeHeight(3.9F)
                    .clientTrackingRange(12).fireImmune().build("kaos"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.spirelink.entity.Rhazul>> RHAZUL = ENTITIES.register("rhazul",
            () -> EntityType.Builder.<com.messickmedia.spirelink.entity.Rhazul>of(com.messickmedia.spirelink.entity.Rhazul::new, MobCategory.MONSTER).sized(3.2F, 3.6F).eyeHeight(2.8F)
                    .clientTrackingRange(12).fireImmune().build("rhazul"));

    /** Linkweave: the starter set every new player links in with. Better than iron, with a little toughness. */
    public static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> LINKWEAVE = ARMOR.register("linkweave",
            () -> new net.minecraft.world.item.ArmorMaterial(
                    net.minecraft.Util.make(new java.util.EnumMap<>(net.minecraft.world.item.ArmorItem.Type.class), m -> {
                        m.put(net.minecraft.world.item.ArmorItem.Type.HELMET, 3);
                        m.put(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 7);
                        m.put(net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 6);
                        m.put(net.minecraft.world.item.ArmorItem.Type.BOOTS, 3);
                        m.put(net.minecraft.world.item.ArmorItem.Type.BODY, 7);
                    }),
                    14, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_CHAIN,
                    () -> net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.world.item.Items.AMETHYST_SHARD),
                    java.util.List.of(new net.minecraft.world.item.ArmorMaterial.Layer(SpireLink.id("linkweave"))),
                    1.5F, 0.05F));

    private static DeferredItem<Item> armor(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ITEMS.register(id, () -> new com.messickmedia.spirelink.item.LinkweaveArmor(LINKWEAVE, type,
                new Item.Properties().durability(type.getDurability(22))));
    }

    public static final DeferredItem<Item> LINKWEAVE_CIRCLET = armor("linkweave_circlet", net.minecraft.world.item.ArmorItem.Type.HELMET);
    public static final DeferredItem<Item> LINKWEAVE_COAT = armor("linkweave_coat", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> LINKWEAVE_GREAVES = armor("linkweave_greaves", net.minecraft.world.item.ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<Item> LINKWEAVE_BOOTS = armor("linkweave_boots", net.minecraft.world.item.ArmorItem.Type.BOOTS);
    public static final DeferredItem<Item> WAYFARER_BLADE = ITEMS.register("wayfarer_blade", () -> new SpireWeapon(new WeaponSpec("wayfarer_blade",
            com.messickmedia.spirelink.combat.WeaponClass.ONE_HANDED, 7, -2.4F, 1, 1600)));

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
        e.put(RHAZUL.get(), com.messickmedia.spirelink.entity.Rhazul.attributes().build());
    }

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
        ARMOR.register(bus);
        ENTITIES.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }
}
