package com.atom.firefly.fabric;

import com.atom.firefly.CommonClass;
import com.atom.firefly.Constants;
import com.atom.firefly.network.CatchFireflyPayload;
import com.atom.firefly.registry.FireflyContent;
import com.atom.firefly.world.FireflyEntity;
import com.atom.firefly.world.FireflyJarBlock;
import com.atom.firefly.world.FireflyJarItem;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class FireflyFabric implements ModInitializer {

    private static final Identifier FIREFLY_ID = Constants.id("firefly");
    private static final Identifier FIREFLY_JAR_ID = Constants.id("firefly_jar");

    public static final ResourceKey<EntityType<?>> FIREFLY_KEY = ResourceKey.create(Registries.ENTITY_TYPE, FIREFLY_ID);
    public static final ResourceKey<Block> FIREFLY_JAR_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, FIREFLY_JAR_ID);
    public static final ResourceKey<Item> FIREFLY_JAR_ITEM_KEY = ResourceKey.create(Registries.ITEM, FIREFLY_JAR_ID);

    public static final EntityType<FireflyEntity> FIREFLY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            FIREFLY_ID,
            EntityType.Builder.<FireflyEntity>of(FireflyEntity::new, MobCategory.AMBIENT)
                    .sized(0.35F, 0.35F)
                    .build(FIREFLY_KEY)
    );

    public static final SimpleParticleType FIREFLY_PARTICLE = Registry.register(
            BuiltInRegistries.PARTICLE_TYPE,
            FIREFLY_ID,
            FabricParticleTypes.simple()
    );

    public static final FireflyJarBlock FIREFLY_JAR_BLOCK = Registry.register(
            BuiltInRegistries.BLOCK,
            FIREFLY_JAR_ID,
            new FireflyJarBlock(BlockBehaviour.Properties.of()
                    .setId(FIREFLY_JAR_BLOCK_KEY)
                    .lightLevel(state -> 12)
                    .noOcclusion()
                    .sound(BlockSoundSets.GLASS)
                    .strength(0.3F))
    );

    public static final FireflyJarItem FIREFLY_JAR_ITEM = Registry.register(
            BuiltInRegistries.ITEM,
            FIREFLY_JAR_ID,
            new FireflyJarItem(
                    FIREFLY_JAR_BLOCK,
                    new Item.Properties().setId(FIREFLY_JAR_ITEM_KEY).useBlockDescriptionPrefix()
            )
    );

    @Override
    public void onInitialize() {
        // Bind loader-registered objects into common before running shared initialization.
        FireflyContent.init(
                () -> FIREFLY,
                () -> FIREFLY_JAR_BLOCK,
                () -> FIREFLY_JAR_ITEM,
                () -> FIREFLY_PARTICLE
        );
        CommonClass.init();

        PayloadTypeRegistry.serverboundPlay().register(CatchFireflyPayload.TYPE, CatchFireflyPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CatchFireflyPayload.TYPE, this::handleCatchFirefly);

        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(output -> output.accept(FIREFLY_JAR_ITEM));
    }

    private void handleCatchFirefly(CatchFireflyPayload payload, ServerPlayNetworking.Context context) {
        ServerPlayer player = context.player();
        InteractionHand hand = payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack held = player.getItemInHand(hand);

        if (player.getCooldowns().isOnCooldown(held) || !held.is(Items.GLASS_BOTTLE)) {
            return;
        }

        player.getCooldowns().addCooldown(held, 10);
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }

        ItemStack jarStack = new ItemStack(FIREFLY_JAR_ITEM);
        if (!player.getInventory().add(jarStack)) {
            player.drop(jarStack, false, Prediction.SERVER_ONLY);
        }

        player.level().playSound(
                null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F
        );
    }
}