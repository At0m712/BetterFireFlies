package com.atom.firefly;

import com.atom.firefly.block.FireflyJarBlock;
import com.atom.firefly.client.FireflyCommand;
import com.atom.firefly.client.FireflyEntity;
import com.atom.firefly.item.FireflyJarItem;
import com.atom.firefly.network.CatchFireflyPacket;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Constants.MOD_ID)
public class FireFly {

    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel NETWORK = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Constants.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            s -> true,
            s -> true
    );

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Constants.MOD_ID);

    public static final RegistryObject<EntityType<FireflyEntity>> FIREFLY_ENTITY = ENTITY_TYPES.register(
            "firefly",
            () -> EntityType.Builder.<FireflyEntity>of(FireflyEntity::new, MobCategory.AMBIENT)
                    .sized(0.35F, 0.35F)
                    .build("firefly")
    );

    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Constants.MOD_ID);

    public static final RegistryObject<SimpleParticleType> FIREFLY_PARTICLE = PARTICLE_TYPES.register(
            "firefly",
            () -> new SimpleParticleType(false)
    );

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Constants.MOD_ID);

    public static final RegistryObject<Block> FIREFLY_JAR_BLOCK = BLOCKS.register(
            "firefly_jar",
            () -> new FireflyJarBlock(BlockBehaviour.Properties.of()
                    .lightLevel(state -> 12)
                    .noOcclusion()
                    .sound(SoundType.GLASS)
                    .strength(0.3F))
    );

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Constants.MOD_ID);

    public static final RegistryObject<Item> FIREFLY_JAR_ITEM = ITEMS.register(
            "firefly_jar",
            () -> new FireflyJarItem(FIREFLY_JAR_BLOCK.get(), new Item.Properties())
    );

    public FireFly() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ENTITY_TYPES.register(modEventBus);
        PARTICLE_TYPES.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);

        modEventBus.addListener(this::addCreativeTab);

        NETWORK.registerMessage(0, CatchFireflyPacket.class,
                CatchFireflyPacket::encode, CatchFireflyPacket::decode, CatchFireflyPacket::handle);

        MinecraftForge.EVENT_BUS.addListener(FireflyCommand::register);

        CommonClass.init();
        Constants.LOG.info("FireFly 3D (Forge 1.20.1) initialized!");
    }

    private void addCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
            event.accept(FIREFLY_JAR_ITEM.get());
        }
    }
}
