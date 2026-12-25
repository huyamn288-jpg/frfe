package com.example;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class RemoteMod implements ModInitializer {
	public static final String ID = "plasma-remote";
	public static Item REMOTE;

	@Override
	public void onInitialize() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(ID, "remote"));
		REMOTE = Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1)));

		PayloadTypeRegistry.serverboundPlay().register(PowerPayload.TYPE, PowerPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PowerPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			boolean holding = player.getMainHandItem().is(REMOTE) || player.getOffhandItem().is(REMOTE);
			if (holding && payload.power() >= 0 && payload.power() < Power.values().length) {
				Powers.use(player, Power.values()[payload.power()]);
			}
		});

		// Give the remote when you join
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			if (!player.getInventory().contains(new ItemStack(REMOTE))) {
				player.getInventory().add(new ItemStack(REMOTE));
			}
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> Powers.tick());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Powers.stop());
	}
}
