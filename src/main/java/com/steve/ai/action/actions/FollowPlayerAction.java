package com.steve.ai.action.actions;

import com.steve.ai.action.ActionResult;
import com.steve.ai.action.Task;
import com.steve.ai.entity.SteveEntity;
import com.steve.ai.util.ActionUtils;
import com.steve.ai.util.PlayerTargetRules;
import net.minecraft.world.entity.player.Player;

import java.util.List;

public class FollowPlayerAction extends BaseAction {
    private String playerName;
    private Player targetPlayer;
    private int ticksRunning;
    private static final int MAX_TICKS = 6000; // 5 minutes

    public FollowPlayerAction(SteveEntity steve, Task task) {
        super(steve, task);
    }

    @Override
    protected void onStart() {
        playerName = task.getStringParameter("player");
        ticksRunning = 0;
        
        findPlayer();
        
        if (targetPlayer == null) {
            result = ActionResult.failure("Player not found: " + playerName);
        }
    }

    @Override
    protected void onTick() {
        ticksRunning++;
        
        if (ticksRunning > MAX_TICKS) {
            result = ActionResult.success("Stopped following");
            return;
        }
        
        if (targetPlayer == null || !targetPlayer.isAlive() || targetPlayer.isRemoved()) {
            findPlayer();
            if (targetPlayer == null) {
                result = ActionResult.failure("Lost track of player");
                return;
            }
        }
        
        double distance = steve.distanceTo(targetPlayer);
        if (distance > 3.0) {
            steve.getNavigation().moveTo(targetPlayer, 1.0);
        } else if (distance < 2.0) {
            steve.getNavigation().stop();
        }
    }

    @Override
    protected void onCancel() {
        steve.getNavigation().stop();
    }

    @Override
    public String getDescription() {
        return "Follow player " + playerName;
    }

    private void findPlayer() {
        targetPlayer = null;
        java.util.List<? extends Player> players = steve.level().players();
        
        // First try exact name match
        for (Player player : players) {
            if (PlayerTargetRules.matchesExact(playerName, player.getName().getString())) {
                targetPlayer = player;
                return;
            }
        }
        
        if (PlayerTargetRules.isFallbackPlaceholder(playerName)) {
            Player nearest = ActionUtils.findNearestPlayer(steve);
            if (nearest != null) {
                targetPlayer = nearest;
                playerName = nearest.getName().getString(); // Update to actual name
                com.steve.ai.SteveMod.LOGGER.info("Steve '{}' following nearest player: {}", 
                    steve.getSteveName(), playerName);
            }
        }
    }
}
