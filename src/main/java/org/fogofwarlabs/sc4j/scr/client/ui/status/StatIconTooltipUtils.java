package org.fogofwarlabs.sc4j.scr.client.ui.status;

import java.util.Locale;
import org.fogofwarlabs.sc4j.scr.client.ui.status.StatusPanel.Icon;
import org.fogofwarlabs.sc4j.scr.client.ui.text.StatText;
import org.fogofwarlabs.sc4j.scr.client.world.ScrGameView;
import org.fogofwarlabs.sc4j.scr.content.ScrUnitIds;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrWeaponTypeView;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.jetbrains.annotations.NotNull;

public final class StatIconTooltipUtils {
   private static final int DAMAGE_LABEL = 777;
   private static final int ARMOR_LABEL = 778;
   private static final int SHIELDS_LABEL = 779;
   private static final int INTERCEPTORS_NAME = 791;
   private static final int SCARABS_NAME = 792;
   private static final int NUKES_NAME = 793;
   private static final int SPIDER_MINES_NAME = 794;
   private static final int PER_ROCKET = 1301;
   private static final int CHITINOUS_BONUS = 2;
   private static final char COLOR_GREEN = '\u0007';
   private static final char COLOR_DEFAULT = '\u0002';
   @NotNull
   private static final String FORMAT = "%s\n%s %d";
   @NotNull
   private static final String BONUS_FORMAT = "%s\n%s %d+%d";

   @NotNull
   public static String build(@NotNull ScrGameView var0, @NotNull StatText var1, @NotNull Unit var2, @NotNull Icon var3) {
      int var4 = var3.getSubject();

      return switch (var3.getKind()) {
         case 0 -> buildWeapon(var0, var1, var2, var4, var1.getString(var0, var0.requireGameData().getWeaponTypes().getLabel(var4)));
         case 1 -> {
            ScrUnitTypeView var5 = var0.requireGameData().getUnitTypes();
            int var6 = var5.getArmor(var2.getUnitId());
            String var7 = sizeName(var5.getSizeClass(var2.getUnitId()));
            String var8 = var1.getString(var0, var0.requireGameData().getUpgradeTypes().getLabel(var4));
            if (!var7.isEmpty()) {
               var8 = var8 + "（" + var7 + "）";
            }

            yield formatBonus(var8, var1.getString(var0, 778), var6, getArmorBonus(var0, var2));
         }
         case 2 -> formatBonus(
            var1.getString(var0, var0.requireGameData().getUpgradeTypes().getLabel(var4)),
            var1.getString(var0, 779),
            0,
            StatusPanel.getUpgradeLevel(var0, var2.getOwnerIndex(), 15)
         );
         case 3 -> {
            switch (ScrUnitIds.orNone(var4)) {
               case 13:
                  yield buildWeapon(var0, var1, var2, 6, var1.getString(var0, 794));
               case 14:
                  yield var1.getString(var0, 793);
               case 73:
                  yield buildWeapon(var0, var1, var2, 79, var1.getString(var0, 791));
               case 85:
                  yield buildWeapon(var0, var1, var2, 82, var1.getString(var0, 792));
               default:
                  yield "";
            }
         }
         default -> "";
      };
   }

   @NotNull
   private static String buildWeapon(@NotNull ScrGameView var0, @NotNull StatText var1, @NotNull Unit var2, int var3, @NotNull String var4) {
      ScrWeaponTypeView var5 = var0.requireGameData().getWeaponTypes();
      int var6 = var5.getDamageFactor(var3);
      int var7 = var5.getDamageAmount(var3) * var6;
      int var8 = var5.getDamageBonus(var3) * StatusPanel.getUpgradeLevel(var0, var2.getOwnerIndex(), var5.getDamageUpgrade(var3)) * var6;
      int var9 = var7 + var8;
      String var10 = formatBonus(var4, var1.getString(var0, 777), var7, var8);
      int var11 = var5.getCooldown(var3);
      if (var11 > 0) {
         var10 = var10 + String.format(Locale.ROOT, "\n攻速 %.2f 秒/次（24fps）", var11 / 24.0);
      }

      String var12 = damageBySize(var9, var5.getDamageType(var3));
      if (!var12.isEmpty()) {
         var10 = var10 + "\n" + var12;
      }

      return var3 == 103 ? var10 + " " + var1.getString(var0, 1301) : var10;
   }

   @NotNull
   private static String damageBySize(int var0, int var1) {
      double var2 = damageAgainst(var0, var1, 1);
      double var4 = damageAgainst(var0, var1, 2);
      double var6 = damageAgainst(var0, var1, 3);
      if (var2 == var4 && var4 == var6) {
         return "";
      }

      double var8 = Math.min(var2, Math.min(var4, var6));
      return "对轻甲 " + coloredDamage(var2, var8) + "  对中甲 " + coloredDamage(var4, var8) + "  对重甲 " + coloredDamage(var6, var8);
   }

   private static double damageAgainst(int var0, int var1, int var2) {
      double var3;
      if (var1 == 1) {
         var3 = var2 == 1 ? 0.5 : (var2 == 2 ? 0.75 : 1.0);
      } else if (var1 == 2) {
         var3 = var2 == 1 ? 1.0 : (var2 == 2 ? 0.5 : 0.25);
      } else {
         var3 = 1.0;
      }

      return Math.max(0.5, var0 * var3);
   }

   @NotNull
   private static String coloredDamage(double var0, double var2) {
      return var0 > var2 ? "\u0007" + formatNumber(var0) + "(+" + formatNumber(var0 - var2) + ")" : formatNumber(var0);
   }

   @NotNull
   private static String formatNumber(double var0) {
      if (var0 == Math.rint(var0)) {
         return Integer.toString((int)var0);
      }

      String var2 = String.format(Locale.ROOT, "%.2f", var0);

      while (var2.endsWith("0")) {
         var2 = var2.substring(0, var2.length() - 1);
      }

      return var2.endsWith(".") ? var2.substring(0, var2.length() - 1) : var2;
   }

   @NotNull
   private static String sizeName(int var0) {
      return switch (var0) {
         case 1 -> "轻甲";
         case 2 -> "中甲";
         case 3 -> "重甲";
         default -> "";
      };
   }

   @NotNull
   private static String formatBonus(@NotNull String var0, @NotNull String var1, int var2, int var3) {
      return var3 != 0 ? String.format(Locale.ROOT, "%s\n%s %d+%d", var0, var1, var2, var3) : String.format(Locale.ROOT, "%s\n%s %d", var0, var1, var2);
   }

   private static int getArmorBonus(@NotNull ScrGameView var0, @NotNull Unit var1) {
      ScrUnitTypeView var2 = var0.requireGameData().getUnitTypes();
      int var3 = var1.getUnitId();
      int var4 = StatusPanel.getUpgradeLevel(var0, var1.getOwnerIndex(), var2.getArmorUpgrade(var3));
      boolean var5 = var3 == 39 || var3 == 48;
      boolean var6 = (var2.getFlags(var3) & 64) != 0;
      if (var5 && (var6 || StatusPanel.getUpgradeLevel(var0, var1.getOwnerIndex(), 52) != 0)) {
         var4 += 2;
      }

      return var4;
   }

   private StatIconTooltipUtils() {
   }
}
