package org.fogofwarlabs.sc4j.scr.client.world;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;
import org.fogofwarlabs.sc4j.engine.resource.graphics.TextureSheet;
import org.fogofwarlabs.sc4j.scr.client.ui.input.PlacementPreview;
import org.fogofwarlabs.sc4j.scr.data.resource.ScrImageAnimation;
import org.fogofwarlabs.sc4j.scr.data.resource.ScrImageSheet;
import org.fogofwarlabs.sc4j.scr.data.type.ScrImageTypeView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrSpriteTypeView;
import org.fogofwarlabs.sc4j.scr.data.type.ScrUnitTypeView;
import org.fogofwarlabs.sc4j.scr.game.player.PlayerColorRows;
import org.fogofwarlabs.sc4j.scr.game.sprite.Sprite;
import org.fogofwarlabs.sc4j.scr.game.sprite.SpriteImage;
import org.fogofwarlabs.sc4j.scr.game.sprite.SpritePool;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitPool;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitQueries;
import org.fogofwarlabs.sc4j.scr.game.unit.UnitTypeTraitsUtils;
import org.fogofwarlabs.sc4j.scr.game.visibility.LocalVision;
import org.fogofwarlabs.sc4j.scr.render.SceneRenderer;
import org.fogofwarlabs.sc4j.scr.render.WorldRenderer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class WorldSceneExtraction {
   private static final int MARKER_IMAGE = 445;
   private static final int ARBITER_ENGINE_GLOW_IMAGE = 132;
   private static final int ARBITER_FIRST_GLOW_OFFSET = 1;
   private static final int ARBITER_LAST_GLOW_OFFSET = 2;
   private static final int MINERAL_FIELD_FIRST = 176;
   private static final int MINERAL_FIELD_LAST = 178;
   private static final int VESPENE_GEYSER = 188;
   private static final int SOLID_CIRCLE_IMAGES = 10;
   private static final int PERCENT_SCALE = 100;
   private static final int BYTE_MASK = 255;
   private static final int WORD_MASK = 65535;
   private static final int INITIAL_FOLIAGE_CAPACITY = 64;
   private static final int FOLIAGE_CAPACITY_GROWTH_FACTOR = 2;
   private static final int PLACEMENT_CENTER_DIVISOR = 2;
   private static final int FOLIAGE_RESOURCE_FIELDS = 4;
   private static final int FOLIAGE_RESOURCE_X = 0;
   private static final int FOLIAGE_RESOURCE_Y = 1;
   private static final int FOLIAGE_RESOURCE_WIDTH = 2;
   private static final int FOLIAGE_RESOURCE_HEIGHT = 3;
   private static final int CLOAK_MODIFIER_OFFSET = 3;
   private static final byte CLOAK_VIEW_NONE = 0;
   private static final byte CLOAK_VIEW_VISIBLE = 1;
   private static final byte CLOAK_VIEW_HIDDEN = 2;
   @NotNull
   private static final IntUnaryOperator REVEALED_TILE_FLAGS = var0 -> 0;
   private final byte @NotNull [] colorRowBytes = new byte[96];
   private int @NotNull [] foliageResources = new int[64];
   private byte @NotNull [] cloakViews = new byte[0];
   @NotNull
   private final SpriteDrawOrder drawOrder = new SpriteDrawOrder();

   static int getViewModifier(int var0, int var1, boolean var2) {
      if (var1 == 1) {
         if (!var2) {
            if (var0 >= 2 && var0 <= 4) {
               return var0 + 3;
            } else {
               return var0 == 0 ? 6 : var0;
            }
         } else {
            return var0 >= 2 && var0 <= 7 ? 0 : var0;
         }
      } else if (var1 != 2) {
         return var0;
      } else if (var2) {
         return var0 != 0 && var0 != 2 && var0 != 4 ? var0 : 3;
      } else {
         return var0 >= 5 && var0 <= 7 ? var0 - 3 : var0;
      }
   }

   private static int getUnitImage(@NotNull ScrGameView var0, int var1) {
      int var2 = var0.requireGameData().getUnitTypes().getFlingyType(var1);
      int var3 = var0.requireGameData().getFlingyTypes().getSprite(var2);
      return var0.requireGameData().getSpriteTypes().getImage(var3);
   }

   private static int getPlayerColor(@NotNull IntUnaryOperator var0, boolean var1, int var2) {
      return var1 && var2 >= 0 && var2 < 12 ? 16 + var2 : var0.applyAsInt(var2);
   }

   public void draw(
      @NotNull SceneRenderer var1,
      @NotNull WorldRenderer var2,
      @NotNull ScrGameView var3,
      @Nullable WorldOverlayState var4,
      @NotNull IntUnaryOperator var5,
      @NotNull Consumer<String> var6
   ) {
      SpritePool var7 = var3.getSpritePool();
      LocalVision var8 = var3.getLocalVision();
      var1.setImageOverlayOffsets(var3.requireGameData()::getImageOverlayOffset);
      PlayerColorRows var9 = var3.getPlayerTable().getPlayerColorRows();
      boolean var10 = var9 != null;
      if (var9 != null) {
         var9.copyUnitRows(this.colorRowBytes);
         var1.setPlayerColorRows(this.colorRowBytes);

         for (int var11 = 0; var11 < 8; var11++) {
            if (var9.hasCustomColor(var11)) {
               var1.setCustomTeamColor(var11, var9.getCustomColor(var11));
            }
         }
      }

      this.drawFoliage(var1, var3, var6);
      if (var7 != null) {
         this.collectCloakViews(var3, var7, var8.getViewMask());
         ScrImageTypeView var40 = var3.requireGameData().getImageTypes();
         boolean var12 = var3.hasPlugins();
         int var13 = Math.floorDiv((int)Math.floor(var2.getCameraY()), 32);
         int var14 = (int)Math.ceil(var2.getViewHeight() / var2.getScale());
         int var15 = this.drawOrder.collect(var7, var13, var14, var3.getMap().getHeight(), var8);

         for (int var16 = 0; var16 < var15; var16++) {
            Sprite var17 = var7.getSprite(this.drawOrder.getPoolIndex(var16));
            int var18 = getPlayerColor(var5, var10, var17.getOwner());
            List var19 = var17.getImages();
            byte var20 = var17.getPoolIndex() < this.cloakViews.length ? this.cloakViews[var17.getPoolIndex()] : 0;
            boolean var21 = (var17.getFlags() & 64) != 0;

            for (int var22 = var19.size() - 1; var22 >= 0; var22--) {
               SpriteImage var23 = (SpriteImage)var19.get(var22);
               if ((var23.getFlags() & 64) == 0) {
                  if (var23.getModifier() == 13) {
                     this.drawSelectionCircle(var1, var17, var23, var6);
                  } else if (var23.getModifier() == 11) {
                     this.drawHealthBar(var1, var3, var17, var23, var6);
                  } else {
                     try {
                        int var24 = var12 ? var3.findImageDrawFunction(var23) : -1;
                        int var25 = getViewModifier(var24 >= 0 ? var24 : var23.getModifier(), var20, var21);
                        int var26 = var12 ? var3.findImageFrame(var23) : -1;
                        int var27 = var26 >= 0 ? var26 : var23.getDrawnFrameIndex();
                        if (var20 != 2 || !var21 || var40.getDrawIfCloaked(var23.getImageTypeId()) != 0) {
                           ScrImageSheet var28 = var12 ? var3.findImageSheet(var23) : null;
                           ScrImageAnimation var29 = var12 && var1.getAssetScale() > 0 ? var3.findImageAnimation(var23) : null;
                           TextureSheet var30 = var29 != null ? var29.findSheet(var1.getAssetScale()) : null;
                           int var31 = var12 && var28 == null && var30 == null ? var3.findImageTypeId(var23) : -1;
                           int var32 = var31 >= 0 ? var31 : var23.getImageTypeId();
                           if (var30 != null
                              ? var27 < var30.getFrameCount()
                              : (var28 != null ? var27 < var28.getFrameCount() : var2.isDrawnFrame(var32, var27))) {
                              int var33 = var17.getX() + var23.getOffsetX();
                              int var34 = var17.getY() + var23.getOffsetY();
                              if (var32 == 132 && var1.isRemastered() && (var23.getOffsetY() == 1 || var23.getOffsetY() == 2)) {
                                 var34 -= var23.getOffsetY();
                              }

                              boolean var35 = (var23.getFlags() & 2) != 0;
                              if ((var23.getFlags() & 4) != 0) {
                                 var34 = var2.getFrozenCenterY(var32, var27, var23.getFrozenMapY());
                              }

                              if (var30 != null) {
                                 var1.drawImageAnimation(var30, var28, var32, var27, var25, var23.getModifierData1(), var18, var33, var34, var35);
                              } else if (var28 != null) {
                                 var1.drawImageSheet(var28, var32, var27, var25, var23.getModifierData1(), var18, var33, var34, var35);
                              } else if (var25 == 15) {
                                 var1.drawUpdateRectangle(var32, var27, var33, var34, var35);
                              } else if (var25 == 9) {
                                 var1.drawRemappedImage(var32, var27, var23.getColorRemappingIndex(), var18, var33, var34, var35);
                              } else if (var25 != 10) {
                                 var1.drawImage(var32, var27, var25, var23.getModifierData1(), var18, var33, var34, var35);
                              } else {
                                 SpriteImage var36 = var17.getMainImage();
                                 int var37 = var36 != null && var36.getModifier() == 12 ? var36.getModifierData1() : -1;
                                 var1.drawShadowImage(var32, var27, var37, var33, var34, var35);
                              }
                           }
                        }
                     } catch (IOException var39) {
                        var6.accept("Runtime image " + var23.getImageTypeId() + ": " + var39.getMessage());
                     }
                  }
               }
            }
         }

         PlacementPreview var45 = var4 != null ? var4.getPlacementPreview() : null;
         if (var45 != null && (var45.getType() >= 0 || !var45.getGhosts().isEmpty())) {
            this.drawPlacement(var1, var3, var45, var4.getViewingPlayer(), getPlayerColor(var5, var10, var4.getViewingPlayer()), var6);
         }
      }

      if (var3.getMap().hasTileFlags()) {
         IntUnaryOperator var41 = var8.isReplayOrObserver() && var8.isRevealed() ? REVEALED_TILE_FLAGS : var3.getMap()::getTileFlags;
         var1.drawFog(var41, var8.getViewMask(), var3.getGameContext().getVisibleFogLevel(), var8.isObserver());
      }

      if (var7 != null && var4 != null) {
         int var42 = var3.getCurrentFrame();

         for (int var43 = 0; var43 < var4.getMarkerCount(); var43++) {
            int var44 = var42 - var4.getMarkerFrame(var43);
            if (var4.getMarkerTarget(var43) == null && var4.getMarkerRememberedSprite(var43) == null && var44 >= 0 && var44 < 5) {
               try {
                  var1.drawImage(445, var44, 0, 0, getPlayerColor(var5, var10, var4.getViewingPlayer()), var4.getMarkerX(var43), var4.getMarkerY(var43), false);
               } catch (IOException var38) {
                  var6.accept("Click marker: " + var38.getMessage());
               }
            }
         }
      }
   }

   private void drawFoliage(@NotNull SceneRenderer var1, @NotNull ScrGameView var2, @NotNull Consumer<String> var3) {
      ScrUnitTypeView var4 = var2.requireGameData().getUnitTypes();
      UnitPool var5 = var2.getUnitSystem().getUnitPool();
      int var6 = 0;
      if (var5 != null) {
         for (int var7 = 1; var7 <= var5.getCapacity(); var7++) {
            if (var5.isAllocated(var7)) {
               Unit var8 = var5.getUnit(var7);
               int var9 = var8.getUnitId();
               if (var9 >= 176 && var9 <= 178 || var9 == 188) {
                  int var10 = (short)var4.getPlacementWidth(var9) / 32;
                  int var11 = (short)var4.getPlacementHeight(var9) / 32;
                  if (this.foliageResources.length < (var6 + 1) * 4) {
                     this.foliageResources = Arrays.copyOf(this.foliageResources, this.foliageResources.length * 2);
                  }

                  int var12 = var6 * 4;
                  int var13 = var8.getPositionX() / 32 - var10 / 2;
                  int var14 = var8.getPositionY() / 32 - var11 / 2;
                  this.foliageResources[var12 + 0] = var13;
                  this.foliageResources[var12 + 1] = var14;
                  this.foliageResources[var12 + 2] = var10;
                  this.foliageResources[var12 + 3] = var11;
                  var6++;
               }
            }
         }
      }

      try {
         var1.drawFoliage(
            var2.getMap(), var2.getGameContext().getGameSeed(), var2.getCurrentFrame(), var2.getMap()::getTileIdentifier, this.foliageResources, var6
         );
      } catch (IOException var15) {
         var3.accept("Foliage: " + var15.getMessage());
      }
   }

   private void drawPlacement(
      @NotNull SceneRenderer var1, @NotNull ScrGameView var2, @NotNull PlacementPreview var3, int var4, int var5, @NotNull Consumer<String> var6
   ) {
      ScrUnitTypeView var7 = var2.requireGameData().getUnitTypes();
      UnitPool var8 = var2.getUnitSystem().getUnitPool();
      var3.prune(var2, var4);
      if (var3.isShowingPsiFields() && var8 != null) {
         for (int var9 = 1; var9 <= var8.getCapacity(); var9++) {
            if (var8.isAllocated(var9)) {
               Unit var10 = var8.getUnit(var9);
               Sprite var11 = var10.getOwnerIndex() == var4 ? var10.getPsiFieldSprite() : null;
               if (var11 != null) {
                  for (int var12 = var11.getImages().size() - 1; var12 >= 0; var12--) {
                     SpriteImage var13 = var11.getImages().get(var12);

                     try {
                        var1.drawImage(
                           var13.getImageTypeId(),
                           var13.getDrawnFrameIndex(),
                           var13.getModifier(),
                           var13.getModifierData1(),
                           var5,
                           var11.getX() + var13.getOffsetX(),
                           var11.getY() + var13.getOffsetY(),
                           (var13.getFlags() & 2) != 0
                        );
                     } catch (IOException var17) {
                        var6.accept("Psi field: " + var17.getMessage());
                     }
                  }
               }
            }
         }
      }

      for (PlacementPreview.Ghost var20 : var3.getGhosts()) {
         int var22 = var20.getType();

         try {
            var1.drawPlacementGhost(
               getUnitImage(var2, var22),
               0,
               8,
               var20.getTileX() * 32 + var7.getPlacementWidth(var22) / 2,
               var20.getTileY() * 32 + var7.getPlacementHeight(var22) / 2
            );
         } catch (IOException var16) {
            var6.accept("Queued placement ghost: " + var16.getMessage());
         }
      }

      if (var3.isVisible()) {
         try {
            int var19 = var3.getType();
            var1.drawPlacementGhost(
               getUnitImage(var2, var19),
               0,
               var5,
               var3.getTileX() * 32 + var7.getPlacementWidth(var19) / 2,
               var3.getTileY() * 32 + var7.getPlacementHeight(var19) / 2
            );
            int var21 = var3.getParentType();
            if (var21 >= 0) {
               var1.drawPlacementGhost(
                  getUnitImage(var2, var21),
                  0,
                  var5,
                  var3.getParentPixelX() + var7.getPlacementWidth(var21) / 2,
                  var3.getParentPixelY() + var7.getPlacementHeight(var21) / 2
               );
            }
         } catch (IOException var15) {
            var6.accept("Placement ghost: " + var15.getMessage());
         }
      }
   }

   private void drawSelectionCircle(@NotNull SceneRenderer var1, @NotNull Sprite var2, @NotNull SpriteImage var3, @NotNull Consumer<String> var4) {
      int var5 = var3.getImageTypeId();
      int var6 = var3.getModifierData1() & 0xFF;
      int var7 = var6 == 0 ? 0 : (var6 == 1 ? 1 : 2);
      int var8 = var2.getX() + var3.getOffsetX();
      int var9 = var2.getY() + var3.getOffsetY();

      try {
         if ((var5 - 561 & 65535) < 10) {
            var1.drawSelectionCircle(var5, var7, var8, var9);
         } else {
            var1.drawRelationImage(var5, var3.getDrawnFrameIndex(), var7, var8, var9, (var3.getFlags() & 2) != 0);
         }
      } catch (IOException var11) {
         var4.accept("Selection circle image " + var5 + ": " + var11.getMessage());
      }
   }

   private void drawHealthBar(
      @NotNull SceneRenderer var1, @NotNull ScrGameView var2, @NotNull Sprite var3, @NotNull SpriteImage var4, @NotNull Consumer<String> var5
   ) {
      UnitPool var6 = var2.getUnitSystem().getUnitPool();
      int var7 = var4.getModifierData1();
      Unit var8 = var6 != null && var7 > 0 && var7 <= var6.getCapacity() ? var6.getUnit(var7) : null;
      if (var8 == null) {
         var5.accept("Image " + var4.getImageTypeId() + " has draw function 11 without a bound unit.");
      } else if ((var8.getStatus() & 67108864) == 0) {
         ScrUnitTypeView var9 = var2.requireGameData().getUnitTypes();
         ScrSpriteTypeView var10 = var2.requireGameData().getSpriteTypes();
         int var11 = var8.getUnitId();
         int var12 = UnitQueries.getHitPointPercent(var9, var8);
         int var13 = -1;
         if (var9.getShieldEnabled(var11) != 0) {
            var13 = (var8.getShieldPoints() >> 8) * 100 / Math.max(var9.getShieldAmount(var11), 1);
         }

         int var14 = -1;
         boolean var15 = (var8.getStatus() & 1073741824) != 0;
         if (UnitTypeTraitsUtils.isSpellcaster(var9, var8)) {
            int var18 = var2.getUnitInitializer().getMaximumEnergy(var8, var9) >> 8;
            var14 = (var8.getEnergy() >> 8) * 100 / Math.max(var18, 1);
         } else if (var15 || var11 == 40) {
            int var16 = var15 ? 1350 : 1800;
            var14 = (var8.getRemainingLifetime() & 65535) * 100 / var16;
         }

         try {
            var1.drawHealthBar(
               var3.getX() + var4.getOffsetX(), var3.getY() + var4.getOffsetY(), var10.getHealthBarWidth(var3.getSpriteTypeId()), var12, var13, var14
            );
         } catch (IOException var17) {
            var5.accept("Health bar: " + var17.getMessage());
         }
      }
   }

   private void collectCloakViews(@NotNull ScrGameView var1, @NotNull SpritePool var2, int var3) {
      if (this.cloakViews.length < var2.getCapacity() + 1) {
         this.cloakViews = new byte[var2.getCapacity() + 1];
      }

      Arrays.fill(this.cloakViews, (byte)0);
      UnitPool var4 = var1.getUnitSystem().getUnitPool();
      if (var4 != null) {
         for (int var5 = 1; var5 <= var4.getCapacity(); var5++) {
            if (var4.isAllocated(var5)) {
               Unit var6 = var4.getUnit(var5);
               if ((var6.getStatus() & 256) != 0) {
                  byte var7 = (byte)((var6.getDetectionFlags() & var3) != 0 ? 1 : 2);
                  Sprite var8 = var6.getSpriteOrNull();
                  if (var8 != null && var8.getPoolIndex() >= 0 && var8.getPoolIndex() < this.cloakViews.length) {
                     this.cloakViews[var8.getPoolIndex()] = var7;
                  }

                  Unit var9 = var6.getSubunit();
                  if (var9 != null) {
                     Sprite var10 = var9.getSpriteOrNull();
                     if (var10 != null && var10.getPoolIndex() >= 0 && var10.getPoolIndex() < this.cloakViews.length) {
                        this.cloakViews[var10.getPoolIndex()] = var7;
                     }
                  }
               }
            }
         }
      }
   }
}
