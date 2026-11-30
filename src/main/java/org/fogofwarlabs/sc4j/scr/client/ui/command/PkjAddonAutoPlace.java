package org.fogofwarlabs.sc4j.scr.client.ui.command;

import java.lang.reflect.Field;
import org.fogofwarlabs.sc4j.scr.client.ui.console.ConsoleModel;
import org.fogofwarlabs.sc4j.scr.client.world.ScrGameView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.production.PlacementResult;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.jetbrains.annotations.NotNull;

public final class PkjAddonAutoPlace {
   public static boolean tryPlace(@NotNull CommandInput var0, int var1) {
      try {
         Field var2 = CommandInput.class.getDeclaredField("console");
         var2.setAccessible(true);
         ConsoleModel var3 = (ConsoleModel)var2.get(var0);
         Unit var4 = var3.getSelection().getActiveUnit();
         if (var4 != null && var4.getSpriteOrNull() != null) {
            ScrGameView var5 = var3.getView();
            ScrUnitTypeView var6 = var5.requireGameData().getUnitTypes();
            int var7 = var4.getUnitId();
            int var8 = var4.getSpriteOrNull().getX();
            int var9 = var4.getSpriteOrNull().getY();
            int var10 = (var8 - var6.getPlacementWidth(var7) / 2 + var6.getAddonHorizontalOffset(var1)) / 32;
            int var11 = (var9 - var6.getPlacementHeight(var7) / 2 + var6.getAddonVerticalOffset(var1)) / 32;
            PlacementResult var12 = var5.getUnitPlacement().evaluateAddon(var4, var4.getOwnerIndex(), var1, var10, var11, false, false, false, null);
            if (!var12.isValid()) {
               return false;
            }

            InterfaceMode var13 = var3.getMode();
            var13.startPlacement(ButtonAction.BUILD_ADDON, var1);
            return var0.clickPlacement(var10, var11) == CommandInput.Result.COMMAND;
         } else {
            return false;
         }
      } catch (ReflectiveOperationException | RuntimeException var14) {
         return false;
      }
   }

   private PkjAddonAutoPlace() {
   }
}
