package com.example.client;

import com.example.RemoteMod;
import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class RemoteClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(RemoteMod.ID, "main"));
		KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.plasma-remote.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (open.consumeClick()) {
				if (client.player == null) continue;
				if (client.player.getMainHandItem().is(RemoteMod.REMOTE)) {
					client.gui.setScreen(new RemoteScreen());
				} else {
					client.player.sendSystemMessage(Component.literal("Hold the Destroyer Remote, then press R"));
				}
			}
		});
	}
}
