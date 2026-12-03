package com.cukkoo.sheepsculptor.util;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.DyeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DyeColor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public final class WoolColorUtil {
    private static final Map<Block, DyeColor> WOOL_TO_COLOR = Map.ofEntries(
            Map.entry(Blocks.WHITE_WOOL, DyeColor.WHITE),
            Map.entry(Blocks.ORANGE_WOOL, DyeColor.ORANGE),
            Map.entry(Blocks.MAGENTA_WOOL, DyeColor.MAGENTA),
            Map.entry(Blocks.LIGHT_BLUE_WOOL, DyeColor.LIGHT_BLUE),
            Map.entry(Blocks.YELLOW_WOOL, DyeColor.YELLOW),
            Map.entry(Blocks.LIME_WOOL, DyeColor.LIME),
            Map.entry(Blocks.PINK_WOOL, DyeColor.PINK),
            Map.entry(Blocks.GRAY_WOOL, DyeColor.GRAY),
            Map.entry(Blocks.LIGHT_GRAY_WOOL, DyeColor.LIGHT_GRAY),
            Map.entry(Blocks.CYAN_WOOL, DyeColor.CYAN),
            Map.entry(Blocks.PURPLE_WOOL, DyeColor.PURPLE),
            Map.entry(Blocks.BLUE_WOOL, DyeColor.BLUE),
            Map.entry(Blocks.BROWN_WOOL, DyeColor.BROWN),
            Map.entry(Blocks.GREEN_WOOL, DyeColor.GREEN),
            Map.entry(Blocks.RED_WOOL, DyeColor.RED),
            Map.entry(Blocks.BLACK_WOOL, DyeColor.BLACK)
    );

    private WoolColorUtil() {}

    public static Block getWoolBlock(DyeColor color) {
        return switch (color) {
            case WHITE -> Blocks.WHITE_WOOL;
            case ORANGE -> Blocks.ORANGE_WOOL;
            case MAGENTA -> Blocks.MAGENTA_WOOL;
            case LIGHT_BLUE -> Blocks.LIGHT_BLUE_WOOL;
            case YELLOW -> Blocks.YELLOW_WOOL;
            case LIME -> Blocks.LIME_WOOL;
            case PINK -> Blocks.PINK_WOOL;
            case GRAY -> Blocks.GRAY_WOOL;
            case LIGHT_GRAY -> Blocks.LIGHT_GRAY_WOOL;
            case CYAN -> Blocks.CYAN_WOOL;
            case PURPLE -> Blocks.PURPLE_WOOL;
            case BLUE -> Blocks.BLUE_WOOL;
            case BROWN -> Blocks.BROWN_WOOL;
            case GREEN -> Blocks.GREEN_WOOL;
            case RED -> Blocks.RED_WOOL;
            case BLACK -> Blocks.BLACK_WOOL;
        };
    }

    @Nullable
    public static DyeColor getWoolColor(ItemStack stack) {
        if (stack.getItem() instanceof BlockItem blockItem) {
            return WOOL_TO_COLOR.get(blockItem.getBlock());
        }
        return null;
    }

    @Nullable
    public static DyeColor getDyeColor(ItemStack stack) {
        if (stack.getItem() instanceof DyeItem dyeItem) {
            return dyeItem.getColor();
        }
        return null;
    }
}