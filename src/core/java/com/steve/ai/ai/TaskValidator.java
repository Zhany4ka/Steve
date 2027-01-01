package com.steve.ai.ai;

import com.steve.ai.action.Task;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Validates decoded tasks against the schema the system prompt teaches.
 *
 * <p>Problem messages name only fixed schema keys and limits; parameter values
 * are never echoed because they come from model output and may contain user
 * text.</p>
 */
public final class TaskValidator {
    public static final int MAX_PATHFIND_COORDINATE = 30_000_000;
    public static final int MIN_WORLD_Y = -64;
    public static final int MAX_WORLD_Y = 320;
    public static final int MAX_MINE_QUANTITY = 256;
    public static final int MAX_CRAFT_QUANTITY = 256;
    public static final int MAX_GATHER_QUANTITY = 256;
    public static final int MAX_TEXT_LENGTH = 64;
    public static final int MAX_BUILD_WIDTH = 48;
    public static final int MAX_BUILD_DEPTH = 48;
    public static final int MAX_BUILD_HEIGHT = 64;
    public static final int MAX_BUILD_VOLUME = 50_000;

    private TaskValidator() {
    }

    /**
     * Returns the list of schema violations, or an empty list when the task is runnable.
     */
    public static List<String> problems(Task task) {
        if (task == null) {
            return List.of("task is null");
        }
        String action = task.getAction() == null ? "" : task.getAction().trim().toLowerCase(Locale.ROOT);
        List<String> problems = new ArrayList<>();
        switch (action) {
            case "pathfind" -> validateCoordinates(task, problems);
            case "mine" -> {
                requireText(task, "block", problems);
                requireQuantity(task, "quantity", MAX_MINE_QUANTITY, problems);
            }
            case "place" -> {
                requireText(task, "block", problems);
                validateCoordinates(task, problems);
            }
            case "craft" -> {
                requireText(task, "item", problems);
                requireQuantity(task, "quantity", MAX_CRAFT_QUANTITY, problems);
            }
            case "attack" -> requireText(task, "target", problems);
            case "follow" -> requireText(task, "player", problems);
            case "gather" -> {
                requireText(task, "resource", problems);
                requireQuantity(task, "quantity", MAX_GATHER_QUANTITY, problems);
            }
            case "build" -> validateBuild(task, problems);
            default -> problems.add("unknown action");
        }
        return problems;
    }

    public static boolean isValid(Task task) {
        return problems(task).isEmpty();
    }

    /**
     * Returns valid tasks in their original order. Null input and null entries are ignored.
     */
    public static List<Task> filterValid(List<Task> tasks) {
        if (tasks == null || tasks.isEmpty()) {
            return List.of();
        }
        List<Task> valid = new ArrayList<>();
        for (Task task : tasks) {
            if (task != null && isValid(task)) {
                valid.add(task);
            }
        }
        return List.copyOf(valid);
    }

    private static void validateCoordinates(Task task, List<String> problems) {
        Integer x = readInt(task.getParameter("x"));
        Integer y = readInt(task.getParameter("y"));
        Integer z = readInt(task.getParameter("z"));
        if (x == null) {
            problems.add("x is missing or non-integer");
        } else if (Math.abs((long) x) > MAX_PATHFIND_COORDINATE) {
            problems.add("x is outside the world");
        }
        if (z == null) {
            problems.add("z is missing or non-integer");
        } else if (Math.abs((long) z) > MAX_PATHFIND_COORDINATE) {
            problems.add("z is outside the world");
        }
        if (y == null) {
            problems.add("y is missing or non-integer");
        } else if (y < MIN_WORLD_Y || y > MAX_WORLD_Y) {
            problems.add("y is outside the world");
        }
    }

    private static void requireText(Task task, String key, List<String> problems) {
        Object value = task.getParameter(key);
        if (!(value instanceof CharSequence text) || text.toString().isBlank()) {
            problems.add(key + " is missing or blank");
        } else if (text.length() > MAX_TEXT_LENGTH) {
            problems.add(key + " is too long");
        }
    }

    private static void requireQuantity(Task task, String key, int max, List<String> problems) {
        Integer quantity = readInt(task.getParameter(key));
        if (quantity == null) {
            problems.add(key + " is missing or non-integer");
        } else if (quantity < 1 || quantity > max) {
            problems.add(key + " is out of range 1.." + max);
        }
    }

    private static void validateBuild(Task task, List<String> problems) {
        requireText(task, "structure", problems);

        Object blocks = task.getParameter("blocks");
        if (blocks != null) {
            if (!(blocks instanceof List<?> list)) {
                problems.add("blocks must be a list");
            } else if (list.isEmpty()) {
                problems.add("blocks must not be empty");
            } else {
                boolean hasName = false;
                for (Object entry : list) {
                    if (entry instanceof CharSequence text && !text.toString().isBlank()
                            && text.length() <= MAX_TEXT_LENGTH) {
                        hasName = true;
                        break;
                    }
                }
                if (!hasName) {
                    problems.add("blocks must contain at least one usable block name");
                }
            }
        }

        Object dimensions = task.getParameter("dimensions");
        if (dimensions != null) {
            if (!(dimensions instanceof List<?> list) || list.size() < 3) {
                problems.add("dimensions must be a list of three integers");
                return;
            }
            Integer width = readInt(list.get(0));
            Integer height = readInt(list.get(1));
            Integer depth = readInt(list.get(2));
            if (width == null || height == null || depth == null) {
                problems.add("dimensions must contain three integers");
                return;
            }
            if (width < 1 || width > MAX_BUILD_WIDTH || depth < 1 || depth > MAX_BUILD_DEPTH
                    || height < 1 || height > MAX_BUILD_HEIGHT) {
                problems.add("dimensions are out of the supported range");
                return;
            }
            long volume = (long) width * height * depth;
            if (volume > MAX_BUILD_VOLUME) {
                problems.add("build volume is too large (max " + MAX_BUILD_VOLUME + " blocks)");
            }
            // A tower is square; reject a plan the generator would silently reshape.
            if ("tower".equalsIgnoreCase(task.getStringParameter("structure", "")) && width.intValue() != depth.intValue()) {
                problems.add("tower requires equal width and depth");
            }
        }
    }

    private static Integer readInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            double asDouble = number.doubleValue();
            if (!Double.isFinite(asDouble) || asDouble != Math.rint(asDouble)
                    || asDouble < Integer.MIN_VALUE || asDouble > Integer.MAX_VALUE) {
                return null;
            }
            return (int) asDouble;
        }
        if (value instanceof CharSequence text) {
            try {
                return new BigDecimal(text.toString().trim()).intValueExact();
            } catch (NumberFormatException | ArithmeticException ignored) {
                return null;
            }
        }
        return null;
    }
}
