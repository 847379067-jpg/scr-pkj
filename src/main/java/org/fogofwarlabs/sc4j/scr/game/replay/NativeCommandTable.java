package org.fogofwarlabs.sc4j.scr.game.replay;

import java.util.List;
import org.fogofwarlabs.sc4j.base.exception.Exceptions;
import org.fogofwarlabs.sc4j.engine.command.CommandRegistry;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayBuildCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayChatCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayCommandCodec;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayCommandCodecs;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayHotkeyCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayModCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayPositionCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayRawCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplaySelectionCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayTargetCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayValueCommand;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrSimulationPlugins;
import org.fogofwarlabs.sc4j.scr.game.order.UnitSelection;
import org.fogofwarlabs.sc4j.scr.game.replay.ScrCommandType.Action;
import org.fogofwarlabs.sc4j.scr.game.replay.ScrCommandType.Dispatch;
import org.fogofwarlabs.sc4j.scr.game.replay.ScrCommandType.IssuerAction;
import org.jetbrains.annotations.NotNull;

final class NativeCommandTable {
   static final int TYPE_COUNT = 256;
   @NotNull
   private final ReplayCommandExecutor executor;
   private final int instructionLimit;

   private static <C> void register(
      @NotNull CommandRegistry<ScrCommandType<?>> var0,
      @NotNull ReplayCommandCodec<C> var1,
      @NotNull Dispatch var2,
      @NotNull Action<C> var3,
      int @NotNull ... var4
   ) {
      for (int var8 : var4) {
         requireOwnCodec(var1, var8);
         var0.register(new ScrCommandType(var8, var1, var2, var3));
      }
   }

   private static <C> void registerWithIssuer(
      @NotNull CommandRegistry<ScrCommandType<?>> var0, @NotNull ReplayCommandCodec<C> var1, @NotNull Dispatch var2, @NotNull IssuerAction<C> var3, int var4
   ) {
      requireOwnCodec(var1, var4);
      var0.register(new ScrCommandType(var4, var1, var2, var3));
   }

   private static void requireOwnCodec(@NotNull ReplayCommandCodec<?> var0, int var1) {
      if (ReplayCommandCodecs.find(var1) != var0) {
         throw Exceptions.newIllegalStateException("The command type {0} is registered with another codec than its own.", new Object[]{var1});
      }
   }

   private static void registerTargets(@NotNull CommandRegistry<ScrCommandType<?>> var0, @NotNull Action<ReplayTargetCommand> var1, int @NotNull ... var2) {
      for (int var6 : var2) {
         ReplayCommandCodec var7 = switch (var6) {
            case 20 -> ReplayCommandCodecs.RIGHT_CLICK;
            case 21 -> ReplayCommandCodecs.TARGETED_ORDER;
            case 96 -> ReplayCommandCodecs.RIGHT_CLICK_121;
            case 97 -> ReplayCommandCodecs.TARGETED_ORDER_121;
            default -> throw Exceptions.newIllegalArgumentException("The command type {0} is no target command.", new Object[]{var6});
         };
         register(var0, var7, Dispatch.SELECTION, var1, var6);
      }
   }

   NativeCommandTable(@NotNull ReplayCommandExecutor var1, int var2) {
      this.executor = var1;
      this.instructionLimit = var2;
   }

   @NotNull
   CommandRegistry<ScrCommandType<?>> createTypes() {
      CommandRegistry var1 = new CommandRegistry(256);
      this.registerSession(var1);
      this.registerPlayer(var1);
      this.registerProduction(var1);
      this.registerUnits(var1);
      this.registerSelection(var1);
      var1.freeze();
      return var1;
   }

   private void registerSession(@NotNull CommandRegistry<ScrCommandType<?>> var1) {
      ReplayCommandCodec var2 = ReplayRawCommand.CODEC;
      register(var1, var2, Dispatch.MARKER, (var0, var1x, var2x) -> {}, 5, 55);
      register(var1, var2, Dispatch.SESSION, (var1x, var2x, var3) -> this.executor.restartGame(var1x), 8);
      register(var1, ReplayValueCommand.DWORD, Dispatch.SESSION, (var1x, var2x, var3) -> this.executor.seekReplay(var1x, var3.getValue()), 93);
      register(var1, var2, Dispatch.SESSION, (var0, var1x, var2x) -> {}, 6, 7, 85, 86, 95, 102);
      register(var1, var2, Dispatch.SELECTION, (var1x, var2x, var3) -> this.executor.pauseOrResume(var1x, var2x, true), 16);
      register(var1, var2, Dispatch.SELECTION, (var1x, var2x, var3) -> this.executor.pauseOrResume(var1x, var2x, false), 17);
      register(
         var1,
         ReplayChatCommand.CODEC,
         Dispatch.SELECTION,
         (var0, var1x, var2x) -> var0.getInterfaceLink().getMessageLines().writeChat(var2x.getSender(), var2x.copyText()),
         92
      );
      register(var1, ReplayValueCommand.BYTE, Dispatch.SELECTION, (var0, var1x, var2x) -> {
         if (var2x.getValue() < 7) {
            var0.setRequestedGameSpeed(var2x.getValue());
         }
      }, 15);
      register(
         var1,
         ReplayValueCommand.DWORD,
         Dispatch.SELECTION,
         (var1x, var2x, var3) -> var1x.getGameCheats().apply(var3.getValue(), var2x, this.instructionLimit),
         18
      );
      register(var1, ReplayPositionCommand.CODEC, Dispatch.SELECTION, (var0, var1x, var2x) -> {}, 88);
      registerWithIssuer(var1, ReplayModCommand.CODEC, Dispatch.SESSION, (var0, var1x, var2x, var3) -> {
         ScrSimulationPlugins var4 = var0.getSimulationPlugins();
         if (var4 != null) {
            var4.runModCommand(var1x, var3.copyData());
         }
      }, 128);
   }

   private void registerPlayer(@NotNull CommandRegistry<ScrCommandType<?>> var1) {
      register(var1, ReplayValueCommand.WORD, Dispatch.SELECTION, (var0, var1x, var2) -> var0.getPlayerDeparture().setSharedVision(var1x, var2.getValue()), 13);
      register(var1, ReplayValueCommand.DWORD, Dispatch.SELECTION, (var0, var1x, var2) -> var0.getPlayerDeparture().setAlliances(var1x, var2.getValue()), 14);
      register(
         var1,
         ReplayValueCommand.BYTE,
         Dispatch.SELECTION,
         (var1x, var2, var3) -> var1x.getPlayerDeparture().leave(var2, (byte)var3.getValue(), this.instructionLimit),
         87
      );
   }

   private void registerProduction(@NotNull CommandRegistry<ScrCommandType<?>> var1) {
      ReplayCommandCodec var2 = ReplayRawCommand.CODEC;
      Dispatch var3 = Dispatch.SELECTION;
      register(var1, ReplayBuildCommand.CODEC, var3, (var1x, var2x, var3x) -> {
         int var4 = var3x.getTileX();
         boolean var5 = (var4 & 32768) != 0;
         var1x.getUnitCommands().build(var2x, var3x.getOrder(), var3x.getUnitType(), var4 & 32767, var3x.getTileY(), var5, this.instructionLimit);
      }, 12);
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitConstruction().cancelSelected(var2x, false, this.instructionLimit), 24);
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitConstruction().cancelSelected(var2x, true, this.instructionLimit), 25);
      register(
         var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitResearch().research(var2x, var3x.getValue(), this.instructionLimit), 48
      );
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitResearch().cancelResearch(var2x, this.instructionLimit), 49);
      register(
         var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitResearch().upgrade(var2x, var3x.getValue(), this.instructionLimit), 50
      );
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitResearch().cancelUpgrade(var2x, this.instructionLimit), 51);
      register(
         var1,
         ReplayValueCommand.WORD,
         var3,
         (var1x, var2x, var3x) -> var1x.getProductionQueueCommands().cancelEntry(var2x, var3x.getValue(), this.instructionLimit),
         32
      );
      register(var1, ReplayValueCommand.WORD, var3, (var0, var1x, var2x) -> var0.getUnitProduction().train(var1x, var2x.getValue()), 31);
      register(
         var1, ReplayValueCommand.WORD, var3, (var1x, var2x, var3x) -> var1x.getUnitProduction().morph(var2x, var3x.getValue(), this.instructionLimit), 35
      );
      register(
         var1,
         ReplayValueCommand.WORD,
         var3,
         (var1x, var2x, var3x) -> var1x.getUnitProduction().morphBuilding(var2x, var3x.getValue(), this.instructionLimit),
         53
      );
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitAddons().cancelSelected(var2x, this.instructionLimit), 52);
      register(
         var1,
         ReplayPositionCommand.CODEC,
         var3,
         (var1x, var2x, var3x) -> var1x.getUnitBuildingFlight().liftOff(var2x, var3x.getX(), var3x.getY(), this.instructionLimit),
         47
      );
      register(var1, var2, var3, (var0, var1x, var2x) -> var0.getUnitHangar().trainFighter(var1x), 39);
   }

   private void registerUnits(@NotNull CommandRegistry<ScrCommandType<?>> var1) {
      ReplayCommandCodec var2 = ReplayRawCommand.CODEC;
      Dispatch var3 = Dispatch.SELECTION;
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitCommands().orderNothing(var2x, this.instructionLimit), 29);
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getArchonOrders().merge(var2x, false, this.instructionLimit), 42);
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getArchonOrders().merge(var2x, true, this.instructionLimit), 90);
      register(var1, var2, var3, (var0, var1x, var2x) -> var0.getUnitTechnology().cancelNuke(var1x), 46);
      register(var1, ReplayValueCommand.BYTE, var3, (var0, var1x, var2x) -> var0.getUnitTechnology().cloak(var1x, true), 33);
      register(var1, ReplayValueCommand.BYTE, var3, (var0, var1x, var2x) -> var0.getUnitTechnology().cloak(var1x, false), 34);
      register(
         var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitTechnology().siege(var2x, true, var3x.isSet(), this.instructionLimit), 38
      );
      register(
         var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitTechnology().siege(var2x, false, var3x.isSet(), this.instructionLimit), 37
      );
      register(var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitBurrowing().burrow(var2x, var3x.isSet(), this.instructionLimit), 44);
      register(var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitBurrowing().unburrow(var2x, this.instructionLimit), 45);
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitTechnology().stimPack(var2x, this.instructionLimit), 54);
      register(
         var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitTransport().unloadAll(var2x, var3x.isSet(), this.instructionLimit), 40
      );
      Action<ReplayValueCommand> var4 = (var1x, var2x, var3x) -> var1x.getUnitTransport()
         .unload(var2x, var1x.getUnitSystem().requireUnitPool().resolveHandle(var3x.getValue()), this.instructionLimit);
      register(var1, ReplayValueCommand.WORD, var3, var4, 41);
      register(var1, ReplayValueCommand.DWORD, var3, var4, 98);
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitHangar().stop(var2x, 52, this.instructionLimit), 27);
      register(var1, var2, var3, (var1x, var2x, var3x) -> var1x.getUnitHangar().stop(var2x, 7, this.instructionLimit), 28);
      register(
         var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitCommands().returnCargo(var2x, var3x.isSet(), this.instructionLimit), 30
      );
      register(
         var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitCommands().holdPosition(var2x, var3x.isSet(), this.instructionLimit), 43
      );
      register(var1, ReplayValueCommand.BYTE, var3, (var1x, var2x, var3x) -> var1x.getUnitCommands().stop(var2x, var3x.isSet(), this.instructionLimit), 26);
      registerTargets(
         var1,
         (var1x, var2x, var3x) -> var1x.getUnitCommands()
            .order(
               var2x,
               var3x.getOrderIdentifier(),
               var3x.getX(),
               var3x.getY(),
               var1x.getUnitSystem().requireUnitPool().resolveHandle((int)var3x.getTargetHandle()),
               var3x.getUnitTypeIdentifier(),
               var3x.getQueueFlags() != 0,
               this.instructionLimit
            ),
         21,
         97
      );
      registerTargets(
         var1,
         (var1x, var2x, var3x) -> var1x.getUnitCommands()
            .rightClick(
               var2x,
               var3x.getX(),
               var3x.getY(),
               var1x.getUnitSystem().requireUnitPool().resolveHandle((int)var3x.getTargetHandle()),
               var3x.getUnitTypeIdentifier(),
               var3x.getQueueFlags() != 0,
               this.instructionLimit
            ),
         20,
         96
      );
   }

   private void registerSelection(@NotNull CommandRegistry<ScrCommandType<?>> var1) {
      register(var1, ReplayHotkeyCommand.CODEC, Dispatch.SELECTION, (var0, var1x, var2x) -> {
         UnitSelection var3x = var0.requireSelection();
         var3x.executeControlGroup(var0, var1x, var2x.getGroup(), var2x.getOperation());
      }, 19);
      List var2 = List.of(
         ReplayCommandCodecs.SELECT,
         ReplayCommandCodecs.SELECT_ADD,
         ReplayCommandCodecs.SELECT_REMOVE,
         ReplayCommandCodecs.SELECT_121,
         ReplayCommandCodecs.SELECT_ADD_121,
         ReplayCommandCodecs.SELECT_REMOVE_121
      );
      int[] var3 = new int[]{9, 10, 11, 99, 100, 101};

      for (int var4 = 0; var4 < var3.length; var4++) {
         register(var1, (ReplayCommandCodec<ReplaySelectionCommand>)var2.get(var4), Dispatch.SELECTION, (var0, var1x, var2x) -> {
            UnitSelection var3x = var0.requireSelection();
            var3x.execute(var0, var2x, var1x);
         }, var3[var4]);
      }
   }
}
