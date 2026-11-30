package org.fogofwarlabs.sc4j.scr.pkj;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.fogofwarlabs.sc4j.base.log.Logger;
import org.fogofwarlabs.sc4j.engine.player.Player;
import org.fogofwarlabs.sc4j.scr.client.ui.input.UnitPicker;
import org.fogofwarlabs.sc4j.scr.client.ui.status.PkjHoverState;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrDrawList;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrGamePlugin;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrKeyInput;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrDrawList.Align;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrDrawList.Font;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrDrawList.Space;
import org.fogofwarlabs.sc4j.scr.game.order.UnitSelection;
import org.fogofwarlabs.sc4j.scr.game.presentation.LocalDisplay;
import org.fogofwarlabs.sc4j.scr.game.presentation.LocalSelection;
import org.fogofwarlabs.sc4j.scr.game.production.PkjRally;
import org.fogofwarlabs.sc4j.scr.game.sprite.Sprite;
import org.fogofwarlabs.sc4j.scr.game.state.Game;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitCreationContext;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitPool;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitQueries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PkjIdleWorkerPlugin implements ScrGamePlugin {
   @NotNull
   private static final Logger LOGGER = Logger.of(PkjIdleWorkerPlugin.class);
   private static final int VK_TILDE = 192;
   private static final int VK_F1 = 112;
   private static final int VK_F2 = 113;
   private static final int PLAYER_SLOTS = 8;
   private static final int MAX_ARMY_SELECTION = 48;
   private static final int RESOURCE_RADIUS = 384;
   private static final long ZERG_RALLY_HINT_COOLDOWN_MILLIS = 300000L;
   private static final int STATUS_BAR_WIDTH = 40;
   private static final int STATUS_BAR_HEIGHT = 6;
   private static final int STATUS_BAR_DURATION = 131;
   @NotNull
   private final Game game;
   @NotNull
   private final ScrDrawList drawList = new ScrDrawList();
   private int lastIndex = -1;
   private int lastBaseIndex = -1;
   private long lastTankLog;
   private long lastZergRallyHintAt;
   private int scanFrame = -1;
   @NotNull
   private final List<Unit> frameUnits = new ArrayList<>();
   @NotNull
   private final Set<Integer> visited = new HashSet<>();
   private boolean tipsShown;

   public PkjIdleWorkerPlugin(@NotNull Game var1) {
      this.game = var1;
      LOGGER.info("PKJ IDLE WORKER: plugin created", new Object[0]);
   }

   @Override
   public boolean onKeyInput(@NotNull ScrKeyInput var1) {
      if (!var1.isPressed()) {
         return false;
      }

      int var2 = var1.getVirtualKey();
      if (var2 != 192 && var2 != 112 && var2 != 113) {
         return false;
      }

      LOGGER.info("PKJ KEY: " + var2, new Object[0]);

      try {
         if (var2 == 113) {
            this.selectAllArmy();
         } else {
            this.selectNextIdleWorker();
         }
      } catch (RuntimeException var4) {
         LOGGER.info("PKJ IDLE WORKER: failed: " + var4, new Object[0]);
      }

      return true;
   }

   @Override
   public void onFramePlayed(int var1) {
      if (!this.tipsShown) {
         this.tipsShown = true;
         this.showStartupTips();
      }
   }

   private void showStartupTips() {
      try {
         byte[] var1 = "操作提示\n~ 或 F1：切换闲置工人\nF2：选中全部军队\n鼠标滚轮：缩放镜头\nShift+右键：虫族基地设置兵种集结点".getBytes(StandardCharsets.UTF_8);
         this.game.getInterfaceLink().getMessageLines().writeGameMessage(var1, 15000);
         LOGGER.info("PKJ IDLE WORKER: startup tips shown", new Object[0]);
      } catch (RuntimeException var2) {
         LOGGER.info("PKJ IDLE WORKER: startup tips unavailable: " + var2, new Object[0]);
      }
   }

   private void showZergRallyHint() {
      int var1 = this.localPlayer();
      if (var1 >= 0) {
         LocalSelection var2 = this.game.getInterfaceLink().getLocalSelection();
         UnitPool var3 = this.game.getUnitSystem().requireUnitPool();
         int var4 = 0;

         for (int var5 = 0; var5 < 48; var5++) {
            int var6 = var2.getSelectedPoolIndex(var5);
            if (var6 > 0) {
               Unit var7 = var3.getUnit(var6);
               if (var7 != null && !var7.isDestroyed() && var7.getOwnerIndex() == var1) {
                  int var8 = var7.getUnitId();
                  if (var8 == 131 || var8 == 132 || var8 == 133) {
                     var4++;
                  }
               }
            }
         }

         if (var4 == 1) {
            long var10 = System.currentTimeMillis();
            if (var10 - this.lastZergRallyHintAt >= 300000L) {
               this.lastZergRallyHintAt = var10;

               try {
                  byte[] var11 = "Shift+右键：设置虫族军事单位集结点".getBytes(StandardCharsets.UTF_8);
                  this.game.getInterfaceLink().getMessageLines().writeGameMessage(var11, 6000);
                  LOGGER.info("PKJ ZERG RALLY HINT: shown", new Object[0]);
               } catch (RuntimeException var9) {
                  LOGGER.info("PKJ ZERG RALLY HINT: unavailable: " + var9, new Object[0]);
               }
            }
         }
      }
   }

   private void selectNextIdleWorker() {
      UnitPool var1 = this.game.getUnitSystem().requireUnitPool();
      UnitSelection var2 = this.game.requireSelection();
      int var3 = var2.getLocalPlayerIndex();
      if (var3 < 0 || var3 >= 8) {
         UnitCreationContext var4 = this.game.getUnitSystem().getUnitCreationContext();
         if (var4 != null) {
            var3 = var4.getLocalPlayer();
         }
      }

      int var12 = var1.getCapacity();
      LOGGER.info("PKJ IDLE WORKER: local=" + var3 + ", capacity=" + var12, new Object[0]);
      if (var3 >= 0 && var3 < 8 && var12 > 0) {
         ArrayList var5 = new ArrayList();
         HashSet var6 = new HashSet();

         for (int var7 = 1; var7 < var12; var7++) {
            Unit var8 = var1.getUnit(var7);
            if (this.isIdleWorker(var8, var3)) {
               var5.add(var8);
               var6.add(var7);
            }
         }

         LOGGER.info("PKJ IDLE WORKER: idle " + var5.size() + ", visited " + this.visited.size(), new Object[0]);
         if (var5.isEmpty()) {
            this.visited.clear();
            this.lastIndex = -1;
         } else {
            this.visited.retainAll(var6);
            Unit var13 = this.findNextUnvisited(var1, var3, var12);
            if (var13 == null) {
               this.visited.clear();
               var13 = this.findNextUnvisited(var1, var3, var12);
            }

            if (var13 != null) {
               int var14 = var13.getIndex();
               Sprite var9 = var13.getSpriteOrNull();
               if (var9 != null) {
                  LocalSelection var10 = this.game.getInterfaceLink().getLocalSelection();
                  if (!this.selectLikeClick(var10, var13)) {
                     for (int var11 = 0; var11 < 48; var11++) {
                        var10.setSelectedPoolIndexRaw(var11, var11 == 0 ? var14 : 0);
                     }
                  }

                  this.playSelectionSound(var10, var13);
                  this.game.getInterfaceLink().getLocalView().centerScreen(var9.getX(), var9.getY());
                  this.visited.add(var14);
                  this.lastIndex = var14;
                  LOGGER.info(
                     "PKJ IDLE WORKER: selected unit "
                        + var13.getUnitId()
                        + " at "
                        + var9.getX()
                        + ","
                        + var9.getY()
                        + " (idle "
                        + var5.size()
                        + ", visited "
                        + this.visited.size()
                        + ")",
                     new Object[0]
                  );
               }
            }
         }
      }
   }

   @Nullable
   private Unit findNextUnvisited(@NotNull UnitPool var1, int var2, int var3) {
      int var4 = this.lastIndex < 0 ? 0 : this.lastIndex;

      for (int var5 = 1; var5 <= var3; var5++) {
         int var6 = Math.floorMod(var4 + var5, var3);
         if (var6 != 0) {
            Unit var7 = var1.getUnit(var6);
            if (!this.visited.contains(var6) && this.isIdleWorker(var7, var2)) {
               return var7;
            }
         }
      }

      return null;
   }

   private void selectAllArmy() {
      int var1 = this.localPlayer();
      if (var1 >= 0 && var1 < 8) {
         UnitPool var2 = this.game.getUnitSystem().requireUnitPool();
         ScrUnitTypeView var3 = this.game.requireGameData().getUnitTypes();
         ArrayList var4 = new ArrayList();

         for (int var5 = var2.getFirstOwnerIndex(var1); var5 != 0 && var4.size() < 48; var5 = var2.getNextOwnerIndex(var5)) {
            Unit var6 = var2.getUnit(var5);
            if (!var6.isDestroyed() && (var6.getStatus() & 65) == 1) {
               int var7 = var6.getUnitId();
               int var8 = var3.getFlags(var7);
               if (!UnitQueries.isBuilding(var3, var7) && (var8 & 8) == 0 && (var8 & 16) == 0) {
                  int var9 = var3.getBaseType(var7);
                  if (var9 != 35 && var9 != 36 && UnitPicker.canBeSelected(var6)) {
                     var4.add(var6);
                  }
               }
            }
         }

         if (var4.isEmpty()) {
            LOGGER.info("PKJ F2: no army units", new Object[0]);
         } else {
            LocalSelection var10 = this.game.getInterfaceLink().getLocalSelection();
            if (this.selectLikeClick(var10, var4)) {
               this.playSelectionSound(var10, var4);
            }

            LOGGER.info("PKJ F2: selected " + var4.size() + " army units", new Object[0]);
         }
      }
   }

   private boolean selectLikeClick(@NotNull LocalSelection var1, @NotNull Unit var2) {
      return this.selectLikeClick(var1, List.of(var2));
   }

   private boolean selectLikeClick(@NotNull LocalSelection var1, @NotNull List<Unit> var2) {
      try {
         Method var3 = var1.getClass().getDeclaredMethod("submitSelection", int.class, List.class);
         var3.setAccessible(true);
         var3.invoke(var1, 99, var2);
         LOGGER.info("PKJ SELECTION: command sent for " + var2.size() + " units", new Object[0]);
         return true;
      } catch (ReflectiveOperationException | RuntimeException var4) {
         LOGGER.info("PKJ SELECTION: command unavailable: " + var4, new Object[0]);
         return false;
      }
   }

   private void playSelectionSound(@NotNull LocalSelection var1, @NotNull Unit var2) {
      this.playSelectionSound(var1, List.of(var2));
   }

   private void playSelectionSound(@NotNull LocalSelection var1, @NotNull List<Unit> var2) {
      try {
         Field var3 = var1.getClass().getDeclaredField("responses");
         var3.setAccessible(true);
         Object var4 = var3.get(var1);
         if (var4 == null) {
            return;
         }

         Class var5 = Class.forName("org.fogofwarlabs.sc4j.scr.client.ui.input.WorldInterface$Responses");
         Method var6 = var5.getMethod("respondToSelection", List.class);
         var6.invoke(var4, var2);
         LOGGER.info("PKJ SELECTION: sound requested for " + var2.size() + " units", new Object[0]);
      } catch (ReflectiveOperationException | RuntimeException var7) {
         LOGGER.info("PKJ SELECTION: sound unavailable: " + var7.getMessage(), new Object[0]);
      }
   }

   @Nullable
   @Override
   public ScrDrawList findDrawList() {
      this.drawList.clear();

      try {
         this.showZergRallyHint();
         this.frameUnits();
         this.drawBaseSaturation();
         this.drawRallyLines();
         this.drawTankRanges();
         this.drawStatusCountdowns();
      } catch (RuntimeException var2) {
      }

      return this.drawList;
   }

   private int localPlayer() {
      int var1 = this.game.requireSelection().getLocalPlayerIndex();
      if (var1 < 0 || var1 >= 8) {
         UnitCreationContext var2 = this.game.getUnitSystem().getUnitCreationContext();
         if (var2 != null) {
            var1 = var2.getLocalPlayer();
         }
      }

      return var1;
   }

   private boolean isResourceBase(int var1) {
      return var1 == 106 || var1 == 154 || var1 == 131 || var1 == 132 || var1 == 133;
   }

   @Nullable
   private Unit findResourceBase(@NotNull UnitPool var1, int var2, int var3) {
      for (int var4 = 1; var4 < var2; var4++) {
         Unit var5 = var1.getUnit(var4);
         if (!var5.isDestroyed() && var5.getOwnerIndex() == var3 && this.isResourceBase(var5.getUnitId())) {
            return var5;
         }
      }

      return null;
   }

   @NotNull
   private List<Unit> frameUnits() {
      int var1 = this.game.getCurrentFrame();
      if (var1 == this.scanFrame) {
         return this.frameUnits;
      }

      this.scanFrame = var1;
      this.frameUnits.clear();
      UnitPool var2 = this.game.getUnitSystem().requireUnitPool();

      for (int var3 = 1; var3 < var2.getCapacity(); var3++) {
         Unit var4 = var2.getUnit(var3);
         if (!var4.isDestroyed()) {
            this.frameUnits.add(var4);
         }
      }

      return this.frameUnits;
   }

   private void drawBaseSaturation() {
      UnitPool var1 = this.game.getUnitSystem().requireUnitPool();
      int var2 = var1.getCapacity();
      int var3 = this.localPlayer();
      if (var3 >= 0 && var3 < 8 && var2 > 0) {
         LocalSelection var4 = this.game.getInterfaceLink().getLocalSelection();
         int var5 = var4.getSelectedPoolIndex(0);
         Unit var6 = null;
         if (var5 > 0 && var5 < var2) {
            Unit var7 = var1.getUnit(var5);
            if (var7 != null && !var7.isDestroyed() && var7.getOwnerIndex() == var3 && this.isResourceBase(var7.getUnitId())) {
               var6 = var7;
               this.lastBaseIndex = var5;
            }
         }

         if (var6 == null && this.lastBaseIndex > 0 && this.lastBaseIndex < var2) {
            Unit var20 = var1.getUnit(this.lastBaseIndex);
            if (var20 != null && !var20.isDestroyed() && var20.getOwnerIndex() == var3 && this.isResourceBase(var20.getUnitId())) {
               var6 = var20;
            } else {
               this.lastBaseIndex = -1;
            }
         }

         if (var6 == null) {
            var6 = this.findResourceBase(var1, var2, var3);
            if (var6 != null) {
               this.lastBaseIndex = var6.getIndex();
            }
         }

         if (var6 != null) {
            ScrUnitTypeView var21 = this.game.requireGameData().getUnitTypes();
            int var8 = var3;
            int var9 = 0;
            int var10 = 0;
            int var11 = 0;
            int var12 = 0;
            int var13 = 0;

            for (Unit var15 : this.frameUnits) {
               int var16 = var15.getUnitId();
               if (var21.isMineralField(var16)) {
                  if (this.isNear(var6, var15)) {
                     var9++;
                  }
               } else if (var16 == 188) {
                  if (this.isNear(var6, var15)) {
                     var10++;
                  }
               } else if (var21.isGasStructure(var16)) {
                  if (this.isNear(var6, var15)) {
                     var11++;
                  }
               } else if (var15.getOwnerIndex() == var8 && (var21.getFlags(var16) & 8) != 0) {
                  Unit var17 = var15.getGatherTarget();
                  if (var17 == null) {
                     var17 = var15.getTargetResourceUnit();
                  }

                  if (var17 == null) {
                     var17 = var15.getOrderTargetUnit();
                  }

                  if (var17 != null && this.isNear(var6, var17)) {
                     int var18 = var17.getUnitId();
                     if (var21.isMineralField(var18)) {
                        var12++;
                     } else if (var21.isGasStructure(var18) || var18 == 188) {
                        var13++;
                     }
                  }
               }
            }

            int var22 = Math.max(var10, var11);
            int var23 = var9 * 2;
            int var24 = var22 * 3;
            if (var23 != 0 || var24 != 0) {
               LocalDisplay var25 = this.game.getInterfaceLink().getLocalDisplay();
               float var26 = var25.getInterfaceWidth() / 2.0F;
               float var19 = var25.getInterfaceHeight() - 126.0F;
               this.drawList.drawText(Space.SCREEN, "矿 " + var12 + "/" + var23, var26 - 8.0F, var19, Font.MEDIUM, Align.RIGHT, -10761985);
               this.drawList.drawText(Space.SCREEN, "气 " + var13 + "/" + var24, var26 + 8.0F, var19, Font.MEDIUM, Align.LEFT, -10682486);
            }
         }
      }
   }

   private boolean isNear(@NotNull Unit var1, @NotNull Unit var2) {
      Sprite var3 = var1.getSpriteOrNull();
      Sprite var4 = var2.getSpriteOrNull();
      if (var3 != null && var4 != null) {
         long var5 = (long)var3.getX() - var4.getX();
         long var7 = (long)var3.getY() - var4.getY();
         return var5 * var5 + var7 * var7 <= 147456L;
      } else {
         return false;
      }
   }

   private void drawRallyLines() {
      LocalSelection var1 = this.game.getInterfaceLink().getLocalSelection();
      UnitPool var2 = this.game.getUnitSystem().requireUnitPool();
      ScrUnitTypeView var3 = this.game.requireGameData().getUnitTypes();
      int var4 = var2.getCapacity();
      int var5 = this.localPlayer();

      for (int var6 = 0; var6 < 48; var6++) {
         int var7 = var1.getSelectedPoolIndex(var6);
         if (var7 > 0 && var7 < var4) {
            Unit var8 = var2.getUnit(var7);
            if (!var8.isDestroyed() && (var5 < 0 || var8.getOwnerIndex() == var5) && var3.isRallyProducer(var8.getUnitId())) {
               Sprite var9 = var8.getSpriteOrNull();
               if (var9 != null) {
                  boolean var10 = this.isResourceBase(var8.getUnitId());
                  int var11 = var8.getRallyPositionX();
                  int var12 = var8.getRallyPositionY();
                  if (var11 != 0) {
                     this.drawDashedLine(var9.getX(), var9.getY(), var11, var12, 2.0F, var10 ? -1 : -12192);
                  }

                  PkjRally.ArmyRally var13 = PkjRally.getArmy(this.game, var8);
                  if (var13 != null && var13.getPositionX() != 0) {
                     this.drawDashedLine(var9.getX(), var9.getY(), var13.getPositionX(), var13.getPositionY(), 2.0F, -5211579);
                  }
               }
            }
         }
      }
   }

   private void drawDashedLine(float var1, float var2, float var3, float var4, float var5, int var6) {
      float var7 = var3 - var1;
      float var8 = var4 - var2;
      float var9 = (float)Math.sqrt(var7 * var7 + var8 * var8);
      if (!(var9 < 1.0F)) {
         float var10 = var7 / var9;
         float var11 = var8 / var9;
         float var12 = 12.0F;
         float var13 = 8.0F;

         for (float var14 = 0.0F; var14 < var9; var14 += var12 + var13) {
            float var15 = Math.min(var14 + var12, var9);
            this.drawList.drawLine(Space.WORLD, var1 + var10 * var14, var2 + var11 * var14, var1 + var10 * var15, var2 + var11 * var15, var5, var6);
         }
      }
   }

   private void drawTankRanges() {
      LocalSelection var1 = this.game.getInterfaceLink().getLocalSelection();
      UnitPool var2 = this.game.getUnitSystem().requireUnitPool();
      ScrUnitTypeView var3 = this.game.requireGameData().getUnitTypes();
      int var4 = this.localPlayer();
      boolean var5 = PkjHoverState.isSiegeHovered();

      for (int var6 = 0; var6 < 48; var6++) {
         int var7 = var1.getSelectedPoolIndex(var6);
         if (var7 > 0 && var7 < var2.getCapacity()) {
            Unit var8 = var2.getUnit(var7);
            int var9 = var8.getUnitId();
            if (!var8.isDestroyed() && var8.getOwnerIndex() == var4 && (var9 == 5 || var9 == 30)) {
               Sprite var10 = var8.getSpriteOrNull();
               if (var10 != null) {
                  byte var11 = 6;
                  byte var12 = 31;
                  int var13 = this.getGroundRange(var8, var11, var3);
                  int var14 = this.getGroundRange(var8, var12, var3);
                  if (System.currentTimeMillis() - this.lastTankLog > 1000L) {
                     this.lastTankLog = System.currentTimeMillis();
                     LOGGER.info(
                        "PKJ TANK RANGE: type="
                           + var9
                           + " weapon="
                           + var3.getGroundWeapon(var11)
                           + " current="
                           + var13
                           + " siege="
                           + var14
                           + " hover="
                           + var5
                           + " at="
                           + var10.getX()
                           + ","
                           + var10.getY(),
                        new Object[0]
                     );
                  }

                  if (var9 == 30) {
                     this.drawRangeCircle(var10, var14, false, -2130706433);
                  } else if (var5) {
                     this.drawRangeCircle(var10, var13, true, -2130706433);
                     this.drawRangeCircle(var10, var14, false, -2142437496);
                  }
               }
            }
         }
      }
   }

   private int getGroundRange(@NotNull Unit var1, int var2, @NotNull ScrUnitTypeView var3) {
      int var4 = var3.getGroundWeapon(var2);
      return var4 < 0 ? 0 : this.game.getUnitTargeting().getWeaponMaximumRange(var1, var4);
   }

   private void drawRangeCircle(@NotNull Sprite var1, int var2, boolean var3, int var4) {
      if (var2 > 0) {
         if (var3) {
            this.drawList.drawCircle(Space.WORLD, var1.getX(), var1.getY(), var2, 1.0F, var4);
         } else {
            byte var5 = 96;

            for (byte var6 = 0; var6 < var5; var6 += 2) {
               double var7 = (Math.PI * 2) * var6 / var5;
               double var9 = (Math.PI * 2) * (var6 + 1) / var5;
               this.drawList
                  .drawLine(
                     Space.WORLD,
                     var1.getX() + (float)Math.cos(var7) * var2,
                     var1.getY() + (float)Math.sin(var7) * var2,
                     var1.getX() + (float)Math.cos(var9) * var2,
                     var1.getY() + (float)Math.sin(var9) * var2,
                     1.5F,
                     var4
                  );
            }
         }
      }
   }

   private void drawStatusCountdowns() {
      int var1 = this.localPlayer();
      Player var2 = var1 < 0 ? null : this.game.getEngineGame().getPlayer(var1);

      for (Unit var4 : this.frameUnits) {
         if (var4.getOwnerIndex() == var1 || var2 != null && this.game.getEngineGame().getVisibility().isUnitVisible(var2, var4)) {
            int var5 = var4.getStasisTimer();
            int var6 = var4.getLockdownTimer();
            int var7;
            int var8;
            if (var5 > 0) {
               var7 = var5;
               var8 = -11549705;
            } else {
               if (var6 <= 0) {
                  continue;
               }

               var7 = var6;
               var8 = -6381922;
            }

            Sprite var9 = var4.getSpriteOrNull();
            if (var9 != null) {
               float var10 = var9.getX() - 20.0F;
               float var11 = var9.getY() - 40.0F;
               float var12 = 40 * Math.min(var7, 131) / 131;
               this.drawList.fillRectangle(Space.WORLD, var10, var11, 40.0F, 6.0F, -1073741824);
               this.drawList.fillRectangle(Space.WORLD, var10, var11, var12, 6.0F, var8);
               this.drawList.drawRectangle(Space.WORLD, var10, var11, 40.0F, 6.0F, 1.0F, -1);
            }
         }
      }
   }

   private boolean isIdleWorker(@NotNull Unit var1, int var2) {
      if (var1.isDestroyed() || var1.getOwnerIndex() != var2) {
         return false;
      }

      if ((this.game.requireGameData().getUnitTypes().getFlags(var1.getUnitId()) & 8) == 0) {
         return false;
      }

      if ((var1.getStatus() & 1) != 0 && !var1.isGatheringResource()) {
         Sprite var3 = var1.getSpriteOrNull();
         if (var3 == null || (var3.getFlags() & 32) != 0) {
            return false;
         }

         if (var1.getFirstOrder() == null) {
            return true;
         }

         int var4 = var1.getPrimaryOrder();
         return var4 != 1 && var4 != 23 && var4 != 107 && var4 != 2 && var4 != 3
            ? var4 == 6 && this.game.getEngineGame().getMovement().isAtDestination(var1)
            : true;
      } else {
         return false;
      }
   }
}
