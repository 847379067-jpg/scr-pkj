package org.fogofwarlabs.sc4j.scr.game.production;

import org.fogofwarlabs.sc4j.base.exception.Exceptions;
import org.fogofwarlabs.sc4j.base.log.Logger;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.ability.UnitNuclear;
import org.fogofwarlabs.sc4j.scr.game.creep.CreepField;
import org.fogofwarlabs.sc4j.scr.game.order.OrderPool;
import org.fogofwarlabs.sc4j.scr.game.order.ScrOrderSystem;
import org.fogofwarlabs.sc4j.scr.game.order.UnitSelection;
import org.fogofwarlabs.sc4j.scr.game.order.OrderPool.Order;
import org.fogofwarlabs.sc4j.scr.game.path.PathPool;
import org.fogofwarlabs.sc4j.scr.game.player.Player;
import org.fogofwarlabs.sc4j.scr.game.player.UnitAccounting;
import org.fogofwarlabs.sc4j.scr.game.presentation.NotificationEvents.Kind;
import org.fogofwarlabs.sc4j.scr.game.sprite.Sprite;
import org.fogofwarlabs.sc4j.scr.game.sprite.SpriteEffect;
import org.fogofwarlabs.sc4j.scr.game.sprite.SpriteImage;
import org.fogofwarlabs.sc4j.scr.game.state.Game;
import org.fogofwarlabs.sc4j.scr.game.terrain.RegionPathSearch;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitCreationContext;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitInitializer;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitLifecycle;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitPool;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitQueries;
import org.fogofwarlabs.sc4j.scr.game.unit.finder.UnitSpatialIndex;
import org.fogofwarlabs.sc4j.scr.game.visibility.SpriteVisibility;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class UnitConstruction {
   private static final Logger LOGGER = Logger.of(UnitConstruction.class);
   private static final int FIXED_POINT_FRACTION_BITS = 8;
   private static final int PROBE_STATE_START = 0;
   private static final int PROBE_STATE_APPROACHING = 1;
   private static final int PROBE_STATE_BRAKING = 2;
   private static final int PROBE_STATE_WARPING = 3;
   private static final int ASSIMILATOR_PLACEMENT_REACH = 88;
   private static final int PLACEMENT_REACH = 70;
   private static final int LAND_STATE_START = 0;
   private static final int LAND_STATE_APPROACHING = 1;
   private static final int LAND_STATE_LANDING = 2;
   private static final int LANDING_APPROACH_OFFSET = 7;
   private static final int GEYSER_LANDING_RANGE = 32;
   private static final int LANDING_REACH = 128;
   private static final int DRONE_SHADOW_OFFSET = 7;
   private static final int MORPH_STATE_FIRST_STAGE = 0;
   private static final int MORPH_STATE_FIRST_ANIMATION = 1;
   private static final int MORPH_STATE_SECOND_STAGE = 2;
   private static final int MORPH_STATE_SECOND_ANIMATION = 3;
   private static final int MORPH_STATE_THIRD_STAGE = 4;
   private static final int MORPH_STATE_ALMOST_BUILT = 5;
   private static final int MORPH_STATE_FINISHING = 6;
   private static final int FIRST_STAGE_QUARTERS = 3;
   private static final int SECOND_STAGE_DIVISOR = 2;
   private static final int REFUND_QUARTERS = 3;
   private static final int QUARTER_DIVISOR = 4;
   private static final int HIT_POINT_FRACTION_BITS = 8;
   private static final int MINIMUM_MORPH_HIT_POINTS = 256;
   @NotNull
   private final Game game;

   public UnitConstruction(@NotNull Game var1) {
      this.game = var1;
   }

   public boolean cancelSelected(int var1, boolean var2, int var3) {
      UnitSelection var4 = this.game.getSelection();
      if (var4 == null) {
         throw Exceptions.newUnsupportedOperationException("Cancel commands require initialized selection storage.", new Object[0]);
      }

      if (!var2) {
         Unit var8 = var4.getSelectedUnit(var1, 0);
         if (var8 != null && var4.getSelectedUnit(var1, 1) == null && var8.getOwnerIndex() == var1) {
            this.cancelBuildingUnit(var8, var3);
            return true;
         } else {
            return false;
         }
      } else {
         boolean var5 = false;

         for (int var6 = 0; var6 < 48; var6++) {
            Unit var7 = var4.getSelectedUnit(var1, var6);
            if (var7 == null) {
               break;
            }

            if (!var7.isDestroyed()) {
               if (var7.getOwnerIndex() != var1) {
                  return false;
               }

               if (this.cancelBuildingUnit(var7, var3)) {
                  var5 = true;
               }
            }
         }

         return var5;
      }
   }

   public boolean cancelBuildingUnit(@NotNull Unit var1, int var2) {
      if (var1.getPrimaryOrder() == 0) {
         return false;
      }

      int var3 = var1.getStatus();
      int var4 = var1.getUnitId();
      int var5 = this.game.getBaseType(var4);
      if ((var3 & 1) != 0 || var5 == 44 || var5 == 103 || var5 == 62) {
         return false;
      }

      if (var4 == 134 && UnitQueries.getLinkedUnit(var1) != null) {
         return false;
      }

      if (var5 != 43 && var5 != 38) {
         ScrUnitTypeView var6 = this.game.requireGameData().getUnitTypes();
         Player var7 = this.game.getPlayerTable().requirePlayer(var1.getOwnerIndex());
         if (UnitQueries.isGroundedBuilding(var1)) {
            if ((var6.getGroupFlags(var4) & 1) != 0) {
               this.cancelZergBuilding(var1, var2);
               return true;
            }

            var7.setMinerals(var7.getMinerals() + var6.getMineralCost(var4) * 3 / 4);
            var7.setGas(var7.getGas() + var6.getGasCost(var4) * 3 / 4);
         } else {
            OrderPool var8 = this.game.getOrderPool();
            if (var8 == null) {
               throw Exceptions.newIllegalStateException("Unit cancellation requires an established order pool.", new Object[0]);
            }

            if (!var8.canQueueDieOrder(var1)) {
               return false;
            }

            int var9 = var4;
            if (var6.isEgg(var4)) {
               var9 = UnitQueries.getQueueSlotType(var1, 0);
            }

            var7.setMinerals(var7.getMinerals() + var6.getMineralCost(var9));
            var7.setGas(var7.getGas() + var6.getGasCost(var9));
         }

         int var11 = var5 == 59 ? 43 : (var5 == 97 ? 38 : -1);
         if (var11 >= 0) {
            this.game.getUnitMorphing().morph(var1, var11, var2);
            var1.setRemainingBuildTime(0);
            UnitLifecycle.clearCurrentQueueSlot(var1);
            int var12 = var6.getFlingyType(var1.getPreviousUnitType());
            int var10 = this.game.requireGameData().getFlingyTypes().getSprite(var12);
            this.game.getIscriptExecutor().replaceSpriteImages(var1, this.game.requireGameData().getSpriteTypes().getImage(var10), 0, var2);
            var1.setOrderSignal(var1.getOrderSignal() & -5);
            this.game.getIscriptExecutor().runSpriteAnimation(var1.requireSprite(), var1, 14, 1, var2);
            this.game.getOrders().issueUntargeted(var1, 41, var2);
         } else {
            if (var5 == 14) {
               UnitNuclear.cancel(var6, var1);
            }

            this.game.getUnitLifecycle().kill(var1, var2);
         }

         return true;
      } else {
         return false;
      }
   }

   private void cancelZergBuilding(@NotNull Unit var1, int var2) {
      ScrUnitTypeView var3 = this.game.requireGameData().getUnitTypes();
      UnitCreationContext var4 = this.game.getUnitSystem().getUnitCreationContext();
      Player var5 = this.game.getPlayerTable().requirePlayer(var1.getOwnerIndex());
      if (var4 == null) {
         throw Exceptions.newIllegalStateException("Zerg building cancellation requires its creation context.", new Object[0]);
      }

      UnitAccounting var6 = this.game.getPlayerTable().requireUnitAccounting();
      int var7 = UnitQueries.getQueuedType(var1);
      boolean var8 = UnitQueries.isBuildingMorph(var3, var1);
      Sprite var9 = var1.requireSprite();
      short var10 = (short)var9.getX();
      short var11 = (short)var9.getY();
      if (var8) {
         UnitLifecycle.clearCurrentQueueSlot(var1);
         var5.setMinerals(var5.getMinerals() + var3.getMineralCost(var7) * 3 / 4);
         var5.setGas(var5.getGas() + var3.getGasCost(var7) * 3 / 4);
         var1.setStatus(var1.getStatus() | 1);
         var6.updateCompleted(var1, var3, -1, false, this.game.getPlayerTable().getProductionStatistics());
         var1.setStatus(var1.getStatus() & -2);
         int var12 = var1.getHitPoints();
         this.game.getUnitCompletion().initializeBeforePlacement(var4, var1, var2);
         this.game.getUnitCompletion().completeAfterPlacement(var4, var1, var5.getType(), var2);
         this.game.getUnitHealth().setHitPoints(var1, var12, var2);
         this.game.getIscriptExecutor().runSpriteAnimation(var1.requireSprite(), var1, 15, 1, var2);
         this.game.getInterfaceLink().getSoundEvents().add(4, var10, var11, var1.getUnitId());
      } else {
         int var17 = var1.getUnitId();
         var5.setMinerals(var5.getMinerals() + var3.getMineralCost(var17) * 3 / 4);
         var5.setGas(var5.getGas() + var3.getGasCost(var17) * 3 / 4);
         var6.revokeUnitProduction(var1.getOwnerIndex(), var3.getBuildScore(var17));
         int var13 = var1.getPreviousVisibleHitPoints() << 8;
         if (var17 == 149) {
            Unit var14 = this.game
               .getUnitStorageConstructor()
               .create(var4, var6, 41, var10, var11, var1.getOwnerIndex(), this.game.getUnitSystem().requireUnitPool().getCreationTag(var1.getIndex()), var2);
            if (var14 == null) {
               this.game.getUnitStorageConstructor().notifyCreationFailure(var1.getOwnerIndex());
               this.game.getUnitLifecycle().kill(var1, var2);
            } else {
               this.game.getUnitCompletion().initializeBeforePlacement(var4, var14, var2);
               this.game
                  .getUnitCompletion()
                  .completeAfterPlacement(var4, var14, this.game.getPlayerTable().requirePlayer(var14.getOwnerIndex()).getType(), var2);
               this.game.getUnitHealth().setHitPoints(var14, var13, var2);
               this.game.getUnitLifecycle().kill(var1, var2);
            }
         } else {
            SpriteEffect var18 = this.game.getIscriptExecutor().createSpriteEffect(182, var10, var11, 0, var2);
            if (var18 != null) {
               Sprite var15 = var18.getSprite();
               var15.setElevationLevel(var9.getElevationLevel() + 1);
               SpriteVisibility.updatePositionTile(var15, this.game.getMap(), this.game.getLocalVision().getComparisonMask());
            }

            this.game.getUnitMorphing().morph(var1, 41, var2);
            this.game.getComputerUnits().notifyBuildingTransformed(var1, var2);
            this.game.getUnitCompletion().initializeBeforePlacement(var4, var1, var2);
            this.game.getUnitCompletion().completeAfterPlacement(var4, var1, var5.getType(), var2);
            SpriteImage var19 = var1.requireSprite().getImages().getLast();
            if (var19.getModifier() == 10) {
               var19.setOffsetY(7);
            }

            this.game.getOrders().issueUntargeted(var1, 150, var2);
            this.game.getOrders().queueReplacingSameOrders(var1, var3.getReturnToIdleOrder(41), null, 0, 0, 228);
            this.game.getUnitHealth().setHitPoints(var1, var13, var2);
            CreepField var16 = this.game.getCreepField();
            if (var16 == null) {
               throw Exceptions.newIllegalStateException("Zerg building cancellation requires creep storage.", new Object[0]);
            }

            var16.removeProvider(this.game, var17, var10, var11, false);
            this.game.getInterfaceLink().getSoundEvents().add(4, var10, var11, 41);
         }
      }
   }

   public boolean place(@NotNull Unit var1, int var2, int var3, int var4, int var5, int var6) {
      return this.place(var1, var2, var3, var4, var5, false, var6);
   }

   public boolean place(@NotNull Unit var1, int var2, int var3, int var4, int var5, boolean var6, int var7) {
      if (var2 != 25 && var2 != 30 && var2 != 31 && var2 != 36) {
         throw Exceptions.newUnsupportedOperationException("Construction reservation order is not represented: {0}", new Object[]{var2});
      }

      if (this.game.getBaseType(var1) != 41 || var1.getPrimaryOrder() != 26 && (var1.getPrimaryOrder() != 70 || (var1.getStatus() & 12288) == 0)) {
         ScrUnitTypeView var8 = this.game.requireGameData().getUnitTypes();
         boolean var9 = (var8.getFlags(var1.getUnitId()) & 1) != 0 && (var8.getFlags(var3) & 1) != 0;
         if (var6 && !var9) {
            if (!this.game.getCostTests().testUnit(this.game, var1.getOwnerIndex(), var3, true, true)) {
               return false;
            }

            int var10 = var1.getPrimaryOrder();
            boolean var11 = var10 == 25 || var10 == 26 || var10 == 30 || var10 == 31 || var10 == 33;
            if (!var11) {
               this.game.getUnitLifecycle().resetBuildQueue(var1, var7);
            }

            int var12 = this.game.getUnitProduction().pushBuildQueue(var1, var3);
            LOGGER.info(
               "PKJ QUEUE: builder=" + var1.getIndex() + " type=" + var3 + " slot=" + var12 + " index=" + var1.getBuildQueueIndex() + " building=" + var11,
               new Object[0]
            );
            if (var12 < 0) {
               return false;
            }

            if (var11) {
               this.game.getOrders().queueBack(var1, var2, null, var4, var5, 228);
            } else {
               this.game.getOrders().issue(var1, var2, null, var4, var5, 228, false, var7);
            }

            return true;
         } else {
            if (!this.game.getCostTests().testUnit(this.game, var1.getOwnerIndex(), var3, true, true)) {
               return false;
            }

            this.game.getOrders().issue(var1, var2, null, var4, var5, 228, false, var7);
            this.game.getUnitLifecycle().resetBuildQueue(var1, var7);
            if (var9) {
               var1.setAddonBuildType(var3);
            } else {
               this.game.getUnitProduction().pushBuildQueue(var1, var3);
            }

            return true;
         }
      } else {
         return false;
      }
   }

   public void updateProtoss(@NotNull Unit var1, int var2) {
      if (var1.getComputerRecord() != null) {
         var1.setStatus(var1.getStatus() | 8388608);
      }

      int var3 = var1.getPrimaryOrderState();
      short var4 = (short)var1.getOrderTargetX();
      short var5 = (short)var1.getOrderTargetY();
      if (var3 == 0) {
         this.game.getEngineGame().getMovement().setDestination(var1, var4, var5);
         var1.setDirectionTargetX(var4);
         var1.setDirectionTargetY(var5);
         var1.setPrimaryOrderState(1);
      } else if (var3 == 3) {
         Unit var6 = var1.getOrderTargetUnit();
         if (var6 != null && var6.getUnitId() == 157 && var1.getFirstOrder() == null) {
            this.game.getOrders().issue(var1, 82, var6, 0, 0, 228, false, var2);
         } else {
            this.game.getOrders().finishOrder(var1, var2);
         }

         this.game.getIscriptExecutor().runSpriteAnimation(var1.requireSprite(), var1, 12, 1, var2);
      } else {
         int var14 = UnitQueries.getQueuedType(var1);
         if (var3 != 2 || (var1.getMovementFlags() & 2) == 0) {
            int var7 = RegionPathSearch.calculateDistance(0, (var4 << 8) - var1.getFixedPositionX(), 0, (var5 << 8) - var1.getFixedPositionY()) >> 8;
            if (var7 > (var14 == 157 ? 88 : 70)) {
               if (this.game.getEngineGame().getMovement().isAtDestination(var1)) {
                  this.game.getEngineGame().getMovement().setDestination(var1, var4, var5);
                  var1.setDirectionTargetX(var4);
                  var1.setDirectionTargetY(var5);
               }
            } else if (var3 == 1) {
               this.game.getUnitPointMovement().stopAndFaceDestination(var1);
               var1.setPrimaryOrderState(2);
            } else if (!this.game.getCostTests().testUnit(this.game, var1.getOwnerIndex(), var14, true, true)) {
               this.game.getOrders().finishOrder(var1, var2);
            } else if (!this.game.getUnitPlacement().canPlaceBuilding(var1, var1.getOwnerIndex(), var14, var4, var5, true, false)) {
               this.game.getInterfaceLink().getCommandErrorEvents().raiseBlockedBuildLocation(this.game, var1);
               this.game.getOrders().finishOrder(var1, var2);
            } else {
               UnitCreationContext var8 = this.game.getUnitSystem().getUnitCreationContext();
               if (var8 == null) {
                  throw Exceptions.newIllegalStateException("Construction requires initialized creation context.", new Object[0]);
               }

               this.game.getCostTests().spend(this.game, var1.getOwnerIndex());
               Unit var9 = var14 == 157
                  ? this.buildRefinery(var1, var14, var2)
                  : this.game
                     .getUnitStorageConstructor()
                     .create(
                        var8,
                        this.game.getPlayerTable().requireUnitAccounting(),
                        var14,
                        var4,
                        var5,
                        var1.getOwnerIndex(),
                        this.game.getUnitSystem().requireUnitPool().getCreationTag(var1.getIndex()),
                        var2
                     );
               UnitLifecycle.clearCurrentQueueSlot(var1);
               int var10 = (var1.getBuildQueueIndex() + 1) % 8;
               if (var1.getBuildQueueUnitType(var10) != 228) {
                  var1.setBuildQueueIndex(var10);
               }

               if (var9 == null) {
                  this.game.getUnitStorageConstructor().notifyCreationFailure(var1.getOwnerIndex());
                  this.game.getOrders().finishOrder(var1, var2);
               } else {
                  Sprite var11 = var9.requireSprite();

                  for (SpriteImage var13 : var11.getImages()) {
                     this.game.getSpriteSystem().requireImagePool().recycle(var13);
                  }

                  var11.clearImages();
                  this.game.getIscriptExecutor().createImage(var11, null, 211, 0, 0, 0, var9, var2);
                  this.game.getComputerUnits().notifyCreated(var1, var9, var2);
                  if (var14 == 157) {
                     this.game.getIscriptExecutor().createImageBelowMain(var9, 344, var2);
                  }

                  this.game.getOrders().issueUntargeted(var9, 48, var2);
                  var1.setOrderTargetUnit(var9);
                  var1.setPrimaryOrderState(3);
                  Sprite var15 = var1.requireSprite();
                  this.game.getInterfaceLink().getSoundEvents().add(528, var15.getX(), var15.getY(), var1.getUnitId());
               }
            }
         }
      }
   }

   public void startDroneBuild(@NotNull Unit var1, int var2) {
      int var3 = var1.getOrderTargetX();
      int var4 = var1.getOrderTargetY();
      this.game.getOrders().issue(var1, 70, null, var3, var4, 228, false, var2);
      this.game.getOrders().queueBack(var1, 26, null, var3, var4, 228);
   }

   public void landDrone(@NotNull Unit var1, int var2) {
      if (var1.getComputerRecord() != null) {
         var1.setStatus(var1.getStatus() | 8388608);
      }

      int var3 = UnitQueries.getQueuedType(var1);
      ScrUnitTypeView var4 = this.game.requireGameData().getUnitTypes();
      short var5 = (short)var1.getOrderTargetX();
      short var6 = (short)var1.getOrderTargetY();
      Sprite var7 = var1.getSpriteOrNull();
      if (var7 == null) {
         throw Exceptions.newIllegalStateException("Drone landing requires its sprite.", new Object[0]);
      }

      int var8 = var1.getPrimaryOrderState();
      if (var8 == 0) {
         this.game.getEngineGame().getMovement().setDestination(var1, var5, var6 - 7);
         var1.setDirectionTargetX(var5);
         var1.setDirectionTargetY(var6 - 7);
         var1.setPrimaryOrderState(1);
      } else if (var8 == 1) {
         if (!this.game.getEngineGame().getMovement().isAtDestination(var1)) {
            return;
         }

         boolean var9 = false;
         if ((var1.getStatus() & 524288) == 0) {
            var9 = this.game.getUnitPlacement().canPlaceBuilding(var1, var1.getOwnerIndex(), var3, var5, var6, true, true);
            if (var9 && var3 == 149) {
               Unit var10 = this.findBuildingAtCenter(var5, var6, 188);
               if (var10 != null && this.game.getUnitTargetMovement().isTargetInRange(var1, var10, 32)) {
                  var1.setStatus(var1.getStatus() & -1048577);
                  var7.setElevationLevel(var4.getElevationLevel(var1.getUnitId()) + 1);
                  this.game.getOrders().queueReplacingSameOrders(var1, 150, null, 0, 0, 228);
                  this.game.getOrders().queueReplacingSameOrders(var1, var4.getReturnToIdleOrder(var1.getUnitId()), null, 0, 0, 228);
                  this.game.getEngineGame().getMovement().setDestination(var1, var5, var6);
                  var1.setDirectionTargetX(var5);
                  var1.setDirectionTargetY(var6);
                  var1.setStatus(var1.getStatus() | 4096);
                  var1.setPrimaryOrderState(2);
                  return;
               }
            }
         }

         if (var9) {
            int var13 = RegionPathSearch.calculateDistance(0, (var5 << 8) - var1.getFixedPositionX(), 0, (var6 << 8) - var1.getFixedPositionY()) >> 8;
            if (var13 <= 128) {
               SpriteImage var11 = var7.getImages().getLast();
               if (var11.getModifier() == 10) {
                  var11.freezeMapY();
               }

               this.game.getEngineGame().getMovement().setDestination(var1, var5, var6);
               var1.setDirectionTargetX(var5);
               var1.setDirectionTargetY(var6);
               var1.setStatus(var1.getStatus() | 4096);
               var1.setPrimaryOrderState(2);
            } else {
               var9 = false;
            }
         }

         if (!var9) {
            this.game.getInterfaceLink().getNotificationEvents().raise(Kind.LANDING_INTERRUPTED, var1);
            this.game.getOrders().removeQueued(var1, 26);
            this.game.getOrders().issueUntargeted(var1, var4.getReturnToIdleOrder(var1.getUnitId()), var2);
         }
      } else {
         if (var8 != 2) {
            throw Exceptions.newIllegalStateException("Drone landing state is outside its state machine: {0}", new Object[]{var8});
         }

         if (!this.game.getEngineGame().getMovement().isAtDestination(var1)) {
            return;
         }

         SpriteImage var12 = var7.getImages().getLast();
         if (var12.getModifier() == 10) {
            var12.setOffsetY(0);
            var12.unfreezeMapY();
         }

         if ((var1.getStatus() & 524288) == 0) {
            Order var14 = var1.getFirstOrder();
            if (var14 != null && var14.getOrderId() == 26) {
               this.game.getUnitPositioning().move(var1, var5, var6);
            } else {
               if (var12.getModifier() == 10) {
                  var12.setOffsetY(7);
               }

               this.game.getOrders().queueFront(var1, 150, null, 0, 0, 228);
            }
         } else {
            this.game.getInterfaceLink().getNotificationEvents().raise(Kind.LANDING_INTERRUPTED, var1);
            this.game.getOrders().removeQueued(var1, 26);
            if (var12.getModifier() == 10) {
               var12.setOffsetY(7);
            }

            this.game.getOrders().queueFront(var1, 150, null, 0, 0, 228);
         }

         this.game.getOrders().completeOrder(var1, var2);
      }
   }

   public void buildDrone(@NotNull Unit var1, int var2) {
      int var3 = UnitQueries.getQueuedType(var1);
      Sprite var4 = var1.getSpriteOrNull();
      if (var4 == null) {
         throw Exceptions.newIllegalStateException("Drone construction requires its sprite.", new Object[0]);
      }

      if (var4.getX() == var1.getOrderTargetX() && var4.getY() == var1.getOrderTargetY()) {
         if (!this.game.getUnitPlacement().canPlaceBuilding(var1, var1.getOwnerIndex(), var3, (short)var4.getX(), (short)var4.getY(), true, true)) {
            this.game.getInterfaceLink().getCommandErrorEvents().raiseBlockedBuildLocation(this.game, var1);
            this.finishDroneBuildFailure(var1, var2);
         } else if (!this.game.getCostTests().testUnit(this.game, var1.getOwnerIndex(), var3, true, true)) {
            this.finishDroneBuildFailure(var1, var2);
         } else {
            ScrUnitTypeView var5 = this.game.requireGameData().getUnitTypes();
            this.game.getCostTests().spend(this.game, var1.getOwnerIndex());
            if (var1.getCarriedPowerup() != null) {
               this.game.getUnitPowerups().drop(var1, var2);
            }

            if (var3 == 149) {
               Unit var6 = this.buildRefinery(var1, var3, var2);
               if (var6 == null) {
                  this.finishDroneBuildFailure(var1, var2);
                  return;
               }

               this.game.getComputerUnits().notifyCreated(var1, var6, var2);
               var1.setUserActionFlags(var1.getUserActionFlags() | 4);
               this.game.getUnitLifecycle().kill(var1, var2);
               this.startZergConstruction(var6, var2);
               this.game.getIscriptExecutor().createImageBelowMain(var6, 345, var2);
            } else {
               UnitAccounting var7 = this.game.getPlayerTable().requireUnitAccounting();
               var7.updateCompleted(var1, var5, -1, false, this.game.getPlayerTable().getProductionStatistics());
               var1.setStatus(var1.getStatus() & -2);
               this.game.getUnitMorphing().morph(var1, var3, var2);
               this.game.getComputerUnits().notifyWorkerTransformed(var1, var2);
               this.startZergConstruction(var1, var2);
            }
         }
      } else {
         this.finishDroneBuildFailure(var1, var2);
      }
   }

   private void finishDroneBuildFailure(@NotNull Unit var1, int var2) {
      SpriteImage var3 = var1.requireSprite().getImages().getLast();
      if (var3.getModifier() == 10) {
         var3.setOffsetY(7);
      }

      this.game.getOrders().queueFront(var1, 150, null, 0, 0, 228);
      this.game.getOrders().completeOrder(var1, var2);
   }

   @Nullable
   Unit buildRefinery(@NotNull Unit var1, int var2, int var3) {
      Unit var4 = var1.getOrderTargetUnit();
      if (var4 == null || var4.getUnitId() != 188) {
         var4 = this.findBuildingAtCenter((short)var1.getOrderTargetX(), (short)var1.getOrderTargetY(), 188);
         if (var4 == null) {
            return null;
         }
      }

      ScrUnitTypeView var5 = this.game.requireGameData().getUnitTypes();
      this.game.getPlayerTable().requireUnitAccounting().updateCompleted(var4, var5, -1, true, this.game.getPlayerTable().getProductionStatistics());
      var4.setStatus(var4.getStatus() & -2);
      this.game.getUnitOwnership().changeOwner(var4, var1.getOwnerIndex(), false, var3);
      this.game.getUnitMorphing().morph(var4, var2, var3);
      UnitMorphing.writeButtonSet(var5, var4, 231);
      this.game.getIscriptExecutor().createImageBelowMain(var4, 345, var3);
      var4.setHitPoints(var5.getHitPoints(var2) / 10);
      return var4;
   }

   private void startZergConstruction(@NotNull Unit var1, int var2) {
      CreepField var3 = this.game.getCreepField();
      Sprite var4 = var1.getSpriteOrNull();
      if (var3 != null && var4 != null) {
         var3.addProvider(this.game, var1.getUnitId(), (short)var4.getX(), (short)var4.getY(), (var1.getStatus() & 1) != 0);
         ScrUnitTypeView var5 = this.game.requireGameData().getUnitTypes();
         UnitMorphing.writeButtonSet(var5, var1, var5.isRallyProducer(var1.getUnitId()) ? 234 : 233);
         this.game.getIscriptExecutor().initializeConstructionImage(var1, 1, var2);
         var1.setHitPoints(var5.getHitPoints(var1.getUnitId()) / 10);
         this.game.getOrders().issueUntargeted(var1, 45, var2);
         UnitLifecycle.clearCurrentQueueSlot(var1);
      } else {
         throw Exceptions.newIllegalStateException("Zerg construction requires creep storage and the building sprite.", new Object[0]);
      }
   }

   public void startZergBuildingMorph(@NotNull Unit var1, int var2) {
      int var3 = UnitQueries.getQueuedType(var1);
      ScrUnitTypeView var4 = this.game.requireGameData().getUnitTypes();
      if (!this.game.getCostTests().testUnit(this.game, var1.getOwnerIndex(), var3, true, true)) {
         this.game.getOrders().queueReplacingSameOrders(var1, var4.getReturnToIdleOrder(var1.getUnitId()), null, 0, 0, 228);
      } else {
         this.game.getCostTests().spend(this.game, var1.getOwnerIndex());
         var1.setStatus(var1.getStatus() & -2);
         UnitMorphing.writeButtonSet(var4, var1, 236);
         this.game.getIscriptExecutor().initializeConstructionImage(var1, 1, var2);
         var1.setRemainingBuildTime(var4.getBuildTime(var3));
         this.game.getIscriptExecutor().runSpriteAnimation(var1.requireSprite(), var1, 13, 1, var2);
         this.game.getOrders().issueUntargeted(var1, 45, var2);
      }
   }

   public void updateZergMorphing(@NotNull Unit var1, int var2) {
      ScrUnitTypeView var3 = this.game.requireGameData().getUnitTypes();
      int var4 = var1.getUnitId();
      int var5 = UnitQueries.getQueuedType(var1);
      if (var3.isBuildingMorphType(var5)) {
         var4 = var5;
      }

      boolean var6 = var3.isBuildingMorphType(var4);
      boolean var7 = var6 && var3.isAddedType(var4) && (var3.getFlags(var4) & 1) == 0;
      Sprite var8 = var1.getSpriteOrNull();
      if (var8 == null) {
         throw Exceptions.newIllegalStateException("Incomplete morphing requires its sprite.", new Object[0]);
      }

      int var9 = var3.getBuildTime(var4);
      int var10 = var1.getPrimaryOrderState();
      switch (var10) {
         case 0:
            if (var1.getRemainingBuildTime() < var9 * 3 / 4) {
               var1.setPrimaryOrderState(1);
            }
            break;
         case 1:
            if (var1.getUnitId() == 149) {
               this.game.getIscriptExecutor().destroyFirstImage(var8, 345);
            }

            this.game.getIscriptExecutor().runSpriteAnimation(var8, var1, 13, 1, var2);
            var1.setPrimaryOrderState(2);
            break;
         case 2:
            if (var1.getRemainingBuildTime() < var9 / 2) {
               var1.setPrimaryOrderState(3);
            }
            break;
         case 3:
            this.game.getIscriptExecutor().runSpriteAnimation(var8, var1, 14, 1, var2);
            var1.setPrimaryOrderState(4);
            break;
         case 4:
            if (var1.getRemainingBuildTime() == 0) {
               var1.setPrimaryOrderState(5);
            }
            break;
         case 5:
            this.game.getIscriptExecutor().runSpriteAnimation(var8, var1, 15, 1, var2);
            var1.setPrimaryOrderState(6);
            this.game.getInterfaceLink().getNotificationEvents().raise(Kind.WORK_DONE, var1);
            break;
         case 6:
            if ((var1.getOrderSignal() & 4) == 0) {
               return;
            }

            var1.setOrderSignal(var1.getOrderSignal() & -5);
            short var11 = (short)var8.getX();
            short var12 = (short)var8.getY();
            if (var6) {
               var1.setStatus(var1.getStatus() | 1);
               this.game.getPlayerTable().requireUnitAccounting().updateCompleted(var1, var3, -1, false, this.game.getPlayerTable().getProductionStatistics());
               var1.setStatus(var1.getStatus() & -2);
               int var13 = var1.getHitPoints();
               this.game.getUnitMorphing().morph(var1, var4, var2);
               var13 += var3.getHitPoints(var4) - var3.getHitPoints(var1.getPreviousUnitType());
               this.game.getUnitHealth().setHitPoints(var1, Math.max(var13, 256), var2);
               var1.setRemainingBuildTime(0);
               if (var7) {
                  UnitLifecycle.clearCurrentQueueSlot(var1);
                  this.game.getComputerUnits().notifyBuildingTransformed(var1, var2);
               }
            }

            UnitCreationContext var18 = this.game.getUnitSystem().getUnitCreationContext();
            Player var14 = this.game.getPlayerTable().getPlayer(var1.getOwnerIndex());
            CreepField var15 = this.game.getCreepField();
            if (var18 != null && var14 != null && var15 != null) {
               this.game.getUnitCompletion().initializeBeforePlacement(var18, var1, var2);
               this.game.getUnitCompletion().completeAfterPlacement(var18, var1, var14.getType(), var2);
               if (var7) {
                  this.completeUnitMorph(var1, var11, var12, var15, var2);
                  return;
               }

               var8 = var1.requireSprite();
               var15.addProvider(this.game, var1.getUnitId(), (short)var8.getX(), (short)var8.getY(), true);
               this.game.getIscriptExecutor().runSpriteAnimation(var8, var1, 15, 1, var2);
               var15.spreadUnderBuilding(this.game, var4, (short)var8.getX(), (short)var8.getY());
               return;
            }

            throw Exceptions.newIllegalStateException("Incomplete morph completion requires its creation context, owner and creep storage.", new Object[0]);
         default:
            throw Exceptions.newIllegalStateException("Incomplete morphing state is outside its state machine: {0}", new Object[]{var10});
      }

      if (var1.getRemainingBuildTime() != 0) {
         this.game.getUnitBuildTime().advance(var1);
      }

      if (!var6) {
         this.game.getUnitHealth().setHitPoints(var1, var1.getHitPoints() + this.game.getUnitBuildTime().getHitPointIncrement(var1), var2);
      }
   }

   private void completeUnitMorph(@NotNull Unit var1, int var2, int var3, @NotNull CreepField var4, int var5) {
      ScrUnitTypeView var6 = this.game.requireGameData().getUnitTypes();
      UnitPool var7 = this.game.getUnitSystem().requireUnitPool();

      for (int var8 = var7.getFirstCreatedIndex(true); var8 != 0; var8 = var7.getNextCreatedIndex(var8)) {
         Unit var9 = var7.getUnit(var8);
         if (var9.getParentUnit() == var1 && var6.isLarvaOrEgg(var9.getUnitId())) {
            var9.setParentUnit(null);
         }
      }

      ScrOrderSystem.setSecondaryOrder(var1, 23);
      var4.removeProvider(this.game, var1.getPreviousUnitType(), var2, var3, true);
      if ((var1.getStatus() & 4) != 0) {
         this.game.getOrders().completeOrderToIdle(var1, var5);
      } else {
         this.game.getOrders().issueUntargeted(var1, 150, var5);
         this.game.getOrders().queueReplacingSameOrders(var1, var6.getReturnToIdleOrder(var1.getUnitId()), null, 0, 0, 228);
      }
   }

   public void resetCollision(@NotNull Unit var1, int var2) {
      ScrUnitTypeView var3 = this.game.requireGameData().getUnitTypes();
      Sprite var4 = var1.getSpriteOrNull();
      UnitSpatialIndex var5 = this.game.getUnitSystem().getUnitSpatialIndex();
      if (var4 != null && var5 != null) {
         var4.setElevationLevel(var3.getElevationLevel(var1.getUnitId()));
         var1.setStatus(var1.getStatus() & -10485761 | 1048576);
         var5.notifyCollision(var1, var3);
         if (var1.getPathIndex() >= 0) {
            PathPool var6 = this.game.getPathSystem().getPathPool();
            if (var6 == null) {
               throw Exceptions.newUnsupportedOperationException("Collision reset requires the path pool.", new Object[0]);
            }

            var6.release(var1.getPathIndex());
            var1.setPathIndex(-1);
         }

         var1.setMovementState(0);
         UnitInitializer.updateGroundElevationPathFlag(var1, var4.getElevationLevel());
         this.game.getOrders().completeOrderToIdle(var1, var2);
      } else {
         throw Exceptions.newIllegalStateException("Collision reset requires the sprite and spatial collision state.", new Object[0]);
      }
   }

   @Nullable
   private Unit findBuildingAtCenter(int var1, int var2, int var3) {
      UnitSpatialIndex var4 = this.game.getUnitSystem().getUnitSpatialIndex();
      if (var4 == null) {
         throw Exceptions.newIllegalStateException("The building site lookup requires the unit spatial index.", new Object[0]);
      }

      for (int var8 : var4.findAllAtPoint(var1, var2)) {
         Unit var9 = this.game.getUnitSystem().requireUnitPool().getUnit(var8);
         if (var9.getUnitId() == var3) {
            Sprite var10 = var9.requireSprite();
            if (var10.getX() / 32 == var1 / 32 && var10.getY() / 32 == var2 / 32) {
               return var9;
            }
         }
      }

      return null;
   }
}
