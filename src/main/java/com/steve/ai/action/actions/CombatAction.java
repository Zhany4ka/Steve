package com.steve.ai.action.actions;

import com.steve.ai.action.ActionResult;
import com.steve.ai.action.Task;
import com.steve.ai.entity.SteveEntity;
import com.steve.ai.util.CombatMath;
import com.steve.ai.util.CombatTargetRules;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;

import java.util.List;

public class CombatAction extends BaseAction {
    private String targetType;
    private LivingEntity target;
    private int ticksRunning;
    private int ticksStuck;
    private double lastX, lastZ;
    private static final int MAX_TICKS = 600;
    private static final double ATTACK_RANGE = 3.5;
    private static final int ATTACK_INTERVAL_TICKS = 7; // Roughly three hits per second

    public CombatAction(SteveEntity steve, Task task) {
        super(steve, task);
    }

    @Override
    protected void onStart() {
        targetType = task.getStringParameter("target");
        ticksRunning = 0;
        ticksStuck = 0;
        
        // Make sure we're not flying (in case we were building)
        steve.setFlying(false);
        
        steve.setInvulnerableBuilding(true);
        
        findTarget();
        
        if (target == null) {
            com.steve.ai.SteveMod.LOGGER.warn("Steve '{}' no targets nearby", steve.getSteveName());
        }
    }

    @Override
    protected void onTick() {
        ticksRunning++;
        
        if (ticksRunning > MAX_TICKS) {
            // Combat complete - clean up and disable invulnerability
            steve.setInvulnerableBuilding(false);
            steve.setSprinting(false);
            steve.getNavigation().stop();
            com.steve.ai.SteveMod.LOGGER.info("Steve '{}' combat complete, invulnerability disabled", 
                steve.getSteveName());
            result = ActionResult.success("Combat complete");
            return;
        }
        
        // Re-search for targets periodically or if current target is invalid
        if (target == null || !target.isAlive() || target.isRemoved()) {
            if (ticksRunning % 20 == 0) {
                findTarget();
            }
            if (target == null) {
                return; // Keep searching
            }
        }
        
        double distance = steve.distanceTo(target);
        
        steve.setSprinting(true);
        steve.getNavigation().moveTo(target, 2.5); // High speed multiplier for sprinting
        
        double currentX = steve.getX();
        double currentZ = steve.getZ();
        if (Math.abs(currentX - lastX) < 0.1 && Math.abs(currentZ - lastZ) < 0.1) {
            ticksStuck++;
            
            if (ticksStuck > 40 && distance > ATTACK_RANGE) {
                // Teleport up to 4 blocks closer, without ever dividing by zero.
                CombatMath.Step step = CombatMath.teleportStep(
                    target.getX(), target.getZ(), steve.getX(), steve.getZ(), ATTACK_RANGE, 4.0);
                if (step.isMoving()) {
                    steve.teleportTo(steve.getX() + step.dx(), steve.getY(), steve.getZ() + step.dz());
                    com.steve.ai.SteveMod.LOGGER.info("Steve '{}' was stuck, teleported closer to target",
                        steve.getSteveName());
                }
                ticksStuck = 0;
            }
        } else {
            ticksStuck = 0;
        }
        lastX = currentX;
        lastZ = currentZ;
        
        if (distance <= ATTACK_RANGE) {
            steve.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            
            // Deal damage only on the attack interval; swinging every tick is just the animation.
            if (ticksRunning % ATTACK_INTERVAL_TICKS == 0) {
                steve.doHurtTarget(target);
            }
        }
    }

    @Override
    protected void onCancel() {
        steve.setInvulnerableBuilding(false);
        steve.getNavigation().stop();
        steve.setSprinting(false);
        steve.setFlying(false);
        target = null;
        com.steve.ai.SteveMod.LOGGER.info("Steve '{}' combat cancelled, invulnerability disabled", 
            steve.getSteveName());
    }

    @Override
    public String getDescription() {
        return "Attack " + targetType;
    }

    private void findTarget() {
        AABB searchBox = steve.getBoundingBox().inflate(32.0);
        List<Entity> entities = steve.level().getEntities(steve, searchBox);
        
        LivingEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        
        for (Entity entity : entities) {
            if (entity instanceof LivingEntity living && isValidTarget(living)) {
                double distance = steve.distanceTo(living);
                if (distance < nearestDistance) {
                    nearest = living;
                    nearestDistance = distance;
                }
            }
        }
        
        target = nearest;
        if (target != null) {
            com.steve.ai.SteveMod.LOGGER.info("Steve '{}' locked onto: {} at {}m", 
                steve.getSteveName(), target.getType().toString(), (int)nearestDistance);
        }
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (!entity.isAlive() || entity.isRemoved()) {
            return false;
        }
        
        // Don't attack other Steves or players
        if (entity instanceof SteveEntity || entity instanceof net.minecraft.world.entity.player.Player) {
            return false;
        }
        
        return CombatTargetRules.matches(targetType, entity instanceof Monster, entity.getType().toString());
    }
}
