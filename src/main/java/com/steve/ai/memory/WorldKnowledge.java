package com.steve.ai.memory;

import com.steve.ai.entity.SteveEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.*;

public class WorldKnowledge {
    private final SteveEntity steve;
    private final int scanRadius = 16;
    private Map<Block, Integer> nearbyBlocks;
    private List<Entity> nearbyEntities;
    private String biomeName;

    public WorldKnowledge(SteveEntity steve) {
        this.steve = steve;
        scan();
    }

    private void scan() {
        scanBiome();
        scanBlocks();
        scanEntities();
    }

    private void scanBiome() {
        Level level = steve.level();
        BlockPos pos = steve.blockPosition();
        
        Biome biome = level.getBiome(pos).value();
        var biomeRegistry = level.registryAccess().registryOrThrow(Registries.BIOME);
        var biomeKey = biomeRegistry.getKey(biome);
        
        if (biomeKey != null) {
            biomeName = biomeKey.getPath();
        } else {
            biomeName = "unknown";
        }
    }

    private void scanBlocks() {
        nearbyBlocks = new HashMap<>();
        Level level = steve.level();
        BlockPos stevePos = steve.blockPosition();
        
        for (int x = -scanRadius; x <= scanRadius; x += 2) {
            for (int y = -scanRadius; y <= scanRadius; y += 2) {
                for (int z = -scanRadius; z <= scanRadius; z += 2) {
                    BlockPos checkPos = stevePos.offset(x, y, z);
                    BlockState state = level.getBlockState(checkPos);
                    Block block = state.getBlock();
                    
                    if (block != Blocks.AIR && block != Blocks.CAVE_AIR && block != Blocks.VOID_AIR) {
                        nearbyBlocks.put(block, nearbyBlocks.getOrDefault(block, 0) + 1);
                    }
                }
            }
        }
    }

    private void scanEntities() {
        Level level = steve.level();
        AABB searchBox = steve.getBoundingBox().inflate(scanRadius);
        nearbyEntities = level.getEntities(steve, searchBox);
    }

    public String getBiomeName() {
        return biomeName == null || biomeName.isBlank() ? "unknown" : biomeName;
    }

    public String getNearbyBlocksSummary() {
        if (nearbyBlocks == null || nearbyBlocks.isEmpty()) {
            return WorldSummary.NONE;
        }
        Map<String, Integer> counts = new HashMap<>();
        for (Map.Entry<Block, Integer> entry : nearbyBlocks.entrySet()) {
            counts.put(entry.getKey().getName().getString(), entry.getValue());
        }
        return WorldSummary.topNames(counts, 5);
    }

    public String getNearbyEntitiesSummary() {
        if (nearbyEntities == null || nearbyEntities.isEmpty()) {
            return WorldSummary.NONE;
        }

        Map<String, Integer> entityCounts = new HashMap<>();
        for (Entity entity : nearbyEntities) {
            ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            String name = key != null ? key.toString() : "unknown";
            entityCounts.merge(name, 1, Integer::sum);
        }

        return WorldSummary.countedSummary(entityCounts, 5);
    }

    public Map<Block, Integer> getNearbyBlocks() {
        return nearbyBlocks == null ? Map.of() : Collections.unmodifiableMap(nearbyBlocks);
    }

    public List<Entity> getNearbyEntities() {
        return nearbyEntities == null ? List.of() : List.copyOf(nearbyEntities);
    }

    public String getNearbyPlayerNames() {
        List<String> playerNames = new ArrayList<>();
        for (Entity entity : nearbyEntities) {
            if (entity instanceof Player player) {
                playerNames.add(player.getName().getString());
            }
        }
        
        return WorldSummary.joinedNames(playerNames);
    }
}
