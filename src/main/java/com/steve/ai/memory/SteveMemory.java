package com.steve.ai.memory;

import com.steve.ai.entity.SteveEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

/**
 * Per-Steve goal and recent-action memory, persisted in the entity's NBT.
 */
public class SteveMemory {
    private final SteveEntity steve;
    private String currentGoal;
    private final Queue<String> taskQueue;
    private final LinkedList<String> recentActions;
    private static final int MAX_RECENT_ACTIONS = 20;

    public SteveMemory(SteveEntity steve) {
        this.steve = steve;
        this.currentGoal = "";
        this.taskQueue = new LinkedList<>();
        this.recentActions = new LinkedList<>();
    }

    public synchronized String getCurrentGoal() {
        return currentGoal;
    }

    public synchronized void setCurrentGoal(String goal) {
        this.currentGoal = goal == null ? "" : goal;
    }

    /**
     * Records a completed action description. Null or blank entries are ignored
     * so the NBT save can never fail on a null string tag.
     */
    public synchronized void addAction(String action) {
        if (action == null || action.isBlank()) {
            return;
        }
        recentActions.addLast(action);
        while (recentActions.size() > MAX_RECENT_ACTIONS) {
            recentActions.removeFirst();
        }
    }

    /**
     * Returns up to {@code count} newest actions in chronological order.
     */
    public synchronized List<String> getRecentActions(int count) {
        if (count <= 0 || recentActions.isEmpty()) {
            return List.of();
        }
        int startIndex = Math.max(0, recentActions.size() - count);
        List<String> result = new ArrayList<>(recentActions.size() - startIndex);
        for (int i = startIndex; i < recentActions.size(); i++) {
            result.add(recentActions.get(i));
        }
        return List.copyOf(result);
    }

    public synchronized void clearTaskQueue() {
        taskQueue.clear();
        currentGoal = "";
    }

    public synchronized void saveToNBT(CompoundTag tag) {
        tag.putString("CurrentGoal", currentGoal);

        ListTag actionsList = new ListTag();
        for (String action : recentActions) {
            actionsList.add(StringTag.valueOf(action));
        }
        tag.put("RecentActions", actionsList);
    }

    public synchronized void loadFromNBT(CompoundTag tag) {
        if (tag.contains("CurrentGoal")) {
            currentGoal = tag.getString("CurrentGoal");
        }

        if (tag.contains("RecentActions")) {
            recentActions.clear();
            ListTag actionsList = tag.getList("RecentActions", 8); // 8 = String type
            // A hand-edited or older save may hold more entries than the live cap.
            int start = Math.max(0, actionsList.size() - MAX_RECENT_ACTIONS);
            for (int i = start; i < actionsList.size(); i++) {
                String action = actionsList.getString(i);
                if (!action.isBlank()) {
                    recentActions.addLast(action);
                }
            }
        }
    }
}
