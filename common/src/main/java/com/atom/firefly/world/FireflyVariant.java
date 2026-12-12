package com.atom.firefly.world;

import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

public enum FireflyVariant {
    FOREST("forest", 0xBAF533),
    SWAMP("swamp", 0xFFB733),
    LUSH_CAVES("lush_caves", 0x33F5D5),
    CHERRY("cherry", 0xFF85C8);

    private static final FireflyVariant[] VALUES = values();

    private final String name;
    private final int colorRGB;
    private final int colorARGB;
    private final float red;
    private final float green;
    private final float blue;

    FireflyVariant(String name, int colorRGB) {
        this.name = name;
        this.colorRGB = colorRGB;
        this.colorARGB = 0xFF000000 | colorRGB;
        this.red = ((colorRGB >> 16) & 0xFF) / 255.0F;
        this.green = ((colorRGB >> 8) & 0xFF) / 255.0F;
        this.blue = (colorRGB & 0xFF) / 255.0F;
    }

    public String getName() {
        return this.name;
    }

    public int getColorRGB() {
        return this.colorRGB;
    }

    public int getColorARGB() {
        return this.colorARGB;
    }

    public float getRed() {
        return this.red;
    }

    public float getGreen() {
        return this.green;
    }

    public float getBlue() {
        return this.blue;
    }

    public static FireflyVariant byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }

    public static FireflyVariant fromBiome(Holder<Biome> biome) {
        if (biome.is(Biomes.CHERRY_GROVE)) {
            return CHERRY;
        }
        if (biome.is(Biomes.LUSH_CAVES) || biome.is(BiomeTags.IS_JUNGLE)) {
            return LUSH_CAVES;
        }
        if (biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) {
            return SWAMP;
        }
        return FOREST;
    }
}