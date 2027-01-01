package com.steve.ai.ai;

import com.steve.ai.action.Task;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses and validates the parameters of a {@code build} task.
 *
 * <p>BuildStructureAction used to cast the dimensions list directly and take
 * the structure name without a null check, so a malformed plan could throw
 * inside an entity tick. BuildRequest normalizes the structure name, resolves
 * materials, applies per-structure default dimensions, honours explicit
 * width/height/depth parameters and enforces the same limits as the task
 * validator.</p>
 */
public final class BuildRequest {
    public static final int DEFAULT_WIDTH = 9;
    public static final int DEFAULT_HEIGHT = 6;
    public static final int DEFAULT_DEPTH = 9;
    public static final String DEFAULT_MATERIAL = "oak_planks";
    public static final int MAX_MATERIALS = 16;

    private BuildRequest() {
    }

    /** Validated build parameters; {@code blocks} is never empty or modifiable. */
    public record Parsed(String structure, List<String> blocks, int width, int height, int depth) {
        public Parsed {
            blocks = List.copyOf(blocks);
        }
    }

    /** Either a parsed request or a content-free error reason. */
    public record Result(Parsed request, String error) {
        public boolean isSuccess() {
            return request != null;
        }
    }

    public static Result from(Task task) {
        if (task == null) {
            return failure("task is null");
        }

        String structure = StructureNameRules.normalize(task.getStringParameter("structure", ""));
        if (structure.isEmpty() || !StructureNameRules.isValid(structure)) {
            return failure("structure name is invalid");
        }

        List<String> blocks = extractBlocks(task);
        if (blocks.isEmpty()) {
            blocks.add(fallbackMaterial(task));
        }

        int[] defaults = defaultDimensions(structure);
        int width = defaults[0];
        int height = defaults[1];
        int depth = defaults[2];

        Object dimensions = task.getParameter("dimensions");
        if (dimensions != null && !(dimensions instanceof List<?>)) {
            return failure("dimensions must be a list of three integers");
        }
        if (dimensions instanceof List<?> list) {
            if (list.size() < 3) {
                return failure("dimensions must contain width, height and depth");
            }
            Integer parsedWidth = TaskNumbers.asInt(list.get(0));
            Integer parsedHeight = TaskNumbers.asInt(list.get(1));
            Integer parsedDepth = TaskNumbers.asInt(list.get(2));
            if (parsedWidth == null || parsedHeight == null || parsedDepth == null) {
                return failure("dimensions must contain three integers");
            }
            width = parsedWidth;
            height = parsedHeight;
            depth = parsedDepth;
        } else {
            if (task.getParameter("width") != null) {
                Integer parsed = TaskNumbers.asInt(task.getParameter("width"));
                if (parsed == null) {
                    return failure("width must be an integer");
                }
                width = parsed;
            }
            if (task.getParameter("height") != null) {
                Integer parsed = TaskNumbers.asInt(task.getParameter("height"));
                if (parsed == null) {
                    return failure("height must be an integer");
                }
                height = parsed;
            }
            if (task.getParameter("depth") != null) {
                Integer parsed = TaskNumbers.asInt(task.getParameter("depth"));
                if (parsed == null) {
                    return failure("depth must be an integer");
                }
                depth = parsed;
            }
        }

        if (width < 1 || width > TaskValidator.MAX_BUILD_WIDTH
                || depth < 1 || depth > TaskValidator.MAX_BUILD_DEPTH
                || height < 1 || height > TaskValidator.MAX_BUILD_HEIGHT) {
            return failure("dimensions are outside the supported range");
        }
        long volume = (long) width * height * depth;
        if (volume > TaskValidator.MAX_BUILD_VOLUME) {
            return failure("build volume is too large");
        }
        if ("tower".equals(structure) && width != depth) {
            return failure("tower requires equal width and depth");
        }

        return new Result(new Parsed(structure, blocks, width, height, depth), null);
    }

    /**
     * Default [width, height, depth] for a normalized structure name.
     */
    public static int[] defaultDimensions(String structure) {
        String normalized = structure == null ? "" : structure.trim().toLowerCase(java.util.Locale.ROOT);
        return switch (normalized) {
            case "castle", "catle", "fort" -> new int[]{14, 10, 14};
            case "tower" -> new int[]{6, 16, 6};
            case "barn", "shed" -> new int[]{12, 8, 14};
            case "wall" -> new int[]{12, 6, 1};
            case "platform" -> new int[]{9, 1, 9};
            case "box", "cube" -> new int[]{5, 5, 5};
            default -> new int[]{DEFAULT_WIDTH, DEFAULT_HEIGHT, DEFAULT_DEPTH};
        };
    }

    private static List<String> extractBlocks(Task task) {
        List<String> blocks = new ArrayList<>();
        Object value = task.getParameter("blocks");
        if (value instanceof List<?> list) {
            for (Object entry : list) {
                if (blocks.size() >= MAX_MATERIALS) {
                    break;
                }
                if (entry instanceof CharSequence text) {
                    String name = text.toString().strip();
                    if (!name.isEmpty()) {
                        blocks.add(name);
                    }
                }
            }
        }
        return blocks;
    }

    private static String fallbackMaterial(Task task) {
        Object value = task.getParameter("material");
        if (value instanceof CharSequence text) {
            String name = text.toString().strip();
            if (!name.isEmpty()) {
                return name;
            }
        }
        return DEFAULT_MATERIAL;
    }

    private static Result failure(String error) {
        return new Result(null, error);
    }
}
