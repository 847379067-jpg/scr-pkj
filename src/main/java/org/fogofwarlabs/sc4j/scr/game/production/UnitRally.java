package org.fogofwarlabs.sc4j.scr.game.production;

import org.fogofwarlabs.sc4j.scr.game.sprite.Sprite;
import org.fogofwarlabs.sc4j.scr.game.state.Game;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class UnitRally {
   private static final int @NotNull [] GAS_STRUCTURE_TYPES = new int[]{110, 149, 157};
   @NotNull
   private final Game game;

   public UnitRally(@NotNull Game var1) {
      this.game = var1;
   }

   public void issueRallyOrder(@NotNull Unit var1, @NotNull Unit var2, int var3) {
      boolean var4 = (this.game.requireGameData().getUnitTypes().getFlags(var2.getUnitId()) & 8) != 0;
      PkjRally.ArmyRally var5 = !var4 && this.isZergBase(var1) ? PkjRally.getArmy(this.game, var1) : null;
      Unit var6;
      int var7;
      int var8;
      if (var5 != null) {
         var6 = var5.getTarget();
         var7 = var5.getPositionX();
         var8 = var5.getPositionY();
      } else {
         var6 = var1.getRallyTargetUnit();
         var7 = var1.getRallyPositionX();
         var8 = var1.getRallyPositionY();
      }

      if (this.game.requireGameData().getUnitTypes().isRallyProducer(var1.getUnitId()) && var6 != var1 && var7 != 0) {
         if (var6 != null && !var6.isDestroyed()) {
            int var9 = var6.getUnitId();
            if (var4 && this.game.requireGameData().getUnitTypes().isMineralField(var9) && this.issueTargetOrder(var2, 85, var6, var3)) {
               return;
            }

            if (var4 && var9 == 188) {
               Unit var10 = this.findGasStructure(var6, var2.getOwnerIndex());
               Unit var11 = var10 != null ? var10 : var6;
               if (this.issueTargetOrder(var2, 81, var11, var3)) {
                  return;
               }
            }

            if (var4
               && this.game.requireGameData().getUnitTypes().isGasStructure(var9)
               && var6.getOwnerIndex() == var2.getOwnerIndex()
               && this.issueTargetOrder(var2, 81, var6, var3)) {
               return;
            }

            if (var9 == 125 && this.game.getUnitTransport().canLoad(var6, var2) && this.issueTargetOrder(var2, 92, var6, var3)) {
               return;
            }

            if (var9 == 134 && var6.getOwnerIndex() == var2.getOwnerIndex() && this.issueTargetOrder(var2, 47, var6, var3)) {
               return;
            }
         }

         if (var4 && (var6 == null || var6.isDestroyed()) && PkjRally.isWorkerMineral(this.game, var1)) {
            Unit var12 = this.game.getComputerResources().findNearbyMineral(var2, var7, var8);
            if (var12 != null && this.issueTargetOrder(var2, 85, var12, var3)) {
               return;
            }
         }

         if (var6 != null && !var6.isDestroyed() && var6.getOwnerIndex() == var2.getOwnerIndex()) {
            this.game.getOrders().issue(var2, 49, var6, 0, 0, 228, false, var3);
         } else {
            this.game.getOrders().issue(var2, 6, null, var7, var8, 228, false, var3);
         }
      }
   }

   private boolean isZergBase(@NotNull Unit var1) {
      int var2 = var1.getUnitId();
      return var2 == 131 || var2 == 132 || var2 == 133;
   }

   private boolean issueTargetOrder(@NotNull Unit var1, int var2, @NotNull Unit var3, int var4) {
      Sprite var5 = var3.getSpriteOrNull();
      if (var5 == null) {
         return false;
      }

      this.game.getOrders().issue(var1, var2, var3, var5.getX(), var5.getY(), 228, false, var4);
      return true;
   }

   @Nullable
   private Unit findGasStructure(@NotNull Unit var1, int var2) {
      Sprite var3 = var1.getSpriteOrNull();
      if (var3 == null) {
         return null;
      }

      for (int var7 : GAS_STRUCTURE_TYPES) {
         Unit var8 = this.game.getUnitTargeting().findUnitOfTypeAt(var7, var3.getX(), var3.getY());
         if (var8 != null && var8.getOwnerIndex() == var2) {
            return var8;
         }
      }

      return null;
   }
}
