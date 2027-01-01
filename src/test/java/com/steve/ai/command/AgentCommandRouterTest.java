package com.steve.ai.command;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgentCommandRouterTest {

    private static AgentCommandRouter.Dispatch route(String command, String... names) {
        return AgentCommandRouter.route(command, List.of(names));
    }

    @Test
    void commandWithoutTargetHasNoTargetsAndKeepsInstruction() {
        AgentCommandRouter.Dispatch dispatch = route("build a house", "Bob", "Alex");
        assertTrue(dispatch.targets().isEmpty());
        assertFalse(dispatch.broadcast());
        assertEquals("build a house", dispatch.instruction());
        assertTrue(dispatch.hasInstruction());
    }

    @Test
    void singleTargetPrefixIsStripped() {
        AgentCommandRouter.Dispatch dispatch = route("Bob build a house", "Bob", "Alex");
        assertEquals(List.of("Bob"), dispatch.targets());
        assertEquals("build a house", dispatch.instruction());
        assertFalse(dispatch.broadcast());
    }

    @Test
    void targetMatchingIsCaseInsensitiveAndReturnsCanonicalName() {
        AgentCommandRouter.Dispatch dispatch = route("bob follow me", "Bob");
        assertEquals(List.of("Bob"), dispatch.targets());
        assertEquals("follow me", dispatch.instruction());
    }

    @Test
    void targetMatchRequiresWordBoundary() {
        AgentCommandRouter.Dispatch dispatch = route("Bobby build a house", "Bob");
        assertTrue(dispatch.targets().isEmpty());
        assertEquals("Bobby build a house", dispatch.instruction());
    }

    @Test
    void commaSeparatedTargetsAreAllSelected() {
        AgentCommandRouter.Dispatch dispatch = route("Bob, Alex build a tower", "Bob", "Alex", "Carl");
        assertEquals(List.of("Bob", "Alex"), dispatch.targets());
        assertEquals("build a tower", dispatch.instruction());
    }

    @Test
    void commaSeparatedTargetsSupportThreeNamesAndTightCommas() {
        assertEquals(List.of("Bob", "Alex", "Carl"),
            route("bob,alex,carl mine iron", "Bob", "Alex", "Carl").targets());
        assertEquals("mine iron", route("bob,alex,carl mine iron", "Bob", "Alex", "Carl").instruction());
    }

    @Test
    void commaSeparatedTargetsDeduplicateRepeatedNames() {
        AgentCommandRouter.Dispatch dispatch = route("Bob, bob, Alex build", "Bob", "Alex");
        assertEquals(List.of("Bob", "Alex"), dispatch.targets());
        assertEquals("build", dispatch.instruction());
    }

    @Test
    void commaAfterTargetWithoutASecondNameStartsTheInstruction() {
        AgentCommandRouter.Dispatch dispatch = route("Bob, build a house", "Bob", "Alex");
        assertEquals(List.of("Bob"), dispatch.targets());
        assertEquals("build a house", dispatch.instruction());
    }

    @Test
    void commaListWithoutInstructionLeavesInstructionEmpty() {
        AgentCommandRouter.Dispatch dispatch = route("Bob, Alex", "Bob", "Alex");
        assertEquals(List.of("Bob", "Alex"), dispatch.targets());
        assertFalse(dispatch.hasInstruction());
    }

    @Test
    void broadcastPrefixesSelectAllNames() {
        for (String command : List.of("everyone build a house", "everybody build a house",
                "all build a house", "all steves build a house", "ALL STEVES build a house")) {
            AgentCommandRouter.Dispatch dispatch = route(command, "Bob", "Alex");
            assertTrue(dispatch.broadcast(), command);
            assertEquals(List.of("Bob", "Alex"), dispatch.targets(), command);
            assertEquals("build a house", dispatch.instruction(), command);
        }
    }

    @Test
    void broadcastWithNoAvailableStevesStillReportsBroadcastAndInstruction() {
        AgentCommandRouter.Dispatch dispatch = AgentCommandRouter.route("everyone build a house", List.of());
        assertTrue(dispatch.broadcast());
        assertTrue(dispatch.targets().isEmpty());
        assertEquals("build a house", dispatch.instruction());
    }

    @Test
    void broadcastPrefixWithoutInstructionHasEmptyInstruction() {
        AgentCommandRouter.Dispatch dispatch = route("all", "Bob", "Alex");
        assertTrue(dispatch.broadcast());
        assertEquals(List.of("Bob", "Alex"), dispatch.targets());
        assertFalse(dispatch.hasInstruction());
    }

    @Test
    void broadcastPrefixNeedsAWordBoundary() {
        AgentCommandRouter.Dispatch alligator = route("alligator build a house", "Bob");
        assertFalse(alligator.broadcast());
        assertTrue(alligator.targets().isEmpty());
        assertEquals("alligator build a house", alligator.instruction());

        AgentCommandRouter.Dispatch everyone42 = route("everyone42 build a house", "Bob");
        assertFalse(everyone42.broadcast());
        assertTrue(everyone42.targets().isEmpty());
    }

    @Test
    void allPrefixDoesNotStealAnAgentNamedAlligator() {
        AgentCommandRouter.Dispatch dispatch = route("alligator build a house", "alligator");
        assertFalse(dispatch.broadcast());
        assertEquals(List.of("alligator"), dispatch.targets());
        assertEquals("build a house", dispatch.instruction());
    }

    @Test
    void namesWithSpacesMatchBeforeShorterNames() {
        AgentCommandRouter.Dispatch dispatch = route("Bob Smith build a house", "Bob", "Bob Smith");
        assertEquals(List.of("Bob Smith"), dispatch.targets());
        assertEquals("build a house", dispatch.instruction());
    }

    @Test
    void longerNameIsUsedWhenOnlyTheSpacedNameExists() {
        AgentCommandRouter.Dispatch dispatch = route("bob smith follow me", "Bob Smith");
        assertEquals(List.of("Bob Smith"), dispatch.targets());
        assertEquals("follow me", dispatch.instruction());
    }

    @Test
    void nullAndBlankCommandsProduceAnEmptyDispatch() {
        for (String command : new String[]{null, "", "   "}) {
            AgentCommandRouter.Dispatch dispatch = AgentCommandRouter.route(command, List.of("Bob"));
            assertTrue(dispatch.targets().isEmpty());
            assertFalse(dispatch.hasInstruction());
            assertFalse(dispatch.broadcast());
        }
    }

    @Test
    void nullAndBlankAvailableNamesAreIgnored() {
        AgentCommandRouter.Dispatch dispatch = AgentCommandRouter.route("everyone build", null);
        assertTrue(dispatch.broadcast());
        assertTrue(dispatch.targets().isEmpty());
        assertEquals("build", dispatch.instruction());

        AgentCommandRouter.Dispatch withBlanks = AgentCommandRouter.route("Bob build", List.of("", " ", "Bob"));
        assertEquals(List.of("Bob"), withBlanks.targets());
    }

    @Test
    void internalWhitespaceInInstructionIsPreservedAfterAddressing() {
        AgentCommandRouter.Dispatch dispatch = route("Bob   mine   iron  ", "Bob");
        assertEquals("mine   iron", dispatch.instruction());
    }

    @Test
    void dispatchIsImmutable() {
        AgentCommandRouter.Dispatch dispatch = route("Bob build", "Bob");
        org.junit.jupiter.api.Assertions.assertThrows(UnsupportedOperationException.class,
            () -> dispatch.targets().add("Alex"));
    }
}
