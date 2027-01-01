package com.steve.ai.action;

import com.steve.ai.SteveMod;
import com.steve.ai.action.actions.*;
import com.steve.ai.ai.ResponseParser;
import com.steve.ai.ai.TaskPlanner;
import com.steve.ai.ai.TaskValidator;
import com.steve.ai.config.SteveConfig;
import com.steve.ai.entity.SteveEntity;

import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

/**
 * Runs queued tasks for one Steve and coordinates command planning.
 *
 * <p>Planning performs blocking HTTP requests and happens on the command
 * thread, outside the state lock. Queue/action state is only read or written
 * while holding the executor monitor, and a plan that finishes after a newer
 * command was issued is discarded.</p>
 */
public class ActionExecutor {
    private final SteveEntity steve;
    private TaskPlanner taskPlanner;  // Lazy-initialized to avoid loading dependencies on entity creation
    private final Queue<Task> taskQueue;

    private BaseAction currentAction;
    private String currentGoal;
    private int ticksSinceLastAction;
    private BaseAction idleFollowAction;  // Follow player when idle
    private long commandSequence;

    public ActionExecutor(SteveEntity steve) {
        this.steve = steve;
        this.taskPlanner = null;  // Will be initialized when first needed
        this.taskQueue = new LinkedList<>();
        this.ticksSinceLastAction = 0;
        this.idleFollowAction = null;
    }

    private synchronized TaskPlanner getTaskPlanner() {
        if (taskPlanner == null) {
            SteveMod.LOGGER.info("Initializing TaskPlanner for Steve '{}'", steve.getSteveName());
            taskPlanner = new TaskPlanner();
        }
        return taskPlanner;
    }

    public void processNaturalLanguageCommand(String command) {
        if (command == null || command.isBlank()) {
            sendToGUI(steve.getSteveName(), "Please tell me what to do.");
            return;
        }
        SteveMod.LOGGER.info("Steve '{}' processing command: {}", steve.getSteveName(), command);

        long requestId;
        synchronized (this) {
            requestId = ++commandSequence;
            if (currentAction != null) {
                currentAction.cancel();
                currentAction = null;
            }
            if (idleFollowAction != null) {
                idleFollowAction.cancel();
                idleFollowAction = null;
            }
            // Drop the previous queue immediately, even if planning below fails.
            taskQueue.clear();
            currentGoal = null;
            steve.getMemory().setCurrentGoal("");
        }

        ResponseParser.ParsedResponse response = null;
        try {
            // Blocking HTTP call: deliberately outside the executor monitor so ticks continue.
            response = getTaskPlanner().planTasks(steve, command);
        } catch (NoClassDefFoundError e) {
            SteveMod.LOGGER.error("Failed to initialize AI components", e);
            synchronized (this) {
                if (requestId == commandSequence) {
                    sendToGUI(steve.getSteveName(), "Sorry, I'm having trouble with my AI systems!");
                }
            }
            return;
        } catch (Exception e) {
            SteveMod.LOGGER.error("Error planning command", e);
        }

        synchronized (this) {
            if (requestId != commandSequence) {
                // A newer command arrived while this plan was being generated.
                SteveMod.LOGGER.info("Discarding outdated plan for Steve '{}'", steve.getSteveName());
                return;
            }
            if (response == null) {
                sendToGUI(steve.getSteveName(), "I couldn't understand that command.");
                return;
            }

            currentGoal = response.getPlan();
            steve.getMemory().setCurrentGoal(currentGoal);
            taskQueue.addAll(response.getTasks());

            // Send response to GUI pane only
            if (SteveConfig.ENABLE_CHAT_RESPONSES.get()) {
                sendToGUI(steve.getSteveName(), "Okay! " + currentGoal);
            }
            SteveMod.LOGGER.info("Steve '{}' queued {} tasks", steve.getSteveName(), taskQueue.size());
        }
    }

    /**
     * Send a message to the GUI pane (client-side distribution only, no chat spam).
     */
    private void sendToGUI(String steveName, String message) {
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
            com.steve.ai.client.SteveGUI.addSteveMessage(steveName, message);
        }
    }

    public synchronized void tick() {
        ticksSinceLastAction++;

        if (currentAction != null) {
            if (currentAction.isComplete()) {
                ActionResult result = currentAction.getResult();
                if (result == null) {
                    result = ActionResult.failure("Action finished without a result", false);
                }
                SteveMod.LOGGER.info("Steve '{}' - Action completed: {} (Success: {})",
                    steve.getSteveName(), result.getMessage(), result.isSuccess());

                steve.getMemory().addAction(currentAction.getDescription());

                if (!result.isSuccess() && result.requiresReplanning()) {
                    // Action failed, need to replan
                    if (SteveConfig.ENABLE_CHAT_RESPONSES.get()) {
                        sendToGUI(steve.getSteveName(), "Problem: " + result.getMessage());
                    }
                }

                currentAction = null;
            } else {
                if (ticksSinceLastAction % 100 == 0) {
                    SteveMod.LOGGER.info("Steve '{}' - Ticking action: {}",
                        steve.getSteveName(), currentAction.getDescription());
                }
                currentAction.tick();
                return;
            }
        }

        // No tasks remain: clear the goal so the idle behaviour can resume.
        if (taskQueue.isEmpty() && currentAction == null && currentGoal != null) {
            currentGoal = null;
            steve.getMemory().setCurrentGoal("");
        }

        if (ticksSinceLastAction >= SteveConfig.ACTION_TICK_DELAY.get()) {
            if (!taskQueue.isEmpty()) {
                Task nextTask = taskQueue.poll();
                executeTask(nextTask);
                ticksSinceLastAction = 0;
                return;
            }
        }

        // When completely idle (no tasks, no goal), follow nearest player
        if (taskQueue.isEmpty() && currentAction == null && currentGoal == null) {
            if (idleFollowAction == null) {
                idleFollowAction = new IdleFollowAction(steve);
                idleFollowAction.start();
            } else if (idleFollowAction.isComplete()) {
                // Restart idle following if it stopped
                idleFollowAction = new IdleFollowAction(steve);
                idleFollowAction.start();
            } else {
                // Continue idle following
                idleFollowAction.tick();
            }
        } else if (idleFollowAction != null) {
            idleFollowAction.cancel();
            idleFollowAction = null;
        }
    }

    private void executeTask(Task task) {
        List<String> problems = TaskValidator.problems(task);
        if (!problems.isEmpty()) {
            SteveMod.LOGGER.warn("Steve '{}' skipping invalid task: {}",
                steve.getSteveName(), String.join("; ", problems));
            return;
        }

        SteveMod.LOGGER.info("Steve '{}' executing task: {} (action type: {})",
            steve.getSteveName(), task, task.getAction());

        currentAction = createAction(task);

        if (currentAction == null) {
            SteveMod.LOGGER.error("FAILED to create action for task: {}", task);
            return;
        }

        SteveMod.LOGGER.info("Created action: {} - starting now...", currentAction.getClass().getSimpleName());
        currentAction.start();
        SteveMod.LOGGER.info("Action started! Is complete: {}", currentAction.isComplete());
    }

    private BaseAction createAction(Task task) {
        return switch (task.getAction()) {
            case "pathfind" -> new PathfindAction(steve, task);
            case "mine" -> new MineBlockAction(steve, task);
            case "place" -> new PlaceBlockAction(steve, task);
            case "craft" -> new CraftItemAction(steve, task);
            case "attack" -> new CombatAction(steve, task);
            case "follow" -> new FollowPlayerAction(steve, task);
            case "gather" -> new GatherResourceAction(steve, task);
            case "build" -> new BuildStructureAction(steve, task);
            default -> {
                SteveMod.LOGGER.warn("Unknown action type: {}", task.getAction());
                yield null;
            }
        };
    }

    public synchronized void stopCurrentAction() {
        commandSequence++;
        if (currentAction != null) {
            currentAction.cancel();
            currentAction = null;
        }
        if (idleFollowAction != null) {
            idleFollowAction.cancel();
            idleFollowAction = null;
        }
        taskQueue.clear();
        currentGoal = null;
        steve.getMemory().setCurrentGoal("");
    }

    public synchronized boolean isExecuting() {
        return currentAction != null || !taskQueue.isEmpty();
    }

    public synchronized String getCurrentGoal() {
        return currentGoal;
    }
}
