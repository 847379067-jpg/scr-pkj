package org.fogofwarlabs.sc4j.scr.client.ui.input;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.fogofwarlabs.sc4j.base.log.Logger;
import org.fogofwarlabs.sc4j.scr.client.world.ScrGameView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.production.PlacementResult;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitPool;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PlacementPreview {
   private static final Logger LOGGER = Logger.of(PlacementPreview.class);
   private static final int MAX_QUEUED_GHOSTS = 8;
   private final List<PlacementPreview.Ghost> ghosts = new ArrayList<>();
   @Nullable
   private PlacementResult result = null;
   private int type = -1;
   private int parentType = -1;
   private boolean visible = false;
   private boolean psiFields = false;
   private int parentPixelX = 0;
   private int parentPixelY = 0;

   public boolean isVisible() {
      return this.visible && this.type >= 0 && this.result != null;
   }

   public boolean isShowingPsiFields() {
      return this.psiFields && this.type >= 0;
   }

   public int getType() {
      return this.type;
   }

   public int getTileX() {
      return this.result == null ? 0 : this.result.getTileX();
   }

   public int getTileY() {
      return this.result == null ? 0 : this.result.getTileY();
   }

   public int getCode() {
      return this.result == null ? 0 : this.result.getCode();
   }

   public int getTileCode(int var1, int var2) {
      return this.result == null ? 0 : this.result.getTileCode(var2, var1);
   }

   public int getParentType() {
      return this.parentType;
   }

   public int getParentPixelX() {
      return this.parentPixelX;
   }

   public int getParentPixelY() {
      return this.parentPixelY;
   }

   public int getParentTileCode(int var1, int var2) {
      PlacementResult var3 = this.result == null ? null : this.result.getParent();
      return var3 == null ? 0 : var3.getTileCode(var2, var1);
   }

   public void update(@NotNull ScrGameView var1, @Nullable Unit var2, int var3, int var4, int var5, int var6, int var7, int var8, int var9, int var10) {
      this.type = var4;
      ScrUnitTypeView var11 = var1.requireGameData().getUnitTypes();
      this.psiFields = var2 != null && (var11.getGroupFlags(var2.getUnitId()) & 4) != 0;
      if (var5 >= 0 && var6 >= 0 && var5 < var9 && var6 < var10) {
         int var12 = (var5 >> 5) + (var7 >> 5);
         int var13 = (var6 >> 5) + (var8 >> 5);
         if (var12 * 32 - var7 < 0) {
            var12++;
         }

         if (var13 * 32 - var8 < 0) {
            var13++;
         }

         this.visible = true;
         this.parentType = -1;
         RememberedResources var14 = new RememberedResources(var1);
         if ((var11.getFlags(var4) & 2) != 0 && var2 != null) {
            this.result = var1.getUnitPlacement().evaluateAddon(var2, var3, var4, var12, var13, true, false, false, var14);
            this.parentType = var2.getUnitId();
            this.parentPixelX = var12 * 32 - (short)var11.getAddonHorizontalOffset(var4);
            this.parentPixelY = var13 * 32 - (short)var11.getAddonVerticalOffset(var4);
         } else {
            this.result = var1.getUnitPlacement().evaluateBuilding(var2, var3, var4, var12, var13, true, false, false, var14);
         }
      } else {
         this.visible = false;
      }
   }

   public void recordGhost(int var1, int var2, int var3, int var4) {
      if (var1 >= 0 && this.ghosts.size() < 8) {
         if (!this.ghosts.isEmpty()) {
            PlacementPreview.Ghost var5 = this.ghosts.get(this.ghosts.size() - 1);
            if (var5.type == var1 && var5.tileX == var2 && var5.tileY == var3) {
               return;
            }
         }

         this.ghosts.add(new PlacementPreview.Ghost(var1, var2, var3, var4));
      }
   }

   @NotNull
   public List<PlacementPreview.Ghost> getGhosts() {
      return this.ghosts;
   }

   public void prune(@NotNull ScrGameView var1, int var2) {
      UnitPool var3 = var1.getUnitSystem().getUnitPool();
      if (var3 != null) {
         ScrUnitTypeView var4 = var1.requireGameData().getUnitTypes();
         Iterator var5 = this.ghosts.iterator();

         while (var5.hasNext()) {
            PlacementPreview.Ghost var6 = (PlacementPreview.Ghost)var5.next();
            if (this.hasBuilding(var3, var4, var6, var2)) {
               var5.remove();
            } else if (System.currentTimeMillis() - var6.createdAt >= 1000L && var6.builderIndex > 0) {
               Unit var7 = var3.getUnit(var6.builderIndex);
               if (var7 != null && !var7.isDestroyed() && var7.getOwnerIndex() == var2) {
                  int var8 = var7.getPrimaryOrder();
                  if (var8 != 25 && var8 != 26 && var8 != 30 && var8 != 31 && var8 != 33) {
                     LOGGER.info("PKJ GHOST PRUNE: builder=" + var7.getIndex() + " type=" + var6.type + " primary=" + var8, new Object[0]);
                     var5.remove();
                  } else if (!this.isBuilderWaiting(var7, var6)) {
                     var5.remove();
                  }
               } else {
                  var5.remove();
               }
            }
         }
      }
   }

   private boolean hasBuilding(@NotNull UnitPool var1, @NotNull ScrUnitTypeView var2, @NotNull PlacementPreview.Ghost var3, int var4) {
      int var5 = var2.getPlacementWidth(var3.type) / 32;
      int var6 = var2.getPlacementHeight(var3.type) / 32;

      for (int var7 = 1; var7 <= var1.getCapacity(); var7++) {
         if (var1.isAllocated(var7)) {
            Unit var8 = var1.getUnit(var7);
            if (!var8.isDestroyed() && var8.getOwnerIndex() == var4 && var8.getUnitId() == var3.type) {
               int var9 = (var8.getPositionX() - var2.getPlacementWidth(var3.type) / 2) / 32;
               int var10 = (var8.getPositionY() - var2.getPlacementHeight(var3.type) / 2) / 32;
               if (var3.tileX >= var9 && var3.tileX < var9 + var5 && var3.tileY >= var10 && var3.tileY < var10 + var6) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private boolean isBuilderWaiting(@NotNull Unit var1, @NotNull PlacementPreview.Ghost var2) {
      Unit var3 = var1.getOrderTargetUnit();
      if (var3 != null && var3.getUnitId() == var2.type) {
         return true;
      }

      for (int var4 = 0; var4 < 8; var4++) {
         if (var1.getBuildQueueUnitType(var4) == var2.type) {
            return true;
         }
      }

      return false;
   }

   public void clear() {
      this.psiFields = false;
      this.visible = false;
      this.parentType = -1;
      this.type = -1;
      this.result = null;
   }

   public static final class Ghost {
      private final int type;
      private final int tileX;
      private final int tileY;
      private final int builderIndex;
      private final long createdAt;

      private Ghost(int var1, int var2, int var3, int var4) {
         this.type = var1;
         this.tileX = var2;
         this.tileY = var3;
         this.builderIndex = var4;
         this.createdAt = System.currentTimeMillis();
      }

      public int getType() {
         return this.type;
      }

      public int getTileX() {
         return this.tileX;
      }

      public int getTileY() {
         return this.tileY;
      }
   }
}
