package com.example;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExampleMod implements ModInitializer {
	public static final String MOD_ID = "plasma-remote";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final ResourceKey<Item> REMOTE_KEY =
			ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "plasma_remote"));

	public static final Item PLASMA_REMOTE = Registry.register(
			BuiltInRegistries.ITEM,
			REMOTE_KEY,
			new PlasmaRemoteItem(new Item.Properties().setId(REMOTE_KEY).stacksTo(1))
	);

	@Override
	public void onInitialize() {
		ServerTickEvents.END_SERVER_TICK.register(PlasmaStrike::tick);

		// Gives the remote once to each player (same as the datapack's give function)
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			if (!player.getTags().contains("plasma.got")) {
				player.addTag("plasma.got");
				player.getInventory().add(new ItemStack(PLASMA_REMOTE));
				player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
						"You got the Plasma Remote! Hold it, aim at a block and right-click."));
			}
		});

		LOGGER.info("Plasma Remote loaded!");
	}
}
