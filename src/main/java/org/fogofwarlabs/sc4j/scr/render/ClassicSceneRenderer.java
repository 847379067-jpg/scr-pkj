package org.fogofwarlabs.sc4j.scr.render;

import java.io.IOException;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import org.fogofwarlabs.sc4j.base.exception.Exceptions;
import org.fogofwarlabs.sc4j.scr.data.format.image.AnimFile.Entry;
import org.fogofwarlabs.sc4j.scr.data.resource.ScrImageSheet;
import org.fogofwarlabs.sc4j.scr.data.resource.ScrResourceProvider;
import org.fogofwarlabs.sc4j.scr.render.HealthBarLayout.RectangleSink;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ClassicSceneRenderer implements SceneRenderer, AutoCloseable {
   private static final float PLACEMENT_GHOST_OPACITY = 0.2F;
   private static final float LUMINANCE_RED = 0.30196077F;
   private static final float LUMINANCE_GREEN = 0.5921569F;
   private static final float LUMINANCE_BLUE = 0.10980392F;
   private static final float HALLUCINATION_RED = 0.75F;
   private static final float HALLUCINATION_GREEN = 1.125F;
   private static final float HALLUCINATION_BLUE = 2.65F;
   private static final int RECTANGLE_LEFT = 0;
   private static final int RECTANGLE_TOP = 1;
   private static final int RECTANGLE_WIDTH = 2;
   private static final int RECTANGLE_HEIGHT = 3;
   private static final int OUTLINE_ROWS = 2;
   private static final int WARP_TEXTURE_FRAME_MASK = 65535;
   private static final int BYTE_MASK = 255;
   private static final int KEY_FRAME_SHIFT = 16;
   private static final int KEY_RELATION_SHIFT = 32;
   private static final int KEY_FLIP_SHIFT = 34;
   @NotNull
   private final WorldRenderer renderer;
   @NotNull
   private final ScrResourceProvider resources;
   private final int tileset;
   @NotNull
   private final OverlayPass overlay;
   @Nullable
   private OverlayAssets overlayAssets;
   @NotNull
   private final FrameTextureCache relationTextures;
   @NotNull
   private final FrameTextureCache bakedTextures;
   @NotNull
   private final HealthBarLayout barLayout;
   @NotNull
   private final RectangleSink barSink;
   private float barLeft;
   private float barTop;
   private boolean closed;

   private static long createTextureKey(int var0, int var1, int var2, boolean var3) {
      return var0 | (long)var1 << 16 | (long)var2 << 32 | (var3 ? 17179869184L : 0L);
   }

   public ClassicSceneRenderer(@NotNull WorldRenderer var1, @NotNull ScrResourceProvider var2, int var3) {
      this.renderer = var1;
      this.resources = var2;
      this.tileset = var3;
      this.overlay = new OverlayPass(var1);
      this.overlayAssets = null;
      this.relationTextures = new FrameTextureCache();
      this.bakedTextures = new FrameTextureCache();
      this.barLayout = new HealthBarLayout();
      this.barSink = (var1x, var2x, var3x, var4, var5) -> this.overlay
         .fillRectangle(
            this.barLeft + var1x,
            this.barTop + var2x,
            var3x,
            var4,
            this.requireOverlayAssets().getBarColor(var5),
            this.requireOverlayAssets().getBarPaletteIndex(var5)
         );
      this.barLeft = 0.0F;
      this.barTop = 0.0F;
      this.closed = false;
   }

   public boolean isDrawingWith(@NotNull WorldRenderer var1) {
      return this.renderer == var1;
   }

   @Override
   public void setPlayerColorRows(byte @NotNull [] var1) {
      this.overlay.end(false);
      this.renderer.setPlayerColorRows(var1);
   }

   @NotNull
   private OverlayAssets requireOverlayAssets() {
      return this.overlayAssets;
   }

   @NotNull
   private OverlayAssets loadOverlayAssets() throws IOException {
      if (this.overlayAssets == null) {
         this.overlayAssets = OverlayAssets.load(this.resources, this.tileset);
      }

      return this.overlayAssets;
   }

   @Override
   public void drawTerrain(@NotNull IntUnaryOperator var1) throws IOException {
      this.overlay.end(false);
      this.renderer.drawTerrain(var1);
   }

   @Override
   public void drawTerrain(@NotNull IntUnaryOperator var1, @NotNull IntFunction<byte @Nullable []> var2) throws IOException {
      this.overlay.end(false);
      this.renderer.drawTerrain(var1, var2);
   }

   @Override
   public void drawImage(int var1, int var2, int var3, int var4, int var5, int var6, int var7, boolean var8) throws IOException {
      this.overlay.end(false);
      switch (var3) {
         case 0:
         case 1:
         case 14:
            this.drawRemappedImage(var1, var2, 0, var5, var6, var7, var8);
            break;
         case 2:
         case 4:
            this.renderer.drawUnseenCloakingImage(var1, var2, var5, var4 & 0xFF, var6, var7, var8);
            break;
         case 3:
            this.renderer.drawUnseenCloakedImage(var1, var2, var6, var7, var8);
            break;
         case 5:
         case 7:
            this.renderer.drawCloakingImage(var1, var2, var5, var4 & 0xFF, var6, var7, var8);
            break;
         case 6:
            this.renderer.drawCloakedImage(var1, var2, var5, var6, var7, var8);
            break;
         case 8:
            this.renderer.drawDistortionImage(var1, var2, var6, var7, var8);
            break;
         case 9:
            this.drawRemappedImage(var1, var2, 0, var5, var6, var7, var8);
            break;
         case 10:
            this.drawShadowImage(var1, var2, -1, var6, var7, var8);
            break;
         case 11:
         case 13:
         default:
            throw Exceptions.newIOException("Runtime image modifier {0} is not rendered.", new Object[]{var3});
         case 12:
            this.renderer.drawWarpTexture(var1, var2, var4 & 65535, var6, var7, var8);
            break;
         case 15:
            this.drawUpdateRectangle(var1, var2, var6, var7, var8);
            break;
         case 16:
            if (this.renderer.hasBakedRemap(var1)) {
               this.drawBakedImage(var1, var2, true, var6, var7, var8);
            } else {
               this.renderer.drawHallucinatedImage(var1, var2, var5, var6, var7, var8);
            }
            break;
         case 17:
            this.renderer.drawBrightenImage(var1, var2, var4, var6, var7, var8);
      }
   }

   @Override
   public void drawImageSheet(@NotNull ScrImageSheet var1, int var2, int var3, int var4, int var5, int var6, int var7, int var8, boolean var9) throws IOException {
      this.renderer.setImageSheet(var1.getFrame(var3));

      try {
         this.drawImage(var2, 0, var4, var5, var6, var7, var8, var9);
      } finally {
         this.renderer.setImageSheet(null);
      }
   }

   @Override
   public void drawPlacementGhost(int var1, int var2, int var3, int var4, int var5) throws IOException {
      this.overlay.end(false);
      this.renderer.drawTranslucentImage(var1, var2, var3, var4, var5, false, 0.5F);
   }

   @Override
   public void drawRemappedImage(int var1, int var2, int var3, int var4, int var5, int var6, boolean var7) throws IOException {
      this.overlay.end(false);
      if (this.renderer.hasBakedRemap(var1)) {
         this.drawBakedImage(var1, var2, false, var5, var6, var7);
      } else {
         this.renderer.drawImage(var1, var2, var4, var5, var6, var7);
      }
   }

   private void drawBakedImage(int var1, int var2, boolean var3, int var4, int var5, boolean var6) throws IOException {
      ClassicFrame var7 = this.renderer.decodeImageFrame(var1, var2);
      if (var7 != null) {
         Entry var8 = this.renderer.getSdEntry(var1);
         if (var2 >= var8.getFrameCount()) {
            throw Exceptions.newIOException("Image {0} frame {1} is outside its SD anim.", new Object[]{var1, var2});
         }

         int var9 = var8.getFrameWidth(var2);
         int var10 = var8.getFrameHeight(var2);
         if (var9 > 0 && var10 > 0) {
            long var11 = createTextureKey(var1, var2, var3 ? 1 : 0, var6);
            int var13 = this.bakedTextures.getTexture(var11);
            if (var13 == 0) {
               byte[] var14 = this.renderer.decodeSdDiffuse(var1);
               int var15 = var8.getLayerWidth(0);
               byte[] var16 = new byte[var9 * var10 * 4];
               int var17 = var8.getFrameX(var2);
               int var18 = var8.getFrameY(var2);

               for (int var19 = 0; var19 < var10; var19++) {
                  for (int var20 = 0; var20 < var9; var20++) {
                     int var21 = ((var18 + var19) * var15 + var17 + var20) * 4;
                     int var22 = (var19 * var9 + (var6 ? var9 - 1 - var20 : var20)) * 4;
                     float var23 = (var14[var21] & 0xFF) / 255.0F;
                     float var24 = (var14[var21 + 1] & 0xFF) / 255.0F;
                     float var25 = (var14[var21 + 2] & 0xFF) / 255.0F;
                     if (var3) {
                        float var26 = var23 * 0.30196077F + var24 * 0.5921569F + var25 * 0.10980392F;
                        var23 = Math.min(1.0F, 0.75F * var26);
                        var24 = Math.min(1.0F, 1.125F * var26);
                        var25 = Math.min(1.0F, 2.65F * var26);
                     }

                     var16[var22] = (byte)Math.round(var23 * 255.0F);
                     var16[var22 + 1] = (byte)Math.round(var24 * 255.0F);
                     var16[var22 + 2] = (byte)Math.round(var25 * 255.0F);
                     var16[var22 + 3] = var14[var21 + 3];
                  }
               }

               var13 = OverlayPass.uploadRgba(var16, var9, var10);
               this.bakedTextures.putTexture(var11, var13);
            }

            int var27 = var7.getWidth();
            int var28 = var8.getFrameXOffset(var2);
            float var29 = var4 - (var6 ? var27 - var27 / 2 : var27 / 2);
            float var30 = var29 + (var6 ? var27 - var28 - var9 : var28);
            float var31 = var5 - var7.getHeight() / 2 + var8.getFrameYOffset(var2);
            this.overlay.begin(false);
            this.overlay.drawTexture(var13, var30, var31, var9, var10, -1);
         }
      }
   }

   @Override
   public void drawShadowImage(int var1, int var2, int var3, int var4, int var5, boolean var6) throws IOException {
      this.overlay.end(false);
      float var7 = SceneRenderer.getShadowWarpAlpha(this.renderer.getImageRelationType(var1), var3, this.renderer.getSdEntry(210).getFrameCount());
      this.renderer.drawShadowImage(var1, var2, var4, var5, var6, var7);
   }

   @Override
   public void drawUpdateRectangle(int var1, int var2, int var3, int var4, boolean var5) throws IOException {
      ClassicFrame var6 = this.renderer.decodeImageFrame(var1, var2);
      float[] var7 = var6 == null ? null : SceneRenderer.getFrameRectangle(var6, var3, var4, var5);
      if (var7 != null) {
         float var8 = var7[0];
         float var9 = var7[1];
         float var10 = var7[2];
         float var11 = var7[3];
         this.overlay.begin(false);
         this.overlay.fillRectangle(var8, var9, var10, 1.0F, 1113112, -1);
         this.overlay.fillRectangle(var8, var9 + var11 - 1.0F, var10, 1.0F, 1113112, -1);
         this.overlay.fillRectangle(var8, var9 + 1.0F, 1.0F, var11 - 2.0F, 1113112, -1);
         this.overlay.fillRectangle(var8 + var10 - 1.0F, var9 + 1.0F, 1.0F, var11 - 2.0F, 1113112, -1);
      }
   }

   @Override
   public void drawSelectionCircle(int var1, int var2, int var3, int var4) throws IOException {
      int var5 = var1 - 561;
      if (var5 >= 0 && var5 < 20) {
         this.drawRelationImage(var1, 0, var2, var3, var4, false);
      } else {
         throw Exceptions.newIOException("Invalid selection circle {0}", new Object[]{var1});
      }
   }

   @Override
   public void drawRelationImage(int var1, int var2, int var3, int var4, int var5, boolean var6) throws IOException {
      if (var3 >= 0 && var3 <= 2) {
         ClassicFrame var7 = this.renderer.decodeImageFrame(var1, var2);
         if (var7 != null) {
            OverlayAssets var8 = this.loadOverlayAssets();
            int var9 = var7.getWidth();
            int var10 = var7.getHeight();
            long var11 = createTextureKey(var1, var2, var3, var6);
            int var13 = this.relationTextures.getTexture(var11);
            if (var13 == 0) {
               int var14 = var8.getRelationColor(var3);
               byte[] var15 = var7.getCoverage();
               byte[] var16 = new byte[var9 * var10 * 4];

               for (int var17 = 0; var17 < var10; var17++) {
                  for (int var18 = 0; var18 < var9; var18++) {
                     if (var15[var17 * var9 + var18] != 0) {
                        int var19 = (var17 * var9 + (var6 ? var9 - 1 - var18 : var18)) * 4;
                        var16[var19] = (byte)(var14 >>> 16);
                        var16[var19 + 1] = (byte)(var14 >>> 8);
                        var16[var19 + 2] = (byte)var14;
                        var16[var19 + 3] = -1;
                     }
                  }
               }

               var13 = OverlayPass.uploadRgba(var16, var9, var10);
               this.relationTextures.putTexture(var11, var13);
            }

            float var20 = var4 - (var6 ? var9 - var9 / 2 : var9 / 2);
            float var21 = var5 - var10 / 2;
            this.overlay.begin(false);
            this.overlay.drawTexture(var13, var20, var21, var9, var10, var8.getRelationPaletteIndex(var3));
         }
      } else {
         throw Exceptions.newIOException("Invalid relation {0}", new Object[]{var3});
      }
   }

   @Override
   public void drawHealthBar(int var1, int var2, int var3, int var4, int var5, int var6) throws IOException {
      this.loadOverlayAssets();
      this.barLayout.configure(var3, var4, var5, var6);
      this.barLeft = var1 - this.barLayout.getWidth() / 2;
      this.barTop = var2 - this.barLayout.getHeight() / 2;
      this.overlay.begin(false);
      this.barLayout.emit(this.barSink);
   }

   @Override
   public void drawFog(@NotNull IntUnaryOperator var1, int var2, int var3, boolean var4) {
      this.overlay.begin(false);
      this.overlay.drawFog(var1, this.renderer.getMapWidth(), this.renderer.getMapHeight(), var2, var3, var4);
   }

   @Override
   public void finishScene() {
      this.overlay.end(false);
   }

   @Override
   public void close() {
      if (!this.closed) {
         this.closed = true;
         this.bakedTextures.deleteTextures();
         this.relationTextures.deleteTextures();
         this.overlay.close();
      }
   }
}
