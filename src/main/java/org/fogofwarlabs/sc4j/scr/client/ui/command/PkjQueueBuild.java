package org.fogofwarlabs.sc4j.scr.client.ui.command;

import java.lang.reflect.Field;
import org.fogofwarlabs.sc4j.base.log.Logger;
import org.fogofwarlabs.sc4j.scr.client.ui.console.ConsoleModel;
import org.fogofwarlabs.sc4j.scr.client.ui.input.PlacementPreview;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayBuildCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayCommandCodecs;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.jetbrains.annotations.NotNull;

public final class PkjQueueBuild {
   private static final Logger LOGGER = Logger.of(PkjQueueBuild.class);
   private static final int QUEUED_TILE_BIT = 32768;

   public static CommandInput.@NotNull Result click(@NotNull CommandInput var0, int var1, int var2, boolean var3, @NotNull PlacementPreview var4) {
      try {
         Field var5 = CommandInput.class.getDeclaredField("console");
         var5.setAccessible(true);
         Field var6 = CommandInput.class.getDeclaredField("sink");
         var6.setAccessible(true);
         ConsoleModel var7 = (ConsoleModel)var5.get(var0);
         CommandInput.CommandSink var8 = (CommandInput.CommandSink)var6.get(var0);
         InterfaceMode var9 = var7.getMode();
         int var10 = var9.getPlacementType();
         if (var10 < 0) {
            return CommandInput.Result.IGNORED;
         }

         byte var11 = switch (var9.getPlacementAction()) {
            case ZERG_BUILD -> 25;
            case TERRAN_BUILD -> 30;
            case PROTOSS_BUILD -> 31;
            case BUILD_ADDON -> 36;
            case LAND -> 71;
            default -> -1;
         };
         if (var11 < 0) {
            return CommandInput.Result.IGNORED;
         } else {
            int var12 = var3 ? var1 | 32768 : var1;
            byte[] var13 = ReplayCommandCodecs.encode(ReplayCommandCodecs.BUILD, new ReplayBuildCommand(var11, var12, var2, var10));
            LOGGER.info("PKJ CLIENT BUILD: queued=" + var3 + " type=" + var10 + " order=" + var11 + " tile=" + var1 + "," + var2, new Object[0]);
            var8.submit(var7.getPlayer(), 12, var13);
            if (var3) {
               Unit var14 = var7.getSelection().getActiveUnit();
               var4.recordGhost(var10, var1, var2, var14 == null ? -1 : var14.getIndex());
               return CommandInput.Result.INTERFACE;
            } else {
               var9.clear();
               return CommandInput.Result.COMMAND;
            }
         }
      } catch (ReflectiveOperationException | RuntimeException var15) {
         return CommandInput.Result.IGNORED;
      }
   }

   private PkjQueueBuild() {
   }
}
