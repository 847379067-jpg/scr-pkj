package org.fogofwarlabs.sc4j.scr.client.ui.command;

import java.io.File;
import java.io.FileWriter;
import java.util.Objects;
import org.fogofwarlabs.sc4j.scr.client.ui.command.ProductionGate.Failure;
import org.fogofwarlabs.sc4j.scr.client.ui.command.TargetValidation.Click;
import org.fogofwarlabs.sc4j.scr.client.ui.command.TargetValidation.Outcome;
import org.fogofwarlabs.sc4j.scr.client.ui.console.ConsoleModel;
import org.fogofwarlabs.sc4j.scr.client.ui.input.HotkeyProfile;
import org.fogofwarlabs.sc4j.scr.client.world.ScrGameView;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayBuildCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayCommandCodecs;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayPositionCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplaySelectionCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayTargetCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayValueCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.SelectionRequest.Operation;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrButtonInput;
import org.fogofwarlabs.sc4j.scr.game.order.UnitOrderEligibility;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitPool;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitQueries;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitRacesUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class CommandInput {
   public static final int NO_UNIT_TYPE = 228;
   public static final int NOT_ENOUGH_LIFE = 874;
   public static final int FIRST_QUEUE_CONTROL = 2;
   public static final int LAST_QUEUE_CONTROL = 6;
   public static final int RESEARCH_CONTROL = 15;
   public static final int EGG_ADDON_CONTROL = 17;
   public static final int RESEARCH_MODE = 7;
   public static final int UPGRADE_MODE = 8;
   private static final int UNIT_TARGET_ORDER = 0;
   private static final int GROUND_TARGET_ORDER = 1;
   private static final int OBSCURED_TARGET_ORDER = 2;
   private static final int UNIT_HANDLE_BYTES = 4;
   private static final int ENERGY_FRACTION_BITS = 8;
   private static final int STIM_MINIMUM_HIT_POINTS = 2560;
   @NotNull
   private static final String LAND_ERROR_SOUND = "SND_Z_CANT_LAND_THERE";
   @NotNull
   private static final String BUILD_ERROR_SOUND = "SND_Z_BUILD_INTERRUPTED";
   private static final int @NotNull [] @Nullable [] TECHNOLOGY_ORDERS = new int[][]{
      null,
      {115, 115, 115},
      {122, 122, 122},
      {132, 132, 132},
      {139, 139, 139},
      null,
      {141, 141, 141},
      {143, 143, 143},
      {113, 113, 114},
      null,
      null,
      null,
      {27, 6, 28},
      {121, 121, 121},
      {119, 119, 119},
      {144, 144, 144},
      {145, 145, 145},
      {146, 146, 146},
      {120, 120, 120},
      {142, 142, 142},
      {148, 148, 148},
      {137, 137, 137},
      {147, 147, 147},
      null,
      {180, 180, 180},
      {181, 181, 181},
      null,
      {182, 182, 182},
      null,
      {184, 184, 184},
      {185, 185, 185},
      {186, 186, 186}
   };
   @NotNull
   private final ConsoleModel console;
   @NotNull
   private final CommandInput.CommandSink sink;
   @Nullable
   private CommandInput.ReplayControls replayControls;
   @Nullable
   private Runnable acknowledgement;
   @Nullable
   private CommandInput.ErrorOutput errorOutput;
   @Nullable
   private CommandInput.PlacementSoundOutput placementSoundOutput;
   @Nullable
   private CommandInput.InterfaceActions interfaceActions;

   private static boolean isGated(@NotNull ButtonAction action) {
      return switch (action) {
         case UNIT_MORPH, BUILDING_MORPH, ZERG_BUILD, TERRAN_BUILD, PROTOSS_BUILD, BUILD_ADDON -> true;
         default -> false;
      };
   }

   public CommandInput(@NotNull ConsoleModel console, @NotNull CommandInput.CommandSink sink) {
      this.console = console;
      this.sink = sink;
      this.replayControls = null;
      this.acknowledgement = null;
      this.errorOutput = null;
      this.placementSoundOutput = null;
      this.interfaceActions = null;
   }

   public void setAcknowledgement(@Nullable Runnable acknowledgement) {
      this.acknowledgement = acknowledgement;
   }

   public void setErrorOutput(@Nullable CommandInput.ErrorOutput errorOutput) {
      this.errorOutput = errorOutput;
   }

   public void setPlacementSoundOutput(@Nullable CommandInput.PlacementSoundOutput placementSoundOutput) {
      this.placementSoundOutput = placementSoundOutput;
   }

   public void setInterfaceActions(@Nullable CommandInput.InterfaceActions interfaceActions) {
      this.interfaceActions = interfaceActions;
   }

   public void setReplayControls(@Nullable CommandInput.ReplayControls replayControls) {
      this.replayControls = replayControls;
   }

   private int @Nullable [] getTargetOrders(@NotNull ButtonAction action, int value) {
      return switch (action) {
         case MOVE -> new int[]{49, 6, 6};
         case ATTACK -> new int[]{8, this.hasSelectedMovableUnit() ? 14 : 2, 9};
         case PATROL -> new int[]{152, 152, 152};
         case REPAIR -> new int[]{34, 6, 35};
         case GATHER -> new int[]{79, 6, 80};
         case LOAD -> this.isActiveUnitGroundedBuilding() ? new int[]{95, 23, 23} : new int[]{94, 6, 6};
         case HEAL -> new int[]{177, 177, 177};
         case INFESTED_TERRAN_ATTACK -> new int[]{8, 8, 9};
         case CARRIER_MOVE -> new int[]{49, 51, 51};
         case CARRIER_ATTACK -> new int[]{53, 14, 54};
         case REAVER_ATTACK -> new int[]{59, 14, 60};
         case SET_RALLY_POINT -> new int[]{39, 40, 40};
         case BUILDING_ATTACK -> new int[]{19, 18, 18};
         case RECHARGE_SHIELDS -> new int[]{67, 67, 67};
         case NUCLEAR_STRIKE -> new int[]{126, 126, 126};
         case USE_TECHNOLOGY -> value > 0 && value < TECHNOLOGY_ORDERS.length ? TECHNOLOGY_ORDERS[value] : null;
         default -> null;
      };
   }

   @NotNull
   public CommandInput.Result pressSlot(int slot, boolean queued) {
      return this.pressSlot(slot, queued, false);
   }

   @NotNull
   public CommandInput.Result pressSlot(int slot, boolean queued, boolean hotkey) {
      CommandCard card = this.console.getCommandCard();
      ButtonDefinition button = card.getButton(Objects.checkIndex(slot, 9));
      if (button != null && card.getState(slot) == 1) {
         int set = card.getDisplayedSet();
         ScrButtonInput press = ScrButtonInput.ofPress(
            set,
            card.findTableIndex(set, button),
            button.getPosition(),
            button.getIcon(),
            button.getCondition().getNativeAddress(),
            button.getConditionValue(),
            button.getAction().getNativeAddress(),
            button.getActionValue(),
            queued,
            hotkey
         );
         return this.console.getView().deliverButtonInput(press) ? CommandInput.Result.INTERFACE : this.executeButton(button, press, queued);
      } else {
         return CommandInput.Result.IGNORED;
      }
   }

   public int findHotkeySlot(@NotNull HotkeyProfile profile, char character) {
      CommandCard card = this.console.getCommandCard();
      char wanted = Character.toLowerCase(character);

      for (int slot = 0; slot < 9; slot++) {
         ButtonDefinition button = card.getButton(slot);
         if (button != null && card.getState(slot) == 1) {
            String text = button.getEnabledText();
            char hotkey = text == null ? profile.getHotkey(this.console.getView(), button.getEnabledString()) : (text.isEmpty() ? '\u0000' : text.charAt(0));
            if (Character.toLowerCase(hotkey) == wanted) {
               return slot;
            }
         }
      }

      return -1;
   }

   @NotNull
   public CommandInput.Result activateStatusControl(int identifier, int statusMode) {
      if (this.console.getPerspective() == CommandCard.Perspective.NATIVE_REPLAY) {
         return CommandInput.Result.IGNORED;
      }

      if (identifier >= 2 && identifier <= 6) {
         return this.sendCommand(ButtonAction.CANCEL_LAST, identifier - 2, false);
      }

      if (identifier == 15) {
         if (statusMode == 7) {
            return this.sendCommand(ButtonAction.CANCEL_RESEARCH, 0, false);
         } else {
            return statusMode == 8 ? this.sendCommand(ButtonAction.CANCEL_UPGRADE, 0, false) : CommandInput.Result.IGNORED;
         }
      } else if (identifier == 17) {
         Unit active = this.console.getSelection().getActiveUnit();
         if (active == null) {
            return CommandInput.Result.IGNORED;
         } else {
            int type = active.getUnitId();
            if (this.console.getView().requireGameData().getUnitTypes().isEgg(type)) {
               return UnitOrderEligibility.isDisabled(active) ? CommandInput.Result.IGNORED : this.sendCommand(ButtonAction.CANCEL_CONSTRUCTION, 0, false);
            } else {
               return this.sendCommand(ButtonAction.CANCEL_ADDON, 0, false);
            }
         }
      } else {
         return CommandInput.Result.IGNORED;
      }
   }

   @NotNull
   public CommandInput.Result unload(@NotNull Unit loaded) {
      UnitPool pool = this.console.getView().getUnitSystem().getUnitPool();
      Unit active = this.console.getSelection().getActiveUnit();
      if (pool != null && active != null && active.getOwnerIndex() == this.console.getPlayer()) {
         ReplayValueCommand command = new ReplayValueCommand(pool.getHandle(loaded.getIndex()), 4);
         byte[] payload = ReplayCommandCodecs.encode(ReplayCommandCodecs.UNLOAD_121, command);
         this.sink.submit(this.console.getPlayer(), 98, payload);
         return CommandInput.Result.COMMAND;
      } else {
         return CommandInput.Result.IGNORED;
      }
   }

   @NotNull
   public CommandInput.Result pressHotkey(@NotNull HotkeyProfile profile, char character, boolean queued) {
      int slot = this.findHotkeySlot(profile, character);
      return slot < 0 ? CommandInput.Result.IGNORED : this.pressSlot(slot, queued, true);
   }

   @NotNull
   public CommandInput.Result clickTarget(int positionX, int positionY, @Nullable Unit target, int fogType, boolean queued) {
      InterfaceMode mode = this.console.getMode();
      ScrButtonInput scriptButton = mode.getScriptButton();
      if (scriptButton != null) {
         if (this.console.getView().deliverButtonInput(scriptButton.createTargeted(positionX, positionY, target, queued))) {
            return CommandInput.Result.INTERFACE;
         }

         mode.clear();
         return CommandInput.Result.COMMAND;
      } else {
         int order = target != null ? mode.getUnitTargetOrder() : mode.getGroundTargetOrder();
         if (order < 0) {
            return CommandInput.Result.IGNORED;
         }

         ReplayTargetCommand command = ReplayTargetCommand.createTargetedOrder(
            positionX, positionY, this.getTargetHandle(target), 4, this.getTargetFogType(order, fogType), order, queued ? 1 : 0
         );
         byte[] payload = ReplayCommandCodecs.encode(ReplayCommandCodecs.TARGETED_ORDER_121, command);
         this.sink.submit(this.console.getPlayer(), 97, payload);
         mode.clear();
         return CommandInput.Result.COMMAND;
      }
   }

   @NotNull
   public CommandInput.Result clickPlacement(int tileX, int tileY) {
      InterfaceMode mode = this.console.getMode();
      int unitType = mode.getPlacementType();
      if (unitType < 0) {
         return CommandInput.Result.IGNORED;
      }

      int order = switch (mode.getPlacementAction()) {
         case ZERG_BUILD -> 25;
         case TERRAN_BUILD -> 30;
         case PROTOSS_BUILD -> 31;
         case BUILD_ADDON -> 36;
         case LAND -> 71;
         default -> -1;
      };
      if (order < 0) {
         return CommandInput.Result.IGNORED;
      }

      byte[] payload = ReplayCommandCodecs.encode(ReplayCommandCodecs.BUILD, new ReplayBuildCommand(order, tileX, tileY, unitType));
      this.sink.submit(this.console.getPlayer(), 12, payload);
      mode.clear();
      if (this.placementSoundOutput != null) {
         this.placementSoundOutput.playPlacementSound(UnitRacesUtils.getDisplayRace(this.console.getView().requireGameData().getUnitTypes(), unitType));
      }

      return CommandInput.Result.COMMAND;
   }

   @NotNull
   public CommandInput.Result rightClick(int positionX, int positionY, @Nullable Unit target, int fogType, boolean queued) {
      ReplayTargetCommand command = ReplayTargetCommand.createRightClick(positionX, positionY, this.getTargetHandle(target), 4, fogType, queued ? 1 : 0);
      byte[] payload = ReplayCommandCodecs.encode(ReplayCommandCodecs.RIGHT_CLICK_121, command);
      this.sink.submit(this.console.getPlayer(), 96, payload);
      return CommandInput.Result.COMMAND;
   }

   @NotNull
   public CommandInput.Result select(@NotNull Unit... units) {
      UnitPool pool = this.console.getView().getUnitSystem().getUnitPool();
      if (units.length != 0 && units.length <= 48 && pool != null) {
         long[] handles = new long[units.length];

         for (int index = 0; index < units.length; index++) {
            handles[index] = Integer.toUnsignedLong(pool.getHandle(units[index].getIndex()));
         }

         byte[] payload = ReplayCommandCodecs.encode(ReplayCommandCodecs.SELECT_121, ReplaySelectionCommand.create(Operation.REPLACE, 4, handles));
         this.console.showPendingSelection(units);
         this.sink.submit(this.console.getPlayer(), 99, payload);
         return CommandInput.Result.COMMAND;
      } else {
         return CommandInput.Result.IGNORED;
      }
   }

   @NotNull
   private CommandInput.Result executeButton(@NotNull ButtonDefinition button, @NotNull ScrButtonInput press, boolean queued) {
      if (button.getAction() == ButtonAction.BUILD_ADDON && PkjAddonAutoPlace.tryPlace(this, button.getActionValue())) {
         return CommandInput.Result.COMMAND;
      }

      ButtonAction action = button.getAction();
      int value = button.getActionValue();
      InterfaceMode mode = this.console.getMode();
      if (isGated(action) && !this.passesGate(value)) {
         return CommandInput.Result.INTERFACE;
      }

      if (!this.passesUnitGate(action, value)) {
         return CommandInput.Result.INTERFACE;
      }

      return switch (action.getKind()) {
         case COMMAND -> action == ButtonAction.UNLOAD_ALL ? this.unloadAll(queued) : this.sendCommand(action, value, queued);
         case TARGET -> {
            int[] orders = this.getTargetOrders(action, value);
            if (orders == null) {
               yield CommandInput.Result.IGNORED;
            } else {
               mode.startTargeting(orders[0], orders[1], orders[2]);
               yield CommandInput.Result.INTERFACE;
            }
         }
         case PLACEMENT -> {
            mode.startPlacement(action, value);
            yield CommandInput.Result.INTERFACE;
         }
         case INTERFACE -> {
            switch (action) {
               case CHANGE_BUTTONS:
                  this.console.getCommandCard().changeButtons(value);
                  yield CommandInput.Result.INTERFACE;
               case CANCEL_TARGETING:
               case CANCEL_PLACEMENT:
                  mode.clear();
                  yield CommandInput.Result.INTERFACE;
               case SELECT_LARVA:
                  yield this.interfaceActions == null ? CommandInput.Result.IGNORED : this.interfaceActions.selectLarva();
               default:
                  yield CommandInput.Result.IGNORED;
            }
         }
         case SCRIPT -> CommandInput.Result.INTERFACE;
         case SCRIPT_TARGET -> {
            mode.startScriptTargeting(press);
            yield CommandInput.Result.INTERFACE;
         }
         case REPLAY -> {
            CommandInput.ReplayControls controls = this.replayControls;
            if (controls == null) {
               yield CommandInput.Result.IGNORED;
            } else {
               switch (action) {
                  case REPLAY_PLAY_PAUSE:
                     controls.playOrPause();
                     break;
                  case REPLAY_SLOW_DOWN:
                     controls.decreaseSpeed();
                     break;
                  case REPLAY_SPEED_UP:
                     controls.increaseSpeed();
                     break;
                  default:
                     yield CommandInput.Result.IGNORED;
               }

               yield CommandInput.Result.INTERFACE;
            }
         }
      };
   }

   @NotNull
   private CommandInput.Result unloadAll(boolean queued) {
      if (this.isActiveUnitGroundedBuilding()) {
         return this.sendCommand(ButtonAction.UNLOAD_ALL, 0, queued);
      }

      this.console.getMode().startTargeting(112, 112, 112);
      return CommandInput.Result.INTERFACE;
   }

   public boolean checkRightClick(@Nullable Unit target) {
      Outcome outcome = TargetValidation.testRightClick(this.console.getView(), this.console.getSelection(), target);
      this.showTargetError(outcome);
      return outcome.isAccepted();
   }

   private int getTargetFogType(int order, int fogType) {
      return this.console.getView().requireGameData().getOrderTypes().getObscuredOrder(order) != 189 ? fogType : 228;
   }

   public @NotNull Click checkTargetClick(@Nullable Unit target, int fogType, int positionX, int positionY) {
      InterfaceMode mode = this.console.getMode();
      int order = target != null ? mode.getUnitTargetOrder() : mode.getGroundTargetOrder();
      if (order < 0) {
         return new Click(-1, "", 0, true);
      }

      Click click = TargetValidation.testTargetClick(
         this.console.getView(), this.console.getSelection(), order, target, this.getTargetFogType(order, fogType), positionX, positionY
      );
      Unit active = this.console.getSelection().getActiveUnit();
      if (click.getError() != -1 && this.errorOutput != null && active != null && active.getOwnerIndex() == this.console.getPlayer()) {
         this.errorOutput.showError(click.getError(), click.getSound(), click.getRace());
      }

      return click;
   }

   private void showTargetError(@NotNull Outcome outcome) {
      if (outcome.getError() != -1 && this.errorOutput != null) {
         this.errorOutput.showError(outcome.getError(), "SND_Z_CANT_ATTACK", outcome.getRace());
      }
   }

   private boolean passesUnitGate(@NotNull ButtonAction action, int value) {
      if (action != ButtonAction.USE_TECHNOLOGY && action != ButtonAction.CLOAK && action != ButtonAction.STIM_PACKS) {
         return true;
      }

      ScrGameView view = this.console.getView();
      InterfaceSelection selection = this.console.getSelection();
      boolean unlimited = (view.getCheatFlags() & 2048) != 0;

      for (int slot = 0; slot < 48; slot++) {
         Unit unit = selection.getUnit(slot);
         if (unit != null) {
            if (action == ButtonAction.STIM_PACKS) {
               if (unit.getHitPoints() > 2560) {
                  return true;
               }
            } else {
               int technology = action == ButtonAction.CLOAK ? UnitQueries.getCloakTechnology(view.requireGameData().getUnitTypes(), unit) : value;
               if (technology >= 0 && technology < 44) {
                  int cost = view.requireGameData().getTechTypes().getEnergyCost(technology) << 8;
                  if (unlimited || unit.getEnergy() >= cost) {
                     return true;
                  }
               }
            }
         }
      }

      Unit active = selection.getActiveUnit();
      if (this.errorOutput != null && active != null && active.getOwnerIndex() == this.console.getPlayer()) {
         int race = UnitRacesUtils.getSupplyRace(view.requireGameData().getUnitTypes(), active.getUnitId());
         if (action == ButtonAction.STIM_PACKS) {
            this.errorOutput.showError(874, "SND_Z_ERROR", race);
         } else {
            this.errorOutput.showError(864 + race, "SND_Z_NEED_MANA", race);
         }
      }

      return false;
   }

   public boolean showPlacementError(int statTextIdentifier, boolean land) {
      Unit active = this.console.getSelection().getActiveUnit();
      if (this.errorOutput != null && active != null && active.getOwnerIndex() == this.console.getPlayer()) {
         int race = UnitRacesUtils.getDisplayRace(this.console.getView().requireGameData().getUnitTypes(), active.getUnitId());
         this.errorOutput.showError(statTextIdentifier, land ? "SND_Z_CANT_LAND_THERE" : "SND_Z_BUILD_INTERRUPTED", race);
         return true;
      } else {
         return false;
      }
   }

   private boolean passesGate(int unitType) {
      Unit active = this.console.getSelection().getActiveUnit();
      int owner = active != null ? active.getOwnerIndex() : this.console.getPlayer();
      ScrGameView view = this.console.getView();
      if (owner >= 0 && owner < 12) {
         Failure failure = ProductionGate.check(view, this.console.getPresentation(), owner, unitType);
         if (failure == null) {
            return true;
         }

         if (this.errorOutput != null && owner == this.console.getPlayer()) {
            int race = failure.getSoundRace(UnitRacesUtils.getSupplyRace(view.requireGameData().getUnitTypes(), unitType), this.console.getRace());
            this.errorOutput.showError(failure.getTextIdentifier(race), failure.getSoundName(), race);
         }

         return false;
      } else {
         return true;
      }
   }

   @NotNull
   private CommandInput.Result sendCommand(@NotNull ButtonAction action, int value, boolean queued) {
      if (action == ButtonAction.RETURN_CARGO && this.acknowledgement != null) {
         this.acknowledgement.run();
      }

      int opcode = action.getOpcode();

      byte[] payload = switch (action) {
         case UNIT_MORPH, BUILDING_MORPH, TRAIN, CANCEL_LAST, RESEARCH, UPGRADE -> ReplayCommandCodecs.encodeValue(opcode, value);
         default -> new byte[0];
         case STOP, HOLD_POSITION, SIEGE, UNSIEGE, BURROW, UNBURROW, RETURN_CARGO, UNLOAD_ALL, CLOAK, DECLOAK -> ReplayCommandCodecs.encodeValue(
            opcode, queued ? 1 : 0
         );
         case LIFT_OFF -> {
            Unit active = this.console.getSelection().getActiveUnit();
            yield active == null
               ? null
               : ReplayCommandCodecs.encode(ReplayCommandCodecs.LIFT_OFF, new ReplayPositionCommand(active.getPositionX(), active.getPositionY()));
         }
      };
      if (payload != null && opcode >= 0) {
         if (action == ButtonAction.ARCHON_WARP || action == ButtonAction.DARK_ARCHON_MELD) {
            diagnoseMerge(
               "client SEND "
                  + action
                  + " opcode=0x"
                  + Integer.toHexString(opcode)
                  + " player="
                  + this.console.getPlayer()
                  + " count="
                  + this.console.getSelection().getCount()
            );
         }

         this.sink.submit(this.console.getPlayer(), opcode, payload);
         return CommandInput.Result.COMMAND;
      } else {
         return CommandInput.Result.IGNORED;
      }
   }

   private static void diagnoseMerge(@NotNull String text) {
      try {
         File file = new File("userdata/mods/scr-pkj/merge.log");
         File parent = file.getParentFile();
         if (parent != null) {
            parent.mkdirs();
         }

         try (FileWriter writer = new FileWriter(file, true)) {
            writer.write("MERGE " + text + System.lineSeparator());
         }
      } catch (Throwable var8) {
      }
   }

   private boolean hasSelectedMovableUnit() {
      InterfaceSelection selection = this.console.getSelection();

      for (int slot = 0; slot < 48; slot++) {
         Unit unit = selection.getUnit(slot);
         if (unit != null && this.console.getView().getUnitQueries().canMove(unit)) {
            return true;
         }
      }

      return false;
   }

   private boolean isActiveUnitGroundedBuilding() {
      Unit active = this.console.getSelection().getActiveUnit();
      return active != null && UnitQueries.isGroundedBuilding(active);
   }

   private long getTargetHandle(@Nullable Unit target) {
      ScrGameView view = this.console.getView();
      UnitPool pool = view.getUnitSystem().getUnitPool();
      return target != null && pool != null ? Integer.toUnsignedLong(pool.getHandle(target.getIndex())) : 0L;
   }

   public interface CommandSink {
      void submit(int player, int opcode, byte @NotNull [] payload);
   }

   public interface ErrorOutput {
      void showError(int statTextIdentifier, @NotNull String soundName, int race);
   }

   public interface InterfaceActions {
      @NotNull
      CommandInput.Result selectLarva();
   }

   public interface PlacementSoundOutput {
      void playPlacementSound(int race);
   }

   public interface ReplayControls {
      void playOrPause();

      void decreaseSpeed();

      void increaseSpeed();
   }

   public enum Result {
      COMMAND,
      INTERFACE,
      IGNORED;
   }
}
