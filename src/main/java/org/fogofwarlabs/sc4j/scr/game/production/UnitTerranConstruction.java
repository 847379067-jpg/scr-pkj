package org.fogofwarlabs.sc4j.scr.game.production;

import java.util.List;
import org.fogofwarlabs.sc4j.base.exception.Exceptions;
import org.fogofwarlabs.sc4j.base.log.Logger;
import org.fogofwarlabs.sc4j.engine.entity.column.ColumnKey;
import org.fogofwarlabs.sc4j.engine.entity.column.ColumnReset;
import org.fogofwarlabs.sc4j.engine.entity.column.IntColumn;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.movement.FlingyMotionUtils;
import org.fogofwarlabs.sc4j.scr.game.movement.MovementCollision;
import org.fogofwarlabs.sc4j.scr.game.player.Player;
import org.fogofwarlabs.sc4j.scr.game.player.PlayerRelations;
import org.fogofwarlabs.sc4j.scr.game.presentation.NotificationEvents.Kind;
import org.fogofwarlabs.sc4j.scr.game.sprite.Sprite;
import org.fogofwarlabs.sc4j.scr.game.state.Game;
import org.fogofwarlabs.sc4j.scr.game.terrain.RegionPathSearch;
import org.fogofwarlabs.sc4j.scr.game.terrain.TerrainContours;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitCreationContext;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitLifecycle;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitQueries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class UnitTerranConstruction {
   private static final Logger LOGGER = Logger.of(UnitTerranConstruction.class);
   @NotNull
   public static final ColumnKey<IntColumn> REPAIR_TIMER_COLUMN = ColumnKey.ofInt("repairTimer", 0, ColumnReset.KEEP);
   @NotNull
   public static final List<ColumnKey<?>> REPAIR_COLUMNS = List.of(REPAIR_TIMER_COLUMN);
   private static final int FIXED_POINT_SHIFT = 8;
   private static final int WORD_MASK = 65535;
   private static final long LONG_WORD_MASK = 65535L;
   private static final int SECOND_WORD_SHIFT = 16;
   private static final int THIRD_WORD_SHIFT = 32;
   private static final int FOURTH_WORD_SHIFT = 48;
   private static final int CENTER_DIVISOR = 2;
   private static final int ENTER_TRANSPORT_RESULT = 0;
   private static final int PLACEMENT_REACH = 128;
   private static final int PLACE_STATE_START = 0;
   private static final int PLACE_STATE_MOVING = 1;
   private static final int CONSTRUCT_STATE_START = 0;
   private static final int CONSTRUCT_STATE_APPROACHING = 2;
   private static final int CONSTRUCT_STATE_ENTERING = 3;
   private static final int CONSTRUCT_STATE_PICKING = 4;
   private static final int CONSTRUCT_STATE_MOVING = 5;
   private static final int CONSTRUCT_STATE_ARRIVING = 6;
   private static final int CONSTRUCT_STATE_FACING = 7;
   private static final int CONSTRUCT_STATE_BUILDING = 8;
   private static final int INCOMPLETE_STATE_FIRST_STAGE = 0;
   private static final int INCOMPLETE_STATE_FIRST_ANIMATION = 1;
   private static final int INCOMPLETE_STATE_SECOND_STAGE = 2;
   private static final int INCOMPLETE_STATE_SECOND_ANIMATION = 3;
   private static final int INCOMPLETE_STATE_THIRD_STAGE = 4;
   private static final int INCOMPLETE_STATE_THIRD_ANIMATION = 5;
   private static final int INCOMPLETE_STATE_FOURTH_STAGE = 6;
   private static final int STAGE_DIVISOR = 5;
   private static final int SECOND_STAGE_FIFTHS = 2;
   private static final int THIRD_STAGE_FIFTHS = 3;
   private static final int FOURTH_STAGE_FIFTHS = 4;
   private static final int REPAIR_STATE_START = 0;
   private static final int REPAIR_STATE_DECIDING = 1;
   private static final int REPAIR_STATE_FOLLOWING = 6;
   private static final int REPAIR_STATE_FACING = 7;
   private static final int REPAIR_STATE_REPAIRING = 8;
   private static final int REPAIR_RANGE = 5;
   private static final int REPAIR_HIT_POINT_FACTOR = 3;
   private static final int FREE_REPAIR_TIME = 65535;
   private static final int CONSTRUCTION_POINT_RANDOM_SOURCE = 9;
   private static final int CONSTRUCTION_TIMER_RANDOM_SOURCE = 10;
   private static final int CONSTRUCTION_TIMER_BASE = 30;
   private static final int CONSTRUCTION_TIMER_RANDOM_MASK = 63;
   private static final int CONSTRUCTION_POINT_REACH = 20;
   private static final int FACING_VECTOR_LENGTH = 20;
   private static final int COLLISION_RECTANGLE_EXTENT = 128;
   @NotNull
   private final Game game;

   public UnitTerranConstruction(@NotNull Game var1) {
      this.game = var1;
   }

   public int getDefaultConstructionOrder(@NotNull Unit var1, @NotNull Unit var2) {
      ScrUnitTypeView var3 = this.game.requireGameData().getUnitTypes();
      int var4 = var2.getUnitId();
      int var5 = var2.getStatus();
      boolean var6 = (var3.getGroupFlags(var4) & 2) != 0;
      if (UnitQueries.isGroundedBuilding(var2) && (var5 & 1) == 0) {
         if (var2.getOwnerIndex() == var1.getOwnerIndex() && var6 && (var3.getFlags(var4) & 2) == 0) {
            Unit var9 = var2.getParentUnit();
            if (var9 == null || var9.getOrderTargetUnit() != var2) {
               return 33;
            }
         }

         return -1;
      } else {
         PlayerRelations var7 = this.game.getPlayerTable().getPlayerRelations();
         if (var7 == null) {
            throw Exceptions.newUnsupportedOperationException("Default repair eligibility requires player alliances.", new Object[0]);
         } else if (var7.getAlliance(var1.getOwnerIndex(), var2.getOwnerIndex()) == 0) {
            return -1;
         } else {
            boolean var8 = this.game.getUnitCommands().canTransport(var2, var1);
            if (((var3.getFlags(var4) & 1) != 0 || !var8)
               && var6
               && (var3.getFlags(var4) & 1073741824) != 0
               && (var5 & 1) != 0
               && var2.getHitPoints() < var3.getHitPoints(var4)) {
               return 34;
            } else {
               return var8 ? 0 : -1;
            }
         }
      }
   }

   public void placeBuilding(@NotNull Unit var1, int var2) {
      if (var1.getComputerRecord() != null) {
         var1.setStatus(var1.getStatus() | 8388608);
      }

      int var3 = var1.getPrimaryOrderState();
      if (var3 == 0) {
         Unit var4 = var1.getOrderTargetUnit();
         if (var4 != null) {
            Sprite var5 = var4.requireSprite();
            var1.setOrderTargetX(var5.getX());
            var1.setOrderTargetY(var5.getY());
         }

         short var12 = (short)var1.getOrderTargetX();
         short var6 = (short)var1.getOrderTargetY();
         this.game.getEngineGame().getMovement().setDestination(var1, var12, var6);
         var1.setDirectionTargetX(var12);
         var1.setDirectionTargetY(var6);
         var1.setPrimaryOrderState(1);
      } else if (var3 == 1 && this.game.getEngineGame().getMovement().isAtDestination(var1)) {
         short var11 = (short)var1.getOrderTargetX();
         short var13 = (short)var1.getOrderTargetY();
         int var14 = RegionPathSearch.calculateDistance(0, (var11 << 8) - var1.getFixedPositionX(), 0, (var13 << 8) - var1.getFixedPositionY()) >> 8;
         if ((var1.getStatus() & 524288) == 0 && var14 <= 128) {
            int var7 = UnitQueries.getQueuedType(var1);
            if (!this.game.getCostTests().testUnit(this.game, var1.getOwnerIndex(), var7, true, true)) {
               this.game.getOrders().finishOrder(var1, var2);
            } else if (!this.game.getUnitPlacement().canPlaceBuilding(var1, var1.getOwnerIndex(), var7, var11, var13, true, false)) {
               this.game.getInterfaceLink().getCommandErrorEvents().raiseBlockedBuildLocation(this.game, var1);
               this.game.getOrders().finishOrder(var1, var2);
            } else {
               ScrUnitTypeView var8 = this.game.requireGameData().getUnitTypes();
               this.game.getCostTests().spend(this.game, var1.getOwnerIndex());
               var1.setStatus(var1.getStatus() & -1048577);
               var1.requireSprite().setElevationLevel(var8.getElevationLevel(var1.getUnitId()) + 1);
               if (var1.getFirstOrder() == null) {
                  this.game.getOrders().queueBack(var1, 150, null, 0, 0, 228);
                  this.game.getOrders().queueBack(var1, var8.getReturnToIdleOrder(var1.getUnitId()), null, 0, 0, 228);
               } else {
                  this.game.getOrders().queueFront(var1, 150, null, 0, 0, 228);
               }

               var7 = UnitQueries.getQueuedType(var1);
               Unit var9;
               if (var7 == 110) {
                  var9 = this.game.getUnitConstruction().buildRefinery(var1, var7, var2);
               } else {
                  UnitCreationContext var10 = this.game.getUnitSystem().getUnitCreationContext();
                  if (var10 == null) {
                     throw Exceptions.newIllegalStateException("Construction requires initialized creation context.", new Object[0]);
                  }

                  var9 = this.game
                     .getUnitStorageConstructor()
                     .create(
                        var10,
                        this.game.getPlayerTable().requireUnitAccounting(),
                        var7,
                        var11,
                        var13,
                        var1.getOwnerIndex(),
                        this.game.getUnitSystem().requireUnitPool().getCreationTag(var1.getIndex()),
                        var2
                     );
               }

               UnitLifecycle.clearCurrentQueueSlot(var1);
               int var16 = (var1.getBuildQueueIndex() + 1) % 8;
               LOGGER.info("PKJ QUEUE ADVANCE: builder=" + var1.getIndex() + " next=" + var16 + " type=" + var1.getBuildQueueUnitType(var16), new Object[0]);
               if (var1.getBuildQueueUnitType(var16) != 228) {
                  var1.setBuildQueueIndex(var16);
               }

               if (var9 == null) {
                  this.game.getUnitStorageConstructor().notifyCreationFailure(var1.getOwnerIndex());
                  this.game.getOrders().issueUntargeted(var1, var8.getReturnToIdleOrder(var1.getUnitId()), var2);
               } else {
                  var9.setParentUnit(var1);
                  var1.setPrimaryOrder(33);
                  var1.setPrimaryOrderState(3);
                  var1.setOrderTargetUnit(var9);
                  this.game.getOrders().issueUntargeted(var9, 44, var2);
                  this.game.getComputerUnits().notifyCreated(var1, var9, var2);
               }
            }
         } else {
            this.game.getOrders().finishOrder(var1, var2);
         }
      }
   }

   public void updateConstructing(@NotNull Unit var1, int var2) {
      Unit var3 = var1.getOrderTargetUnit();
      if (var3 != null && (var3.getStatus() & 1) == 0) {
         ScrUnitTypeView var4 = this.game.requireGameData().getUnitTypes();
         Sprite var5 = var1.requireSprite();
         Sprite var6 = var3.requireSprite();
         int var7 = var1.getPrimaryOrderState();
         boolean var8 = var7 >= 4;
         if (var7 != 0 && var7 != 2) {
            if (var7 == 3) {
               if (this.game.getEngineGame().getMovement().isAtDestination(var1)) {
                  var1.setPrimaryOrderState(4);
               }
            } else if (var7 == 4) {
               int var29 = var3.getUnitId();
               int var10 = var1.getUnitId();
               int var11 = var6.getX() - var6.getWidth() / 2;
               int var12 = var6.getY() - var6.getHeight() / 2;
               int var13 = var11 + var6.getWidth() - 1;
               int var14 = var12 + var6.getHeight() - 1;
               int var15 = var4.getPlacementWidth(var29);
               int var16 = var4.getPlacementHeight(var29);
               int var17 = var6.getX() - var15 / 2;
               int var18 = var6.getY() - var16 / 2;
               int var19 = var17 + var15 - 1;
               int var20 = var18 + var16 - 1;
               int var21 = Math.max(var17 + var4.getDimensionLeft(var10) + 1, var11);
               int var22 = Math.max(var18 + var4.getDimensionUp(var10) + 1, var12);
               int var23 = Math.min(var19 - var4.getDimensionRight(var10) - 1, var13);
               int var24 = Math.min(var20 - var4.getDimensionDown(var10) - 1, var14);
               int var25 = this.game.getRandom().next(9, var11, var13);
               int var26 = this.game.getRandom().next(9, var12, var14);
               int var27 = this.restrictMoveTargetToValidBounds(var10, var25, var26);
               int var28 = (short)var27;
               var26 = var27 >> 16;
               if (this.isMoveBlockedByTerrainContours(var1, var28, var26)) {
                  var28 = this.game.getRandom().next(9, var21, var23);
                  var26 = this.game.getRandom().next(9, var22, var24);
                  var27 = this.restrictMoveTargetToValidBounds(var10, var28, var26);
                  var28 = (short)var27;
                  var26 = var27 >> 16;
               }

               this.game.getEngineGame().getMovement().setDestination(var1, var28, var26);
               var1.setDirectionTargetX(var28);
               var1.setDirectionTargetY(var26);
               var1.setOrderTargetX(var28);
               var1.setOrderTargetY(var26);
               var1.setPrimaryOrderState(5);
            } else if (var7 == 5) {
               var1.setPrimaryOrderState(6);
            } else if (var7 == 6) {
               short var30 = (short)var1.getOrderTargetX();
               short var32 = (short)var1.getOrderTargetY();
               int var33 = RegionPathSearch.calculateDistance(0, (var30 << 8) - var1.getFixedPositionX(), 0, (var32 << 8) - var1.getFixedPositionY()) >> 8;
               if (var33 <= 20) {
                  this.game.getEngineGame().getMovement().stop(var1);
                  var1.setDirectionTargetX(var6.getX());
                  var1.setDirectionTargetY(var6.getY());
                  int var34 = FlingyMotionUtils.calculateDirection(var6.getX() - var5.getX(), var6.getY() - var5.getY());
                  long var35 = FlingyMotionUtils.calculateDirectionVector(var34, 20);
                  var1.setOrderTargetX(var5.getX() + (int)var35);
                  var1.setOrderTargetY(var5.getY() + (int)(var35 >> 32));
                  var1.setPrimaryOrderState(7);
               }
            } else if (var7 == 7) {
               if (this.isAtDirectionTargetOrWithinAttackAngle(var1)) {
                  int var31 = 30 + (this.game.getRandom().next(10) & 63);
                  var1.setOrderTimer(var31);
                  this.game.getIscriptExecutor().runSpriteAnimation(var5, var1, 15, 1, var2);
                  var1.setPrimaryOrderState(8);
               }
            } else {
               if (var7 != 8) {
                  throw Exceptions.newIllegalStateException("ConstructingBuilding state is outside its state machine: {0}", new Object[]{var7});
               }

               if (var1.getOrderTimer() == 0) {
                  this.game.getIscriptExecutor().runSpriteAnimation(var5, var1, 8, 1, var2);
                  var1.setPrimaryOrderState(4);
               }
            }
         } else {
            if (var7 == 0) {
               if (!this.game.getUnitTargetMovement().moveToTargetReset(var1, var3)) {
                  return;
               }

               var1.setPrimaryOrderState(2);
            }

            if (this.game.getEngineGame().getMovement().isAtDestination(var1)) {
               Unit var9 = var3.getParentUnit();
               if ((var1.getStatus() & 524288) != 0 || var9 != null && var9 != var1 && var9.getOrderTargetUnit() == var3) {
                  this.game.getOrders().finishOrder(var1, var2);
               } else {
                  var3.setParentUnit(var1);
                  var1.setStatus(var1.getStatus() & -1048577);
                  var1.requireSprite().setElevationLevel(var4.getElevationLevel(var1.getUnitId()) + 1);
                  this.game.getOrders().queueReplacingSameOrders(var1, 150, null, 0, 0, 228);
                  this.game.getOrders().queueReplacingSameOrders(var1, var4.getReturnToIdleOrder(var1.getUnitId()), null, 0, 0, 228);
                  this.game.getEngineGame().getMovement().setDestination(var1, var6.getX(), var6.getY());
                  var1.setDirectionTargetX(var6.getX());
                  var1.setDirectionTargetY(var6.getY());
                  var1.setPrimaryOrderState(3);
               }
            }
         }

         if (var8) {
            this.resumeBuilding(var3, var2);
            if ((var3.getStatus() & 1) != 0) {
               this.game.getInterfaceLink().getNotificationEvents().raise(Kind.WORK_DONE, var1);
               this.finishConstructing(var1, var3, var2);
            }
         }
      } else {
         this.finishConstructing(var1, var3, var2);
      }
   }

   private void finishConstructing(@NotNull Unit var1, @Nullable Unit var2, int var3) {
      this.game.getIscriptExecutor().runSpriteAnimation(var1.requireSprite(), var1, 12, 1, var3);
      if (var2 != null) {
         var2.setParentUnit(null);
         if (this.game.getUnitHarvesting().canGatherGas(var1, var2)) {
            this.game.getOrders().issue(var1, 79, var2, 0, 0, 228, false, var3);
            return;
         }
      }

      this.game.getOrders().finishOrder(var1, var3);
   }

   private boolean isAtDirectionTargetOrWithinAttackAngle(@NotNull Unit var1) {
      if (var1.getPositionX() == (short)var1.getDirectionTargetX() && var1.getPositionY() == (short)var1.getDirectionTargetY()) {
         return true;
      }

      int var2 = this.game.getUnitTargeting().getGroundWeapon(var1);
      int var3 = this.game.requireGameData().getWeaponTypes().getAttackAngle(var2);
      Sprite var4 = var1.requireSprite();
      int var5 = FlingyMotionUtils.calculateDirection((short)var1.getDirectionTargetX() - var4.getX(), (short)var1.getDirectionTargetY() - var4.getY());
      return Math.abs((byte)(var1.getHeading() - var5)) <= var3;
   }

   public void updateIncompleteBuilding(@NotNull Unit var1, int var2) {
      int var3 = this.game.requireGameData().getUnitTypes().getHitPoints(var1.getUnitId());
      int var4 = var1.getHitPoints();
      Sprite var5 = var1.requireSprite();
      int var6 = var1.getPrimaryOrderState();
      switch (var6) {
         case 0:
            if (var4 > var3 / 5) {
               var1.setPrimaryOrderState(1);
            }
            break;
         case 1:
            this.game.getIscriptExecutor().runSpriteAnimation(var5, var1, 13, 1, var2);
            var1.setPrimaryOrderState(2);
            break;
         case 2:
            if (var4 > var3 * 2 / 5) {
               var1.setPrimaryOrderState(3);
            }
            break;
         case 3:
            this.game.getIscriptExecutor().runSpriteAnimation(var5, var1, 14, 1, var2);
            var1.setPrimaryOrderState(4);
            break;
         case 4:
            if (var4 > var3 * 3 / 5) {
               var1.setPrimaryOrderState(5);
            }
            break;
         case 5:
            this.game.getIscriptExecutor().initializeConstructionImage(var1, 0, var2);
            this.game.getIscriptExecutor().runSpriteAnimation(var1.requireSprite(), var1, 15, 1, var2);
            var1.setPrimaryOrderState(6);
            break;
         case 6:
            if (var4 > var3 * 4 / 5) {
               this.game.getOrders().issueUntargeted(var1, 23, var2);
            }
            break;
         default:
            throw Exceptions.newIllegalStateException("IncompleteBuilding state is outside its state machine: {0}", new Object[]{var6});
      }
   }

   void resumeBuilding(@NotNull Unit var1, int var2) {
      this.game.getUnitHealth().setHitPoints(var1, var1.getHitPoints() + this.game.getUnitBuildTime().getHitPointIncrement(var1), var2);
      int var3 = var1.getRemainingBuildTime();
      if (var3 != 0) {
         this.game.getUnitBuildTime().advance(var1);
      } else {
         UnitCreationContext var4 = this.game.getUnitSystem().getUnitCreationContext();
         Player var5 = this.game.getPlayerTable().getPlayer(var1.getOwnerIndex());
         if (var4 == null || var5 == null) {
            throw Exceptions.newIllegalStateException("Construction completion requires its creation context and owner.", new Object[0]);
         }

         this.game.getUnitCompletion().initializeBeforePlacement(var4, var1, var2);
         this.game.getUnitCompletion().completeAfterPlacement(var4, var1, var5.getType(), var2);
         if (UnitQueries.isGroundedBuilding(var1) && (this.game.requireGameData().getUnitTypes().getGroupFlags(var1.getUnitId()) & 2) != 0) {
            this.game.getUnitAddons().findAndConnect(var1, var2);
         }
      }
   }

   public void updateRepair(@NotNull Unit var1, int var2) {
      ScrUnitTypeView var3 = this.game.requireGameData().getUnitTypes();
      if ((var3.getFlags(var1.getUnitId()) & 8) == 0) {
         throw Exceptions.newIllegalStateException("Repair requires a worker.", new Object[0]);
      }

      Unit var4 = var1.getOrderTargetUnit();
      Sprite var5 = var1.requireSprite();
      if (var4 != null
         && var4.getHitPoints() < var3.getHitPoints(var4.getUnitId())
         && var4.getStasisTimer() == 0
         && (var4.getStatus() & 64) == 0
         && (var3.getFlags(var4.getUnitId()) & 1073741824) != 0
         && (var4.getStatus() & 1) != 0
         && (var1.getComputerRecord() == null || (var4.getStatus() & 131072) == 0 || var4.getOrderTargetUnit() == var1)) {
         if ((var3.getGroupFlags(var4.getUnitId()) & 2) == 0) {
            this.game.getIscriptExecutor().runSpriteAnimation(var5, var1, 12, 1, var2);
            this.game.getOrders().finishOrder(var1, var2);
         } else {
            Sprite var6 = var4.requireSprite();
            int var7 = var1.getPrimaryOrderState();
            if (var7 != 0 && var7 != 1) {
               if (var7 == 6) {
                  if (!this.game.getEngineGame().getMovement().isAtDestination(var1)) {
                     this.game.getEngineGame().getCombat().pursueTarget(var1, var4, var2);
                  } else if (this.game.getUnitTargetMovement().isTargetInRange(var1, var4, 5)) {
                     var1.setDirectionTargetX(var6.getX());
                     var1.setDirectionTargetY(var6.getY());
                     var1.setOrderTargetX(var6.getX());
                     var1.setOrderTargetY(var6.getY());
                     var1.setPrimaryOrderState(7);
                     this.repair(var1, var4, var2);
                  } else {
                     var1.setPrimaryOrderState(1);
                  }
               } else if (var7 == 7) {
                  if (this.game.getUnitTargetMovement().isTargetInRange(var1, var4, 5)) {
                     var1.setDirectionTargetX(var6.getX());
                     var1.setDirectionTargetY(var6.getY());
                     var1.setOrderTargetX(var6.getX());
                     var1.setOrderTargetY(var6.getY());
                     if (this.isAtDirectionTargetOrWithinAttackAngle(var1)) {
                        this.game.getIscriptExecutor().runSpriteAnimation(var5, var1, 15, 1, var2);
                        var1.setPrimaryOrderState(8);
                     }

                     this.repair(var1, var4, var2);
                  } else {
                     var1.setPrimaryOrderState(1);
                  }
               } else if (var7 == 8) {
                  var1.setDirectionTargetX(var6.getX());
                  var1.setDirectionTargetY(var6.getY());
                  var1.setOrderTargetX(var6.getX());
                  var1.setOrderTargetY(var6.getY());
                  if (!this.game.getUnitTargetMovement().isTargetInRange(var1, var4, 5) || var4.getPrimaryOrder() == 74) {
                     this.game.getIscriptExecutor().runSpriteAnimation(var5, var1, 8, 1, var2);
                     var1.setPrimaryOrderState(1);
                  }

                  this.repair(var1, var4, var2);
               } else {
                  this.repair(var1, var4, var2);
               }
            } else {
               if (var7 == 0) {
                  this.checkRepairCost(var1, var4, var3, false);
                  var1.setPrimaryOrderState(1);
                  var1.setRepairTimer(0);
               }

               if ((var4.getStatus() & 1) != 0) {
                  if (!this.game.getUnitTargetMovement().moveToTargetReset(var1, var4)) {
                     return;
                  }

                  var1.setOrderTargetX(var6.getX());
                  var1.setOrderTargetY(var6.getY());
                  var1.setPrimaryOrderState(6);
               } else {
                  this.game.getOrders().issue(var1, 33, var4, 0, 0, 228, false, var2);
               }
            }
         }
      } else {
         this.game.getIscriptExecutor().runSpriteAnimation(var5, var1, 12, 1, var2);
         this.game.getOrders().finishOrder(var1, var2);
         if (var4 != null && (var4.getStatus() & 64) == 0) {
            var4.setParentUnit(null);
         }
      }
   }

   private void repair(@NotNull Unit var1, @NotNull Unit var2, int var3) {
      ScrUnitTypeView var4 = this.game.requireGameData().getUnitTypes();
      int var5 = var2.getUnitId();
      int var6 = var1.getRepairTimer();
      var1.setRepairTimer(var6 - 1);
      if (var6 == 0 && !this.checkRepairCost(var1, var2, var4, true)) {
         this.game.getIscriptExecutor().runSpriteAnimation(var1.requireSprite(), var1, 12, 1, var3);
         this.game.getOrders().finishOrder(var1, var3);
      } else {
         int var7 = this.game.getUnitBuildTime().getHitPointIncrement(var2);
         this.game.getUnitHealth().setHitPoints(var2, var2.getHitPoints() + var7, var3);
         if (var2.getHitPoints() >= var4.getHitPoints(var5)) {
            this.game.getIscriptExecutor().runSpriteAnimation(var1.requireSprite(), var1, 12, 1, var3);
            this.game.getOrders().finishOrder(var1, var3);
            if ((var2.getStatus() & 64) == 0) {
               var2.setParentUnit(null);
            }
         }
      }
   }

   private boolean checkRepairCost(@NotNull Unit var1, @NotNull Unit var2, @NotNull ScrUnitTypeView var3, boolean var4) {
      int var5 = var3.getMineralCost(var2.getUnitId()) & 65535;
      int var6 = var3.getGasCost(var2.getUnitId()) & 65535;
      int var7 = var5 != 0 && var6 != 0 ? Math.min(var5, var6) : Math.max(var5, var6);
      int var8;
      int var9;
      int var10;
      if (var7 == 0) {
         var8 = 0;
         var9 = 0;
         var10 = 65535;
      } else {
         int var11 = this.game.getUnitBuildTime().getHitPointIncrement(var2);
         int var12 = var11 * var7;
         int var13 = var3.getHitPoints(var2.getUnitId());
         var10 = var13 * 3 / var12;
         if ((var10 & 65535) != 0) {
            if (var7 == var5) {
               var8 = 1;
               var9 = var6 / var5;
            } else {
               var8 = var5 / var6;
               var9 = 1;
            }
         } else {
            var10 = 1;
            var8 = 0;
            if (var5 != 0) {
               int var14 = var11 * var5;
               var8 = Math.max(1, var14 / (var13 * 3));
            }

            var9 = 0;
            if (var6 != 0) {
               int var16 = var11 * var6;
               var9 = Math.max(1, var16 / (var13 * 3));
            }
         }
      }

      Player var15 = this.game.getPlayerTable().requirePlayer(var1.getOwnerIndex());
      if (var15.getMinerals() < var8) {
         this.game.getInterfaceLink().getCommandErrorEvents().raiseResources(var1.getOwnerIndex(), false);
         return false;
      }

      if (var15.getGas() < var9) {
         this.game.getInterfaceLink().getCommandErrorEvents().raiseResources(var1.getOwnerIndex(), true);
         return false;
      }

      if (var4) {
         var1.setRepairTimer(var10);
         var15.setMinerals(var15.getMinerals() - var8);
         var15.setGas(var15.getGas() - var9);
      }

      return true;
   }

   private int restrictMoveTargetToValidBounds(int var1, int var2, int var3) {
      ScrUnitTypeView var4 = this.game.requireGameData().getUnitTypes();
      int var5 = var2 - var4.getDimensionLeft(var1);
      int var6 = var2 + var4.getDimensionRight(var1) + 1;
      int var7 = var3 - var4.getDimensionUp(var1);
      int var8 = var3 + var4.getDimensionDown(var1) + 1;
      int var9 = this.game.getMap().getWidth() * 32;
      int var10 = this.game.getMap().getHeight() * 32 - 32;
      if (var5 < 0) {
         var2 -= var5;
      } else if (var6 >= var9) {
         var2 -= var6 - var9;
      }

      if (var7 < 0) {
         var3 -= var7;
      } else if (var8 >= var10) {
         var3 -= var8 - var10;
      }

      return var2 & 65535 | var3 << 16;
   }

   private boolean isMoveBlockedByTerrainContours(@NotNull Unit var1, int var2, int var3) {
      short var4 = (short)var2;
      short var5 = (short)var3;
      if (var4 >= (short)var1.getTerrainCollisionLeft()
         && var4 <= (short)var1.getTerrainCollisionRight()
         && var5 >= (short)var1.getTerrainCollisionTop()
         && var5 <= (short)var1.getTerrainCollisionBottom()) {
         return false;
      }

      Sprite var6 = var1.requireSprite();
      short var7 = (short)var6.getX();
      short var8 = (short)var6.getY();
      var1.setTerrainCollisionTop(var8 - 128);
      var1.setTerrainCollisionLeft(var7 - 128);
      var1.setTerrainCollisionBottom(var8 + 128);
      var1.setTerrainCollisionRight(var7 + 128);
      ScrUnitTypeView var9 = this.game.requireGameData().getUnitTypes();
      int var10 = var1.getUnitId();
      long var11 = var9.getDimensionUp(var10) & 65535L
         | (-var9.getDimensionRight(var10) & 65535L) << 16
         | (-var9.getDimensionDown(var10) & 65535L) << 32
         | (var9.getDimensionLeft(var10) & 65535L) << 48;
      TerrainContours var13 = this.game.getPathSystem().getTerrainContours();
      if (var13 == null) {
         throw Exceptions.newIllegalStateException("Construction movement requires terrain contours.", new Object[0]);
      }

      var13.initializeCollisionFootprint(var10, var9);
      long var14 = var1.getTerrainCollisionLeft()
         | (long)var1.getTerrainCollisionTop() << 16
         | (long)var1.getTerrainCollisionRight() << 32
         | (long)var1.getTerrainCollisionBottom() << 48;
      var14 = MovementCollision.refreshTerrainRectangle(var13, var11, var7, var8, var14);
      var1.setTerrainCollisionLeft((int)var14);
      var1.setTerrainCollisionTop((int)(var14 >>> 16));
      var1.setTerrainCollisionRight((int)(var14 >>> 32));
      var1.setTerrainCollisionBottom((int)(var14 >>> 48));
      return var4 >= (short)var14 && var4 <= (short)(var14 >>> 32) && var5 >= (short)(var14 >>> 16) && var5 <= (short)(var14 >>> 48)
         ? false
         : !MovementCollision.isTerrainSegmentClear(var13, var11, var7, var8, var4, var5);
   }
}
