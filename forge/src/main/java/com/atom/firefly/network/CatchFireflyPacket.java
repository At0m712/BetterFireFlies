package com.atom.firefly.network;

import com.atom.firefly.FireFly;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class CatchFireflyPacket {
    private final boolean mainHand;

    public CatchFireflyPacket(boolean mainHand) {
        this.mainHand = mainHand;
    }

    public static void encode(CatchFireflyPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.mainHand);
    }

    public static CatchFireflyPacket decode(FriendlyByteBuf buf) {
        return new CatchFireflyPacket(buf.readBoolean());
    }

    public static void handle(CatchFireflyPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;

            InteractionHand hand = msg.mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            ItemStack held = player.getItemInHand(hand);
            if (player.getCooldowns().isOnCooldown(held.getItem())) {
                return;
            }
            if (held.is(Items.GLASS_BOTTLE)) {
                player.getCooldowns().addCooldown(held.getItem(), 10);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                ItemStack jarStack = new ItemStack(FireFly.FIREFLY_JAR_ITEM.get());
                if (!player.getInventory().add(jarStack)) {
                    player.drop(jarStack, false);
                }
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        });
        ctx.setPacketHandled(true);
    }
}
