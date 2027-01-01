package com.steve.ai.util;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockNameResolverTest {

    @Test
    void resolvesPlainNamesToTheMinecraftNamespace() {
        assertEquals("minecraft:stone", BlockNameResolver.resolve("stone").orElseThrow());
        assertEquals("minecraft:oak_planks", BlockNameResolver.resolve("oak_planks").orElseThrow());
    }

    @Test
    void expandsAdvertisedResourceAliases() {
        assertEquals("minecraft:iron_ore", BlockNameResolver.resolve("iron").orElseThrow());
        assertEquals("minecraft:diamond_ore", BlockNameResolver.resolve("diamond").orElseThrow());
        assertEquals("minecraft:coal_ore", BlockNameResolver.resolve("coal").orElseThrow());
        assertEquals("minecraft:gold_ore", BlockNameResolver.resolve("gold").orElseThrow());
        assertEquals("minecraft:copper_ore", BlockNameResolver.resolve("copper").orElseThrow());
        assertEquals("minecraft:redstone_ore", BlockNameResolver.resolve("redstone").orElseThrow());
        assertEquals("minecraft:lapis_ore", BlockNameResolver.resolve("lapis").orElseThrow());
        assertEquals("minecraft:emerald_ore", BlockNameResolver.resolve("emerald").orElseThrow());
    }

    @Test
    void normalisesCaseWhitespaceAndRepeatedSpaces() {
        assertEquals("minecraft:iron_ore", BlockNameResolver.resolve("Iron Ore").orElseThrow());
        assertEquals("minecraft:oak_planks", BlockNameResolver.resolve("  OAK   PLANKS  ").orElseThrow());
        assertEquals("minecraft:iron_ore", BlockNameResolver.resolve("iron_ore").orElseThrow());
    }

    @Test
    void keepsExplicitNamespacesIncludingModdedOnes() {
        assertEquals("minecraft:deepslate_iron_ore", BlockNameResolver.resolve("minecraft:deepslate_iron_ore").orElseThrow());
        assertEquals("create:brass_block", BlockNameResolver.resolve("Create:Brass Block").orElseThrow());
        assertEquals("modid:path/to/block", BlockNameResolver.resolve("modid:path/to/block").orElseThrow());
    }

    @Test
    void aliasesOnlyApplyWithoutAnExplicitNamespace() {
        assertEquals("minecraft:iron", BlockNameResolver.resolve("minecraft:iron").orElseThrow());
        assertEquals("other:iron", BlockNameResolver.resolve("other:iron").orElseThrow());
    }

    @Test
    void rejectsNullBlankAndMalformedNames() {
        assertTrue(BlockNameResolver.resolve(null).isEmpty());
        assertTrue(BlockNameResolver.resolve("").isEmpty());
        assertTrue(BlockNameResolver.resolve("   ").isEmpty());
        assertTrue(BlockNameResolver.resolve("iron!").isEmpty());
        assertTrue(BlockNameResolver.resolve("iron ore!").isEmpty());
        assertTrue(BlockNameResolver.resolve(":iron").isEmpty());
        assertTrue(BlockNameResolver.resolve("minecraft:").isEmpty());
        assertTrue(BlockNameResolver.resolve("a:b:c").isEmpty());
        assertTrue(BlockNameResolver.resolve("..").isEmpty());
        assertTrue(BlockNameResolver.resolve("/leading").isEmpty());
    }

    @Test
    void rejectsOverlongNamespaceOrPath() {
        String longNamespace = "n".repeat(BlockNameResolver.MAX_NAMESPACE_LENGTH + 1);
        String longPath = "p".repeat(BlockNameResolver.MAX_PATH_LENGTH + 1);
        assertTrue(BlockNameResolver.resolve(longNamespace + ":stone").isEmpty());
        assertTrue(BlockNameResolver.resolve("minecraft:" + longPath).isEmpty());
        assertFalse(BlockNameResolver.resolve("minecraft:stone").isEmpty());
    }

    @Test
    void validatesResourceLocationSyntax() {
        assertTrue(BlockNameResolver.isValidResourceLocation("minecraft:stone"));
        assertTrue(BlockNameResolver.isValidResourceLocation("modid:block/with/path"));
        assertFalse(BlockNameResolver.isValidResourceLocation(null));
        assertFalse(BlockNameResolver.isValidResourceLocation("stone"));
        assertFalse(BlockNameResolver.isValidResourceLocation("minecraft:"));
        assertFalse(BlockNameResolver.isValidResourceLocation(":stone"));
        assertFalse(BlockNameResolver.isValidResourceLocation("mine craft:stone"));
        assertFalse(BlockNameResolver.isValidResourceLocation("minecraft:stone!"));
        assertFalse(BlockNameResolver.isValidResourceLocation("a:b:c"));
    }

    @Test
    void resolveNeverThrowsForArbitraryText() {
        for (String input : new String[]{"!!!", "UPPER CASE", "a" + ":".repeat(20), "x".repeat(1000), "\u0000", "ёлка"}) {
            Optional<String> resolved = BlockNameResolver.resolve(input);
            assertTrue(resolved.isEmpty() || BlockNameResolver.isValidResourceLocation(resolved.get()), input);
        }
    }
}
