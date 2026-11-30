package org.fogofwarlabs.sc4j.scr.game.order;

import org.fogofwarlabs.sc4j.base.exception.Exceptions;
import org.fogofwarlabs.sc4j.base.log.Logger;
import org.fogofwarlabs.sc4j.scr.content.ScrOrderIds;
import org.fogofwarlabs.sc4j.scr.content.ScrUnitIds;
import org.fogofwarlabs.sc4j.scr.data.type.ScrOrderTypeView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.movement.UnitGroupMovement;
import org.fogofwarlabs.sc4j.scr.game.production.PkjRally;
import org.fogofwarlabs.sc4j.scr.game.production.PlacementResult;
import org.fogofwarlabs.sc4j.scr.game.sprite.Sprite;
import org.fogofwarlabs.sc4j.scr.game.state.Game;
import org.fogofwarlabs.sc4j.scr.game.trigger.TriggerContext;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitQueries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class UnitCommands {
   private static final Logger LOGGER = Logger.of(UnitCommands.class);
   private static final int WORD_MASK = 65535;
   private static final int POSITION_VERTICAL_SHIFT = 16;
   private static final int FOOTPRINT_CENTER_DIVISOR = 2;
   private static final int FLAG_BEACON_PLACEMENT_SECONDS = 600;
   private static final int RIGHT_CLICK_STATE_START = 0;
   private static final int RIGHT_CLICK_STATE_MOVING = 1;
   private static final int RALLY_INSTRUCTION_LIMIT = 1;
   @NotNull
   private final Game game;

   private static int calculateFootprintCenter(int var0, int var1) {
      return var0 * 32 + var1 / 2;
   }

   public UnitCommands(@NotNull Game var1) {
      this.game = var1;
   }

   public boolean canTransport(@NotNull Unit var1, @NotNull Unit var2) {
      return this.game.getUnitQueries().isTransport(var1) && this.game.getUnitTransport().canLoad(var1, var2);
   }

   @Nullable
   private Unit findBuilder(int var1, int var2, int var3, boolean var4) {
      UnitSelection var5 = this.game.getSelection();
      if (var5 == null) {
         return null;
      }

      for (int var6 = 0; var6 < 48; var6++) {
         Unit var7 = var5.getSelectedUnit(var1, var6);
         if (var7 != null) {
            if (!var7.isDestroyed() && var7.getOwnerIndex() == var1) {
               if (var4) {
                  ScrUnitTypeView var8 = this.game.requireGameData().getUnitTypes();
                  if ((var8.getFlags(var7.getUnitId()) & 8) != 0) {
                     return var7;
                  }
               } else if (var2 != 71 && var2 != 46 && var2 != 155) {
                  if ((var2 == 25 || var2 == 30 || var2 == 31 || var2 == 32 || var2 == 36)
                     && this.game.getUnitProduction().canBuild(var7, var3)
                     && (var4 || this.game.getUnitOrderEligibility().canReceiveOrder(var7, var2, var1))) {
                     return var7;
                  }
               } else if (var7.getUnitId() == var3 && this.game.getUnitOrderEligibility().canReceiveOrder(var7, var2, var1)) {
                  return var7;
               }
            }
            continue;
         }
         break;
      }

      return null;
   }

   public boolean build(int var1, int var2, int var3, int var4, int var5, int var6) {
      return this.build(var1, var2, var3, var4, var5, false, var6);
   }

   public boolean build(int var1, int var2, int var3, int var4, int var5, boolean var6, int var7) {
      UnitSelection var8 = this.game.getSelection();
      if (var8 == null) {
         throw Exceptions.newUnsupportedOperationException("Building commands require initialized selection storage.", new Object[0]);
      }

      Unit var9 = this.findBuilder(var1, var2, var3, var6);
      if (var6) {
         LOGGER.info(
            "PKJ SERVER BUILD: owner=" + var1 + " type=" + var3 + " order=" + var2 + " builder=" + (var9 == null ? -1 : var9.getIndex()), new Object[0]
         );
      }

      if (var9 == null) {
         return false;
      }

      if (Integer.compareUnsigned(var4, this.game.getMap().getWidth()) >= 0 || Integer.compareUnsigned(var5, this.game.getMap().getHeight()) >= 0) {
         return false;
      }

      if (var9.isDestroyed()) {
         return false;
      }

      if (var2 == 71) {
         if (var9.getUnitId() == var3 && this.game.getUnitOrderEligibility().canReceiveOrder(var9, 71, var1)) {
            this.issueAtCommandSite(var9, var1, 71, var3, var4, var5, var7);
            return true;
         } else {
            return false;
         }
      } else if (var2 == 46) {
         if (var9.getUnitId() == var3 && this.game.getUnitOrderEligibility().canReceiveOrder(var9, 46, var1)) {
            this.issueAtCommandSite(var9, var1, 46, var3, var4, var5, var7);
            return true;
         } else {
            return false;
         }
      } else if (var2 == 155) {
         TriggerContext var16 = this.game.getTriggerContext();
         int var17 = var16 == null ? 0 : var16.getElapsedClockTicks();
         if (Integer.compareUnsigned(var17, 600) <= 0 && var9.getUnitId() == var3 && this.game.getUnitOrderEligibility().canReceiveOrder(var9, 155, var1)) {
            this.issueAtCommandSite(var9, var1, 155, var3, var4, var5, var7);
            return true;
         } else {
            return false;
         }
      } else {
         if (var2 != 25 && var2 != 30 && var2 != 31 && var2 != 32 && var2 != 36) {
            return false;
         }

         if (!var6 && !this.game.getUnitProduction().canBuild(var9, var3)) {
            return false;
         }

         if (!var6 && !this.game.getUnitOrderEligibility().canReceiveOrder(var9, var2, var1)) {
            return false;
         }

         int var10 = var9.getUnitId();
         ScrUnitTypeView var11 = this.game.requireGameData().getUnitTypes();
         if ((var11.getFlags(var3) & 2) != 0) {
            int var18 = calculateFootprintCenter(var4, var11.getPlacementWidth(var3));
            int var19 = calculateFootprintCenter(var5, var11.getPlacementHeight(var3));
            if (this.checkCommandSite(var9, var1, var3, var18, var19)) {
               int var14 = calculateFootprintCenter(var4, var11.getPlacementWidth(var10)) - var11.getAddonHorizontalOffset(var3) / 32 * 32;
               int var15 = calculateFootprintCenter(var5, var11.getPlacementHeight(var10)) - var11.getAddonVerticalOffset(var3) / 32 * 32;
               if (this.checkCommandSite(var9, var1, var10, var14, var15)) {
                  this.game.getUnitConstruction().place(var9, var2, var3, var14, var15, var6, var7);
               }
            }

            return true;
         } else {
            int var12 = calculateFootprintCenter(var4, var11.getPlacementWidth(var3));
            int var13 = calculateFootprintCenter(var5, var11.getPlacementHeight(var3));
            if (this.checkCommandSite(var9, var1, var3, var12, var13)) {
               this.game.getUnitConstruction().place(var9, var2, var3, var12, var13, var6, var7);
            }

            return true;
         }
      }
   }

   public boolean stop(int var1, boolean var2, int var3) {
      UnitSelection var4 = this.game.getSelection();
      if (var4 == null) {
         throw Exceptions.newUnsupportedOperationException("Stop requires initialized selection storage.", new Object[0]);
      }

      boolean var5 = false;

      for (int var6 = 0; var6 < 48; var6++) {
         Unit var7 = var4.getSelectedUnit(var1, var6);
         if (var7 == null) {
            break;
         }

         if (var7.getOwnerIndex() == var1 && !var7.isDestroyed()) {
            int var8 = var7.getStatus();
            int var9 = var7.getUnitId();
            int var10 = this.game.getBaseType(var9);
            if ((var8 & 1) != 0
               && !UnitOrderEligibility.isDisabled(var7)
               && (var10 == 103 || (var8 & 16) == 0)
               && (!this.game.requireGameData().getUnitTypes().isGhost(var9) || var7.getPrimaryOrder() != 129)
               && (var10 != 68 && var10 != 63 || var7.getPrimaryOrder() != 106)) {
               this.game.getOrders().issue(var7, 1, null, 0, 0, 228, var2, var3);
               var5 = true;
            }
         }
      }

      return var5;
   }

   public boolean holdPosition(int var1, boolean var2, int var3) {
      UnitSelection var4 = this.game.getSelection();
      if (var4 == null) {
         throw Exceptions.newUnsupportedOperationException("Hold position requires initialized selection storage.", new Object[0]);
      }

      boolean var5 = false;

      for (int var6 = 0; var6 < 48; var6++) {
         Unit var7 = var4.getSelectedUnit(var1, var6);
         if (var7 == null) {
            break;
         }

         if (!var7.isDestroyed()) {
            short var8 = switch (ScrUnitIds.requireValidOrAdded(this.game.getBaseType(var7))) {
               case 34 -> 178;
               case 45, 49 -> 108;
               case 47, 50 -> 136;
               case 72, 82 -> 57;
               case 81, 83 -> 62;
               default -> 107;
            };
            if (this.game.getUnitOrderEligibility().canReceiveOrder(var7, var8, var1)) {
               this.game.getOrders().issue(var7, var8, null, 0, 0, 228, var2, var3);
               var5 = true;
            }
         }
      }

      return var5;
   }

   public boolean orderNothing(int var1, int var2) {
      UnitSelection var3 = this.game.getSelection();
      if (var3 == null) {
         throw Exceptions.newUnsupportedOperationException("Order Nothing requires initialized selection storage.", new Object[0]);
      }

      boolean var4 = false;

      for (int var5 = 0; var5 < 48; var5++) {
         Unit var6 = var3.getSelectedUnit(var1, var5);
         if (var6 == null) {
            break;
         }

         if (this.game.getUnitOrderEligibility().canReceiveOrder(var6, 23, var1)) {
            this.game.getOrders().issueUntargeted(var6, 23, var2);
            var4 = true;
         }
      }

      return var4;
   }

   public boolean returnCargo(int var1, boolean var2, int var3) {
      UnitSelection var4 = this.game.getSelection();
      if (var4 == null) {
         throw Exceptions.newUnsupportedOperationException("Return cargo requires initialized selection storage.", new Object[0]);
      }

      boolean var5 = false;

      for (int var6 = 0; var6 < 48; var6++) {
         Unit var7 = var4.getSelectedUnit(var1, var6);
         if (var7 == null) {
            break;
         }

         if (!var7.isDestroyed()) {
            byte var8;
            if ((var7.getCarryingFlags() & 2) != 0) {
               var8 = 90;
            } else {
               if ((var7.getCarryingFlags() & 1) == 0) {
                  continue;
               }

               var8 = 84;
            }

            if (this.game.getUnitOrderEligibility().canReceiveOrder(var7, var8, var1)) {
               this.game.getOrders().issue(var7, var8, null, 0, 0, 228, var2, var3);
               var5 = true;
            }
         }
      }

      return var5;
   }

   public boolean rally(int var1, int var2, int var3, int var4, @Nullable Unit var5) {
      if (var2 != 39 && var2 != 40) {
         throw Exceptions.newIllegalArgumentException("Rally requires order 39 or 40.", new Object[0]);
      } else {
         return this.order(var1, var2, var3, var4, var5, 228, false, 1);
      }
   }

   public boolean order(int var1, int var2, int var3, int var4, @Nullable Unit var5, int var6, boolean var7, int var8) {
      if (this.isOutsideMap(var3, var4)) {
         return false;
      }

      switch (ScrOrderIds.orNone(var2)) {
         case 0:
         case 15:
         case 20:
         case 25:
         case 29:
         case 30:
         case 31:
         case 32:
         case 33:
         case 36:
         case 46:
         case 71:
         case 72:
         case 73:
         case 80:
         case 81:
         case 82:
         case 83:
         case 85:
         case 86:
         case 87:
         case 88:
         case 89:
         case 155:
            return false;
         default:
            UnitSelection var9 = this.game.getSelection();
            if (var9 == null) {
               throw Exceptions.newUnsupportedOperationException("Explicit orders require initialized selection storage.", new Object[0]);
            } else {
               ScrUnitTypeView var10 = this.game.requireGameData().getUnitTypes();
               ScrOrderTypeView var11 = this.game.requireGameData().getOrderTypes();
               boolean var12 = var11.getCanBeObstructed(var2) != 0;
               boolean var13 = false;
               boolean var14 = false;
               UnitGroupMovement var15 = null;
               int var16 = 0;

               for (; var16 < 48; var16++) {
                  Unit var17 = var9.getSelectedUnit(var1, var16);
                  if (var17 == null) {
                     break;
                  }

                  if (!var17.isDestroyed()) {
                     int var18 = var2;
                     int var19 = var11.getTechnology(var18);
                     if ((
                           var19 == 44
                              ? this.game.getUnitOrderEligibility().canReceiveOrder(var17, var18, var1)
                              : var17.getOwnerIndex() == var1 && this.game.getUnitTechnology().canUseTechnology(var17, var19)
                        )
                        && (var17 != var5 || this.game.getUnitOrderEligibility().canTargetSelf(var17, var18))
                        && var17.getPrimaryOrder() != 125
                        && (this.getDefaultAction(var17) != 0 || var18 == 39 || var18 == 40 || var18 == 67 || var18 == 95)) {
                        int var20 = var17.getUnitId();
                        if (this.game.getBaseType(var20) == 34 && (var18 == 14 || var18 == 8)) {
                           var18 = 177;
                        }

                        Unit var21 = var17.getSubunit();
                        byte var22 = 23;
                        if (var18 == 8) {
                           boolean var23 = var5 != null;
                           var18 = var23 ? var10.getAttackUnitOrder(var20) : var10.getAttackMoveOrder(var20);
                           if (var18 == 23) {
                              continue;
                           }

                           if (var21 != null) {
                              var22 = (byte)(var23 ? var10.getAttackUnitOrder(var21.getUnitId()) : var10.getAttackMoveOrder(var21.getUnitId()));
                           }
                        }

                        if (var18 == 39) {
                           if (var10.isRallyProducer(var20)) {
                              var13 = true;
                              if (var5 == null) {
                                 var5 = var17;
                              }

                              Sprite var26 = var5.getSpriteOrNull();
                              if (var26 == null) {
                                 throw Exceptions.newIllegalStateException("Rally target requires a retained sprite.", new Object[0]);
                              }

                              if (var7 && this.isZergBase(var17)) {
                                 PkjRally.setArmy(this.game, var17, var5, var26.getX(), var26.getY());
                              } else {
                                 var17.setRallyTargetUnit(var5);
                                 var17.setRallyPositionX(var26.getX());
                                 var17.setRallyPositionY(var26.getY());
                                 PkjRally.setWorkerMineral(this.game, var17, var10.isMineralField(var5.getUnitId()));
                              }
                           }
                        } else if (var18 == 40) {
                           if (var10.isRallyProducer(var20)) {
                              var13 = true;
                              if (var7 && this.isZergBase(var17)) {
                                 PkjRally.setArmy(this.game, var17, null, var3, var4);
                              } else {
                                 var17.setRallyTargetUnit(null);
                                 var17.setRallyPositionX(var3);
                                 var17.setRallyPositionY(var4);
                                 PkjRally.setWorkerMineral(this.game, var17, false);
                              }
                           }
                        } else {
                           if (this.isSingleCasterOrder(var18) && var14) {
                              continue;
                           }

                           var13 = true;
                           int var27 = var3;
                           int var24 = var4;
                           if (var5 == null && var6 == 228) {
                              if (var15 == null) {
                                 var15 = new UnitGroupMovement(this.game, var1, var3, var4, var12);
                              }

                              int var25 = var15.calculatePosition(this.game, var17, var3, var4);
                              var27 = var25 & 65535;
                              var24 = var25 >>> 16;
                           }

                           int var28 = var5 != null ? 228 : var6;
                           this.game.getOrders().issue(var17, var18, var5, var27, var24, var28, var7, var8);
                           if (this.isSingleCasterOrder(var18)) {
                              var14 = true;
                           }

                           if (var22 != 23) {
                              this.game.getOrders().issue(var21, var22, var5, var27, var24, var28, var7, var8);
                           }
                        }

                        var17.setUserActionFlags(var17.getUserActionFlags() | 2);
                     }
                  }
               }

               return var13;
            }
      }
   }

   public boolean rightClick(int var1, int var2, int var3, @Nullable Unit var4, int var5, boolean var6, int var7) {
      return this.rightClickImpl(var1, var2, var3, var4, var5, var6, var7);
   }

   private boolean rightClickImpl(int var1, int var2, int var3, @Nullable Unit var4, int var5, boolean var6, int var7) {
      if (this.isOutsideMap(var2, var3)) {
         return false;
      }

      UnitSelection var8 = this.game.getSelection();
      if (var8 == null) {
         throw Exceptions.newUnsupportedOperationException("Unit commands require initialized selection storage.", new Object[0]);
      }

      if (var4 != null) {
         var5 = 228;
      } else if (var5 != 228 && this.game.getUnitTargeting().isPositionVisible(var1, var2, var3)) {
         var4 = this.game.getUnitTargeting().findUnitOfTypeAt(var5, var2, var3);
         var5 = 228;
      }

      ScrUnitTypeView var9 = this.game.requireGameData().getUnitTypes();
      boolean var10 = false;
      UnitGroupMovement var11 = null;

      for (int var12 = 0; var12 < 48; var12++) {
         Unit var13 = var8.getSelectedUnit(var1, var12);
         if (var13 == null) {
            break;
         }

         if (!var13.isDestroyed()) {
            int var14 = var13.getUnitId();
            int var15 = this.getDefaultAction(var13);
            if (var15 == 2 && UnitQueries.isGroundedBuilding(var13)) {
               if (var9.isRallyProducer(var14)) {
                  if (var6 && this.isZergBase(var13)) {
                     PkjRally.setArmy(
                        this.game, var13, var4, var4 == null ? var2 : var4.requireSprite().getX(), var4 == null ? var3 : var4.requireSprite().getY()
                     );
                  } else {
                     var13.setRallyTargetUnit(var4);
                     var13.setRallyPositionX(var4 == null ? var2 : var4.requireSprite().getX());
                     var13.setRallyPositionY(var4 == null ? var3 : var4.requireSprite().getY());
                     PkjRally.setWorkerMineral(this.game, var13, var4 != null && var9.isMineralField(var4.getUnitId()));
                  }

                  var10 = true;
               }
            } else if (var15 != 0 && var15 != 6) {
               int var16;
               if (var4 == null) {
                  var16 = this.getDefaultPointOrder(var13, var15, var5);
               } else {
                  if (var4 == var13) {
                     continue;
                  }

                  var16 = this.getDefaultTargetOrder(var13, var4, var15);
               }

               if (var16 >= 0) {
                  if (var16 == 8) {
                     Unit var17 = var13.getSubunit();
                     if (var17 != null) {
                        this.game.getOrders().issue(var17, var9.getAttackUnitOrder(var17.getUnitId()), var4, var2, var3, 228, var6, var7);
                     }

                     var16 = var9.getAttackUnitOrder(var14);
                  }

                  if (this.game.getUnitOrderEligibility().canReceiveOrder(var13, var16, var1)) {
                     if (var4 == null && var5 != 228) {
                        this.game.getOrders().issue(var13, var16, null, var2, var3, var5, var6, var7);
                     } else if (var4 == null) {
                        if (var11 == null) {
                           var11 = new UnitGroupMovement(this.game, var1, var2, var3, true);
                        }

                        int var18 = var11.calculatePosition(this.game, var13, var2, var3);
                        this.game.getOrders().issue(var13, var16, null, var18 & 65535, var18 >>> 16, 228, var6, var7);
                     } else {
                        this.game.getOrders().issue(var13, var16, var4, var2, var3, 228, var6, var7);
                     }

                     var13.setUserActionFlags(var13.getUserActionFlags() | 2);
                     var10 = true;
                  }
               }
            }
         }
      }

      return var10;
   }

   public void updateRightClickAction(@NotNull Unit var1, int var2) {
      short var3 = (short)var1.getOrderTargetX();
      short var4 = (short)var1.getOrderTargetY();
      if (var1.getPrimaryOrderState() == 0) {
         this.game.getUnitPositioning().setMovementDestination(var1, var3, var4);
         var1.setDirectionTargetX(var3);
         var1.setDirectionTargetY(var4);
         var1.setPrimaryOrderState(1);
      } else if (var1.getPrimaryOrderState() == 1 && this.game.getUnitTargeting().isPositionVisible(var1.getOwnerIndex(), var3, var4)) {
         Unit var5 = this.game.getUnitTargeting().findUnitOfTypeAt(var1.getOrderTargetUnitType(), var3, var4);
         int var6 = this.getDefaultAction(var1);
         int var7;
         if (var6 == 2 && UnitQueries.isGroundedBuilding(var1)) {
            var7 = this.game.requireGameData().getUnitTypes().isRallyProducer(var1.getUnitId()) ? (var5 != null ? 39 : 40) : -1;
         } else if (var6 == 0 || var6 == 6) {
            var7 = -1;
         } else if (var5 == null) {
            var7 = this.getDefaultPointOrder(var1, var6, 228);
         } else {
            var7 = this.getDefaultTargetOrder(var1, var5, var6);
         }

         if (var7 < 0) {
            this.game.getUnitPointMovement().stopAndFaceDestination(var1);
            this.game.getOrders().finishOrder(var1, var2);
         } else {
            if (var7 == 8) {
               var7 = this.game.requireGameData().getUnitTypes().getAttackUnitOrder(var1.getUnitId());
            }

            if (this.game.getUnitOrderEligibility().canReceiveOrder(var1, var7, var1.getOwnerIndex())) {
               if (var7 != 39 && var7 != 40) {
                  if (var5 != null) {
                     this.game.getOrders().queueFront(var1, var7, var5, var5.requireSprite().getX(), var5.requireSprite().getY(), 228);
                  } else {
                     this.game.getOrders().queueFront(var1, var7, null, var3, var4, 228);
                  }

                  this.game.getOrders().finishOrder(var1, var2);
               } else if (this.game.requireGameData().getUnitTypes().isRallyProducer(var1.getUnitId())) {
                  if (var7 == 39 && var5 == null) {
                     var5 = var1;
                  }

                  var1.setRallyTargetUnit(var7 == 39 ? var5 : null);
                  var1.setRallyPositionX(var7 == 39 ? var5.requireSprite().getX() : var3);
                  var1.setRallyPositionY(var7 == 39 ? var5.requireSprite().getY() : var4);
                  PkjRally.setWorkerMineral(
                     this.game, var1, var7 == 39 && var5 != null && this.game.requireGameData().getUnitTypes().isMineralField(var5.getUnitId())
                  );
               }
            }
         }
      }
   }

   private boolean isSingleCasterOrder(int var1) {
      return switch (var1) {
         case 20, 113, 114, 115, 119, 120, 121, 122, 128, 137, 139, 140, 141, 142, 143, 144, 145, 146, 147, 148, 176, 180, 181, 182, 184, 185, 186 -> true;
         default -> false;
      };
   }

   private boolean isZergBase(@NotNull Unit var1) {
      int var2 = var1.getUnitId();
      return var2 == 131 || var2 == 132 || var2 == 133;
   }

   int getDefaultAction(@NotNull Unit var1) {
      int var2 = this.game.getUnitQueries().getRightClickClass(var1);
      if ((var1.getStatus() & 1073741824) != 0 && (var2 == 4 || var2 == 5)) {
         var2 = 1;
      }

      return var2;
   }

   private int getDefaultPointOrder(@NotNull Unit var1, int var2, int var3) {
      if (var2 == 3) {
         return this.game.requireGameData().getUnitTypes().getReturnToIdleOrder(var1.getUnitId());
      }

      if (var2 != 2) {
         if (UnitQueries.isGroundedBuilding(var1)) {
            return -1;
         } else {
            return var3 != 228 ? 133 : 6;
         }
      } else {
         int var4 = this.game.getBaseType(var1);
         return (var4 == 45 || var4 == 49) && var3 != 228 ? 133 : 6;
      }
   }

   private int getDefaultTargetOrder(@NotNull Unit var1, @NotNull Unit var2, int var3) {
      ScrUnitTypeView var4 = this.game.requireGameData().getUnitTypes();
      int var5 = var2.getUnitId();
      if (var3 == 3) {
         return !var4.isBeacon(var5) && (var4.getFlags(var5) & 2048) == 0 && this.game.getUnitTargeting().isEnemy(var1, var2)
            ? 8
            : var4.getReturnToIdleOrder(var1.getUnitId());
      }

      if (var3 == 4 || var3 == 5) {
         if ((var4.getFlags(var5) & 2048) != 0) {
            return 6;
         }

         if (var4.isMineralField(var5)) {
            return (var1.getCarryingFlags() & -4) == 0 ? 85 : 6;
         }

         if (var5 == 188 || var4.isGasStructure(var5) && (var2.getStatus() & 1) != 0 && var2.getOwnerIndex() == var1.getOwnerIndex()) {
            return (var1.getCarryingFlags() & -4) == 0 ? 81 : 6;
         }

         if (this.game.getUnitResourceSearch().isActiveDepot(var2) && var2.getOwnerIndex() == var1.getOwnerIndex()) {
            if ((var1.getCarryingFlags() & 2) != 0) {
               return 90;
            }

            if ((var1.getCarryingFlags() & 1) != 0) {
               return 84;
            }
         }

         if (var3 == 5) {
            int var6 = this.game.getUnitTerranConstruction().getDefaultConstructionOrder(var1, var2);
            if (var6 > 0) {
               return var6;
            }

            if (var6 == 0) {
               return 92;
            }
         }

         var3 = 1;
      }

      if (var3 == 0 || var3 == 6) {
         return -1;
      }

      if (var3 != 1 && var3 != 2) {
         throw Exceptions.newUnsupportedOperationException("Default target action requires stationary attack eligibility: {0}", new Object[]{var3});
      }

      if (UnitQueries.isGroundedBuilding(var1)) {
         if (var3 == 1) {
            return -1;
         } else {
            throw Exceptions.newUnsupportedOperationException("Default building target commands require the factory rally branch.", new Object[0]);
         }
      } else {
         if (var3 == 1) {
            if (var4.isBeacon(var5) || (var4.getFlags(var5) & 2048) != 0) {
               return 6;
            }

            if (this.game.getUnitTargeting().isEnemy(var1, var2)) {
               return 8;
            }
         } else if (this.canTransport(var1, var2)) {
            return 94;
         }

         if (this.canTransport(var2, var1)) {
            return 92;
         } else if ((var2.getStatus() & 16) != 0) {
            return 6;
         } else if (var3 == 2
            && (this.game.getBaseType(var1) == 45 || this.game.getBaseType(var1) == 49)
            && (var2.getStatus() & 67108864) == 0
            && this.game.getUnitInfestation().canBeInfested(var2)) {
            return 27;
         } else {
            return var3 == 2 && this.game.getBaseType(var1) == 34 ? 177 : 49;
         }
      }
   }

   private boolean isOutsideMap(int var1, int var2) {
      return var1 < 0 || var2 < 0 || var1 >= this.game.getMap().getWidth() * 32 || var2 >= this.game.getMap().getHeight() * 32;
   }

   private void issueAtCommandSite(@NotNull Unit var1, int var2, int var3, int var4, int var5, int var6, int var7) {
      ScrUnitTypeView var8 = this.game.requireGameData().getUnitTypes();
      int var9 = calculateFootprintCenter(var5, var8.getPlacementWidth(var4));
      int var10 = calculateFootprintCenter(var6, var8.getPlacementHeight(var4));
      if (this.checkCommandSite(var1, var2, var4, var9, var10)) {
         this.game.getOrders().issue(var1, var3, null, var9, var10, 228, false, var7);
      }
   }

   private boolean checkCommandSite(@NotNull Unit var1, int var2, int var3, int var4, int var5) {
      int var6 = this.game.getUnitPlacement().getPlacementCode(var1, var1, var2, var3, var4, var5, false, false);
      if (var6 == 0) {
         return true;
      }

      this.game.getInterfaceLink().getCommandErrorEvents().raiseStatusText(var2, PlacementResult.getMessageId(var6));
      return false;
   }
}
