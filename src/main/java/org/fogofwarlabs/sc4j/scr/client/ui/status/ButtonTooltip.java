package org.fogofwarlabs.sc4j.scr.client.ui.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.fogofwarlabs.sc4j.scr.client.ui.command.ButtonAction;
import org.fogofwarlabs.sc4j.scr.client.ui.command.ButtonDefinition;
import org.fogofwarlabs.sc4j.scr.client.ui.input.HotkeyProfile;
import org.fogofwarlabs.sc4j.scr.client.ui.text.StatText;
import org.fogofwarlabs.sc4j.scr.client.world.ScrGameView;
import org.fogofwarlabs.sc4j.scr.content.ScrAddedUnitType.TrainButton;
import org.fogofwarlabs.sc4j.scr.content.ScrAddedUnitType.TrainButton.Text;
import org.fogofwarlabs.sc4j.scr.data.type.ScrTechTypeView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUpgradeTypeView;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ButtonTooltip {
   private static final int DOUBLE_EGG_UNIT_COUNT = 2;
   private static final int PROTOSS_COST_SLOT = 0;
   private static final int TERRAN_COST_SLOT = 1;
   private static final int ZERG_COST_SLOT = 2;
   private static final int MINERAL_ICON = 0;
   private static final int FIRST_GAS_ICON = 1;
   private static final int PROTOSS_ENERGY_ICON = 9;
   private static final int TERRAN_ENERGY_ICON = 8;
   private static final int ZERG_ENERGY_ICON = 7;
   private static final int PROTOSS_SUPPLY_ICON = 6;
   private static final int TERRAN_SUPPLY_ICON = 5;
   private static final int ZERG_SUPPLY_ICON = 4;
   private static final int BUTTON_PREFIX_LENGTH = 2;
   private static final int UNIT_PRODUCTION = 1;
   private static final int UPGRADE = 2;
   private static final int TECHNOLOGY_USE = 3;
   private static final int RESEARCH = 4;
   private static final int MORPH = 5;
   private static final int COST_RACE_COUNT = 3;
   private static final int NEXT_LEVEL_STRING = 795;
   @NotNull
   private final String text;
   @NotNull
   private final List<ButtonTooltip.Cost> costs;

   @Nullable
   public static ButtonTooltip build(
      @NotNull ScrGameView var0,
      @NotNull StatText var1,
      @NotNull HotkeyProfile var2,
      @NotNull ButtonDefinition var3,
      boolean var4,
      int var5,
      @Nullable Unit var6,
      int var7,
      int var8
   ) {
      PkjHoverState.setSiegeHovered(var3.getAction() == ButtonAction.SIEGE || var3.getAction() == ButtonAction.UNSIEGE);
      TrainButton var9 = var3.getAddedButton();
      Text var10 = var9 == null ? null : var9.getText(var1.getLocale());
      String var11 = var9 != null
         ? var9.getHotkey() + var10.getEnabledText()
         : (var3.getEnabledText() != null ? var3.getEnabledText() : var2.getString(var0, var3.getEnabledString()));
      char var12 = var11.length() < 2 ? '\u0000' : var11.charAt(1);
      int var13 = var3.getActionValue();
      if (var4) {
         if (var5 == 0) {
            String var30 = var10 == null ? var3.getDisabledText() : var10.getDisabledText();
            return var30 == null ? null : new ButtonTooltip(withDescription(var30, var3), List.of());
         } else {
            int var29 = var5 + (var12 == 2 ? StatusPanel.getUpgradeLevel(var0, var7, var13) : 0);
            return new ButtonTooltip(withDescription(var1.getString(var0, var29), var3), List.of());
         }
      } else {
         String var14 = var11.length() < 2 ? "" : var11.substring(2);
         ScrUnitTypeView var15 = var0.requireGameData().getUnitTypes();
         ScrUpgradeTypeView var16 = var0.requireGameData().getUpgradeTypes();
         ScrTechTypeView var17 = var0.requireGameData().getTechTypes();
         int var18 = 0;
         int var19 = 0;
         int[] var20 = new int[3];
         int[] var21 = new int[3];
         int var22 = 0;
         switch (var12) {
            case '\u0001':
               var18 = var15.getMineralCost(var13);
               var19 = var15.getGasCost(var13);
               int var23 = var15.getSupplyRequired(var13) * ((var15.getFlags(var13) & 1024) != 0 ? 2 : 1) >> 1;
               int var24 = var15.getGroupFlags(var13);
               int var25 = (var24 & 4) != 0 ? 0 : ((var24 & 2) != 0 ? 1 : ((var24 & 1) != 0 ? 2 : -1));
               if (var25 >= 0) {
                  var21[var25] = var23;
               }
               break;
            case '\u0002':
               int var26 = StatusPanel.getUpgradeLevel(var0, var7, var13);
               var18 = var16.getMineralCost(var13) + var16.getMineralCostFactor(var13) * var26;
               var19 = var16.getGasCost(var13) + var16.getGasCostFactor(var13) * var26;
               if (var16.getMaximumLevel(var13) > 1) {
                  var22 = var26 + 1;
               }
               break;
            case '\u0003':
               if (var6 != null) {
                  int var27 = var15.getGroupFlags(var6.getUnitId());
                  int var28 = (var27 & 1) != 0 ? 2 : ((var27 & 4) != 0 ? 0 : ((var27 & 2) != 0 ? 1 : -1));
                  if (var28 >= 0) {
                     var20[var28] = var17.getEnergyCost(var13);
                  }
               }
               break;
            case '\u0004':
               var18 = var17.getMineralCost(var13);
               var19 = var17.getGasCost(var13);
               break;
            case '\u0005':
               var18 = var15.getMineralCost(var13);
               var19 = var15.getGasCost(var13);
         }

         if (var22 != 0) {
            var14 = String.format(Locale.ROOT, "%s\n%s %d", var14, var1.getString(var0, 795), var22);
         }

         ArrayList var31 = new ArrayList();
         int[] var32 = new int[]{var18, var19, var20[0], var20[1], var20[2], var21[0], var21[1], var21[2]};
         int[] var33 = new int[]{0, 1 + Math.clamp(var8, 0, 2), 9, 8, 7, 6, 5, 4};

         for (int var34 = 0; var34 < var32.length; var34++) {
            if (var32[var34] != 0) {
               var31.add(new ButtonTooltip.Cost(var33[var34], var32[var34]));
            }
         }

         return new ButtonTooltip(withDescription(var14, var3), var31);
      }
   }

   private static String withDescription(@NotNull String var0, @NotNull ButtonDefinition var1) {
      String var2 = PkjDescriptions.forButton(var1);
      return var2 == null ? var0 : var0 + "\n" + var2;
   }

   private ButtonTooltip(@NotNull String var1, @NotNull List<ButtonTooltip.Cost> var2) {
      this.text = var1;
      this.costs = var2;
   }

   @NotNull
   public String getText() {
      return this.text;
   }

   @NotNull
   public List<ButtonTooltip.Cost> getCosts() {
      return this.costs;
   }

   public static final class Cost {
      private final int icon;
      private final int amount;

      Cost(int var1, int var2) {
         this.icon = var1;
         this.amount = var2;
      }

      public int getIcon() {
         return this.icon;
      }

      public int getAmount() {
         return this.amount;
      }
   }
}
