package com.example;

public enum Power {
	BLACK_HOLE("Black Hole"), DESTROY_WORLD("DESTROY WORLD"), NUKE("Nuke"), METEORS("Meteor Rain"),
	TORNADO("Tornado"), LIGHTNING("Lightning Storm"), TNT_RAIN("TNT Rain"), BEDROCK_HOLE("Hole to Bedrock"),
	FLATTEN("Flatten"), KILL_MOBS("Kill All Mobs"), STOP("STOP");

	public final String label;

	Power(String label) { this.label = label; }
}
