package com.steve.ai.command;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Routes a GUI instruction to one or more Steves and strips the addressing
 * prefix before the instruction reaches the agent.
 *
 * <p>Before this class the GUI sent the whole line, so "everyone build a house"
 * reached each agent as "everyone build a house" and "Bob build a house" reached
 * Bob as "Bob build a house". Routing is pure and tested independently of the
 * Minecraft client.</p>
 */
public final class AgentCommandRouter {
    private static final List<String> BROADCAST_PREFIXES = List.of("all steves", "everyone", "everybody", "all");

    private AgentCommandRouter() {
    }

    /** Targets in mention order, the instruction to send, and whether this was a broadcast. */
    public record Dispatch(List<String> targets, String instruction, boolean broadcast) {
        public Dispatch {
            targets = List.copyOf(targets);
            instruction = instruction == null ? "" : instruction;
        }

        public boolean hasTargets() {
            return !targets.isEmpty();
        }

        public boolean hasInstruction() {
            return !instruction.isBlank();
        }
    }

    public static Dispatch route(String command, List<String> availableNames) {
        String raw = command == null ? "" : command.strip();
        if (raw.isEmpty()) {
            return new Dispatch(List.of(), "", false);
        }
        List<String> names = cleanNames(availableNames);

        for (String prefix : BROADCAST_PREFIXES) {
            if (startsWithPhrase(raw, prefix)) {
                String rest = raw.substring(prefix.length()).strip();
                return new Dispatch(names, rest, true);
            }
        }

        // Longest names first so "Bob Smith" wins over a shorter "Bob".
        List<String> candidates = new ArrayList<>(names);
        candidates.sort(Comparator.comparingInt(String::length).reversed());

        String matched = findNameAtStart(raw, candidates);
        if (matched == null) {
            return new Dispatch(List.of(), raw, false);
        }
        List<String> targets = new ArrayList<>();
        targets.add(canonical(names, matched));
        String remaining = raw.substring(matched.length()).stripLeading();

        while (remaining.startsWith(",")) {
            remaining = remaining.substring(1).stripLeading();
            String next = findNameAtStart(remaining, candidates);
            if (next == null) {
                break;
            }
            String canonical = canonical(names, next);
            if (!targets.contains(canonical)) {
                targets.add(canonical);
            }
            remaining = remaining.substring(next.length()).stripLeading();
        }
        return new Dispatch(targets, remaining.strip(), false);
    }

    private static List<String> cleanNames(List<String> availableNames) {
        if (availableNames == null) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (String name : availableNames) {
            if (name != null && !name.isBlank()) {
                names.add(name);
            }
        }
        return names;
    }

    private static boolean startsWithPhrase(String text, String phrase) {
        if (text.length() < phrase.length()
                || !text.regionMatches(true, 0, phrase, 0, phrase.length())) {
            return false;
        }
        return text.length() == phrase.length() || Character.isWhitespace(text.charAt(phrase.length()));
    }

    private static String findNameAtStart(String text, List<String> candidates) {
        for (String name : candidates) {
            if (startsWithName(text, name)) {
                return name;
            }
        }
        return null;
    }

    private static boolean startsWithName(String text, String name) {
        if (text.length() < name.length() || !text.regionMatches(true, 0, name, 0, name.length())) {
            return false;
        }
        if (text.length() == name.length()) {
            return true;
        }
        char next = text.charAt(name.length());
        return Character.isWhitespace(next) || next == ',';
    }

    private static String canonical(List<String> names, String matched) {
        for (String name : names) {
            if (name.equalsIgnoreCase(matched)) {
                return name;
            }
        }
        return matched;
    }
}
