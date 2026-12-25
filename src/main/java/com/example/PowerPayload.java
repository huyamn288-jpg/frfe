package com.example;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record PowerPayload(int power) implements CustomPacketPayload {
	public static final Type<PowerPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RemoteMod.ID, "power"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PowerPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.VAR_INT, PowerPayload::power, PowerPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
