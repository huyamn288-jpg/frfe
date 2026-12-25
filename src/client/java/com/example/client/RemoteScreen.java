package com.example.client;

import com.example.Power;
import com.example.PowerPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class RemoteScreen extends Screen {
	public RemoteScreen() {
		super(Component.literal("DESTROYER REMOTE"));
	}

	@Override
	protected void init() {
		for (Power power : Power.values()) {
			int i = power.ordinal();
			int x = power == Power.STOP ? width / 2 - 75 : width / 2 - 155 + (i % 2) * 160;
			addRenderableWidget(Button.builder(Component.literal(power.label), button -> {
				ClientPlayNetworking.send(new PowerPayload(i));
				onClose();
			}).bounds(x, 40 + (i / 2) * 24, 150, 20).build());
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.centeredText(font, title, width / 2, 20, 0xFFFF5555);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
