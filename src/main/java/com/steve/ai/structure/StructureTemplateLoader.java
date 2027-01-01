package com.steve.ai.structure;

import com.steve.ai.SteveMod;
import com.steve.ai.ai.StructureNameRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Loads Minecraft structure templates from NBT files for sequential block-by-block placement.
 *
 * <p>Structure names can originate from model output, so every file lookup goes
 * through {@link StructureNameRules}: only safe names are accepted, and all
 * lookups stay inside the {@code structures/} directory.</p>
 */
public class StructureTemplateLoader {
    private static final int TAG_INT = 3;
    private static final int TAG_COMPOUND = 10;
    /** Matches the TaskValidator build-plan limit. */
    private static final int MAX_TEMPLATE_BLOCKS = 50_000;
    private static final int MAX_WARNINGS_PER_FILE = 5;

    public static class TemplateBlock {
        public final BlockPos relativePos;
        public final BlockState blockState;

        public TemplateBlock(BlockPos relativePos, BlockState blockState) {
            this.relativePos = relativePos;
            this.blockState = blockState;
        }
    }

    public static class LoadedTemplate {
        public final String name;
        public final List<TemplateBlock> blocks;
        public final int width;
        public final int height;
        public final int depth;

        public LoadedTemplate(String name, List<TemplateBlock> blocks, int width, int height, int depth) {
            this.name = name;
            this.blocks = List.copyOf(blocks);
            this.width = width;
            this.height = height;
            this.depth = depth;
        }
    }

    /**
     * Load a structure from an NBT file (either custom or Minecraft's native format).
     * Returns null when the name is unsafe, the file is missing, or it cannot be parsed.
     */
    public static LoadedTemplate loadFromNBT(ServerLevel level, String structureName) {
        if (!StructureNameRules.isValid(structureName)) {
            SteveMod.LOGGER.warn("Ignoring invalid structure name (allowed: letters, digits, spaces, '_' and '-')");
            return null;
        }
        File structuresDir = structuresDirectory();
        SteveMod.LOGGER.debug("Structures directory: {}", structuresDir.getName());
        String normalized = StructureNameRules.normalize(structureName);

        File exactMatch = new File(structuresDir, normalized + ".nbt");
        if (exactMatch.isFile()) {
            SteveMod.LOGGER.info("Found structure (exact match): {}", exactMatch.getName());
            return loadFromFile(exactMatch, normalized);
        }

        String withSpaces = structureName.replaceAll("(\\w)(\\p{Upper})", "$1 $2").toLowerCase(Locale.ROOT);
        if (!withSpaces.equals(normalized) && StructureNameRules.isValid(withSpaces)) {
            File spacedMatch = new File(structuresDir, withSpaces + ".nbt");
            if (spacedMatch.isFile()) {
                SteveMod.LOGGER.info("Found structure (spaced match): {}", spacedMatch.getName());
                return loadFromFile(spacedMatch, normalized);
            }
        }

        if (structuresDir.isDirectory()) {
            File[] files = structuresDir.listFiles(
                (dir, name) -> StructureNameRules.matchesTemplateFile(name, structureName));
            if (files != null && files.length > 0) {
                Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
                SteveMod.LOGGER.info("Found structure (fuzzy match): {}", files[0].getName());
                return loadFromFile(files[0], normalized);
            }
        }

        try {
            ResourceLocation resourceLocation = new ResourceLocation("steve", StructureNameRules.resourcePath(structureName));
            var templateManager = level.getStructureManager();
            var template = templateManager.get(resourceLocation);
            if (template.isPresent()) {
                return loadFromMinecraftTemplate(template.get(), normalized);
            }
        } catch (Exception ignored) {
            // Resource-location syntax and template lookup failures fall through to the warning.
        }

        SteveMod.LOGGER.warn("Structure '{}' not found. Available structures: {}",
            normalized, getAvailableStructures());
        return null;
    }

    private static File structuresDirectory() {
        return new File(System.getProperty("user.dir", "."), "structures");
    }

    /**
     * Load from a custom NBT file. Corrupt files are reported by file name only and
     * never propagate an exception into an entity tick.
     */
    private static LoadedTemplate loadFromFile(File file, String name) {
        try (InputStream inputStream = new FileInputStream(file)) {
            CompoundTag nbt = NbtIo.readCompressed(inputStream);
            if (nbt == null) {
                SteveMod.LOGGER.error("Structure file '{}' contained no NBT data", file.getName());
                return null;
            }
            return parseNBTStructure(nbt, name);
        } catch (IOException | RuntimeException e) {
            SteveMod.LOGGER.error("Failed to load structure file '{}' ({})",
                file.getName(), e.getClass().getSimpleName());
            return null;
        }
    }

    /**
     * Load from Minecraft's native StructureTemplate.
     * Note: This is a simplified version that works with NBT directly.
     */
    private static LoadedTemplate loadFromMinecraftTemplate(StructureTemplate template, String name) {
        // This method is here for future compatibility with Minecraft's template system.
        SteveMod.LOGGER.warn("Direct template loading not fully implemented, please use NBT files directly");
        return null;
    }

    /**
     * Parse a structure from raw NBT data, validating size, palette indices and
     * position lists so malformed templates are skipped instead of throwing.
     */
    private static LoadedTemplate parseNBTStructure(CompoundTag nbt, String name) {
        ListTag sizeList = nbt.getList("size", TAG_INT);
        if (sizeList.size() < 3) {
            SteveMod.LOGGER.warn("Structure '{}' has no valid size; ignoring it", name);
            return null;
        }
        int width = sizeList.getInt(0);
        int height = sizeList.getInt(1);
        int depth = sizeList.getInt(2);
        if (width <= 0 || height <= 0 || depth <= 0) {
            SteveMod.LOGGER.warn("Structure '{}' has a non-positive size; ignoring it", name);
            return null;
        }

        ListTag paletteList = nbt.getList("palette", TAG_COMPOUND);
        List<BlockState> palette = new ArrayList<>();
        int paletteWarnings = 0;
        for (int i = 0; i < paletteList.size(); i++) {
            CompoundTag blockTag = paletteList.getCompound(i);
            String blockName = blockTag.getString("Name");
            BlockState state;
            try {
                ResourceLocation blockLocation = new ResourceLocation(blockName);
                Block block = BuiltInRegistries.BLOCK.get(blockLocation);
                state = block.defaultBlockState();
            } catch (RuntimeException e) {
                if (paletteWarnings++ < MAX_WARNINGS_PER_FILE) {
                    SteveMod.LOGGER.warn("Unknown block in structure '{}'", name);
                }
                state = Blocks.AIR.defaultBlockState();
            }
            palette.add(state);
        }
        if (palette.isEmpty()) {
            SteveMod.LOGGER.warn("Structure '{}' has no palette; ignoring it", name);
            return null;
        }

        List<TemplateBlock> blocks = new ArrayList<>();
        ListTag blocksList = nbt.getList("blocks", TAG_COMPOUND);
        if (blocksList.size() > MAX_TEMPLATE_BLOCKS) {
            SteveMod.LOGGER.warn("Structure '{}' has {} blocks, above the {}-block limit; ignoring it",
                name, blocksList.size(), MAX_TEMPLATE_BLOCKS);
            return null;
        }

        int blockWarnings = 0;
        for (int i = 0; i < blocksList.size(); i++) {
            CompoundTag blockTag = blocksList.getCompound(i);
            int paletteIndex = blockTag.getInt("state");
            if (paletteIndex < 0 || paletteIndex >= palette.size()) {
                if (blockWarnings++ < MAX_WARNINGS_PER_FILE) {
                    SteveMod.LOGGER.warn("Structure '{}' references an invalid palette index; skipping block", name);
                }
                continue;
            }
            ListTag posList = blockTag.getList("pos", TAG_INT);
            if (posList.size() < 3) {
                if (blockWarnings++ < MAX_WARNINGS_PER_FILE) {
                    SteveMod.LOGGER.warn("Structure '{}' has a block without a position; skipping it", name);
                }
                continue;
            }
            BlockPos pos = new BlockPos(posList.getInt(0), posList.getInt(1), posList.getInt(2));
            BlockState state = palette.get(paletteIndex);
            if (!state.isAir()) {
                blocks.add(new TemplateBlock(pos, state));
            }
        }

        if (blocks.isEmpty()) {
            SteveMod.LOGGER.warn("Structure '{}' has no placeable blocks; ignoring it", name);
            return null;
        }

        SteveMod.LOGGER.info("Loaded {} blocks from NBT '{}' ({}x{}x{})", blocks.size(), name, width, height, depth);
        return new LoadedTemplate(name, blocks, width, height, depth);
    }

    /**
     * Get list of available structure templates, sorted case-insensitively.
     */
    public static List<String> getAvailableStructures() {
        List<String> structures = new ArrayList<>();
        File structuresDir = structuresDirectory();
        if (structuresDir.isDirectory()) {
            File[] files = structuresDir.listFiles(
                (dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".nbt"));
            if (files != null) {
                for (File file : files) {
                    String name = StructureNameRules.displayName(file.getName());
                    if (!name.isBlank()) {
                        structures.add(name);
                    }
                }
            }
        }
        structures.sort(String.CASE_INSENSITIVE_ORDER);
        return structures;
    }
}
