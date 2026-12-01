package com.example.jjkseal;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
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

    public static final RegistryObject<Item> PRISON_CUBE = ITEMS.register("prison_cube",
            () -> new PrisonCubeItem(new Item.Properties().stacksTo(1).fireResistant()));
    public static final RegistryObject<Item> CLASS_BOOK = ITEMS.register("class_book",
            () -> new ClassBookItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<EntityType<CubeKeeper>> CUBE_KEEPER = ENTITIES.register("cube_keeper",
            () -> EntityType.Builder.of(CubeKeeper::new, MobCategory.MISC).sized(0.6F, 1.95F).build("cube_keeper"));

    public static final RegistryObject<EntityType<Mahoraga>> MAHORAGA = ENTITIES.register("mahoraga",
            () -> EntityType.Builder.of(Mahoraga::new, MobCategory.MISC).sized(1.9F, 3.8F).fireImmune().build("mahoraga"));

    public static final RegistryObject<Item> KEEPER_EGG = ITEMS.register("cube_keeper_spawn_egg",
            () -> new ForgeSpawnEggItem(CUBE_KEEPER, 0x111118, 0x7B3FE4, new Item.Properties()));

    public JJKSeal() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::creativeTab);
        Network.register();
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(MAHORAGA.get(), Mahoraga.attributes().build());
        event.put(CUBE_KEEPER.get(), Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.0D).build());
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        // Куба здесь нет специально: он единственный на сервере
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(KEEPER_EGG);
    }
}
