package org.fogofwarlabs.sc4j.scr.client.ui.input;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import org.fogofwarlabs.sc4j.engine.client.command.CommandAction;
import org.fogofwarlabs.sc4j.engine.client.command.CommandTarget;
import org.fogofwarlabs.sc4j.engine.client.command.CommandTranslator;
import org.fogofwarlabs.sc4j.engine.client.command.SelectionFilter;
import org.fogofwarlabs.sc4j.engine.client.input.InputEvent;
import org.fogofwarlabs.sc4j.engine.client.input.KeyBindingTable;
import org.fogofwarlabs.sc4j.engine.client.input.KeyModifier;
import org.fogofwarlabs.sc4j.engine.client.input.PointerButton;
import org.fogofwarlabs.sc4j.engine.client.world.ViewJumps;
import org.fogofwarlabs.sc4j.engine.player.Player;
import org.fogofwarlabs.sc4j.scr.client.ui.command.ButtonAction;
import org.fogofwarlabs.sc4j.scr.client.ui.command.CommandInput;
import org.fogofwarlabs.sc4j.scr.client.ui.command.EncodedCommandSink;
import org.fogofwarlabs.sc4j.scr.client.ui.command.InterfaceMode;
import org.fogofwarlabs.sc4j.scr.client.ui.command.InterfaceSelection;
import org.fogofwarlabs.sc4j.scr.client.ui.command.PkjQueueBuild;
import org.fogofwarlabs.sc4j.scr.client.ui.command.InterfaceMode.TargetHandler;
import org.fogofwarlabs.sc4j.scr.client.ui.command.TargetValidation.Click;
import org.fogofwarlabs.sc4j.scr.client.ui.console.ConsoleModel;
import org.fogofwarlabs.sc4j.scr.client.ui.console.UiClockUtils;
import org.fogofwarlabs.sc4j.scr.client.world.ScrGameView;
import org.fogofwarlabs.sc4j.scr.client.world.WorldOverlayState;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayCommandCodec;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayCommandCodecs;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayHotkeyCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplayPositionCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.ReplaySelectionCommand;
import org.fogofwarlabs.sc4j.scr.data.format.replay.SelectionRequest.Operation;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.order.UnitSelection;
import org.fogofwarlabs.sc4j.scr.game.player.PlayerRelations;
import org.fogofwarlabs.sc4j.scr.game.presentation.LocalSelection;
import org.fogofwarlabs.sc4j.scr.game.production.PlacementResult;
import org.fogofwarlabs.sc4j.scr.game.sprite.Sprite;
import org.fogofwarlabs.sc4j.scr.game.sprite.SpriteEffect;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitPool;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitQueries;
import org.fogofwarlabs.sc4j.scr.game.unit.finder.UnitSpatialIndex;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class WorldInterface implements WorldOverlayState, LocalSelection {
   public static final int CLICK_DRAG_LIMIT = 4;
   public static final int MARKER_LIFETIME = 5;
   public static final int FLASH_TIMER = 31;
   private static final int LARVA_SEARCH_RADIUS = 128;
   private static final int CONTROL_GROUP_ASSIGN = 0;
   private static final int CONTROL_GROUP_RECALL = 1;
   private static final int CONTROL_GROUP_ADD = 2;
   private static final int CONTROL_GROUP_COUNT = 10;
   private static final int NO_GROUP = -1;
   private static final int FIRST_HISTORY_GROUP = 10;
   private static final int HISTORY_RECORDS = 8;
   private static final long DOUBLE_RECALL_MILLISECONDS = 500L;
   private static final int MARKER_LIMIT = 8;
   private static final int LANDING_ERROR_STRING = 863;
   private static final int NO_BUILDER_OWNER = 255;
   private static final int DEFAULT_VIEW_WIDTH = 640;
   private static final int DEFAULT_VIEW_HEIGHT = 480;
   @NotNull
   private final ConsoleModel console;
   @NotNull
   private final CommandInput.CommandSink sink;
   private final boolean executesCommands;
   @NotNull
   private final CommandInput input;
   @NotNull
   private final UnitPicker picker;
   @NotNull
   private final CommandTranslator translator;
   @NotNull
   private CommandInput.Result pressResult;
   @NotNull
   private final List<Unit> candidates;
   @NotNull
   private final PlacementPreview placement;
   @Nullable
   private WorldInterface.Responses responses;
   @Nullable
   private BooleanSupplier altKey;
   @Nullable
   private ViewJumps viewJumps;
   @NotNull
   private final List<WorldInterface.ClickMarker> markers;
   private final Unit @NotNull [] @Nullable [] localGroups;
   private int lastRecalledGroup;
   private long lastRecallTime;
   @Nullable
   private Unit hoveredUnit;
   @NotNull
   private WorldInterface.Cursor cursor;
   private int scrollDirection;
   private float cursorScreenX;
   private boolean dragging;
   private int dragStartX;
   private int dragStartY;
   private int dragEndX;
   private int dragEndY;
   private int cameraX;
   private int cameraY;
   private int viewWidth;
   private int viewHeight;
   private int messageIdentifier;
   private long messageTime;
   private boolean pkjQueued;

   @NotNull
   private static Player findPlayer(@NotNull ScrGameView view) {
      Player local = view.getLocalPlayer();
      return local != null ? local : view.getPlayers().getFirst();
   }

   private static int getStoredHandle(@NotNull UnitSelection selections, int player, int group, int position) {
      return group >= 10 ? selections.getHistoryHandle(player, group - 10, position) : selections.getControlGroupHandle(player, group, position);
   }

   public WorldInterface(@NotNull ConsoleModel console, @NotNull CommandInput.CommandSink sink, boolean executesCommands) {
      this.console = console;
      this.sink = sink;
      this.executesCommands = executesCommands;
      this.input = new CommandInput(console, sink);
      this.picker = new UnitPicker(console.getView());
      this.translator = new CommandTranslator(
         findPlayer(console.getView()),
         new EncodedCommandSink(sink),
         console.getSelection(),
         new KeyBindingTable(),
         this.picker,
         console.getMode().getTargeting()
      );
      this.pressResult = CommandInput.Result.IGNORED;
      this.candidates = new ArrayList<>();
      this.placement = new PlacementPreview();
      this.responses = null;
      this.altKey = null;
      this.viewJumps = null;
      this.markers = new ArrayList<>();
      this.localGroups = new Unit[10][];
      this.lastRecalledGroup = -1;
      this.lastRecallTime = 0L;
      this.hoveredUnit = null;
      this.cursor = WorldInterface.Cursor.ARROW;
      this.scrollDirection = -1;
      this.cursorScreenX = 0.0F;
      this.dragging = false;
      this.dragStartX = 0;
      this.dragStartY = 0;
      this.dragEndX = 0;
      this.dragEndY = 0;
      this.cameraX = 0;
      this.cameraY = 0;
      this.viewWidth = 640;
      this.viewHeight = 480;
      this.messageIdentifier = 0;
      this.messageTime = 0L;
      this.input.setInterfaceActions(this::selectLarva);
      WorldInterface.MapClicks clicks = new WorldInterface.MapClicks();
      this.translator.setDefaultAction(clicks);
      console.getMode().setTargetHandler(clicks);
   }

   @NotNull
   public CommandInput getCommandInput() {
      return this.input;
   }

   @Override
   public int getViewingPlayer() {
      return this.console.getPlayer();
   }

   @Override
   public int getSelectionCount() {
      return this.console.getSelection().getCount();
   }

   @NotNull
   @Override
   public Unit getSelectedUnit(int slot) {
      return this.console.getSelection().getUnit(Objects.checkIndex(slot, this.getSelectionCount()));
   }

   public float getCursorScreenX() {
      return this.cursorScreenX;
   }

   @Nullable
   @Override
   public Unit getFlashedUnit() {
      for (int index = this.markers.size() - 1; index >= 0; index--) {
         Unit target = this.markers.get(index).getTarget();
         if (target != null) {
            return target;
         }
      }

      return null;
   }

   public int getPlacementType() {
      return this.console.getMode().getPlacementType();
   }

   public void setView(int cameraX, int cameraY, int viewWidth, int viewHeight) {
      this.cameraX = cameraX;
      this.cameraY = cameraY;
      this.viewWidth = viewWidth;
      this.viewHeight = viewHeight;
   }

   public void setResponses(@Nullable WorldInterface.Responses responses) {
      this.responses = responses;
      this.input.setAcknowledgement(responses == null ? null : () -> {
         Unit active = this.console.getSelection().getActiveUnit();
         if (active != null) {
            responses.respondToOrderAcknowledgement(active);
         }
      });
   }

   public void setViewJumps(@Nullable ViewJumps viewJumps) {
      this.viewJumps = viewJumps;
   }

   public void setAltKey(@Nullable BooleanSupplier altKey) {
      this.altKey = altKey;
   }

   @NotNull
   @Override
   public PlacementPreview getPlacementPreview() {
      return this.placement;
   }

   public int getMessageId(long now, long duration) {
      return this.messageIdentifier != 0 && now - this.messageTime < duration ? this.messageIdentifier : 0;
   }

   @Nullable
   @Override
   public Unit getHoveredUnit() {
      return this.hoveredUnit;
   }

   @Override
   public boolean isDragSelecting() {
      return this.dragging;
   }

   @Override
   public int getDragLeft() {
      return Math.min(this.dragStartX, this.dragEndX);
   }

   @Override
   public int getDragTop() {
      return Math.min(this.dragStartY, this.dragEndY);
   }

   @Override
   public int getDragRight() {
      return Math.max(this.dragStartX, this.dragEndX);
   }

   @Override
   public int getDragBottom() {
      return Math.max(this.dragStartY, this.dragEndY);
   }

   @NotNull
   public WorldInterface.Cursor getCursor() {
      return this.cursor;
   }

   public int getScrollDirection() {
      return this.scrollDirection;
   }

   @Override
   public int getMarkerCount() {
      return this.markers.size();
   }

   @NotNull
   public WorldInterface.ClickMarker getMarker(int index) {
      return this.markers.get(Objects.checkIndex(index, this.markers.size()));
   }

   @Override
   public int getMarkerX(int index) {
      return this.getMarker(index).getX();
   }

   @Override
   public int getMarkerY(int index) {
      return this.getMarker(index).getY();
   }

   @Nullable
   @Override
   public Unit getMarkerTarget(int index) {
      return this.getMarker(index).getTarget();
   }

   @Nullable
   @Override
   public Sprite getMarkerRememberedSprite(int index) {
      return this.getMarker(index).getRememberedSprite();
   }

   @Override
   public int getMarkerRelation(int index) {
      return this.getMarker(index).getKind().ordinal();
   }

   @Override
   public int getMarkerOrder(int index) {
      return this.getMarker(index).getOrder();
   }

   @Override
   public int getMarkerFrame(int index) {
      return this.getMarker(index).getFrame();
   }

   @Override
   public int getSelectedPoolIndex(int position) {
      return this.console.getSelectedPoolIndex(position);
   }

   @Override
   public void setSelectedPoolIndexRaw(int position, int poolIndex) {
      this.console.setSelectedPoolIndexRaw(position, poolIndex);
   }

   @Override
   public void showSelection(@NotNull Unit[] units) {
      this.console.showPendingSelection(units);
   }

   @NotNull
   public WorldInterface.Cursor getMinimapCursor() {
      return this.console.getMode().isTargeting() ? WorldInterface.Cursor.TARGET_NEUTRAL : WorldInterface.Cursor.ARROW;
   }

   @NotNull
   private List<Unit> getGroupUnits(int group, boolean living) {
      ScrGameView view = this.console.getView();
      UnitSelection selections = view.getSelection();
      UnitPool pool = view.getUnitSystem().getUnitPool();
      List<Unit> units = new ArrayList<>();
      int player = this.console.getPlayer();
      if (selections != null && pool != null && player >= 0 && player < 12) {
         int stored = 0;

         while (stored < 48 && getStoredHandle(selections, player, group, stored) != 0) {
            stored++;
         }

         ScrUnitTypeView unitTypes = view.requireGameData().getUnitTypes();

         for (int position = 0; position < stored; position++) {
            Unit unit = pool.resolveHandle(getStoredHandle(selections, player, group, position));
            Sprite sprite = unit != null ? unit.getSpriteOrNull() : null;
            if (unit != null
               && sprite != null
               && (sprite.getFlags() & 32) == 0
               && unit.getOwnerIndex() == player
               && (stored == 1 || UnitSelection.canSelectMultiple(unitTypes, unit))
               && (!living || unit.getPrimaryOrder() != 0)) {
               units.add(unit);
            }
         }

         return units;
      } else {
         return units;
      }
   }

   @NotNull
   private List<Unit> getLiveUnits(@NotNull Unit[] units) {
      UnitPool pool = this.console.getView().getUnitSystem().getUnitPool();
      List<Unit> live = new ArrayList<>();

      for (Unit unit : units) {
         if (pool != null
            && unit.getSpriteOrNull() != null
            && !unit.isDestroyed()
            && pool.isAllocated(unit.getIndex())
            && pool.getUnit(unit.getIndex()) == unit) {
            live.add(unit);
         }
      }

      return live;
   }

   @NotNull
   private List<Unit> getSelectedUnits() {
      InterfaceSelection selection = this.console.getSelection();
      List<Unit> units = new ArrayList<>();

      for (int slot = 0; slot < selection.getCount(); slot++) {
         Unit unit = selection.getUnit(slot);
         if (unit != null) {
            units.add(unit);
         }
      }

      return units;
   }

   private void acknowledge() {
      Unit active = this.console.getSelection().getActiveUnit();
      if (this.responses != null && active != null) {
         this.responses.respondToOrderAcknowledgement(active);
      }
   }

   public void cancelMode() {
      this.console.getMode().clear();
      this.placement.clear();
   }

   public void showMessage(int statTextIdentifier, long now) {
      this.messageIdentifier = statTextIdentifier;
      this.messageTime = now;
      this.console.getPresentation().getInterfaceLink().getMessageLines().writeStatus(null, statTextIdentifier);
   }

   private void updatePlacement(int mapX, int mapY) {
      int type = this.console.getMode().getPlacementType();
      if (type < 0) {
         this.placement.clear();
      } else {
         Unit builder = this.console.getSelection().getActiveUnit();
         int owner = builder != null ? builder.getOwnerIndex() : 255;
         this.placement
            .update(
               this.console.getView(),
               builder,
               owner,
               type,
               mapX - this.cameraX,
               mapY - this.cameraY,
               this.cameraX,
               this.cameraY,
               this.viewWidth,
               this.viewHeight
            );
      }
   }

   public void handlePointerMove(int mapX, int mapY, float screenX, int scrollDirection) throws IOException {
      this.cursorScreenX = screenX;
      this.hoveredUnit = this.picker.pickUnit(mapX, mapY);
      this.updatePlacement(mapX, mapY);
      if (this.dragging) {
         this.dragEndX = mapX;
         this.dragEndY = mapY;
      }

      this.scrollDirection = this.dragging ? -1 : scrollDirection;
      this.cursor = this.computeCursor();
   }

   @NotNull
   public CommandInput.Result handleLeftPress(int mapX, int mapY, boolean queued) throws IOException {
      this.pkjQueued = queued;
      if (this.dispatchPress(PointerButton.LEFT, mapX, mapY, queued)) {
         return this.pressResult;
      }

      this.dragging = true;
      this.dragStartX = mapX;
      this.dragStartY = mapY;
      this.dragEndX = mapX;
      this.dragEndY = mapY;
      this.cursor = WorldInterface.Cursor.DRAG;
      return CommandInput.Result.INTERFACE;
   }

   private boolean dispatchPress(@NotNull PointerButton button, int mapX, int mapY, boolean queued) throws IOException {
      this.pressResult = CommandInput.Result.IGNORED;

      try {
         return this.translator.handleInput(InputEvent.createButtonPressed(button, queued ? KeyModifier.SHIFT.getMask() : 0, mapX, mapY, false));
      } catch (UncheckedIOException exception) {
         throw exception.getCause();
      }
   }

   @NotNull
   private CommandInput.Result clickPlacement(@NotNull CommandTarget target) {
      this.updatePlacement(target.getX(), target.getY());
      if (!this.placement.isVisible()) {
         return CommandInput.Result.IGNORED;
      }

      if (this.placement.getCode() != 0) {
         boolean land = this.console.getMode().getPlacementAction() == ButtonAction.LAND;
         int placementMessageIdentifier = land ? 863 : PlacementResult.getMessageId(this.placement.getCode());
         if (!this.input.showPlacementError(placementMessageIdentifier, land)) {
            this.showMessage(placementMessageIdentifier, UiClockUtils.getHostTimeMilliseconds());
         }

         return CommandInput.Result.INTERFACE;
      } else {
         CommandInput.Result result = PkjQueueBuild.click(this.input, this.placement.getTileX(), this.placement.getTileY(), this.pkjQueued, this.placement);
         if (result == CommandInput.Result.COMMAND) {
            this.placement.clear();
         }

         return result;
      }
   }

   @NotNull
   private CommandInput.Result clickTarget(@NotNull CommandTarget target, boolean queued) {
      InterfaceMode mode = this.console.getMode();
      Unit unit = (Unit)target.getUnit();
      int mapX = target.getX();
      int mapY = target.getY();
      int order = unit != null ? mode.getUnitTargetOrder() : mode.getGroundTargetOrder();
      SpriteEffect remembered = this.markClick(mapX, mapY, unit, order);
      int fogType = remembered != null ? UnitPicker.getRememberedBuildingType(remembered) : 228;
      Click click = this.input.checkTargetClick(unit, fogType, mapX, mapY);
      if (!click.isSent()) {
         return CommandInput.Result.INTERFACE;
      }

      CommandInput.Result result = this.input.clickTarget(mapX, mapY, unit, fogType, queued);
      if (result == CommandInput.Result.COMMAND && click.getError() == -1) {
         this.acknowledge();
      }

      return result;
   }

   @NotNull
   public CommandInput.Result handleLeftRelease(
      int mapX, int mapY, boolean shift, boolean control, boolean alt, boolean doubleClick, int viewLeft, int viewTop, int viewRight, int viewBottom
   ) throws IOException {
      if (!this.dragging) {
         return CommandInput.Result.IGNORED;
      }

      this.dragging = false;
      this.dragEndX = mapX;
      this.dragEndY = mapY;
      int left = this.getDragLeft();
      int top = this.getDragTop();
      int right = this.getDragRight();
      int bottom = this.getDragBottom();
      int mapHeight = this.console.getView().getMap().getHeight() * 32;
      if (top >= mapHeight) {
         return CommandInput.Result.IGNORED;
      }

      bottom = Math.min(bottom, mapHeight - 1);
      if (right - left <= 4 && bottom - top <= 4) {
         return this.clickSelect(left, top, shift, control, alt, doubleClick, viewLeft, viewTop, viewRight, viewBottom);
      }

      this.picker.collect(left, top, right, bottom, this.candidates);
      List<Unit> chosen = this.createSelectionFilter().filterBox(this.candidates);
      if (!chosen.isEmpty() && chosen.stream().anyMatch(this::isBuilding)) {
         List<Unit> unitsOnly = new ArrayList<>(chosen.size());

         for (Unit candidate : chosen) {
            if (!this.isBuilding(candidate)) {
               unitsOnly.add(candidate);
            }
         }

         chosen = unitsOnly;
      }

      if (chosen.isEmpty()) {
         return CommandInput.Result.IGNORED;
      } else if (shift && this.console.getSelection().getCount() != 0) {
         return this.selectMerged(chosen, alt);
      } else {
         return alt && chosen.size() == 1 && this.recallHistory(chosen.getFirst()) ? CommandInput.Result.COMMAND : this.selectReplacing(chosen, true);
      }
   }

   @NotNull
   private CommandInput.Result clickSelect(
      int mapX, int mapY, boolean shift, boolean control, boolean alt, boolean doubleClick, int viewLeft, int viewTop, int viewRight, int viewBottom
   ) throws IOException {
      Unit unit = this.picker.pickUnit(mapX, mapY);
      if (unit == null) {
         return CommandInput.Result.IGNORED;
      }

      List<Unit> current = this.getSelectedUnits();
      boolean typeSelect = control || doubleClick && current.contains(unit);
      if (!typeSelect) {
         if (shift && !current.isEmpty()) {
            return this.toggleSelection(current, unit);
         } else {
            return alt && this.recallHistory(unit) ? CommandInput.Result.COMMAND : this.selectReplacing(List.of(unit), true);
         }
      } else {
         this.picker.collect(viewLeft, viewTop, viewRight, viewBottom, this.candidates);
         List<Unit> chosen = this.createSelectionFilter().filterType(this.candidates, unit);
         return shift && !current.isEmpty() ? this.selectMerged(chosen, false) : this.selectReplacing(chosen, true);
      }
   }

   @NotNull
   public CommandInput.Result selectFromPanel(@NotNull Unit clicked, @NotNull List<Unit> shown, boolean shift, boolean control, boolean alt) {
      List<Unit> chosen = new ArrayList<>();
      if (shift) {
         for (Unit unit : shown) {
            if (unit != clicked) {
               chosen.add(unit);
            }
         }
      } else if (control) {
         for (Unit unit : shown) {
            if (unit.getUnitId() == clicked.getUnitId() && (this.executesCommands || unit.getOwnerIndex() == clicked.getOwnerIndex())) {
               chosen.add(unit);
            }
         }
      } else {
         chosen.add(clicked);
      }

      if (chosen.isEmpty()) {
         return CommandInput.Result.IGNORED;
      } else {
         return alt && chosen.size() == 1 && this.recallHistory(chosen.getFirst()) ? CommandInput.Result.COMMAND : this.selectReplacing(chosen, false);
      }
   }

   @NotNull
   public CommandInput.Result handleRightClick(int mapX, int mapY, boolean queued) throws IOException {
      if (this.console.getMode().getTargeting().isActive()) {
         this.dispatchPress(PointerButton.RIGHT, mapX, mapY, queued);
         this.placement.clear();
         return CommandInput.Result.INTERFACE;
      } else {
         return this.dispatchPress(PointerButton.RIGHT, mapX, mapY, queued) ? this.pressResult : CommandInput.Result.IGNORED;
      }
   }

   @NotNull
   private CommandInput.Result rightClick(@NotNull CommandTarget target, boolean queued) {
      Unit unit = (Unit)target.getUnit();
      int mapX = target.getX();
      int mapY = target.getY();
      SpriteEffect remembered = this.markClick(mapX, mapY, unit, -1);
      int fogType = remembered != null ? UnitPicker.getRememberedBuildingType(remembered) : 228;
      CommandInput.Result result = this.input.rightClick(mapX, mapY, unit, fogType, queued);
      if (result == CommandInput.Result.COMMAND && this.input.checkRightClick(unit)) {
         this.acknowledge();
      }

      return result;
   }

   @NotNull
   public CommandInput.Result handleMinimapRightClick(int mapX, int mapY, boolean queued) {
      Unit first = this.console.getSelection().getActiveUnit();
      if (this.executesCommands && first != null && first.getOwnerIndex() == this.console.getPlayer() && !this.console.isLocalSelection()) {
         CommandInput.Result result = this.input.rightClick(mapX, mapY, null, 228, queued);
         if (result == CommandInput.Result.COMMAND) {
            this.acknowledge();
            this.addMarker(mapX, mapY, null, null, -1);
         }

         return result;
      } else {
         return CommandInput.Result.IGNORED;
      }
   }

   @NotNull
   public CommandInput.Result handleMinimapTarget(int mapX, int mapY, boolean queued) {
      int order = this.console.getMode().getGroundTargetOrder();
      Click click = this.input.checkTargetClick(null, 228, mapX, mapY);
      if (!click.isSent()) {
         return CommandInput.Result.INTERFACE;
      }

      CommandInput.Result result = this.input.clickTarget(mapX, mapY, null, 228, queued);
      this.addMarker(mapX, mapY, null, null, order);
      if (result == CommandInput.Result.COMMAND && click.getError() == -1) {
         this.acknowledge();
      }

      return result;
   }

   @NotNull
   public CommandInput.Result handleMinimapPing(int mapX, int mapY) {
      if (!this.executesCommands) {
         return CommandInput.Result.IGNORED;
      }

      byte[] payload = ReplayCommandCodecs.encode(ReplayCommandCodecs.MINIMAP_PING, new ReplayPositionCommand(mapX, mapY));
      this.sink.submit(this.console.getPlayer(), 88, payload);
      return CommandInput.Result.COMMAND;
   }

   @NotNull
   public CommandInput.Result handleControlGroupKey(int group, boolean control, boolean shift, boolean alt, long now) {
      Objects.checkIndex(group, 10);
      int operation = control ? 0 : (shift ? 2 : 1);
      if (!this.executesCommands) {
         return this.handleLocalControlGroupKey(group, operation);
      }

      if (operation != 1) {
         this.lastRecalledGroup = -1;
         if (this.console.getSelection().getCount() != 0 && !this.console.isLocalSelection()) {
            this.console.followSynchronizedSelection();
            this.sink.submit(this.console.getPlayer(), 19, ReplayCommandCodecs.encode(ReplayCommandCodecs.HOTKEY, new ReplayHotkeyCommand(operation, group)));
            return CommandInput.Result.COMMAND;
         } else {
            return CommandInput.Result.IGNORED;
         }
      } else {
         if (alt) {
            this.centerOnGroup(group);
         }

         return this.recallGroup(group, now);
      }
   }

   @NotNull
   private CommandInput.Result recallGroup(int group, long now) {
      List<Unit> units = this.getGroupUnits(group, false);
      this.cancelMode();
      if (!units.isEmpty() && this.responses != null) {
         this.responses.respondToSelection(units);
      }

      if (units.isEmpty()) {
         this.console.followSynchronizedSelection();
      } else {
         this.console.showPendingSelection(units.toArray(new Unit[0]));
      }

      this.sink.submit(this.console.getPlayer(), 19, ReplayCommandCodecs.encode(ReplayCommandCodecs.HOTKEY, new ReplayHotkeyCommand(1, group)));
      if (group == this.lastRecalledGroup && now - this.lastRecallTime < 500L) {
         this.centerOnGroup(group);
         this.lastRecalledGroup = -1;
      } else {
         this.lastRecalledGroup = group;
         this.lastRecallTime = now;
      }

      return CommandInput.Result.COMMAND;
   }

   private void centerOnGroup(int group) {
      ViewJumps jumps = this.viewJumps;
      List<Unit> units = this.getGroupUnits(group, true);
      if (jumps != null && !units.isEmpty()) {
         int sumX = 0;
         int sumY = 0;

         for (Unit unit : units) {
            sumX += unit.getPositionX();
            sumY += unit.getPositionY();
         }

         jumps.centerOn(sumX / units.size(), sumY / units.size());
      }
   }

   private boolean recallHistory(@NotNull Unit unit) {
      ScrGameView view = this.console.getView();
      UnitSelection selections = view.getSelection();
      UnitPool pool = view.getUnitSystem().getUnitPool();
      int player = this.console.getPlayer();
      if (this.executesCommands && selections != null && pool != null && player >= 0 && player < 12) {
         int best = -1;
         int bestStamp = 0;

         for (int record = 7; record >= 0; record--) {
            for (int position = 0; position < 48; position++) {
               int handle = selections.getHistoryHandle(player, record, position);
               int stamp = selections.getHistoryTimestamp(player, record);
               if (handle != 0 && pool.resolveHandle(handle) == unit && stamp > bestStamp) {
                  best = record;
                  bestStamp = stamp;
               }
            }
         }

         if (best == -1) {
            return false;
         }

         this.recallGroup(10 + best, UiClockUtils.getHostTimeMilliseconds());
         return true;
      } else {
         return false;
      }
   }

   public boolean centerOnActiveUnit() {
      Unit active = this.console.getSelection().getActiveUnit();
      Sprite sprite = active != null ? active.getSpriteOrNull() : null;
      ViewJumps jumps = this.viewJumps;
      if (sprite != null && jumps != null) {
         jumps.centerOn(sprite.getX(), sprite.getY());
         return true;
      } else {
         return false;
      }
   }

   @NotNull
   private CommandInput.Result handleLocalControlGroupKey(int group, int operation) {
      InterfaceSelection selection = this.console.getSelection();
      List<Unit> units = new ArrayList<>();
      if (operation == 2) {
         Unit[] groupUnits = this.localGroups[group];
         if (groupUnits != null) {
            units.addAll(this.getLiveUnits(groupUnits));
         }
      }

      if (operation == 1) {
         Unit[] groupUnits = this.localGroups[group];
         if (groupUnits == null) {
            return CommandInput.Result.IGNORED;
         }

         List<Unit> live = this.getLiveUnits(groupUnits);
         if (live.isEmpty()) {
            return CommandInput.Result.IGNORED;
         }

         this.console.showLocalSelection(live.toArray(new Unit[0]));
         return CommandInput.Result.INTERFACE;
      } else {
         for (int slot = 0; slot < selection.getCount() && units.size() < 48; slot++) {
            Unit unit = selection.getUnit(slot);
            if (unit != null && !units.contains(unit)) {
               units.add(unit);
            }
         }

         if (units.isEmpty()) {
            return CommandInput.Result.IGNORED;
         }

         this.localGroups[group] = units.toArray(new Unit[0]);
         return CommandInput.Result.INTERFACE;
      }
   }

   @NotNull
   public CommandInput.Result selectAllArmy() {
      UnitPool pool = this.console.getView().getUnitSystem().getUnitPool();
      if (pool == null) {
         return CommandInput.Result.IGNORED;
      }

      ScrUnitTypeView unitTypes = this.console.getView().requireGameData().getUnitTypes();
      int owner = this.console.getPlayer();
      List<Unit> chosen = new ArrayList<>();

      for (int index = pool.getFirstOwnerIndex(owner); index != 0 && chosen.size() < 48; index = pool.getNextOwnerIndex(index)) {
         Unit unit = pool.getUnit(index);
         if (!unit.isDestroyed() && (unit.getStatus() & 65) == 1) {
            int type = unit.getUnitId();
            if (!UnitQueries.isBuilding(unitTypes, type)
               && (unitTypes.getFlags(type) & 8) == 0
               && unitTypes.getBaseType(type) != 35
               && unitTypes.getBaseType(type) != 36
               && UnitPicker.canBeSelected(unit)) {
               chosen.add(unit);
            }
         }
      }

      return chosen.isEmpty() ? CommandInput.Result.IGNORED : this.selectReplacing(chosen, true);
   }

   public void expireMarkers(int currentFrame, int lifetime) {
      this.markers.removeIf(marker -> currentFrame - marker.getFrame() >= (marker.isFlash() ? 32 : lifetime) || currentFrame < marker.getFrame());
   }

   @NotNull
   public CommandInput.Result selectLarva() {
      ScrGameView view = this.console.getView();
      Unit active = this.console.getSelection().getActiveUnit();
      UnitSpatialIndex index = view.getUnitSystem().getUnitSpatialIndex();
      UnitPool pool = view.getUnitSystem().getUnitPool();
      if (active != null && index != null && pool != null) {
         int activeMapX = active.getPositionX();
         int activeMapY = active.getPositionY();
         List<Unit> larvae = new ArrayList<>();

         for (int poolIndex : index.findAllInRectangleUnexpanded(activeMapX - 128, activeMapY - 128, activeMapX + 128, activeMapY + 128)) {
            Unit candidate = pool.getUnit(poolIndex);
            Sprite sprite = candidate.getSpriteOrNull();
            if (candidate.getUnitId() == 35 && candidate.getParentUnit() == active && sprite != null && (sprite.getFlags() & 32) == 0) {
               larvae.add(candidate);
               if (larvae.size() == 48) {
                  break;
               }
            }
         }

         if (larvae.isEmpty()) {
            return CommandInput.Result.IGNORED;
         }

         BooleanSupplier alt = this.altKey;
         return larvae.size() == 1 && alt != null && alt.getAsBoolean() && this.recallHistory(larvae.getFirst())
            ? CommandInput.Result.COMMAND
            : this.selectReplacing(larvae, true);
      } else {
         return CommandInput.Result.IGNORED;
      }
   }

   @Override
   public void removeUnit(@NotNull Unit unit) {
      this.console.removeUnit(unit);
   }

   @Override
   public void addHatchedUnit(@NotNull Unit egg, @NotNull Unit second) {
      if (this.executesCommands) {
         List<Unit> current = this.getSelectedUnits();
         if (current.contains(egg) && current.size() < 48) {
            List<Unit> chosen = new ArrayList<>(current);
            chosen.add(second);
            if (egg.getOwnerIndex() != this.console.getPlayer()) {
               this.console.showLocalSelection(chosen.toArray(new Unit[0]));
            } else {
               UnitPool pool = this.console.getView().getUnitSystem().getUnitPool();
               if (pool == null) {
                  this.console.showLocalSelection(chosen.toArray(new Unit[0]));
               } else {
                  this.sendSelection(100, List.of(second), pool);
                  this.console.showLocalSelection(chosen.toArray(new Unit[0]));
               }
            }
         }
      }
   }

   private boolean isBuilding(@NotNull Unit unit) {
      return UnitQueries.isBuilding(this.console.getView().requireGameData().getUnitTypes(), unit.getUnitId());
   }

   @NotNull
   private CommandInput.Result toggleSelection(@NotNull List<Unit> current, @NotNull Unit unit) {
      if (current.contains(unit)) {
         if (!this.executesCommands) {
            List<Unit> remaining = new ArrayList<>(current);
            remaining.remove(unit);
            this.console.showLocalSelection(remaining.toArray(new Unit[0]));
            return CommandInput.Result.INTERFACE;
         } else {
            return this.submitSelection(101, List.of(unit));
         }
      } else {
         ScrSelectionRules rules = this.createSelectionRules();
         if (current.size() < 48 && rules.canJoinMultipleSelection(unit) && rules.canJoinMultipleSelection(current.getFirst())) {
            List<Unit> merged = new ArrayList<>(current);
            merged.add(unit);
            return this.selectAdding(merged, List.of(unit));
         } else {
            return CommandInput.Result.IGNORED;
         }
      }
   }

   @NotNull
   private ScrSelectionRules createSelectionRules() {
      return new ScrSelectionRules(
         this.console.getView(), this.console.getPlayer(), !this.executesCommands, this.console.getView().getLocalVision().getComparisonMask()
      );
   }

   @NotNull
   private SelectionFilter<Unit> createSelectionFilter() {
      return new SelectionFilter(48, this.createSelectionRules());
   }

   @NotNull
   private CommandInput.Result selectMerged(@NotNull List<Unit> chosen, boolean alt) {
      List<Unit> current = this.getSelectedUnits();
      List<Unit> merged = this.createSelectionFilter().merge(current, chosen);
      if (alt && merged.size() == 1 && this.recallHistory(merged.getFirst())) {
         return CommandInput.Result.COMMAND;
      }

      List<Unit> added = new ArrayList<>();

      for (Unit unit : merged) {
         if (!current.contains(unit)) {
            added.add(unit);
         }
      }

      return this.selectAdding(merged, added);
   }

   @NotNull
   private CommandInput.Result selectAdding(@NotNull List<Unit> merged, @NotNull List<Unit> added) {
      if (!this.executesCommands) {
         this.console.showLocalSelection(merged.toArray(new Unit[0]));
         return CommandInput.Result.INTERFACE;
      }

      if (!added.isEmpty() && this.responses != null) {
         this.responses.respondToSelectionClick();
      }

      CommandInput.Result result = added.isEmpty() ? CommandInput.Result.INTERFACE : this.submitSelection(100, added);
      if (this.responses != null) {
         this.responses.respondToSelection(merged);
      }

      return result;
   }

   @NotNull
   private CommandInput.Result selectReplacing(@NotNull List<Unit> chosen, boolean sound) {
      if (!this.executesCommands) {
         this.console.showLocalSelection(chosen.toArray(new Unit[0]));
         return CommandInput.Result.INTERFACE;
      }

      if (sound && this.responses != null) {
         this.responses.respondToSelectionClick();
      }

      Unit first = chosen.getFirst();
      UnitPool pool = this.console.getView().getUnitSystem().getUnitPool();
      if (first.getOwnerIndex() == this.console.getPlayer() && pool != null) {
         CommandInput.Result result = this.submitSelection(99, chosen);
         if (sound && this.responses != null) {
            this.responses.respondToSelection(chosen);
         }

         if (sound && chosen.size() == 1) {
            this.showRally(first);
         }

         return result;
      } else {
         this.console.showLocalSelection(first);
         if (sound && this.responses != null) {
            this.responses.respondToSelection(List.of(first));
         }

         if (pool == null) {
            return CommandInput.Result.INTERFACE;
         }

         this.sendSelection(99, List.of(first), pool);
         return CommandInput.Result.COMMAND;
      }
   }

   private void showRally(@NotNull Unit unit) {
      if (unit.getOwnerIndex() == this.console.getPlayer() && this.console.getView().requireGameData().getUnitTypes().isRallyProducer(unit.getUnitId())) {
         int rallyMapX = unit.getRallyPositionX();
         int rallyMapY = unit.getRallyPositionY();
         if ((rallyMapX != 0 || rallyMapY != 0) && (rallyMapX != unit.getPositionX() || rallyMapY != unit.getPositionY())) {
            this.markClick(rallyMapX, rallyMapY, null, -1);
         }
      }
   }

   @NotNull
   private CommandInput.Result submitSelection(int opcode, @NotNull List<Unit> units) {
      UnitPool pool = this.console.getView().getUnitSystem().getUnitPool();
      if (pool == null) {
         return CommandInput.Result.IGNORED;
      }

      List<Unit> shown = opcode == 99 ? new ArrayList<>() : this.getSelectedUnits();
      if (opcode == 101) {
         shown.removeAll(units);
      } else {
         for (Unit unit : units) {
            if (!shown.contains(unit) && shown.size() < 48) {
               shown.add(unit);
            }
         }
      }

      this.console.showPendingSelection(shown.toArray(new Unit[0]));
      this.sendSelection(opcode, units, pool);
      return CommandInput.Result.COMMAND;
   }

   private void sendSelection(int opcode, @NotNull List<Unit> units, @NotNull UnitPool pool) {
      long[] handles = new long[units.size()];

      for (int index = 0; index < units.size(); index++) {
         handles[index] = Integer.toUnsignedLong(pool.getHandle(units.get(index).getIndex()));
      }
      Operation operation = switch (opcode) {
         case 100 -> Operation.ADD;
         case 101 -> Operation.REMOVE;
         default -> Operation.REPLACE;
      };

      ReplayCommandCodec<ReplaySelectionCommand> codec = switch (opcode) {
         case 100 -> ReplayCommandCodecs.SELECT_ADD_121;
         case 101 -> ReplayCommandCodecs.SELECT_REMOVE_121;
         default -> ReplayCommandCodecs.SELECT_121;
      };
      byte[] payload = ReplayCommandCodecs.encode(codec, ReplaySelectionCommand.create(operation, 4, handles));
      this.sink.submit(this.console.getPlayer(), opcode, payload);
   }

   @Nullable
   private SpriteEffect markClick(int mapX, int mapY, @Nullable Unit target, int order) {
      SpriteEffect remembered = this.picker.pickRememberedBuilding(mapX, mapY);
      Sprite flashed = remembered != null ? remembered.getSprite() : (target != null ? target.getSpriteOrNull() : null);
      if (flashed != null) {
         flashed.setFlashTimer(31);
      }

      this.addMarker(mapX, mapY, remembered == null ? target : null, remembered, order);
      return remembered;
   }

   private void addMarker(int mapX, int mapY, @Nullable Unit target, @Nullable SpriteEffect remembered, int order) {
      WorldInterface.MarkerKind kind;
      if (target != null) {
         kind = this.classify(target.getOwnerIndex());
      } else if (remembered != null) {
         kind = this.classify(remembered.getSprite().getOwner());
      } else {
         kind = WorldInterface.MarkerKind.GROUND;
      }

      if (this.markers.size() >= 8) {
         this.markers.removeFirst();
      }

      this.markers.add(new WorldInterface.ClickMarker(mapX, mapY, target, remembered, kind, order, this.console.getView().getCurrentFrame()));
   }

   @NotNull
   private WorldInterface.MarkerKind classify(int owner) {
      int player = this.console.getPlayer();
      if (owner == player) {
         return WorldInterface.MarkerKind.OWN;
      }

      if (owner >= 8) {
         return WorldInterface.MarkerKind.ALLY;
      }

      ScrGameView view = this.console.getView();
      PlayerRelations relations = view.getPlayerTable().getPlayerRelations();
      return relations != null && relations.getAlliance(player, owner) != 0 ? WorldInterface.MarkerKind.ALLY : WorldInterface.MarkerKind.ENEMY;
   }

   @NotNull
   private WorldInterface.Cursor computeCursor() {
      if (this.dragging) {
         return WorldInterface.Cursor.DRAG;
      } else {
         boolean targeting = this.console.getMode().isTargeting();
         if (this.scrollDirection >= 0 && !targeting) {
            return WorldInterface.Cursor.SCROLL;
         } else {
            Unit unit = this.hoveredUnit;
            if (unit == null) {
               return targeting ? WorldInterface.Cursor.TARGET_NONE : WorldInterface.Cursor.ARROW;
            } else {
               int player = this.console.getPlayer();
               int owner = unit.getOwnerIndex();
               if (owner == 11) {
                  return targeting ? WorldInterface.Cursor.TARGET_NEUTRAL : WorldInterface.Cursor.MAGNIFIER_NEUTRAL;
               } else {
                  PlayerRelations relations = this.console.getView().getPlayerTable().getPlayerRelations();
                  boolean friendly = !this.executesCommands
                     || owner == player
                     || player < 12 && owner < 12 && relations != null && relations.getAlliance(player, owner) != 0;
                  if (friendly) {
                     return targeting ? WorldInterface.Cursor.TARGET_OWN : WorldInterface.Cursor.MAGNIFIER_OWN;
                  } else {
                     return targeting ? WorldInterface.Cursor.TARGET_ENEMY : WorldInterface.Cursor.MAGNIFIER_ENEMY;
                  }
               }
            }
         }
      }
   }

   public static final class ClickMarker {
      private final int mapX;
      private final int mapY;
      @Nullable
      private final Unit target;
      @Nullable
      private final SpriteEffect remembered;
      @NotNull
      private final WorldInterface.MarkerKind kind;
      private final int order;
      private final int frame;

      private ClickMarker(
         int mapX, int mapY, @Nullable Unit target, @Nullable SpriteEffect remembered, @NotNull WorldInterface.MarkerKind kind, int order, int frame
      ) {
         this.mapX = mapX;
         this.mapY = mapY;
         this.target = target;
         this.remembered = remembered;
         this.kind = kind;
         this.order = order;
         this.frame = frame;
      }

      public int getX() {
         return this.mapX;
      }

      public int getY() {
         return this.mapY;
      }

      @Nullable
      public Unit getTarget() {
         return this.target;
      }

      @Nullable
      public Sprite getRememberedSprite() {
         return this.remembered != null ? this.remembered.getSpriteOrNull() : null;
      }

      public boolean isFlash() {
         return this.target != null || this.remembered != null;
      }

      @NotNull
      public WorldInterface.MarkerKind getKind() {
         return this.kind;
      }

      public int getOrder() {
         return this.order;
      }

      public int getFrame() {
         return this.frame;
      }
   }

   public enum Cursor {
      ARROW,
      MAGNIFIER_OWN,
      MAGNIFIER_NEUTRAL,
      MAGNIFIER_ENEMY,
      TARGET_NONE,
      TARGET_OWN,
      TARGET_NEUTRAL,
      TARGET_ENEMY,
      DRAG,
      SCROLL;
   }

   private final class MapClicks implements TargetHandler, CommandAction {
      public boolean isTargeted() {
         return true;
      }

      public boolean issue(@NotNull CommandTranslator translator, @Nullable CommandTarget target, boolean queued) {
         if (target != null && !WorldInterface.this.console.isLocalSelection()) {
            WorldInterface.this.pressResult = WorldInterface.this.rightClick(target, queued);
            return true;
         } else {
            return false;
         }
      }

      @Override
      public boolean clickTarget(@NotNull CommandTarget target, boolean queued) {
         CommandInput.Result result = WorldInterface.this.clickTarget(target, queued);
         WorldInterface.this.pressResult = result;
         return result == CommandInput.Result.COMMAND;
      }

      @Override
      public boolean clickPlacement(@NotNull CommandTarget target) {
         CommandInput.Result result = WorldInterface.this.clickPlacement(target);
         WorldInterface.this.pressResult = result;
         return result == CommandInput.Result.COMMAND;
      }
   }

   public enum MarkerKind {
      GROUND,
      OWN,
      ALLY,
      ENEMY;
   }

   public interface Responses {
      void respondToSelection(@NotNull List<Unit> selection);

      void respondToOrderAcknowledgement(@NotNull Unit active);

      default void respondToSelectionClick() {
      }
   }
}
