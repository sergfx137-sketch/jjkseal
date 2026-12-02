package com.example.jjkseal;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(JJKSeal.MODID)
public class JJKSeal {
    public static final String MODID = "jjkseal";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    // Неразрушимая стена: прочность -1, как у бедрока
    public static final RegistryObject<Block> VOID_WALL = BLOCKS.register("void_wall", () -> new Block(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F)
                    .noLootTable().pushReaction(PushReaction.BLOCK).lightLevel(s -> 7)
                    .isValidSpawn((s, l, p, e) -> false)));

    private static Block domainBlock(int light) {
        return new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3600000.0F)
                .noLootTable().pushReaction(PushReaction.BLOCK).lightLevel(s -> light)
                .isValidSpawn((s, l, p, e) -> false));
    }

    public static final RegistryObject<Block> DOMAIN_VOID = BLOCKS.register("domain_void", () -> domainBlock(10));
    public static final RegistryObject<Block> DOMAIN_SHRINE = BLOCKS.register("domain_shrine", () -> domainBlock(6));
    public static final RegistryObject<Block> DOMAIN_SHADOW = BLOCKS.register("domain_shadow", () -> domainBlock(2));

    public static final RegistryObject<Item> PRISON_CUBE = ITEMS.register("prison_cube",
            () -> new PrisonCubeItem(new Item.Properties().stacksTo(1).fireResistant()));
    public static final RegistryObject<Item> CLASS_BOOK = ITEMS.register("class_book",
            () -> new ClassBookItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<EntityType<CubeKeeper>> CUBE_KEEPER = ENTITIES.register("cube_keeper",
            () -> EntityType.Builder.of(CubeKeeper::new, MobCategory.MISC).sized(0.6F, 1.95F).build("cube_keeper"));

    public static final RegistryObject<EntityType<Mahoraga>> MAHORAGA = ENTITIES.register("mahoraga",
            () -> EntityType.Builder.of(Mahoraga::new, MobCategory.MISC).sized(1.9F, 3.8F).fireImmune().build("mahoraga"));

    public static final RegistryObject<EntityType<Curse>> CURSE = ENTITIES.register("curse",
            () -> EntityType.Builder.of(Curse::new, MobCategory.MONSTER).sized(1.0F, 1.3F).build("curse"));
    public static final RegistryObject<EntityType<Sukuna>> SUKUNA = ENTITIES.register("sukuna",
            () -> EntityType.Builder.of(Sukuna::new, MobCategory.MONSTER).sized(0.7F, 2.1F).fireImmune().build("sukuna"));
    public static final RegistryObject<EntityType<GojoNpc>> GOJO = ENTITIES.register("gojo",
            () -> EntityType.Builder.of(GojoNpc::new, MobCategory.CREATURE).sized(0.6F, 2.0F).build("gojo"));

    public static final RegistryObject<Item> SPLIT_SOUL_KATANA = ITEMS.register("split_soul_katana",
            () -> new CursedWeapons.SplitSoulKatana(new Item.Properties()));
    public static final RegistryObject<Item> INVERTED_SPEAR = ITEMS.register("inverted_spear",
            () -> new CursedWeapons.InvertedSpear(new Item.Properties()));
    public static final RegistryObject<Item> PLAYFUL_CLOUD = ITEMS.register("playful_cloud",
            () -> new CursedWeapons.PlayfulCloud(new Item.Properties()));
    public static final RegistryObject<Item> CURSED_FINGER = ITEMS.register("cursed_finger",
            () -> new CursedWeapons.CursedFinger(new Item.Properties()));
    public static final RegistryObject<Item> CURSE_ORB = ITEMS.register("curse_orb",
            () -> new CursedWeapons.CurseOrb(new Item.Properties()));

    public static final DeferredRegister<net.minecraft.world.item.CreativeModeTab> TABS =
            DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, MODID);
    public static final RegistryObject<net.minecraft.world.item.CreativeModeTab> TAB = TABS.register("main",
            () -> net.minecraft.world.item.CreativeModeTab.builder()
                    .title(net.minecraft.network.chat.Component.translatable("itemGroup.jjkseal"))
                    .icon(() -> new net.minecraft.world.item.ItemStack(CLASS_BOOK.get()))
                    .displayItems((params, out) -> {
                        out.accept(CLASS_BOOK.get());
                        out.accept(SPLIT_SOUL_KATANA.get());
                        out.accept(INVERTED_SPEAR.get());
                        out.accept(PLAYFUL_CLOUD.get());
                        out.accept(CURSED_FINGER.get());
                        out.accept(CURSE_ORB.get());
                        out.accept(JJKSeal.KEEPER_EGG.get());
                        out.accept(JJKSeal.CURSE_EGG.get());
                        out.accept(JJKSeal.SUKUNA_EGG.get());
                        out.accept(JJKSeal.GOJO_EGG.get());
                    }).build());

    public static final RegistryObject<Item> CURSE_EGG = ITEMS.register("curse_spawn_egg",
            () -> new ForgeSpawnEggItem(CURSE, 0x3C2054, 0xFFE83C, new Item.Properties()));
    public static final RegistryObject<Item> SUKUNA_EGG = ITEMS.register("sukuna_spawn_egg",
            () -> new ForgeSpawnEggItem(SUKUNA, 0xEE8EA8, 0xCD1920, new Item.Properties()));
    public static final RegistryObject<Item> GOJO_EGG = ITEMS.register("gojo_spawn_egg",
            () -> new ForgeSpawnEggItem(GOJO, 0xF6F6FC, 0x78C8FF, new Item.Properties()));

    public static final RegistryObject<Item> KEEPER_EGG = ITEMS.register("cube_keeper_spawn_egg",
            () -> new ForgeSpawnEggItem(CUBE_KEEPER, 0x111118, 0x7B3FE4, new Item.Properties()));

    public JJKSeal() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::creativeTab);
        bus.addListener(this::spawnPlacements);
        Network.register();
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(CURSE.get(), Curse.attributes().build());
        event.put(SUKUNA.get(), Sukuna.attributes().build());
        event.put(GOJO.get(), GojoNpc.attributes().build());
        event.put(MAHORAGA.get(), Mahoraga.attributes().build());
        event.put(CUBE_KEEPER.get(), Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.0D).build());
    }

    private void spawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(CURSE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.OR);
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        // Куба здесь нет специально: он единственный на сервере
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(KEEPER_EGG);
            event.accept(CURSE_EGG);
            event.accept(SUKUNA_EGG);
            event.accept(GOJO_EGG);
        }
    }
}
