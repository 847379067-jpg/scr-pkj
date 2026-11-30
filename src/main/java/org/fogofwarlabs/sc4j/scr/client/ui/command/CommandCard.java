package org.fogofwarlabs.sc4j.scr.client.ui.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import org.fogofwarlabs.sc4j.scr.client.world.ScrGameView;
import org.fogofwarlabs.sc4j.scr.content.ScrAddedUnitType;
import org.fogofwarlabs.sc4j.scr.content.ScrAddedUnitTypes;
import org.fogofwarlabs.sc4j.scr.content.ScrUnits;
import org.fogofwarlabs.sc4j.scr.content.ScrAddedUnitType.ProductionAction;
import org.fogofwarlabs.sc4j.scr.content.ScrAddedUnitType.TrainButton;
import org.fogofwarlabs.sc4j.scr.data.type.ScrOrderTypeView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.presentation.HostButtonSets;
import org.fogofwarlabs.sc4j.scr.game.presentation.HostButtonSets.Button;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class CommandCard {
   public static final int SLOT_COUNT = 9;
   public static final int HIDDEN = 0;
   public static final int ENABLED = 1;
   public static final int DISABLED = 2;
   public static final int UNRESOLVED = 3;
   public static final int UNAVAILABLE_STRING = 762;
   public static final int NO_HIGHLIGHT = 65535;
   private static final int REPLAY_PAUSED_SET = 248;
   private static final int REPLAY_PLAYING_SET = 249;
   private static final int TARGETING_SET = 229;
   private static final int PLACEMENT_SET = 230;
   private static final int GENERIC_SET = 244;
   private static final int WORKER_SET = 245;
   private static final int CLOAK_SET = 246;
   private static final int BURROW_SET = 247;
   private static final boolean MIXED_SELECTION_SET = false;
   private static final int STOP_ICON = 229;
   private static final int WORD_MASK = 65535;
   @NotNull
   private static final ButtonDefinition[] NO_BUTTONS = new ButtonDefinition[0];
   @NotNull
   private final ScrGameView view;
   @NotNull
   private final ButtonConditionEvaluator conditions;
   @NotNull
   private final Map<Button[], ButtonDefinition[]> hostSets;
   private int hostRevision;
   @NotNull
   private final Map<Integer, ButtonDefinition[][]> trainButtonSets;
   @Nullable
   private final ButtonDefinition @NotNull [] slotButtons;
   private final int @NotNull [] slotStates;
   private final int @NotNull [] slotDisabledStrings;
   private final int @NotNull [] shownIcons;
   private final int @NotNull [] pressCancellations;
   private int interfaceSet;
   private int mixedSelectionSet;
   private int displayedSet;
   private int highlightedIcon;
   @Nullable
   private Unit lastActiveUnit;
   private int lastSelectionCount;
   private int lastSelections;

   @NotNull
   private static ButtonDefinition[] convertHostButtons(@NotNull Button[] var0) {
      ButtonDefinition[] var1 = new ButtonDefinition[var0.length];
      int var2 = 0;

      for (int var3 = 0; var3 < var0.length; var3++) {
         Button var4 = var0[var3];
         ButtonCondition var5 = ButtonCondition.ofNativeAddress(var4.getCondition());
         ButtonAction var6 = ButtonAction.ofNativeAddress(var4.getAction());
         if (var5 != null && var6 != null) {
            var1[var2++] = new ButtonDefinition(
               var4.getPosition(),
               var4.getIcon(),
               var5,
               var4.getConditionValue(),
               var6,
               var4.getActionValue(),
               var4.getEnabledString(),
               var4.getDisabledString(),
               var4.getEnabledText(),
               var4.getDisabledText(),
               var3
            );
         }
      }

      return var2 == var1.length ? var1 : Arrays.copyOf(var1, var2);
   }

   public CommandCard(@NotNull ScrGameView var1) {
      this.view = var1;
      this.conditions = new ButtonConditionEvaluator(var1);
      this.hostSets = new IdentityHashMap<>();
      this.hostRevision = 0;
      this.trainButtonSets = new HashMap<>();
      this.slotButtons = new ButtonDefinition[9];
      this.slotStates = new int[9];
      this.slotDisabledStrings = new int[9];
      this.shownIcons = new int[9];
      this.pressCancellations = new int[9];
      this.interfaceSet = 228;
      this.mixedSelectionSet = 228;
      this.displayedSet = 228;
      this.highlightedIcon = 65535;
      this.lastActiveUnit = null;
      this.lastSelectionCount = 0;
      this.lastSelections = 0;
      Arrays.fill(this.shownIcons, -1);
   }

   public int getDisplayedSet() {
      return this.displayedSet;
   }

   public void setDisplayedSet(int var1) {
      this.displayedSet = var1 & 65535;
   }

   public int getHighlightedIcon() {
      return this.highlightedIcon;
   }

   public int getPressCancellations(int var1) {
      return this.pressCancellations[Objects.checkIndex(var1, 9)];
   }

   public int getInterfaceSet() {
      return this.interfaceSet;
   }

   @Nullable
   public ButtonDefinition getButton(int var1) {
      return this.slotButtons[Objects.checkIndex(var1, 9)];
   }

   public int getState(int var1) {
      return this.slotStates[Objects.checkIndex(var1, 9)];
   }

   public int getDisabledString(int var1) {
      return this.slotDisabledStrings[Objects.checkIndex(var1, 9)];
   }

   @NotNull
   private ButtonDefinition[] getButtons(int var1) {
      HostButtonSets var2 = this.view.getGameContext().getHostButtonSets();
      if (!var2.isReplaced()) {
         this.hostSets.clear();
         return this.addTrainButtons(var1, ButtonSetTable.getButtons(var1));
      }

      Button[] var3 = var2.getButtons(var1);
      if (var3 == null) {
         return this.addTrainButtons(var1, NO_BUTTONS);
      }

      if (var2.getRevision() != this.hostRevision) {
         this.hostRevision = var2.getRevision();
         this.hostSets.keySet().removeIf(var1x -> !isHeld(var2, var1x));
      }

      return this.addTrainButtons(var1, this.hostSets.computeIfAbsent(var3, CommandCard::convertHostButtons));
   }

   private static boolean isHeld(@NotNull HostButtonSets var0, @NotNull Button[] var1) {
      for (int var2 = 0; var2 < 250; var2++) {
         if (var0.getButtons(var2) == var1) {
            return true;
         }
      }

      return false;
   }

   public int findTableIndex(int var1, @NotNull ButtonDefinition var2) {
      if (var2.getTableIndex() == -1 && var1 < 250 && !this.view.getGameContext().getHostButtonSets().isReplaced()) {
         ButtonDefinition[] var3 = ButtonSetTable.getButtons(var1);

         for (int var4 = 0; var4 < var3.length; var4++) {
            if (var3[var4] == var2) {
               return var4;
            }
         }

         return -1;
      } else {
         return var2.getTableIndex();
      }
   }

   @NotNull
   private ButtonDefinition[] addTrainButtons(int var1, @NotNull ButtonDefinition[] var2) {
      ScrAddedUnitTypes var3 = this.view.requireGameData().getAddedUnitTypes();
      if (var3.getCount() == 0) {
         return var2;
      }

      ButtonDefinition[][] var4 = this.trainButtonSets.get(var1);
      if (var4 != null && var4[0] == var2) {
         return var4[1];
      }

      ArrayList var5 = new ArrayList<>(Arrays.asList(var2));

      for (ScrAddedUnitType var7 : var3.getTypes()) {
         TrainButton var8 = var7.getTrainButton();
         if (var8 != null && ScrUnits.getNativeId(var8.getProducerType()) == var1) {
            int var9 = var3.getId(var7.getType());
            int var10 = 0;

            while (var10 < var5.size() && ((ButtonDefinition)var5.get(var10)).getPosition() <= var8.getPosition()) {
               var10++;
            }

            ButtonAction var11 = var8.getAction() == ProductionAction.TRAIN ? ButtonAction.TRAIN : ButtonAction.BUILDING_MORPH;
            var5.add(
               var10,
               new ButtonDefinition(
                  var8.getPosition(), this.view.requireGameData().getCommandIcon(var9), ButtonCondition.UNIT_REQUIREMENT, var9, var11, var9, var8
               )
            );
         }
      }

      ButtonDefinition[] var12 = var5.size() == var2.length ? var2 : (ButtonDefinition[]) var5.toArray(new ButtonDefinition[0]);
      this.trainButtonSets.put(var1, new ButtonDefinition[][]{var2, var12});
      return var12;
   }

   private int getConnectedSet(int var1) {
      HostButtonSets var2 = this.view.getGameContext().getHostButtonSets();
      return var2.isReplaced() ? var2.getConnectedSet(var1) : ButtonSetTable.getConnectedSet(var1);
   }

   public void changeButtons(int var1) {
      this.interfaceSet = var1 < 250 ? var1 : 228;
   }

   public void update(@NotNull InterfaceSelection var1, @NotNull CommandCard.Perspective var2, boolean var3, int var4, int var5, boolean var6, boolean var7) {
      boolean var8 = var2 == CommandCard.Perspective.NATIVE_REPLAY;
      Unit var9 = var1.getActiveUnit();
      if (var9 != this.lastActiveUnit || var1.getCount() != this.lastSelectionCount || var1.getSelectionCount() != this.lastSelections) {
         this.lastActiveUnit = var9;
         this.lastSelectionCount = var1.getCount();
         this.lastSelections = var1.getSelectionCount();
         if (this.interfaceSet != 230 && this.interfaceSet != 229) {
            this.interfaceSet = 228;
         }

         this.displayedSet = 228;
      }

      int var10 = this.view.getButtonStates().takeRequestedButtonSet();
      if (var10 != -1) {
         this.changeButtons(var10);
      }

      if (!var8 && (var6 || var7) && var1.getCount() != 0) {
         this.interfaceSet = var6 ? 230 : 229;
      } else if (this.interfaceSet == 230 || this.interfaceSet == 229) {
         this.interfaceSet = 228;
      }

      int var11 = this.interfaceSet;
      if (var8) {
         var11 = var3 ? 248 : 249;
      }

      this.mixedSelectionSet = 228;
      int var12 = var11 != 228 ? var11 : (this.mixedSelectionSet != 228 ? this.mixedSelectionSet : (var9 != null ? var9.getCurrentButtonSet() : 228));
      if (var12 < 250) {
         this.displayedSet = var12;
      }

      this.conditions.setReplayControls(var8, var4, var5);
      this.refreshSlots(var1, var8);

      for (int var13 = 0; var13 < 9; var13++) {
         ButtonDefinition var14 = this.slotButtons[var13];
         int var15 = var14 == null ? -1 : var14.getIcon();
         if (this.shownIcons[var13] != -1 && var15 != this.shownIcons[var13]) {
            this.pressCancellations[var13]++;
         }

         this.shownIcons[var13] = var15;
      }

      this.highlightedIcon = this.computeHighlightedIcon(var9);
   }

   private int computeHighlightedIcon(@Nullable Unit var1) {
      if (var1 == null) {
         return this.highlightedIcon;
      }

      ScrOrderTypeView var2 = this.view.requireGameData().getOrderTypes();
      int var3 = var2.getHighlight(var1.getPrimaryOrder()) & 65535;
      Unit var4 = var1.getSubunit();
      int var5 = var4 == null ? 65535 : var2.getHighlight(var4.getPrimaryOrder()) & 65535;
      if (var3 == 65535 || var5 != 65535 && var3 == 229) {
         var3 = var5;
      }

      for (ButtonDefinition var9 : this.slotButtons) {
         if (var9 != null && var9.getIcon() == var3) {
            return var3;
         }
      }

      return 65535;
   }

   private int computeMixedSelectionSet(@NotNull InterfaceSelection var1, @NotNull Unit var2) {
      if (var1.getCount() <= 1) {
         return 228;
      }

      ScrUnitTypeView var3 = this.view.requireGameData().getUnitTypes();
      int var4 = var2.getCurrentButtonSet();
      int var5 = 228;
      int var6 = 0;
      int var7 = 0;
      int var8 = 0;
      boolean var9 = false;

      for (int var10 = 0; var10 < 48; var10++) {
         Unit var11 = var1.getUnit(var10);
         if (var11 != null) {
            int var12 = var11.getCurrentButtonSet();
            int var13 = var3.getFlags(var11.getUnitId());
            if ((var13 & 8) != 0) {
               var6++;
            }

            if ((var13 & 512) != 0) {
               var7++;
            }

            if ((var11.getStatus() & 4) == 0 && (var3.getGroupFlags(var11.getUnitId()) & 1) != 0) {
               var8++;
            }

            if (this.view.getUnitQueries().isBurrowable(var11)) {
               var9 = true;
            }

            if (var12 != var4 && var12 < 250 && var4 < 250 && this.getButtons(var12) != this.getButtons(var4) && this.getConnectedSet(var12) != var4) {
               if (this.getConnectedSet(var4) == var12) {
                  var4 = var12;
                  var5 = var12;
               } else {
                  var5 = 244;
               }
            }
         }
      }

      int var14 = var1.getCount();
      if (var14 == var6) {
         return switch (var2.getUnitId()) {
            case 7 -> 7;
            case 41 -> 41;
            case 64 -> 64;
            default -> var4;
         };
      } else if (var5 == 228) {
         return var5;
      } else if (var14 == var7) {
         return 246;
      } else {
         return var9 && var14 == var8 ? 247 : var5;
      }
   }

   private void refreshSlots(@NotNull InterfaceSelection var1, boolean var2) {
      Arrays.fill(this.slotButtons, null);
      Arrays.fill(this.slotStates, 0);
      Arrays.fill(this.slotDisabledStrings, 0);
      if (this.displayedSet < 250) {
         Unit var3 = var1.getActiveUnit();
         if ((var2 || var3 != null) && (var2 || var3.getOwnerIndex() == var1.getPlayer())) {
            ButtonDefinition[] var4 = this.getButtons(this.displayedSet);
            int var5 = 0;

            for (int var6 = 1; var6 <= 9; var6++) {
               int var7 = 0;
               boolean var8 = false;

               while (var5 < var4.length) {
                  try {
                     var7 = this.conditions.evaluate(var4[var5], var1);
                  } catch (UnsupportedOperationException var11) {
                     var8 = true;
                     var7 = 1;
                  }

                  if (var7 != 0) {
                     break;
                  }

                  var5++;
               }

               if (var5 < var4.length && var6 >= var4[var5].getPosition()) {
                  int var9 = var6 - 1;
                  this.slotButtons[var9] = var4[var5];
                  if (var8) {
                     this.slotStates[var9] = 3;
                  } else if (var7 < 0) {
                     this.slotStates[var9] = 2;
                     boolean var10 = this.conditions.getRequirements().getFailureCode() == 21;
                     this.slotDisabledStrings[var9] = var10 ? 762 : (var4[var5].getDisabledText() != null ? 0 : var4[var5].getDisabledString());
                  } else {
                     this.slotStates[var9] = 1;
                  }

                  var5++;
               }
            }
         }
      }
   }

   public enum Perspective {
      PLAYER,
      NATIVE_REPLAY;
   }
}
