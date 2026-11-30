package org.fogofwarlabs.sc4j.scr.render.hd;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SequencedMap;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import org.fogofwarlabs.sc4j.base.exception.Exceptions;
import org.fogofwarlabs.sc4j.base.exception.IgnoreException;
import org.fogofwarlabs.sc4j.base.exception.IgnoreException.Callback;
import org.fogofwarlabs.sc4j.base.log.Logger;
import org.fogofwarlabs.sc4j.engine.client.render.GraphicsDevice;
import org.fogofwarlabs.sc4j.engine.client.render.ShaderProgram;
import org.fogofwarlabs.sc4j.engine.resource.graphics.SpriteFrame;
import org.fogofwarlabs.sc4j.engine.resource.graphics.SpriteSheet;
import org.fogofwarlabs.sc4j.engine.resource.graphics.TextureSheet;
import org.fogofwarlabs.sc4j.scr.data.format.image.AnimFile;
import org.fogofwarlabs.sc4j.scr.data.format.image.AnimLights;
import org.fogofwarlabs.sc4j.scr.data.format.image.DdsFile;
import org.fogofwarlabs.sc4j.scr.data.format.image.DdsGrpFile;
import org.fogofwarlabs.sc4j.scr.data.format.image.AnimFile.Entry;
import org.fogofwarlabs.sc4j.scr.data.format.terrain.TerrainTileset;
import org.fogofwarlabs.sc4j.scr.data.resource.ScrImageSheet;
import org.fogofwarlabs.sc4j.scr.render.ClassicFrame;
import org.fogofwarlabs.sc4j.scr.render.HealthBarLayout;
import org.fogofwarlabs.sc4j.scr.render.ImageOverlayOffsets;
import org.fogofwarlabs.sc4j.scr.render.OverlayPass;
import org.fogofwarlabs.sc4j.scr.render.SceneRenderer;
import org.fogofwarlabs.sc4j.scr.render.WorldRenderer;
import org.fogofwarlabs.sc4j.scr.render.HealthBarLayout.RectangleSink;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;

public final class HdSceneRenderer implements SceneRenderer {
   @NotNull
   public static final String[] LIGHTING_DEBUG_VIEWS = new String[]{"off", "lights", "lighting", "albedo", "normals", "ao", "emissive", "amount"};
   static final int FRAME_CANVAS_PLACED = 1;
   @NotNull
   private static final Logger LOGGER = Logger.of(HdSceneRenderer.class);
   @NotNull
   private static final String SHADER_PROGRAM_NAME = "HD renderer";
   private static final int @NotNull [] ATTRIBUTE_SIZES = new int[]{2, 2, 2, 3, 1, 1, 1, 1};
   private static final int VERTEX_FLOATS = 13;
   private static final float @NotNull [] CLEAR_COLOR = new float[]{0.0F, 0.0F, 0.0F, 0.0F};
   private static final float @NotNull [] CLEAR_EFFECT = new float[]{0.0F, 0.0F, 0.0F, 0.0F};
   private static final int MAXIMUM_VERTICES = 24576;
   private static final int VERTEX_RING_BATCHES = 16;
   private static final int ARRAY_LAYERS = 512;
   private static final int SLOT_ARRAY_SHIFT = 16;
   private static final int SLOT_LAYER_MASK = 65535;
   private static final int SCENE_TARGET_COUNT = 2;
   private static final int SPRITE_UNIT = 0;
   private static final int TEAM_COLOR_UNIT = 1;
   private static final int TILE_UNIT = 2;
   private static final int FIRST_LIGHTING_UNIT = 3;
   private static final int MASK_UNIT = 7;
   private static final long UPLOAD_BUDGET_NANOSECONDS = 3000000L;
   private static final long NANOSECONDS_PER_MILLISECOND = 1000000L;
   private static final boolean STATISTICS = Boolean.getBoolean("sc4j.hdStatistics");
   private static final int STATISTICS_INTERVAL = 600;
   private static final int MODE_TILE = 0;
   private static final int MODE_SPRITE = 1;
   private static final int MODE_PART_SOLID = 2;
   private static final int MODE_SHADOW = 3;
   private static final int MODE_CLOAKED = 4;
   private static final int MODE_WARPED = 5;
   private static final int MODE_EDGE = 7;
   private static final int MODE_MAPPED = 8;
   private static final int MODE_BRIGHTEN = 9;
   private static final int MODE_SOLID = 10;
   private static final int MODE_TINT = 12;
   private static final int MODE_GHOST = 13;
   private static final int MODE_TRANSLUCENT = 14;
   private static final int MODE_STACKED_SHADOW = 15;
   private static final int MODE_TILE_EFFECT = 16;
   private static final int MODE_TILE_LAND = 17;
   private static final int MODE_EDGE_EFFECT = 18;
   private static final int MODE_COUNT = 19;
   private static final int TILES_ALL = 0;
   private static final int TILES_UNMASKED = 1;
   private static final int TILES_MASKED = 2;
   private static final int TILES_CREEP = 3;
   private static final float STACKED_SHADOW_ALPHA = 0.5F;
   private static final int SHEET_PALETTE_SELECTIONS = 28;
   private static final int MAXIMUM_SHEET_FRAMES = 256;
   private static final float VISIBLE_CLOAK_ALPHA = 0.5F;
   private static final float CLOAK_THRESHOLD_DIVISOR = 8.0F;
   private static final int @NotNull [] DEFAULT_LIGHTING_COLORS = new int[]{0, -2147483520, -16777216, 16777215};
   private static final float FRAME_UNIT_SCALE = 4.0F;
   private static final float LIGHT_INTENSITY_DIVISOR = 100.0F;
   @NotNull
   private static final String[] LIGHTING_LAYERS = HdImageLoader.LIGHTING_LAYERS;
   private static final int HALF_SCALE_ANIMATION = 2;
   private static final int HALF_SCALE_COORDINATE_FACTOR = 2;
   private static final int FOLIAGE_RECTANGLE_DIVISOR = 8;
   private static final int FOLIAGE_SCALE_MULTIPLIER = 2;
   private static final int FOLIAGE_DIFFUSE_LAYER = 0;
   private static final int FOLIAGE_SIZE_VALUES = 2;
   private static final int RESOURCE_VALUES = 4;
   private static final int RESOURCE_COLUMN = 0;
   private static final int RESOURCE_ROW = 1;
   private static final int RESOURCE_COLUMNS = 2;
   private static final int RESOURCE_ROWS = 3;
   private static final int RECTANGLE_LEFT = 0;
   private static final int RECTANGLE_TOP = 1;
   private static final int RECTANGLE_WIDTH = 2;
   private static final int RECTANGLE_HEIGHT = 3;
   private static final int OUTLINE_WIDTH = 1;
   private static final int OUTLINE_ROWS = 2;
   private static final int POST_FOG_IMAGE = 0;
   private static final int POST_FOG_FRAME = 1;
   private static final int POST_FOG_MODIFIER = 2;
   private static final int POST_FOG_DATA = 3;
   private static final int POST_FOG_COLOR = 4;
   private static final int POST_FOG_X = 5;
   private static final int POST_FOG_Y = 6;
   private static final int POST_FOG_FLIPPED = 7;
   private static final int BYTE_MASK = 255;
   private static final int WORD_MASK = 65535;
   private static final long DWORD_MASK = 4294967295L;
   private static final int PACKED_OFFSET_Y_SHIFT = 16;
   private static final int ORIGIN_LEFT_SHIFT = 32;
   private static final long NO_PLACEMENT = -1L;
   @NotNull
   private static final String VERTEX_SHADER = "#version 330 core\nlayout(location = 0) in vec2 position;\nlayout(location = 1) in vec2 coordinates;\nlayout(location = 2) in vec2 mapCoordinates;\nlayout(location = 3) in vec3 color;\nlayout(location = 4) in float parameter;\nlayout(location = 5) in float layer;\nlayout(location = 6) in float flip;\nlayout(location = 7) in float lighting;\nuniform vec2 framebufferSize;\nout vec2 texCoord;\nout vec2 mapCoord;\nflat out vec3 teamColor;\nflat out float shaderParameter;\nflat out float textureLayer;\nflat out float flipSign;\nflat out float lightingAmount;\nvoid main() {\n    gl_Position = vec4(position.x * 2.0 / framebufferSize.x - 1.0,\n                       1.0 - position.y * 2.0 / framebufferSize.y, 0.0, 1.0);\n    texCoord = coordinates;\n    mapCoord = mapCoordinates;\n    teamColor = color;\n    shaderParameter = parameter;\n    textureLayer = layer;\n    flipSign = flip;\n    lightingAmount = lighting;\n}\n";
   @NotNull
   private static final String FRAGMENT_SHADER = "#version 330 core\nin vec2 texCoord;\nin vec2 mapCoord;\nflat in vec3 teamColor;\nflat in float shaderParameter;\nflat in float textureLayer;\nflat in float flipSign;\nflat in float lightingAmount;\nuniform sampler2D spriteTex;\nuniform sampler2D teamcolorTex;\nuniform sampler2DArray tileTex;\nuniform sampler2D emissiveTex;\nuniform sampler2D normalTex;\nuniform sampler2D specularTex;\nuniform sampler2D ao_depthTex;\nuniform sampler2DArray maskTex;\nuniform int mode;\nuniform int deferred;\nlayout(location = 0) out vec4 frag_color;\nlayout(location = 1) out vec4 frag_effect;\nlayout(location = 2) out vec4 frag_emissive;\nlayout(location = 3) out vec4 frag_specular;\nlayout(location = 4) out vec4 frag_normal;\nlayout(location = 5) out vec4 frag_ao_d_l;\nconst vec3 BRIGHTNESS = vec3(0.30196078, 0.59215686, 0.10980392);\nvoid shade();\nvoid main() {\n    shade();\n    frag_emissive = vec4(0.0);\n    frag_specular = vec4(0.0);\n    frag_normal = vec4(0.0);\n    frag_ao_d_l = vec4(0.0);\n    if (deferred == 0)\n        return;\n    // Terrain is lit as a flat surface (normal up, AO 1, lighting 1): deferred_blit.glsl applies\n    // ApplyEffect_Shadow only to the lit color, and SC:R shows unit shadows and the directional\n    // lambert (0.92) on terrain.\n    if (mode == 0 || mode == 16 || mode == 17) {\n        frag_normal = vec4(0.5, 0.5, 0.0, 1.0);\n        frag_ao_d_l = vec4(1.0, 0.0, 1.0, 1.0);\n    } else if (mode == 1 || mode == 2 || mode == 14) {\n        float a = frag_color.a;\n        if (a == 0.0) discard;\n        if (a >= 0.1) {\n            frag_specular = vec4(texture(specularTex, texCoord).rgb, a);\n            frag_emissive = vec4(texture(emissiveTex, texCoord).rgb, a);\n            vec4 aoDepth = texture(ao_depthTex, texCoord);\n            vec4 normalSample = texture(normalTex, texCoord);\n            frag_ao_d_l = vec4(aoDepth.g, aoDepth.a, lightingAmount, a);\n            vec3 normal = vec3(normalSample.x, normalSample.a, 0.0) * 2.0 - 1.0;\n            normal.x *= flipSign;\n            frag_normal = vec4((normal.xy + 1.0) / 2.0, 0.0, a);\n        }\n    } else if (mode == 10 || mode == 12 || mode == 13) {\n        frag_ao_d_l = vec4(0.0, 0.0, 0.0, mode == 10 ? 1.0 : frag_effect.a);\n    } else if (mode == 9) {\n        // sprite_brighten_frag DEFERRED (pass 0x25): white into the emissive target at half alpha.\n        frag_emissive = vec4(vec3(1.0), frag_color.a * 0.5);\n    }\n}\nvoid shade() {\n    if (mode == 0) {\n        float waterMask = mapCoord.x > 0.5 ? texture(maskTex, vec3(texCoord, mapCoord.x - 1.0)).r : 0.0;\n        frag_color = vec4(texture(tileTex, vec3(texCoord, textureLayer)).rgb, waterMask);\n        frag_effect = vec4(vec3(0.0), 1.0);\n        return;\n    }\n    if (mode == 17) {\n        // sprite_tile.glsl DRAW_EFFECT=1: the tile into the color and effect targets (opaque tiles keep alpha 1).\n        vec4 tile = vec4(texture(tileTex, vec3(texCoord, textureLayer)).rgb, 1.0);\n        frag_color = tile;\n        frag_effect = tile;\n        return;\n    }\n    if (mode == 16) {\n        // effect_mask.glsl: color target white, effect target the tile color with the water mask in alpha.\n        float waterMask = mapCoord.x > 0.5 ? texture(maskTex, vec3(texCoord, mapCoord.x - 1.0)).r : 0.0;\n        frag_color = vec4(1.0);\n        frag_effect = vec4(texture(tileTex, vec3(texCoord, textureLayer)).rgb, waterMask);\n        return;\n    }\n    vec4 spriteColor = texture(spriteTex, texCoord);\n    if (mode == 7) {\n        if (spriteColor.a == 0.0) discard;\n        frag_color = spriteColor;\n        frag_effect = vec4(vec3(0.0), spriteColor.a);\n    } else if (mode == 18) {\n        // The edge color into both targets; the alpha blend clears the water mask under the edge.\n        if (spriteColor.a == 0.0) discard;\n        frag_color = spriteColor;\n        frag_effect = spriteColor;\n    } else if (mode == 1 || mode == 2 || mode == 14) {\n        if (mode == 2 && dot(BRIGHTNESS, spriteColor.rgb) < shaderParameter) discard;\n        float maskValue = texture(teamcolorTex, texCoord).r;\n        spriteColor.rgb = mix(spriteColor.rgb, spriteColor.rgb * teamColor, maskValue);\n        if (mode == 14)\n            spriteColor.a *= shaderParameter;\n        frag_effect = vec4(vec3(0.0), spriteColor.a);\n        if (mode == 1) {\n            float brightness = dot(spriteColor.rgb, BRIGHTNESS);\n            spriteColor.rgb = mix(spriteColor.rgb, vec3(0.75, 1.125, 2.65) * brightness, shaderParameter);\n        }\n        frag_color = spriteColor;\n    } else if (mode == 3) {\n        // sprite_effect.glsl SPRITE_SHADOW times the multiply alpha.\n        frag_color = vec4(0.0);\n        frag_effect = vec4(0.0, 1.0, 0.0, spriteColor.a * shaderParameter);\n    } else if (mode == 15) {\n        // sprite_solid_frag.glsl: solid color (0, 0, 0, shaderParameter), multiply color alpha 0\n        // (the effect and G-buffer targets are left as they are).\n        if (spriteColor.a == 0.0) discard;\n        frag_color = vec4(0.0, 0.0, 0.0, spriteColor.a * shaderParameter);\n        frag_effect = vec4(0.0);\n    } else if (mode == 4) {\n        frag_color = vec4(0.0);\n        // sprite_effect.glsl: SPRITE_CLOAKED (pass 0x13) writes the brightness; the lit path uses SPRITE_DEFERRED_CLOAK\n        // (pass 0x15, native render commands) with the blue channel 1.\n        frag_effect = deferred == 1 ? vec4(0.0, 0.0, 1.0, spriteColor.a)\n                                    : vec4(vec3(dot(BRIGHTNESS, spriteColor.rgb)), spriteColor.a);\n    } else if (mode == 5) {\n        frag_color = vec4(0.0);\n        frag_effect = vec4(vec3((spriteColor.r + spriteColor.g + spriteColor.b) / 3.0), spriteColor.a);\n    } else if (mode == 10) {\n        frag_color = vec4(teamColor, 1.0);\n        frag_effect = vec4(0.0, 0.0, 0.0, 1.0);\n    } else if (mode == 12) {\n        frag_color = vec4(teamColor, spriteColor.a);\n        frag_effect = vec4(vec3(0.0), spriteColor.a);\n    } else if (mode == 13) {\n        float ghostMask = texture(teamcolorTex, texCoord).r;\n        spriteColor.rgb = mix(spriteColor.rgb, spriteColor.rgb * teamColor, ghostMask);\n        frag_color = vec4(spriteColor.rgb, spriteColor.a * 0.2);\n        frag_effect = vec4(vec3(0.0), spriteColor.a * 0.2);\n    } else if (mode == 8) {\n        frag_color = vec4(texture(teamcolorTex, mapCoord).rgb, spriteColor.a);\n        frag_effect = vec4(vec3(0.0), spriteColor.a);\n    } else {\n        frag_color = vec4(vec3(1.0), spriteColor.a * shaderParameter);\n        frag_effect = vec4(0.0);\n    }\n}\n";
   @NotNull
   private static final String COMPOSITE_FRAGMENT_SHADER = "#version 330 core\nin vec2 texCoord;\nuniform sampler2D spriteTex;\nuniform sampler2D teamcolorTex;\nuniform float spriteWidth;\nlayout(location = 0) out vec4 frag_color;\nlayout(location = 1) out vec4 frag_effect;\nvoid main() {\n    vec4 effect = texture(teamcolorTex, texCoord);\n    float brightness = effect.b;\n    vec2 tc = vec2((brightness + 0.0625) * 8.0 * spriteWidth, texCoord.y);\n    tc.x += texCoord.x;\n    vec4 adjustedEffect = texture(teamcolorTex, tc);\n    float warpOffset = effect.r * spriteWidth * 8.0;\n    vec4 spriteColor;\n    if (effect.b * adjustedEffect.b > 0.0) {\n        tc.x += warpOffset;\n        spriteColor = texture(spriteTex, tc);\n    } else {\n        spriteColor = texture(spriteTex, vec2(texCoord.x + warpOffset, texCoord.y));\n    }\n    frag_color = vec4(spriteColor.rgb * (1.0 - effect.g * 0.5), 1.0);\n    frag_effect = vec4(0.0);\n}\n";
   @NotNull
   private final WorldRenderer world;
   @NotNull
   private final HdRenderAssets assets;
   @NotNull
   private final HdImageSet imageSet;
   private final boolean ownsImageSet;
   private final boolean compressedTextures;
   @NotNull
   private final Runnable imageUploadPreparation;
   private boolean lightingEnabled;
   private int lightingDebugView;
   private boolean smoothTurning;
   private boolean environmentEffects;
   private boolean streaming;
   @Nullable
   private ImageOverlayOffsets imageOverlayOffsets;
   private boolean preloading;
   private int @NotNull [] preloadMegatiles;
   private int preloadMegatile;
   private int megatileCount;
   private int @NotNull [] tileSlots;
   private int @NotNull [] tileWaterFrames;
   private boolean @NotNull [] tileCreep;
   private float @NotNull [] maskedTileRectangles;
   private final float @NotNull [] teamColor;
   private final float @NotNull [] playerTeamColors;
   private boolean foliageLoaded;
   @Nullable
   private HdFoliage foliage;
   @Nullable
   private Object foliageMap;
   private int foliageSeed;
   private int @Nullable [] foliageTextures;
   private float @Nullable [] foliageTextureSizes;
   @Nullable
   private IntUnaryOperator fogTileFlags;
   @NotNull
   private final List<int[]> postFogImages;
   @NotNull
   private final SequencedMap<SpriteSheet, int[]> sheetTextures;
   @Nullable
   private HdImageTextures animationTextures;
   @Nullable
   private ScrImageSheet animationPlacement;
   @NotNull
   private final Map<Integer, Integer> megatileTextures;
   @NotNull
   private final Map<Integer, byte[]> megatilePictures;
   @Nullable
   private IntFunction<byte[]> terrainMegatiles;
   private boolean fogRequested;
   private int fogVisionMask;
   private int fogVisibleLevel;
   private boolean fogObserver;
   private boolean sceneActive;
   private float cameraX;
   private float cameraY;
   private float scale;
   private int batchMode;
   private int batchTexture;
   private int batchSecondTexture;
   private int @Nullable [] batchLayers;
   private float vertexFlip;
   private float vertexLighting;
   private long vertexRingOffset;
   private long drawCalls;
   private final long @NotNull [] modeDrawCalls;
   private long frameCounter;
   @NotNull
   private final ShaderProgram program;
   private final int modeUniform;
   private final int deferredUniform;
   private final int framebufferUniform;
   @NotNull
   private final ShaderProgram compositeProgram;
   private final int compositeFramebufferUniform;
   private final int spriteWidthUniform;
   private final int vertexArray;
   private final int vertexBuffer;
   @Nullable
   private final FloatBuffer vertices;
   private final int blackTexture;
   private final int @Nullable [] defaultLightingTextures;
   @Nullable
   private HdLighting lighting;
   private final int @NotNull [] megatileSlots;
   private final int @Nullable [] megatileArrays;
   private int megatileArrayCount;
   @Nullable
   private final OverlayPass overlay;
   @Nullable
   private final HdTerrainEffect water;
   @NotNull
   private final HealthBarLayout barLayout;
   @NotNull
   private final RectangleSink barSink;
   private int barLeft;
   private int barTop;
   private final int @Nullable [] creepEdgeTextures;
   private int sceneFramebuffer;
   private int sceneColorTexture;
   private int sceneEffectTexture;
   private int sceneWidth;
   private int sceneHeight;
   private boolean closed;

   @NotNull
   private static ShaderProgram compileProgram(@NotNull String var0) {
      ShaderProgram var1 = GraphicsDevice.getCurrent()
         .createShaderProgram(
            "HD renderer",
            "#version 330 core\nlayout(location = 0) in vec2 position;\nlayout(location = 1) in vec2 coordinates;\nlayout(location = 2) in vec2 mapCoordinates;\nlayout(location = 3) in vec3 color;\nlayout(location = 4) in float parameter;\nlayout(location = 5) in float layer;\nlayout(location = 6) in float flip;\nlayout(location = 7) in float lighting;\nuniform vec2 framebufferSize;\nout vec2 texCoord;\nout vec2 mapCoord;\nflat out vec3 teamColor;\nflat out float shaderParameter;\nflat out float textureLayer;\nflat out float flipSign;\nflat out float lightingAmount;\nvoid main() {\n    gl_Position = vec4(position.x * 2.0 / framebufferSize.x - 1.0,\n                       1.0 - position.y * 2.0 / framebufferSize.y, 0.0, 1.0);\n    texCoord = coordinates;\n    mapCoord = mapCoordinates;\n    teamColor = color;\n    shaderParameter = parameter;\n    textureLayer = layer;\n    flipSign = flip;\n    lightingAmount = lighting;\n}\n",
            var0
         );
      var1.use();
      GL33C.glUniform1i(var1.getUniformLocation("spriteTex"), 0);
      GL33C.glUniform1i(var1.getUniformLocation("teamcolorTex"), 1);
      GL33C.glUniform1i(var1.getUniformLocation("tileTex"), 2);
      GL33C.glUniform1i(var1.getUniformLocation("emissiveTex"), 3);
      GL33C.glUniform1i(var1.getUniformLocation("normalTex"), 4);
      GL33C.glUniform1i(var1.getUniformLocation("specularTex"), 5);
      GL33C.glUniform1i(var1.getUniformLocation("ao_depthTex"), 6);
      GL33C.glUniform1i(var1.getUniformLocation("maskTex"), 7);
      return var1;
   }

   private static void deleteTextures(int @NotNull [] var0) {
      for (int var4 : var0) {
         if (var4 != 0) {
            IgnoreException.execute(new Callback[]{() -> GL33C.glDeleteTextures(var4)});
         }
      }
   }

   public HdSceneRenderer(@NotNull WorldRenderer var1, @NotNull HdRenderAssets var2) throws IOException {
      this(var1, var2, new HdImageSet(var2.getAnimations(), false), true);
   }

   public HdSceneRenderer(@NotNull WorldRenderer var1, @NotNull HdRenderAssets var2, @NotNull HdImageSet var3) throws IOException {
      this(var1, var2, var3, false);
   }

   private HdSceneRenderer(@NotNull WorldRenderer var1, @NotNull HdRenderAssets var2, @NotNull HdImageSet var3, boolean var4) throws IOException {
      if (var3.getQuality() != var2.getQuality()) {
         throw Exceptions.newIllegalArgumentException(
            "The image set quality {0} differs from the assets {1}", new Object[]{var3.getQuality(), var2.getQuality()}
         );
      }

      this.world = var1;
      this.assets = var2;
      this.imageSet = var3;
      this.ownsImageSet = var4;
      this.compressedTextures = GL.getCapabilities().GL_EXT_texture_compression_s3tc;
      this.imageUploadPreparation = this::beforeImageUpload;
      this.lightingEnabled = var3.isLighting();
      this.lightingDebugView = 0;
      this.smoothTurning = true;
      this.environmentEffects = true;
      this.streaming = false;
      this.imageOverlayOffsets = null;
      this.preloading = false;
      this.preloadMegatiles = new int[0];
      this.preloadMegatile = 0;
      this.megatileCount = 0;
      this.tileSlots = new int[0];
      this.tileWaterFrames = new int[0];
      this.tileCreep = new boolean[0];
      this.maskedTileRectangles = new float[0];
      this.teamColor = new float[3];
      this.playerTeamColors = new float[36];
      this.foliageLoaded = false;
      this.foliage = null;
      this.foliageMap = null;
      this.foliageSeed = 0;
      this.foliageTextures = null;
      this.foliageTextureSizes = null;
      this.fogTileFlags = null;
      this.postFogImages = new ArrayList<>();
      this.sheetTextures = new LinkedHashMap<>();
      this.animationTextures = null;
      this.animationPlacement = null;
      this.megatileTextures = new HashMap<>();
      this.megatilePictures = new HashMap<>();
      this.terrainMegatiles = null;
      this.fogRequested = false;
      this.fogVisionMask = 0;
      this.fogVisibleLevel = 31;
      this.fogObserver = false;
      this.sceneActive = false;
      this.cameraX = 0.0F;
      this.cameraY = 0.0F;
      this.scale = 0.0F;
      this.batchMode = 0;
      this.batchTexture = 0;
      this.batchSecondTexture = 0;
      this.batchLayers = null;
      this.vertexFlip = 0.0F;
      this.vertexLighting = 0.0F;
      this.vertexRingOffset = 0L;
      this.drawCalls = 0L;
      this.modeDrawCalls = new long[19];
      this.frameCounter = 0L;

      try {
         this.program = compileProgram(
            "#version 330 core\nin vec2 texCoord;\nin vec2 mapCoord;\nflat in vec3 teamColor;\nflat in float shaderParameter;\nflat in float textureLayer;\nflat in float flipSign;\nflat in float lightingAmount;\nuniform sampler2D spriteTex;\nuniform sampler2D teamcolorTex;\nuniform sampler2DArray tileTex;\nuniform sampler2D emissiveTex;\nuniform sampler2D normalTex;\nuniform sampler2D specularTex;\nuniform sampler2D ao_depthTex;\nuniform sampler2DArray maskTex;\nuniform int mode;\nuniform int deferred;\nlayout(location = 0) out vec4 frag_color;\nlayout(location = 1) out vec4 frag_effect;\nlayout(location = 2) out vec4 frag_emissive;\nlayout(location = 3) out vec4 frag_specular;\nlayout(location = 4) out vec4 frag_normal;\nlayout(location = 5) out vec4 frag_ao_d_l;\nconst vec3 BRIGHTNESS = vec3(0.30196078, 0.59215686, 0.10980392);\nvoid shade();\nvoid main() {\n    shade();\n    frag_emissive = vec4(0.0);\n    frag_specular = vec4(0.0);\n    frag_normal = vec4(0.0);\n    frag_ao_d_l = vec4(0.0);\n    if (deferred == 0)\n        return;\n    // Terrain is lit as a flat surface (normal up, AO 1, lighting 1): deferred_blit.glsl applies\n    // ApplyEffect_Shadow only to the lit color, and SC:R shows unit shadows and the directional\n    // lambert (0.92) on terrain.\n    if (mode == 0 || mode == 16 || mode == 17) {\n        frag_normal = vec4(0.5, 0.5, 0.0, 1.0);\n        frag_ao_d_l = vec4(1.0, 0.0, 1.0, 1.0);\n    } else if (mode == 1 || mode == 2 || mode == 14) {\n        float a = frag_color.a;\n        if (a == 0.0) discard;\n        if (a >= 0.1) {\n            frag_specular = vec4(texture(specularTex, texCoord).rgb, a);\n            frag_emissive = vec4(texture(emissiveTex, texCoord).rgb, a);\n            vec4 aoDepth = texture(ao_depthTex, texCoord);\n            vec4 normalSample = texture(normalTex, texCoord);\n            frag_ao_d_l = vec4(aoDepth.g, aoDepth.a, lightingAmount, a);\n            vec3 normal = vec3(normalSample.x, normalSample.a, 0.0) * 2.0 - 1.0;\n            normal.x *= flipSign;\n            frag_normal = vec4((normal.xy + 1.0) / 2.0, 0.0, a);\n        }\n    } else if (mode == 10 || mode == 12 || mode == 13) {\n        frag_ao_d_l = vec4(0.0, 0.0, 0.0, mode == 10 ? 1.0 : frag_effect.a);\n    } else if (mode == 9) {\n        // sprite_brighten_frag DEFERRED (pass 0x25): white into the emissive target at half alpha.\n        frag_emissive = vec4(vec3(1.0), frag_color.a * 0.5);\n    }\n}\nvoid shade() {\n    if (mode == 0) {\n        float waterMask = mapCoord.x > 0.5 ? texture(maskTex, vec3(texCoord, mapCoord.x - 1.0)).r : 0.0;\n        frag_color = vec4(texture(tileTex, vec3(texCoord, textureLayer)).rgb, waterMask);\n        frag_effect = vec4(vec3(0.0), 1.0);\n        return;\n    }\n    if (mode == 17) {\n        // sprite_tile.glsl DRAW_EFFECT=1: the tile into the color and effect targets (opaque tiles keep alpha 1).\n        vec4 tile = vec4(texture(tileTex, vec3(texCoord, textureLayer)).rgb, 1.0);\n        frag_color = tile;\n        frag_effect = tile;\n        return;\n    }\n    if (mode == 16) {\n        // effect_mask.glsl: color target white, effect target the tile color with the water mask in alpha.\n        float waterMask = mapCoord.x > 0.5 ? texture(maskTex, vec3(texCoord, mapCoord.x - 1.0)).r : 0.0;\n        frag_color = vec4(1.0);\n        frag_effect = vec4(texture(tileTex, vec3(texCoord, textureLayer)).rgb, waterMask);\n        return;\n    }\n    vec4 spriteColor = texture(spriteTex, texCoord);\n    if (mode == 7) {\n        if (spriteColor.a == 0.0) discard;\n        frag_color = spriteColor;\n        frag_effect = vec4(vec3(0.0), spriteColor.a);\n    } else if (mode == 18) {\n        // The edge color into both targets; the alpha blend clears the water mask under the edge.\n        if (spriteColor.a == 0.0) discard;\n        frag_color = spriteColor;\n        frag_effect = spriteColor;\n    } else if (mode == 1 || mode == 2 || mode == 14) {\n        if (mode == 2 && dot(BRIGHTNESS, spriteColor.rgb) < shaderParameter) discard;\n        float maskValue = texture(teamcolorTex, texCoord).r;\n        spriteColor.rgb = mix(spriteColor.rgb, spriteColor.rgb * teamColor, maskValue);\n        if (mode == 14)\n            spriteColor.a *= shaderParameter;\n        frag_effect = vec4(vec3(0.0), spriteColor.a);\n        if (mode == 1) {\n            float brightness = dot(spriteColor.rgb, BRIGHTNESS);\n            spriteColor.rgb = mix(spriteColor.rgb, vec3(0.75, 1.125, 2.65) * brightness, shaderParameter);\n        }\n        frag_color = spriteColor;\n    } else if (mode == 3) {\n        // sprite_effect.glsl SPRITE_SHADOW times the multiply alpha.\n        frag_color = vec4(0.0);\n        frag_effect = vec4(0.0, 1.0, 0.0, spriteColor.a * shaderParameter);\n    } else if (mode == 15) {\n        // sprite_solid_frag.glsl: solid color (0, 0, 0, shaderParameter), multiply color alpha 0\n        // (the effect and G-buffer targets are left as they are).\n        if (spriteColor.a == 0.0) discard;\n        frag_color = vec4(0.0, 0.0, 0.0, spriteColor.a * shaderParameter);\n        frag_effect = vec4(0.0);\n    } else if (mode == 4) {\n        frag_color = vec4(0.0);\n        // sprite_effect.glsl: SPRITE_CLOAKED (pass 0x13) writes the brightness; the lit path uses SPRITE_DEFERRED_CLOAK\n        // (pass 0x15, native render commands) with the blue channel 1.\n        frag_effect = deferred == 1 ? vec4(0.0, 0.0, 1.0, spriteColor.a)\n                                    : vec4(vec3(dot(BRIGHTNESS, spriteColor.rgb)), spriteColor.a);\n    } else if (mode == 5) {\n        frag_color = vec4(0.0);\n        frag_effect = vec4(vec3((spriteColor.r + spriteColor.g + spriteColor.b) / 3.0), spriteColor.a);\n    } else if (mode == 10) {\n        frag_color = vec4(teamColor, 1.0);\n        frag_effect = vec4(0.0, 0.0, 0.0, 1.0);\n    } else if (mode == 12) {\n        frag_color = vec4(teamColor, spriteColor.a);\n        frag_effect = vec4(vec3(0.0), spriteColor.a);\n    } else if (mode == 13) {\n        float ghostMask = texture(teamcolorTex, texCoord).r;\n        spriteColor.rgb = mix(spriteColor.rgb, spriteColor.rgb * teamColor, ghostMask);\n        frag_color = vec4(spriteColor.rgb, spriteColor.a * 0.2);\n        frag_effect = vec4(vec3(0.0), spriteColor.a * 0.2);\n    } else if (mode == 8) {\n        frag_color = vec4(texture(teamcolorTex, mapCoord).rgb, spriteColor.a);\n        frag_effect = vec4(vec3(0.0), spriteColor.a);\n    } else {\n        frag_color = vec4(vec3(1.0), spriteColor.a * shaderParameter);\n        frag_effect = vec4(0.0);\n    }\n}\n"
         );
         this.modeUniform = this.program.getUniformLocation("mode");
         this.deferredUniform = this.program.getUniformLocation("deferred");
         this.framebufferUniform = this.program.getUniformLocation("framebufferSize");
         this.compositeProgram = compileProgram(
            "#version 330 core\nin vec2 texCoord;\nuniform sampler2D spriteTex;\nuniform sampler2D teamcolorTex;\nuniform float spriteWidth;\nlayout(location = 0) out vec4 frag_color;\nlayout(location = 1) out vec4 frag_effect;\nvoid main() {\n    vec4 effect = texture(teamcolorTex, texCoord);\n    float brightness = effect.b;\n    vec2 tc = vec2((brightness + 0.0625) * 8.0 * spriteWidth, texCoord.y);\n    tc.x += texCoord.x;\n    vec4 adjustedEffect = texture(teamcolorTex, tc);\n    float warpOffset = effect.r * spriteWidth * 8.0;\n    vec4 spriteColor;\n    if (effect.b * adjustedEffect.b > 0.0) {\n        tc.x += warpOffset;\n        spriteColor = texture(spriteTex, tc);\n    } else {\n        spriteColor = texture(spriteTex, vec2(texCoord.x + warpOffset, texCoord.y));\n    }\n    frag_color = vec4(spriteColor.rgb * (1.0 - effect.g * 0.5), 1.0);\n    frag_effect = vec4(0.0);\n}\n"
         );
         this.compositeFramebufferUniform = this.compositeProgram.getUniformLocation("framebufferSize");
         this.spriteWidthUniform = this.compositeProgram.getUniformLocation("spriteWidth");
         this.vertexArray = GL33C.glGenVertexArrays();
         this.vertexBuffer = GL33C.glGenBuffers();
         this.vertices = MemoryUtil.memAllocFloat(319488);
         GL33C.glBindVertexArray(this.vertexArray);
         GL33C.glBindBuffer(34962, this.vertexBuffer);
         GL33C.glBufferData(34962, this.vertices.capacity() * 4L * 16L, 35040);
         long var5 = 0L;

         for (int var7 = 0; var7 < ATTRIBUTE_SIZES.length; var7++) {
            GL33C.glEnableVertexAttribArray(var7);
            GL33C.glVertexAttribPointer(var7, ATTRIBUTE_SIZES[var7], 5126, false, 52, var5 * 4L);
            var5 += ATTRIBUTE_SIZES[var7];
         }

         this.blackTexture = GL33C.glGenTextures();
         GL33C.glBindTexture(3553, this.blackTexture);
         GL33C.glTexParameteri(3553, 10241, 9728);
         GL33C.glTexParameteri(3553, 10240, 9728);
         GL33C.glTexImage2D(3553, 0, 32856, 1, 1, 0, 6408, 5121, new int[]{0});
         this.defaultLightingTextures = new int[DEFAULT_LIGHTING_COLORS.length];

         for (int var10 = 0; var10 < DEFAULT_LIGHTING_COLORS.length; var10++) {
            this.defaultLightingTextures[var10] = GL33C.glGenTextures();
            GL33C.glBindTexture(3553, this.defaultLightingTextures[var10]);
            GL33C.glTexParameteri(3553, 10241, 9728);
            GL33C.glTexParameteri(3553, 10240, 9728);
            GL33C.glTexImage2D(3553, 0, 32856, 1, 1, 0, 6408, 5121, new int[]{DEFAULT_LIGHTING_COLORS[var10]});
         }

         this.lighting = null;
         if (this.lightingEnabled) {
            this.lighting = new HdLighting();
            this.lighting.setDebugView(this.lightingDebugView);
         }

         this.megatileSlots = new int[var2.getMegatiles().getFrameCount()];
         Arrays.fill(this.megatileSlots, -1);
         this.megatileArrays = new int[Math.ceilDiv(this.megatileSlots.length, 512)];
         this.megatileArrayCount = 0;
         this.overlay = new OverlayPass(var1);
         this.water = var2.hasTerrainEffect() ? var2.createTerrainEffect(this.compressedTextures) : null;
         this.barLayout = new HealthBarLayout();
         this.barSink = (var1x, var2x, var3x, var4x, var5x) -> this.fillBarRectangle(
            this.barLeft + var1x, this.barTop + var2x, var3x, var4x, this.assets.getOverlayAssets().getBarColor(var5x)
         );
         this.barLeft = 0;
         this.barTop = 0;
         DdsGrpFile var11 = var2.getCreepEdges();
         this.creepEdgeTextures = new int[var11.getFrameCount()];
         this.sceneFramebuffer = 0;
         this.sceneColorTexture = 0;
         this.sceneEffectTexture = 0;
         this.sceneWidth = 0;
         this.sceneHeight = 0;
         this.closed = false;

         for (int var8 = 0; var8 < this.creepEdgeTextures.length; var8++) {
            this.creepEdgeTextures[var8] = this.uploadTexture(var11.getFrame(var8));
         }
      } catch (IOException | RuntimeException var9) {
         this.close();
         throw var9;
      }
   }

   @NotNull
   public HdRenderAssets getAssets() {
      return this.assets;
   }

   public long getTextureBytes() {
      return this.imageSet.getTextureBytes();
   }

   @Override
   public boolean isRemastered() {
      return true;
   }

   @Override
   public int getAssetScale() {
      return this.imageSet.getQuality().getScale();
   }

   public boolean isLightingEnabled() {
      return this.lightingEnabled;
   }

   public boolean isPreloading() {
      return this.preloading;
   }

   private float getPreloadProgress() {
      return (this.imageSet.getLoadProgress() * this.imageSet.getLoadImageCount() + this.preloadMegatile)
         / (this.imageSet.getLoadImageCount() + this.preloadMegatiles.length);
   }

   @Override
   public void setImageOverlayOffsets(@Nullable ImageOverlayOffsets var1) {
      this.imageOverlayOffsets = var1;
   }

   @Override
   public void setPlayerColorRows(byte @NotNull [] var1) {
      for (int var2 = 0; var2 < 12; var2++) {
         this.assets.copyPaletteColor(var1[var2 * 8] & 255, this.playerTeamColors, var2 * 3);
      }
   }

   @Override
   public void setCustomTeamColor(int var1, int var2) {
      if (var1 >= 0 && var1 < 12) {
         int var3 = var1 * 3;
         this.playerTeamColors[var3] = (var2 >>> 24) / 255.0F;
         this.playerTeamColors[var3 + 1] = (var2 >>> 16 & 0xFF) / 255.0F;
         this.playerTeamColors[var3 + 2] = (var2 >>> 8 & 0xFF) / 255.0F;
      }
   }

   public void setEnvironmentEffects(boolean var1) {
      this.environmentEffects = var1;
   }

   public void setSmoothTurning(boolean var1) {
      this.smoothTurning = var1;
   }

   public void setLightingEnabled(boolean var1) {
      if (var1 != this.lightingEnabled) {
         if (this.sceneActive) {
            throw Exceptions.newIllegalStateException("The lighting path cannot change during a scene.", new Object[0]);
         }

         this.imageSet.setLighting(var1);
         this.lightingEnabled = var1;
         if (this.imageSet.isLoading()) {
            this.preloading = true;
         }

         if (var1 && this.lighting == null) {
            this.lighting = new HdLighting();
            this.lighting.setDebugView(this.lightingDebugView);
         }
      }
   }

   public void setLightingDebugView(int var1) {
      if (var1 >= 0 && var1 < LIGHTING_DEBUG_VIEWS.length) {
         this.lightingDebugView = var1;
         if (this.lighting != null) {
            this.lighting.setDebugView(var1);
         }
      } else {
         throw Exceptions.newIllegalArgumentException("Unknown lighting debug view: {0}", new Object[]{var1});
      }
   }

   public void setStreaming(boolean var1) {
      this.streaming = var1;
   }

   public void startPreload(@NotNull IntUnaryOperator var1) {
      boolean[] var2 = new boolean[this.megatileSlots.length];
      int var3 = 0;
      int var4 = this.world.getMapWidth() * this.world.getMapHeight();

      for (int var5 = 0; var5 < var4; var5++) {
         int var6;
         try {
            var6 = this.assets.getMegatile(var1.applyAsInt(var5));
         } catch (IOException var8) {
            continue;
         }

         if (var6 >= 0 && var6 < var2.length && !var2[var6]) {
            var2[var6] = true;
            var3++;
         }
      }

      this.preloadMegatiles = new int[var3];
      var3 = 0;

      for (int var10 = 0; var10 < var2.length; var10++) {
         if (var2[var10]) {
            this.preloadMegatiles[var3++] = var10;
         }
      }

      this.imageSet.startLoad();
      this.preloading = true;
      this.preloadMegatile = 0;
   }

   public float continuePreload(long var1) {
      if (!this.preloading) {
         return 1.0F;
      }

      if (this.sceneActive) {
         throw Exceptions.newIllegalStateException("The HD preload cannot run during a scene.", new Object[0]);
      }

      long var3 = System.nanoTime() + var1;
      this.imageSet.continueLoad(var1);
      if (this.imageSet.isLoading()) {
         return this.getPreloadProgress();
      }

      int var5 = GL33C.glGetInteger(34016);
      GL33C.glActiveTexture(33984);
      int var6 = GL33C.glGetInteger(32873);
      int var7 = GL33C.glGetInteger(35869);

      try {
         while (this.preloadMegatile < this.preloadMegatiles.length) {
            try {
               this.getMegatileSlot(this.preloadMegatiles[this.preloadMegatile]);
            } catch (IOException var12) {
               LOGGER.warning("HD megatile {0} is unavailable: {1}", new Object[]{this.preloadMegatiles[this.preloadMegatile], var12.getMessage()});
            }

            this.preloadMegatile++;
            if (System.nanoTime() >= var3) {
               return this.getPreloadProgress();
            }
         }

         this.preloading = false;
         return 1.0F;
      } finally {
         GL33C.glActiveTexture(33984);
         GL33C.glBindTexture(3553, var6);
         GL33C.glBindTexture(35866, var7);
         GL33C.glActiveTexture(var5);
      }
   }

   @Override
   public void drawTerrain(@NotNull IntUnaryOperator var1) throws IOException {
      this.drawTerrainTiles(var1, null);
   }

   @Override
   public void drawTerrain(@NotNull IntUnaryOperator var1, @NotNull IntFunction<byte @Nullable []> var2) throws IOException {
      this.drawTerrainTiles(var1, var2);
   }

   private void drawTerrainTiles(@NotNull IntUnaryOperator var1, @Nullable IntFunction<byte[]> var2) throws IOException {
      this.beginScene();
      this.terrainMegatiles = var2;
      boolean var3 = false;
      int var4 = this.world.getMapWidth();
      int var5 = this.world.getMapHeight();
      int var6 = Math.max(0, (int)Math.floor(this.cameraX / 32.0F));
      int var7 = Math.max(0, (int)Math.floor(this.cameraY / 32.0F));
      int var8 = Math.min(var4, (int)Math.ceil((this.cameraX + this.world.getViewWidth() / this.scale) / 32.0F));
      int var9 = Math.min(var5, (int)Math.ceil((this.cameraY + this.world.getViewHeight() / this.scale) / 32.0F));
      int var10 = Math.max(0, var8 - var6);
      int var11 = var10 * Math.max(0, var9 - var7);
      if (this.tileSlots.length < var11) {
         this.tileSlots = new int[var11];
         this.tileWaterFrames = new int[var11];
         this.tileCreep = new boolean[var11];
      }

      for (int var12 = var7; var12 < var9; var12++) {
         for (int var13 = var6; var13 < var8; var13++) {
            int var14 = var1.applyAsInt(var12 * var4 + var13);
            int var15 = this.assets.getMegatile(var14);
            int var16 = (var12 - var7) * var10 + var13 - var6;
            this.tileCreep[var16] = TerrainTileset.isCreepTile(var14);
            this.tileSlots[var16] = this.getMegatileSlot(var15);
            boolean var17 = var2 != null && var2.apply(var15) != null;
            this.tileWaterFrames[var16] = this.water != null && !var17 ? this.assets.getWaterMaskFrame(var15) + 1 : 0;
            var3 |= this.tileWaterFrames[var16] > 0;
         }
      }

      boolean var18 = var3 && this.water != null;
      if (!var18) {
         this.drawTiles(var6, var7, var10, var11, 0);
         this.drawMegatilePictures(var1, var2, var6, var7, var8, var9);
         this.drawCreepEdges(var1, var4, var5, var6, var7, var8, var9, 7);
      } else {
         this.drawTiles(var6, var7, var10, var11, 1);
         int var19 = this.drawTiles(var6, var7, var10, var11, 2);
         this.drawMegatilePictures(var1, var2, var6, var7, var8, var9);
         this.drawCreepEdges(var1, var4, var5, var6, var7, var8, var9, 18);
         this.flush();
         this.water.update(System.nanoTime() / 1000000L);
         this.water
            .draw(
               this.sceneWidth,
               this.sceneHeight,
               this.world.getViewWidth(),
               this.world.getViewHeight(),
               this.cameraX,
               this.cameraY,
               this.scale,
               var4 * 32.0F,
               36065,
               this.lightingEnabled && this.lighting != null,
               this.maskedTileRectangles,
               var19
            );
         GL33C.glClearBufferfv(6144, 1, CLEAR_EFFECT);
         this.program.use();
         GL33C.glBindVertexArray(this.vertexArray);
         this.batchMode = -1;
         this.drawTiles(var6, var7, var10, var11, 3);
      }
   }

   private int drawTiles(int var1, int var2, int var3, int var4, int var5) {
      int var6 = 0;
      float var7 = 32.0F * this.scale;
      if (var5 == 2 && this.maskedTileRectangles.length < var4 * 3) {
         this.maskedTileRectangles = new float[var4 * 3];
      }

      for (int var8 = 0; var8 < this.megatileArrayCount; var8++) {
         for (int var9 = 0; var9 < var4; var9++) {
            int var10 = this.tileSlots[var9];
            if (var10 >>> 16 == var8) {
               int var11 = this.tileWaterFrames[var9];
               boolean var12 = this.tileCreep[var9];
               byte var13 = 0;
               if (var5 == 1) {
                  if (var12 || var11 > 0) {
                     continue;
                  }

                  var13 = 17;
               } else if (var5 == 2) {
                  if (var12 || var11 == 0) {
                     continue;
                  }

                  var13 = 16;
               } else if (var5 == 3 && !var12) {
                  continue;
               }

               int var14 = var1 + var9 % var3;
               int var15 = var2 + var9 / var3;
               float var16 = (var14 * 32 - this.cameraX) * this.scale;
               float var17 = (var15 * 32 - this.cameraY) * this.scale;
               if (var5 == 2) {
                  this.maskedTileRectangles[var6 * 3 + 0] = var16;
                  this.maskedTileRectangles[var6 * 3 + 1] = var17;
                  this.maskedTileRectangles[var6 * 3 + 2] = var7;
               }

               this.selectBatch(var13, this.megatileArrays[var8], 0, null);
               this.appendQuad(var16, var17, var16 + var7, var17 + var7, 0.0F, 0.0F, 1.0F, 1.0F, var11, 0.0F, var11, 0.0F, 0.0F, var10 & 65535);
               var6++;
            }
         }
      }

      return var6;
   }

   private void drawMegatilePictures(@NotNull IntUnaryOperator var1, @Nullable IntFunction<byte[]> var2, int var3, int var4, int var5, int var6) throws IOException {
      if (var2 != null) {
         int var7 = this.world.getMapWidth();
         float var8 = 32.0F * this.scale;

         for (int var9 = var4; var9 < var6; var9++) {
            for (int var10 = var3; var10 < var5; var10++) {
               int var11 = this.assets.getMegatile(var1.applyAsInt(var9 * var7 + var10));
               byte[] var12 = (byte[])var2.apply(var11);
               if (var12 != null) {
                  int var13 = this.acquireMegatileTexture(var11, var12);
                  float var14 = (var10 * 32 - this.cameraX) * this.scale;
                  float var15 = (var9 * 32 - this.cameraY) * this.scale;
                  this.copyTeamColor(0);
                  this.vertexFlip = 1.0F;
                  this.vertexLighting = 0.0F;
                  this.selectBatch(1, var13, this.blackTexture, null);
                  this.appendQuad(var14, var15, var14 + var8, var15 + var8, 0.0F, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0);
               }
            }
         }
      }
   }

   private int acquireMegatileTexture(int var1, byte @NotNull [] var2) throws IOException {
      Integer var3 = this.megatileTextures.get(var1);
      if (var3 != null && this.megatilePictures.get(var1) == var2) {
         return var3;
      }

      if (var2.length != 1024) {
         throw Exceptions.newIOException("A megatile picture has {0} pixels.", new Object[]{var2.length});
      }

      byte[] var4 = this.world.copyPlayerColorPalette(0);
      if (var4 == null) {
         throw Exceptions.newIOException("The megatile picture needs a loaded map palette.", new Object[0]);
      }

      ByteBuffer var5 = MemoryUtil.memAlloc(var2.length * 4);

      try {
         for (byte var9 : var2) {
            var5.put(var4, (var9 & 255) * 4, 3).put((byte)-1);
         }

         var5.flip();
         this.flush();
         int var13 = var3 != null ? var3 : GL33C.glGenTextures();
         GL33C.glBindTexture(3553, var13);
         GL33C.glTexParameteri(3553, 10241, 9728);
         GL33C.glTexParameteri(3553, 10240, 9728);
         GL33C.glTexParameteri(3553, 10242, 33071);
         GL33C.glTexParameteri(3553, 10243, 33071);
         GL33C.glTexParameteri(3553, 33085, 0);
         GL33C.glPixelStorei(3317, 1);
         GL33C.glTexImage2D(3553, 0, 32856, 32, 32, 0, 6408, 5121, var5);
         this.megatileTextures.put(var1, var13);
         this.megatilePictures.put(var1, var2);
         this.batchTexture = 0;
         return var13;
      } finally {
         MemoryUtil.memFree(var5);
      }
   }

   private void deleteMegatileTextures() {
      for (int var2 : this.megatileTextures.values()) {
         IgnoreException.execute(new Callback[]{() -> GL33C.glDeleteTextures(var2)});
      }

      this.megatileTextures.clear();
      this.megatilePictures.clear();
      this.batchTexture = 0;
   }

   private void drawCreepEdges(@NotNull IntUnaryOperator var1, int var2, int var3, int var4, int var5, int var6, int var7, int var8) throws IOException {
      float var9 = this.scale / this.assets.getQuality().getScale();
      int var10 = WorldRenderer.getCreepNeighborCount();

      for (int var11 = var5; var11 < var7; var11++) {
         for (int var12 = var4; var12 < var6; var12++) {
            if (!TerrainTileset.isCreepTile(var1.applyAsInt(var11 * var2 + var12))) {
               int var13 = 0;

               for (int var14 = 0; var14 < var10; var14++) {
                  int var15 = var12 + WorldRenderer.getCreepNeighborHorizontal(var14);
                  int var16 = var11 + WorldRenderer.getCreepNeighborVertical(var14);
                  if (var15 >= 0 && var15 < var2 && var16 >= 0 && var16 < var3 && TerrainTileset.isCreepTile(var1.applyAsInt(var16 * var2 + var15))) {
                     var13 |= 1 << var14;
                  }
               }

               int var19 = WorldRenderer.getCreepEdgeFrame(var13);
               if (var19 != 0) {
                  if (var19 > this.creepEdgeTextures.length) {
                     throw Exceptions.newIOException("The HD creep-edge container has no frame {0}", new Object[]{var19 - 1});
                  }

                  int var20 = var19 - 1;
                  float var21 = (var12 * 32 - this.cameraX) * this.scale + this.assets.getCreepEdgeXOffset(var20) * var9;
                  float var17 = (var11 * 32 - this.cameraY) * this.scale + this.assets.getCreepEdgeYOffset(var20) * var9;
                  DdsGrpFile var18 = this.assets.getCreepEdges();
                  this.selectBatch(var8, this.creepEdgeTextures[var20], this.blackTexture, null);
                  this.appendQuad(
                     var21,
                     var17,
                     var21 + var18.getFrameWidth(var20) * var9,
                     var17 + var18.getFrameHeight(var20) * var9,
                     0.0F,
                     0.0F,
                     1.0F,
                     1.0F,
                     0.0F,
                     0.0F,
                     0.0F,
                     0.0F,
                     0.0F,
                     0
                  );
               }
            }
         }
      }
   }

   @Override
   public void drawFoliage(@NotNull Object var1, int var2, int var3, @NotNull IntUnaryOperator var4, int @NotNull [] var5, int var6) throws IOException {
      this.beginScene();
      if (!this.foliageLoaded) {
         this.foliageLoaded = true;
         this.foliage = this.assets.loadFoliage();
      }

      HdFoliage var7 = this.foliage;
      if (var7 != null) {
         int var8 = this.world.getMapWidth();
         int var9 = this.world.getMapHeight();
         if (!var7.isPlaced() || this.foliageMap != var1 || this.foliageSeed != var2 || var7.getWidth() != var8 || var7.getHeight() != var9) {
            var7.place(var2, var8, var9, var2x -> this.assets.getCv5Megatile(var4.applyAsInt(var2x)));
            this.foliageMap = var1;
            this.foliageSeed = var2;
         }

         for (int var10 = 0; var10 < var6; var10++) {
            var7.block(var5[var10 * 4 + 0], var5[var10 * 4 + 1], var5[var10 * 4 + 2], var5[var10 * 4 + 3]);
         }

         if (this.environmentEffects) {
            int var49 = (int)Math.floor(this.cameraX / 32.0F);
            int var11 = (int)Math.floor(this.cameraY / 32.0F);
            int var12 = ((int)(this.world.getViewWidth() / this.scale) + 32 - 1) / 32;
            int var13 = ((int)(this.world.getViewHeight() / this.scale) + 32 - 1) / 32;
            var7.update(var3 * 42, var49, var11, var12, var13);
            AnimFile var14 = var7.getAnimations();
            if (this.foliageTextures == null) {
               this.foliageTextures = new int[var14.getEntryCount()];
               this.foliageTextureSizes = new float[var14.getEntryCount() * 2];
            }

            float[] var15 = this.foliageTextureSizes;
            int var16 = var14.getScale() == 2 ? 2 : 1;
            int var17 = Math.max(0, (int)var7.getMaximumWidth() - 1);
            int var18 = Math.max(0, (int)var7.getMaximumHeight() - 1);
            this.vertexFlip = 1.0F;
            this.vertexLighting = 0.0F;

            for (int var19 = var11 - var18; var19 < var11 + var13 + 1 + var18; var19++) {
               if (var19 >= 0 && var19 < var9) {
                  for (int var20 = var49 - var17; var20 < var49 + var12 + 1 + var17; var20++) {
                     if (var20 >= 0 && var20 < var8) {
                        int var21 = var19 * var8 + var20;
                        if ((var7.getFlags(var21) & 1) != 0
                           && (this.terrainMegatiles == null || this.terrainMegatiles.apply(this.assets.getMegatile(var4.applyAsInt(var21))) == null)) {
                           int var22 = var7.getType(var21);
                           int var23 = var7.getAnimationEntry(var22);
                           Entry var24 = var14.getEntry(var23);
                           int var25 = var7.getFirstFrame(var22) + var7.getVariant(var21);
                           if (var25 >= var24.getFrameCount()) {
                              throw Exceptions.newIOException("The foliage anim entry {0} has no frame {1}", new Object[]{var23, var25});
                           }

                           int var26 = this.getFoliageTexture(var24, var23);
                           float var27 = var7.getCanvasWidth(var22);
                           float var28 = var7.getCanvasHeight(var22);
                           float var29 = var7.getScale(var21);
                           int var30 = var24.getFrameXOffset(var25);
                           int var31 = var24.getFrameWidth(var25);
                           float var32;
                           float var33;
                           if ((var7.getFlags(var21) & 8) != 0) {
                              var32 = (var27 - var30) * var16;
                              var33 = (var27 - var31 - var30) * var16;
                           } else {
                              var32 = var30 * var16;
                              var33 = (var30 + var31) * var16;
                           }

                           float var34 = var24.getFrameYOffset(var25) * var16;
                           float var35 = (var24.getFrameYOffset(var25) + var24.getFrameHeight(var25)) * var16;
                           float var36 = var20 * 32 + var7.getOffsetX(var21);
                           float var37 = var19 * 32 + var7.getOffsetY(var21);
                           float var38 = var27 / 2.0F;
                           float var39 = var28 / 2.0F;
                           float var40 = (var36 + (2.0F * var29 * (var32 - var38) + var27) / 8.0F - this.cameraX) * this.scale;
                           float var41 = (var36 + (2.0F * var29 * (var33 - var38) + var27) / 8.0F - this.cameraX) * this.scale;
                           float var42 = (var37 + (2.0F * var29 * (var34 - var39) + var28) / 8.0F - this.cameraY) * this.scale;
                           float var43 = (var37 + (2.0F * var29 * (var35 - var39) + var28) / 8.0F - this.cameraY) * this.scale;
                           float var44 = var24.getFrameX(var25) / var15[var23 * 2];
                           float var45 = (var24.getFrameX(var25) + var31) / var15[var23 * 2];
                           float var46 = var24.getFrameY(var25) / var15[var23 * 2 + 1];
                           float var47 = (var24.getFrameY(var25) + var24.getFrameHeight(var25)) / var15[var23 * 2 + 1];
                           if (var41 < var40) {
                              float var48 = var40;
                              var40 = var41;
                              var41 = var48;
                              var48 = var44;
                              var44 = var45;
                              var45 = var48;
                           }

                           if (!(var40 >= this.world.getViewWidth()) && !(var42 >= this.world.getViewHeight()) && !(var41 <= 0.0F) && !(var43 <= 0.0F)) {
                              this.selectBatch(7, var26, this.blackTexture, null);
                              this.appendQuad(var40, var42, var41, var43, var44, var46, var45, var47, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private int getFoliageTexture(@NotNull Entry var1, int var2) throws IOException {
      int[] var3 = this.foliageTextures;
      float[] var4 = this.foliageTextureSizes;
      if (var3 != null && var4 != null) {
         if (var3[var2] == 0) {
            DdsFile var5 = var1.getLayerTexture(0);
            if (var5 == null) {
               throw Exceptions.newIOException("The foliage anim entry {0} has no diffuse layer.", new Object[]{var2});
            }

            this.flush();
            var3[var2] = this.uploadTexture(var5);
            var4[var2 * 2] = var5.getWidth();
            var4[var2 * 2 + 1] = var5.getHeight();
         }

         return var3[var2];
      } else {
         throw Exceptions.newIllegalStateException("The foliage textures are not prepared.", new Object[0]);
      }
   }

   @Override
   public void drawImage(int var1, int var2, int var3, int var4, int var5, int var6, int var7, boolean var8) throws IOException {
      this.beginScene();
      if (this.fogRequested) {
         this.postFogImages.add(new int[]{var1, var2, var3, var4, var5, var6, var7, var8 ? 1 : 0});
      } else {
         this.drawSceneImage(var1, var2, var3, var4, var5, var6, var7, var8);
      }
   }

   @Override
   public void drawImageSheet(@NotNull ScrImageSheet var1, int var2, int var3, int var4, int var5, int var6, int var7, int var8, boolean var9) throws IOException {
      this.beginScene();
      if (!this.fogRequested && var4 != 15) {
         SpriteSheet var10 = var1.getFrame(var3);
         switch (var4) {
            case 2:
            case 3:
            case 4:
               this.drawSheetFrame(var10, 4, 0.0F, var6, var7, var8, var9);
               break;
            case 5:
            case 6:
            case 7:
               this.drawSheetFrame(var10, 14, 0.5F, var6, var7, var8, var9);
               break;
            case 8:
               this.drawSheetFrame(var10, 5, 0.0F, var6, var7, var8, var9);
               break;
            case 9:
            case 11:
            case 12:
            case 13:
            case 14:
            case 15:
            default:
               this.drawSheetFrame(var10, 1, 0.0F, var6, var7, var8, var9);
               break;
            case 10:
               if (this.world.isShadowStacking()) {
                  this.drawSheetFrame(var10, 15, 0.5F, var6, var7, var8, var9);
               } else {
                  this.drawSheetFrame(var10, 3, 1.0F, var6, var7, var8, var9);
               }
               break;
            case 16:
               this.drawSheetFrame(var10, 1, 1.0F, var6, var7, var8, var9);
               break;
            case 17:
               float var11 = SceneRenderer.getBrightenAlpha(var5);
               if (var11 > 0.0F) {
                  this.drawSheetFrame(var10, 9, var11, var6, var7, var8, var9);
               }
         }
      } else {
         this.drawImage(var2, var3, var4, var5, var6, var7, var8, var9);
      }
   }

   @Override
   public void drawImageAnimation(
      @NotNull TextureSheet var1, @Nullable ScrImageSheet var2, int var3, int var4, int var5, int var6, int var7, int var8, int var9, boolean var10
   ) throws IOException {
      this.beginScene();
      HdImageTextures var11 = null;
      if (!this.fogRequested && var5 != 15) {
         var11 = this.imageSet.acquireSheet(var1, this.streaming, 3000000L, this.frameCounter, this.imageUploadPreparation);
      }

      if (var11 != null) {
         this.animationTextures = var11;
         this.animationPlacement = var2;

         try {
            this.drawSceneImage(var3, var4, var5, var6, var7, var8, var9, var10);
         } finally {
            this.animationTextures = null;
            this.animationPlacement = null;
         }
      } else if (var2 != null && var4 < var2.getFrameCount()) {
         this.drawImageSheet(var2, var3, var4, var5, var6, var7, var8, var9, var10);
      } else if (var2 == null && this.world.isDrawnFrame(var3, var4)) {
         this.drawImage(var3, var4, var5, var6, var7, var8, var9, var10);
      }
   }

   private void drawSheetFrame(@NotNull SpriteSheet var1, int var2, float var3, int var4, int var5, int var6, boolean var7) throws IOException {
      if (var1.getFrameCount() == 0) {
         throw Exceptions.newIOException("The image sheet has no frame.", new Object[0]);
      }

      SpriteFrame var8 = var1.getFrame(0);
      if (var8.getWidth() > 0 && var8.getHeight() > 0) {
         int var9 = var5 - (var7 ? var1.getWidth() - var1.getAnchorX() : var1.getAnchorX());
         int var10 = var7 ? var9 + var1.getWidth() - var8.getX() - var8.getWidth() : var9 + var8.getX();
         int var11 = var6 - var1.getAnchorY() + var8.getY();
         float var12 = (var10 - this.cameraX) * this.scale;
         float var13 = (var11 - this.cameraY) * this.scale;
         float var14 = var12 + var8.getWidth() * this.scale;
         float var15 = var13 + var8.getHeight() * this.scale;
         if (!(var12 >= this.world.getViewWidth()) && !(var13 >= this.world.getViewHeight()) && !(var14 <= 0.0F) && !(var15 <= 0.0F)) {
            int var16 = this.acquireSheetTexture(var1, var4);
            boolean var17 = this.lightingEnabled && (var2 == 1 || var2 == 14);
            this.copyTeamColor(var4);
            this.vertexFlip = var7 ? -1.0F : 1.0F;
            this.vertexLighting = var17 ? 1.0F : 0.0F;
            this.selectBatch(var2, var16, this.blackTexture, var17 ? this.defaultLightingTextures : null);
            this.appendQuad(var12, var13, var14, var15, var7 ? 1.0F : 0.0F, 0.0F, var7 ? 0.0F : 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, var3, 0);
         }
      }
   }

   private int acquireSheetTexture(@NotNull SpriteSheet var1, int var2) throws IOException {
      int[] var3 = this.sheetTextures.get(var1);
      if (var3 == null) {
         if (this.sheetTextures.size() >= 256) {
            this.flush();
            deleteTextures(this.sheetTextures.pollFirstEntry().getValue());
            this.batchTexture = 0;
         }

         var3 = new int[28];
         this.sheetTextures.put(var1, var3);
      } else {
         this.sheetTextures.putLast(var1, var3);
      }

      int var4 = Math.clamp(var2, 0, 27);
      if (var3[var4] != 0) {
         return var3[var4];
      }

      byte[] var5 = this.world.copyPlayerColorPalette(var2);
      if (var5 == null) {
         throw Exceptions.newIOException("The image sheet needs a loaded map palette.", new Object[0]);
      }

      SpriteFrame var6 = var1.getFrame(0);
      int var7 = var6.getWidth() * var6.getHeight();
      byte[] var8 = new byte[var7];
      ByteBuffer var9 = MemoryUtil.memAlloc(var7 * 4);
      var1.getColor().copyBytes(var6.getPixelOffset(), var8, 0, var7);

      try {
         for (byte var13 : var8) {
            int var14 = var13 & 255;
            if (var14 == 0) {
               var9.putInt(0);
            } else {
               var9.put(var5, var14 * 4, 3).put((byte)-1);
            }
         }

         var9.flip();
         this.flush();
         int var18 = GL33C.glGenTextures();
         GL33C.glBindTexture(3553, var18);
         GL33C.glTexParameteri(3553, 10241, 9728);
         GL33C.glTexParameteri(3553, 10240, 9728);
         GL33C.glTexParameteri(3553, 10242, 33071);
         GL33C.glTexParameteri(3553, 10243, 33071);
         GL33C.glTexParameteri(3553, 33085, 0);
         GL33C.glPixelStorei(3317, 1);
         GL33C.glTexImage2D(3553, 0, 32856, var6.getWidth(), var6.getHeight(), 0, 6408, 5121, var9);
         var3[var4] = var18;
         this.batchTexture = 0;
         return var18;
      } finally {
         MemoryUtil.memFree(var9);
      }
   }

   private void deleteSheetTextures() {
      for (int[] var2 : this.sheetTextures.values()) {
         deleteTextures(var2);
      }

      this.sheetTextures.clear();
      this.batchTexture = 0;
   }

   private void drawSceneImage(int var1, int var2, int var3, int var4, int var5, int var6, int var7, boolean var8) throws IOException {
      this.copyTeamColor(var5);
      boolean var9 = this.animationTextures == null;
      if (var9 && !this.smoothTurning && var2 > 0 && this.world.isPreviousFrameRepeated(var1, var2)) {
         var2--;
      }

      int var10 = var9 ? this.assets.getAnchoredOverlayOffset(var1, var2, var8, this.imageOverlayOffsets) : 0;
      if (var10 != 0) {
         var6 -= (short)var10;
         var7 -= (short)(var10 >>> 16);
      }

      switch (var3) {
         case 0:
         case 1:
         case 14:
            this.drawFrame(var1, var2, 1, 0.0F, var6, var7, var8, -1);
            break;
         case 2:
         case 4:
            this.drawFrame(var1, var2, 4, 0.0F, var6, var7, var8, -1);
            this.drawFrame(var1, var2, 2, (var4 & 0xFF) / 8.0F, var6, var7, var8, -1);
            break;
         case 3:
            this.drawFrame(var1, var2, 4, 0.0F, var6, var7, var8, -1);
            break;
         case 5:
         case 7:
            this.drawFrame(var1, var2, 14, 0.5F, var6, var7, var8, -1);
            this.drawFrame(var1, var2, 2, (var4 & 0xFF) / 8.0F, var6, var7, var8, -1);
            break;
         case 6:
            this.drawFrame(var1, var2, 14, 0.5F, var6, var7, var8, -1);
            break;
         case 8:
            this.drawFrame(var1, var2, 5, 0.0F, var6, var7, var8, -1);
            break;
         case 9:
            this.drawFrame(var1, var2, 1, 0.0F, var6, var7, var8, -1);
            break;
         case 10:
            this.drawShadowImage(var1, var2, -1, var6, var7, var8);
            break;
         case 11:
         case 13:
         default:
            throw Exceptions.newIOException("Runtime image modifier {0} is not rendered.", new Object[]{var3});
         case 12:
            this.drawFrame(var1, var2, 8, 0.0F, var6, var7, var8, var4 & 65535);
            break;
         case 15:
            this.drawUpdateRectangle(var1, var2, var6, var7, var8);
            break;
         case 16:
            this.drawFrame(var1, var2, 1, 1.0F, var6, var7, var8, -1);
            break;
         case 17:
            float var11 = SceneRenderer.getBrightenAlpha(var4);
            if (var11 > 0.0F) {
               this.drawFrame(var1, var2, 9, var11, var6, var7, var8, -1);
            }
      }
   }

   @Override
   public void drawShadowImage(int var1, int var2, int var3, int var4, int var5, boolean var6) throws IOException {
      this.beginScene();
      if (this.world.isShadowStacking()) {
         this.drawFrame(var1, var2, 15, 0.5F, var4, var5, var6, -1);
      } else {
         float var7 = 1.0F;
         if (var3 >= 0) {
            HdImageTextures var8 = this.acquireImage(210);
            var7 = SceneRenderer.getShadowWarpAlpha(
               this.imageSet.getAnimations().getRelations().getType(var1), var3, var8 == null ? 0 : var8.geometry.getFrameCount()
            );
         }

         this.drawFrame(var1, var2, 3, Math.clamp(var7, 0.0F, 1.0F), var4, var5, var6, -1);
      }
   }

   @Override
   public void drawPlacementGhost(int var1, int var2, int var3, int var4, int var5) throws IOException {
      this.beginScene();
      this.copyTeamColor(var3);
      this.drawFrame(var1, var2, 13, 0.0F, var4, var5, false, -1);
   }

   @Override
   public void drawSelectionCircle(int var1, int var2, int var3, int var4) throws IOException {
      if (var1 >= 561 && var1 < 581) {
         this.drawRelationImage(var1, 0, var2, var3, var4, false);
      } else {
         throw Exceptions.newIOException("Invalid selection circle {0}", new Object[]{var1});
      }
   }

   @Override
   public void drawRelationImage(int var1, int var2, int var3, int var4, int var5, boolean var6) throws IOException {
      if (var3 >= 0 && var3 <= 2) {
         this.beginScene();
         this.setTeamColor(this.assets.getOverlayAssets().getRelationColor(var3));
         this.drawFrame(var1, var2, 12, 0.0F, var4, var5, var6, -1);
      } else {
         throw Exceptions.newIOException("Invalid relation {0}", new Object[]{var3});
      }
   }

   @Override
   public void drawUpdateRectangle(int var1, int var2, int var3, int var4, boolean var5) throws IOException {
      ClassicFrame var6 = this.world.decodeImageFrame(var1, var2);
      float[] var7 = var6 == null ? null : SceneRenderer.getFrameRectangle(var6, var3, var4, var5);
      if (var7 != null) {
         this.beginScene();
         float var8 = var7[0];
         float var9 = var7[1];
         float var10 = var7[2];
         float var11 = var7[3];
         float var12 = var11 - 2.0F;
         this.fillBarRectangle(var8, var9, var10, 1.0F, 1113112);
         this.fillBarRectangle(var8, var9 + var11 - 1.0F, var10, 1.0F, 1113112);
         this.fillBarRectangle(var8, var9 + 1.0F, 1.0F, var12, 1113112);
         this.fillBarRectangle(var8 + var10 - 1.0F, var9 + 1.0F, 1.0F, var12, 1113112);
      }
   }

   @Override
   public void drawHealthBar(int var1, int var2, int var3, int var4, int var5, int var6) throws IOException {
      this.beginScene();
      this.barLayout.configure(var3, var4, var5, var6);
      this.barLeft = var1 - this.barLayout.getWidth() / 2;
      this.barTop = var2 - this.barLayout.getHeight() / 2;
      this.barLayout.emit(this.barSink);
   }

   private void fillBarRectangle(float var1, float var2, float var3, float var4, int var5) {
      this.setTeamColor(var5);
      this.selectBatch(10, this.blackTexture, this.blackTexture, null);
      float var6 = (var1 - this.cameraX) * this.scale;
      float var7 = (var2 - this.cameraY) * this.scale;
      this.appendQuad(var6, var7, var6 + var3 * this.scale, var7 + var4 * this.scale, 0.0F, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0);
   }

   private void setTeamColor(int var1) {
      this.teamColor[0] = (var1 >>> 16 & 0xFF) / 255.0F;
      this.teamColor[1] = (var1 >>> 8 & 0xFF) / 255.0F;
      this.teamColor[2] = (var1 & 0xFF) / 255.0F;
   }

   private void copyTeamColor(int var1) {
      if (var1 >= 16) {
         System.arraycopy(this.playerTeamColors, Math.min(var1 - 16, 11) * 3, this.teamColor, 0, 3);
      } else {
         this.assets.copyTeamColor(var1, this.teamColor, 0);
      }
   }

   @Override
   public void drawFog(@NotNull IntUnaryOperator var1, int var2, int var3, boolean var4) {
      this.beginScene();
      this.fogTileFlags = var1;
      this.fogVisionMask = var2;
      this.fogVisibleLevel = var3;
      this.fogObserver = var4;
      this.fogRequested = true;
   }

   private void drawFrame(int var1, int var2, int var3, float var4, int var5, int var6, boolean var7, int var8) throws IOException {
      HdImageTextures var9 = this.animationTextures;
      HdImageTextures var10 = var9 != null
         ? var9
         : (var3 == 13 ? this.imageSet.acquireDiffuse(var1, this.streaming, 3000000L, this.frameCounter, this.imageUploadPreparation) : this.acquireImage(var1));
      if (var10 == null) {
         HdFrameGeometry var11 = this.imageSet.getGeometry(var1);
         if (var11 != null
            && this.lightingEnabled
            && this.lighting != null
            && var2 >= 0
            && var2 < var11.getFrameCount()
            && (var3 == 1 || var3 == 2 || var3 == 14)) {
            long var12 = this.getRectangleOrigin(var11, var1, var2, var5, var6, var7);
            this.addFrameLight(var1, var2, (int)(var12 >> 32), (int)var12, var11.getFrameWidth(var2), var7);
         }
      } else {
         HdFrameGeometry var34 = var10.geometry;
         if (var2 < 0 || var2 >= var34.getFrameCount()) {
            throw Exceptions.newIOException("Image {0} has no HD frame {1}", new Object[]{var1, var2});
         }

         int var35 = var34.getFrameWidth(var2);
         int var13 = var34.getFrameHeight(var2);
         long var14 = this.getRectangleOrigin(var34, var1, var2, var5, var6, var7);
         int var16 = (int)(var14 >> 32);
         int var17 = (int)var14;
         float var18 = (var16 / 4.0F - this.cameraX) * this.scale;
         float var19 = (var17 / 4.0F - this.cameraY) * this.scale;
         float var20 = var18 + var35 / 4.0F * this.scale;
         float var21 = var19 + var13 / 4.0F * this.scale;
         if (!(var18 >= this.world.getViewWidth()) && !(var19 >= this.world.getViewHeight()) && !(var20 <= 0.0F) && !(var21 <= 0.0F)) {
            float var22 = var34.getFrameX(var2) / var10.textureWidth;
            float var23 = (var34.getFrameX(var2) + var35) / var10.textureWidth;
            float var24 = var34.getFrameY(var2) / var10.textureHeight;
            float var25 = (var34.getFrameY(var2) + var13) / var10.textureHeight;
            int var26 = var10.teamColorTexture != 0 ? var10.teamColorTexture : this.blackTexture;
            float var27 = 0.0F;
            float var28 = 0.0F;
            float var29 = 0.0F;
            float var30 = 0.0F;
            if (var3 == 8) {
               HdImageTextures var31 = this.acquireImage(210);
               if (var31 == null) {
                  return;
               }

               if (var8 >= var31.geometry.getFrameCount()) {
                  throw Exceptions.newIOException("The HD warp texture has no frame {0}", new Object[]{var8});
               }

               var26 = var31.diffuseTexture;
               var27 = var31.geometry.getFrameX(var8) / var31.textureWidth;
               var28 = var31.geometry.getFrameY(var8) / var31.textureHeight;
               var29 = (var31.geometry.getFrameX(var8) + var35) / var31.textureWidth;
               var30 = (var31.geometry.getFrameY(var8) + var13) / var31.textureHeight;
            }

            boolean var36 = this.lightingEnabled && (var3 == 1 || var3 == 2 || var3 == 14);
            int var32 = var10.diffuseTexture;
            int[] var33 = var36 ? var10.lightingTextures : null;
            if (var36 && (!var10.lightingData || (var34.getFrameFlags(var2) & 8) != 0)) {
               var32 = var10.unlitTexture;
               var26 = var10.keepsTeamColor ? var26 : this.blackTexture;
               var33 = this.defaultLightingTextures;
            }

            this.vertexFlip = var7 ? -1.0F : 1.0F;
            this.vertexLighting = var36 ? 1.0F : 0.0F;
            if (this.lighting != null && var36 && var9 == null) {
               this.addFrameLight(var1, var2, var16, var17, var35, var7);
            }

            this.selectBatch(var3, var32, var26, var33);
            this.appendQuad(var18, var19, var20, var21, var7 ? var23 : var22, var24, var7 ? var22 : var23, var25, var27, var28, var29, var30, var4, 0);
         }
      }
   }

   private long getRectangleOrigin(@NotNull HdFrameGeometry var1, int var2, int var3, int var4, int var5, boolean var6) throws IOException {
      long var7 = this.animationTextures != null && (var1.getFrameFlags(var3) & 1) == 0 ? this.findPlacementOffset(var3, var6) : -1L;
      int var9;
      int var10;
      if ((var1.getFrameFlags(var3) & 1) != 0 || this.animationTextures != null && var7 == -1L) {
         int var13 = var1.getCanvasWidth();
         int var12 = var4 * 4 - (var6 ? var13 - var13 / 2 : var13 / 2);
         var9 = var6 ? var12 + var13 - var1.getFrameXOffset(var3) - var1.getFrameWidth(var3) : var12 + var1.getFrameXOffset(var3);
         var10 = var5 * 4 - var1.getCanvasHeight() / 2 + var1.getFrameYOffset(var3);
      } else {
         int var11 = var7 != -1L ? (int)var7 : this.world.getFrameMapOffset(var2, var3, var6);
         var9 = (var4 + (short)var11) * 4;
         var10 = (var5 + (short)(var11 >>> 16)) * 4;
      }

      return (long)var9 << 32 | var10 & 4294967295L;
   }

   private long findPlacementOffset(int var1, boolean var2) {
      ScrImageSheet var3 = this.animationPlacement;
      if (var3 != null && var1 < var3.getFrameCount()) {
         try {
            SpriteSheet var4 = var3.getFrame(var1);
            SpriteFrame var5 = var4.getFrame(0);
            int var6 = var2 ? var4.getAnchorX() - var5.getX() - var5.getWidth() : var5.getX() - var4.getAnchorX();
            int var7 = var5.getY() - var4.getAnchorY();
            return var6 & 65535 | (var7 & 65535) << 16;
         } catch (IOException var8) {
            return -1L;
         }
      } else {
         return -1L;
      }
   }

   private void addFrameLight(int var1, int var2, int var3, int var4, int var5, boolean var6) {
      AnimLights var7 = this.assets.getLights(var1);
      if (var7.hasLight(var1, var2)) {
         int var8 = var7.getX(var1, var2);
         int var9 = var3 + (var6 ? var5 - var8 : var8);
         int var10 = var4 + var7.getY(var1, var2);
         float var11 = (var9 / 4.0F - this.cameraX) * this.scale;
         float var12 = (var10 / 4.0F - this.cameraY) * this.scale;
         float var13 = var7.getRadius(var1, var2) * this.scale;
         if (!(var11 + var13 < 0.0F)
            && !(var12 + var13 < 0.0F)
            && !(var11 - var13 > this.world.getViewWidth())
            && !(var12 - var13 > this.world.getViewHeight())) {
            this.lighting.addLight(var11, var12, var13, var7.getColor(var1, var2), var7.getIntensity(var1, var2) / 100.0F);
         }
      }
   }

   @Override
   public void finishScene() {
      if (this.sceneActive) {
         this.flush();
         if (STATISTICS && this.frameCounter % 600L == 0L) {
            LOGGER.debug(
               "HD STATS: frame {0}, {1} draw calls per frame, {2} MB textures, by mode {3}",
               new Object[]{
                  this.frameCounter,
                  this.drawCalls / this.frameCounter,
                  this.imageSet.getTextureBytes() >> 20,
                  Arrays.toString(Arrays.stream(this.modeDrawCalls).map(var1x -> var1x / this.frameCounter).toArray())
               }
            );
         }

         this.sceneActive = false;

         for (int var1 = 0; var1 < 6; var1++) {
            GL33C.glColorMaski(var1, true, true, true, true);
         }

         if (this.lightingEnabled && this.lighting != null) {
            this.lighting
               .resolve(
                  this.sceneColorTexture,
                  this.sceneEffectTexture,
                  this.world.getWorldFramebuffer(),
                  this.world.getViewWidth(),
                  this.world.getViewHeight(),
                  this.scale
               );
            GL33C.glBindVertexArray(this.vertexArray);
            this.finishFog();
         } else {
            GL33C.glBindFramebuffer(36160, this.world.getWorldFramebuffer());
            GL33C.glViewport(0, 0, this.sceneWidth, this.sceneHeight);
            GL33C.glColorMaski(2, false, false, false, false);
            GL33C.glColorMaski(0, true, true, true, true);
            GL33C.glColorMaski(1, true, true, true, true);
            GL33C.glDisable(3042);
            GL33C.glEnable(3089);
            GL33C.glScissor(0, this.sceneHeight - this.world.getViewHeight(), this.world.getViewWidth(), this.world.getViewHeight());
            this.compositeProgram.use();
            GL33C.glUniform2f(this.compositeFramebufferUniform, this.sceneWidth, this.sceneHeight);
            GL33C.glUniform1f(this.spriteWidthUniform, 1.0F / this.sceneWidth);
            GL33C.glActiveTexture(33985);
            GL33C.glBindTexture(3553, this.sceneEffectTexture);
            GL33C.glActiveTexture(33984);
            GL33C.glBindTexture(3553, this.sceneColorTexture);
            this.vertices.clear();
            this.appendQuad(0.0F, 0.0F, this.sceneWidth, this.sceneHeight, 0.0F, 1.0F, 1.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0);
            this.vertices.flip();
            GL33C.glBindVertexArray(this.vertexArray);
            GL33C.glBindBuffer(34962, this.vertexBuffer);
            GL33C.glDrawArrays(4, this.writeVertexRing(), 6);
            this.vertices.clear();
            GL33C.glColorMaski(2, true, true, true, true);
            this.finishFog();
         }
      }
   }

   private void finishFog() {
      if (this.fogTileFlags != null) {
         this.overlay.begin(true);
         this.overlay
            .drawFog(this.fogTileFlags, this.world.getMapWidth(), this.world.getMapHeight(), this.fogVisionMask, this.fogVisibleLevel, this.fogObserver);
         this.overlay.end(true);
         this.fogTileFlags = null;
      }

      this.drawPostFogImages();
      this.world.endExternalWorldPass();
   }

   private void drawPostFogImages() {
      if (!this.postFogImages.isEmpty()) {
         GL33C.glBindFramebuffer(36160, this.world.getWorldFramebuffer());
         GL33C.glViewport(0, 0, this.sceneWidth, this.sceneHeight);
         GL33C.glEnable(3089);
         GL33C.glScissor(0, this.sceneHeight - this.world.getViewHeight(), this.world.getViewWidth(), this.world.getViewHeight());

         for (int var1 = 2; var1 < 8; var1++) {
            GL33C.glColorMaski(var1, false, false, false, false);
         }

         this.program.use();
         GL33C.glUniform2f(this.framebufferUniform, this.sceneWidth, this.sceneHeight);
         GL33C.glUniform1i(this.deferredUniform, 0);
         GL33C.glBindVertexArray(this.vertexArray);
         this.vertices.clear();
         this.batchMode = -1;
         this.batchTexture = 0;
         boolean var11 = this.lightingEnabled;
         this.lightingEnabled = false;

         try {
            for (int[] var3 : this.postFogImages) {
               try {
                  this.drawSceneImage(var3[0], var3[1], var3[2], var3[3], var3[4], var3[5], var3[6], var3[7] != 0);
               } catch (IOException var9) {
               }
            }

            this.flush();
         } finally {
            this.lightingEnabled = var11;
            this.postFogImages.clear();

            for (int var6 = 0; var6 < 8; var6++) {
               GL33C.glColorMaski(var6, true, true, true, true);
            }
         }
      }
   }

   private void beginScene() {
      if (!this.sceneActive) {
         if (this.closed) {
            throw Exceptions.newIllegalStateException("The HD renderer is closed.", new Object[0]);
         }

         this.world.beginExternalWorldPass();
         this.sceneActive = true;
         this.frameCounter++;
         this.imageSet.beginFrame();
         this.fogRequested = false;
         this.postFogImages.clear();
         this.cameraX = this.world.getCameraX();
         this.cameraY = this.world.getCameraY();
         this.scale = this.world.getScale();
         int var1 = this.world.getFramebufferWidth();
         int var2 = this.world.getFramebufferHeight();
         if (this.sceneFramebuffer == 0) {
            this.sceneFramebuffer = GL33C.glGenFramebuffers();
            this.sceneColorTexture = GL33C.glGenTextures();
            this.sceneEffectTexture = GL33C.glGenTextures();
         }

         GL33C.glBindFramebuffer(36160, this.sceneFramebuffer);
         if (var1 != this.sceneWidth || var2 != this.sceneHeight) {
            for (int var6 : new int[]{this.sceneColorTexture, this.sceneEffectTexture}) {
               GL33C.glBindTexture(3553, var6);
               GL33C.glTexParameteri(3553, 10241, 9728);
               GL33C.glTexParameteri(3553, 10240, 9728);
               GL33C.glTexParameteri(3553, 10242, 33071);
               GL33C.glTexParameteri(3553, 10243, 33071);
               GL33C.glTexImage2D(3553, 0, 32856, var1, var2, 0, 6408, 5121, (ByteBuffer)null);
            }

            GL33C.glFramebufferTexture2D(36160, 36064, 3553, this.sceneColorTexture, 0);
            GL33C.glFramebufferTexture2D(36160, 36065, 3553, this.sceneEffectTexture, 0);
            if (GL33C.glCheckFramebufferStatus(36160) != 36053) {
               throw Exceptions.newIllegalStateException("The HD scene framebuffer is incomplete.", new Object[0]);
            }

            this.sceneWidth = var1;
            this.sceneHeight = var2;
         }

         GL33C.glViewport(0, 0, var1, var2);
         GL33C.glDisable(3089);
         GL33C.glColorMask(true, true, true, true);
         if (this.lightingEnabled && this.lighting != null) {
            this.lighting.attachTargets(var1, var2);
         } else {
            for (int var7 = 2; var7 < 6; var7++) {
               GL33C.glFramebufferTexture2D(36160, 36064 + var7, 3553, 0, 0);
            }

            GraphicsDevice.getCurrent().selectColorTargets(2);
         }

         GL33C.glClearBufferfv(6144, 0, CLEAR_COLOR);
         GL33C.glClearBufferfv(6144, 1, CLEAR_EFFECT);
         GL33C.glEnable(3089);
         GL33C.glScissor(0, var2 - this.world.getViewHeight(), this.world.getViewWidth(), this.world.getViewHeight());
         this.program.use();
         GL33C.glUniform2f(this.framebufferUniform, var1, var2);
         GL33C.glUniform1i(this.deferredUniform, this.lightingEnabled ? 1 : 0);
         GL33C.glBindVertexArray(this.vertexArray);
         this.vertices.clear();
         this.batchMode = -1;
         this.batchTexture = 0;
      }
   }

   @Nullable
   private HdImageTextures acquireImage(int var1) throws IOException {
      return this.imageSet.acquire(var1, this.streaming, 3000000L, this.frameCounter, this.imageUploadPreparation);
   }

   private void beforeImageUpload() {
      this.flush();
      this.batchTexture = 0;
   }

   private int getMegatileSlot(int var1) throws IOException {
      int var2 = this.megatileSlots[var1];
      if (var2 >= 0) {
         return var2;
      }

      this.flush();
      int var3 = this.megatileCount / 512;
      int var4 = this.megatileCount % 512;
      DdsFile var5 = this.assets.getMegatiles().getFrame(var1);
      int var6 = HdImageLoader.getInternalFormat(var5, this.compressedTextures);
      if (var3 == this.megatileArrayCount) {
         int var7 = GL33C.glGenTextures();
         GL33C.glBindTexture(35866, var7);
         GL33C.glTexParameteri(35866, 10241, 9729);
         GL33C.glTexParameteri(35866, 10240, 9729);
         GL33C.glTexParameteri(35866, 10242, 33071);
         GL33C.glTexParameteri(35866, 10243, 33071);
         GL33C.glTexParameteri(35866, 33085, 0);
         if (var6 != 32856) {
            int var8 = var5.getLevelSize(0);
            GL33C.glCompressedTexImage3D(35866, 0, var6, var5.getWidth(), var5.getHeight(), 512, 0, var8 * 512, 0L);
         } else {
            GL33C.glTexImage3D(35866, 0, 32856, var5.getWidth(), var5.getHeight(), 512, 0, 6408, 5121, (ByteBuffer)null);
         }

         this.megatileArrays[var3] = var7;
         this.megatileArrayCount++;
      }

      GL33C.glBindTexture(35866, this.megatileArrays[var3]);
      if (var6 != 32856) {
         ByteBuffer var18 = MemoryUtil.memAlloc(var5.getLevelSize(0));

         try {
            var5.copyLevel(0, var18);
            var18.flip();
            GL33C.glCompressedTexSubImage3D(35866, 0, 0, 0, var4, var5.getWidth(), var5.getHeight(), 1, var6, var18);
         } finally {
            MemoryUtil.memFree(var18);
         }
      } else {
         byte[] var19 = var5.decodeRgba();
         ByteBuffer var20 = MemoryUtil.memAlloc(var19.length);

         try {
            var20.put(var19).flip();
            GL33C.glPixelStorei(3317, 1);
            GL33C.glTexSubImage3D(35866, 0, 0, 0, var4, var5.getWidth(), var5.getHeight(), 1, 6408, 5121, var20);
         } finally {
            MemoryUtil.memFree(var20);
         }
      }

      var2 = var3 << 16 | var4;
      this.megatileSlots[var1] = var2;
      this.megatileCount++;
      this.batchTexture = 0;
      return var2;
   }

   private int uploadTexture(@NotNull DdsFile var1) {
      int var2 = HdImageLoader.getInternalFormat(var1, this.compressedTextures);
      int var3 = GL33C.glGenTextures();
      GL33C.glBindTexture(3553, var3);
      GL33C.glTexParameteri(3553, 10241, 9729);
      GL33C.glTexParameteri(3553, 10240, 9729);
      GL33C.glTexParameteri(3553, 10242, 33071);
      GL33C.glTexParameteri(3553, 10243, 33071);
      GL33C.glTexParameteri(3553, 33085, 0);
      if (var2 != 32856) {
         ByteBuffer var4 = MemoryUtil.memAlloc(var1.getLevelSize(0));

         try {
            var1.copyLevel(0, var4);
            var4.flip();
            GL33C.glCompressedTexImage2D(3553, 0, var2, var1.getWidth(), var1.getHeight(), 0, var4);
         } finally {
            MemoryUtil.memFree(var4);
         }
      } else {
         byte[] var13 = var1.decodeRgba();
         ByteBuffer var5 = MemoryUtil.memAlloc(var13.length);

         try {
            var5.put(var13).flip();
            GL33C.glPixelStorei(3317, 1);
            GL33C.glTexImage2D(3553, 0, 32856, var1.getWidth(), var1.getHeight(), 0, 6408, 5121, var5);
         } finally {
            MemoryUtil.memFree(var5);
         }
      }

      this.batchTexture = 0;
      return var3;
   }

   private void selectBatch(int var1, int var2, int var3, int @Nullable [] var4) {
      if (this.batchMode != var1 || this.batchTexture != var2 || this.batchSecondTexture != var3 || this.batchLayers != var4) {
         this.flush();
         this.batchMode = var1;
         this.batchTexture = var2;
         this.batchSecondTexture = var3;
         this.batchLayers = var4;
      }
   }

   private void appendQuad(
      float var1,
      float var2,
      float var3,
      float var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      float var12,
      float var13,
      int var14
   ) {
      if (this.vertices.remaining() < 78) {
         this.flush();
      }

      this.appendVertex(var1, var2, var5, var6, var9, var10, var13, var14);
      this.appendVertex(var3, var2, var7, var6, var11, var10, var13, var14);
      this.appendVertex(var3, var4, var7, var8, var11, var12, var13, var14);
      this.appendVertex(var1, var2, var5, var6, var9, var10, var13, var14);
      this.appendVertex(var3, var4, var7, var8, var11, var12, var13, var14);
      this.appendVertex(var1, var4, var5, var8, var9, var12, var13, var14);
   }

   private void appendVertex(float var1, float var2, float var3, float var4, float var5, float var6, float var7, int var8) {
      this.vertices
         .put(var1)
         .put(var2)
         .put(var3)
         .put(var4)
         .put(var5)
         .put(var6)
         .put(this.teamColor[0])
         .put(this.teamColor[1])
         .put(this.teamColor[2])
         .put(var7)
         .put(var8)
         .put(this.vertexFlip)
         .put(this.vertexLighting);
   }

   private void flush() {
      if (this.vertices.position() != 0) {
         this.vertices.flip();
         int var1 = this.batchMode;
         boolean var2 = var1 == 3 || var1 == 4 || var1 == 5;
         boolean var3 = var1 == 9;
         boolean var4 = var3 && this.lightingEnabled;
         GL33C.glColorMaski(0, !var2 && !var4, !var2 && !var4, !var2 && !var4, !var2 && !var4);
         if (var1 == 3) {
            GL33C.glColorMaski(1, false, true, false, true);
         } else if (var1 == 4) {
            GL33C.glColorMaski(1, false, false, true, true);
         } else if (var1 == 5) {
            GL33C.glColorMaski(1, true, false, false, true);
         } else {
            GL33C.glColorMaski(1, !var3, !var3, !var3, !var3);
         }

         GL33C.glEnable(3042);
         if (var1 == 0 || var1 == 16 || var1 == 17) {
            GL33C.glDisable(3042);
         } else if (var1 == 18) {
            GL33C.glBlendFuncSeparate(770, 771, 0, 771);
         } else {
            GL33C.glBlendFunc(770, 771);
         }

         GL33C.glUniform1i(this.modeUniform, var1);
         if (var1 != 0 && var1 != 16 && var1 != 17) {
            GL33C.glActiveTexture(33985);
            GL33C.glBindTexture(3553, this.batchSecondTexture != 0 ? this.batchSecondTexture : this.blackTexture);
            GL33C.glActiveTexture(33984);
            GL33C.glBindTexture(3553, this.batchTexture);
         } else {
            GL33C.glActiveTexture(33986);
            GL33C.glBindTexture(35866, this.batchTexture);
            if (this.water != null) {
               GL33C.glActiveTexture(33991);
               GL33C.glBindTexture(35866, this.water.getMaskTexture());
            }
         }

         if (this.lightingEnabled) {
            for (int var5 = 0; var5 < LIGHTING_LAYERS.length; var5++) {
               int var6 = this.batchLayers != null && var5 < this.batchLayers.length ? this.batchLayers[var5] : 0;
               GL33C.glActiveTexture(33987 + var5);
               GL33C.glBindTexture(3553, var6 != 0 ? var6 : this.blackTexture);
            }
         }

         GL33C.glActiveTexture(33984);
         GL33C.glBindBuffer(34962, this.vertexBuffer);
         int var7 = this.vertices.remaining() / 13;
         int var8 = this.writeVertexRing();
         this.drawCalls++;
         this.modeDrawCalls[var1]++;
         GL33C.glDrawArrays(4, var8, var7);
         this.vertices.clear();
      }
   }

   private int writeVertexRing() {
      long var1 = this.vertices.remaining() * 4L;
      long var3 = this.vertices.capacity() * 4L * 16L;
      if (this.vertexRingOffset + var1 > var3) {
         GL33C.glBufferData(34962, var3, 35040);
         this.vertexRingOffset = 0L;
      }

      long var5 = this.vertexRingOffset;
      GL33C.glBufferSubData(34962, var5, this.vertices);
      this.vertexRingOffset += var1;
      return (int)(var5 / 52L);
   }

   public void close() {
      if (!this.closed) {
         this.closed = true;
         IgnoreException.execute(
            new Callback[]{
               this::deleteSceneTarget,
               this::deleteSheetTextures,
               this.imageSet::releaseSheets,
               this::deleteMegatileTextures,
               this::deleteTileTextures,
               this::closePasses,
               this::deleteDrawObjects,
               this::closeImageSet
            }
         );
      }
   }

   private void deleteSceneTarget() {
      IgnoreException.execute(
         new Callback[]{
            () -> GL33C.glDeleteTextures(this.sceneEffectTexture),
            () -> GL33C.glDeleteTextures(this.sceneColorTexture),
            () -> GL33C.glDeleteFramebuffers(this.sceneFramebuffer)
         }
      );
   }

   private void deleteTileTextures() {
      if (this.foliageTextures != null) {
         for (int var1 = this.foliageTextures.length - 1; var1 >= 0; var1--) {
            int var2 = this.foliageTextures[var1];
            IgnoreException.execute(new Callback[]{() -> GL33C.glDeleteTextures(var2)});
         }
      }

      if (this.megatileArrays != null) {
         for (int var3 = this.megatileArrayCount - 1; var3 >= 0; var3--) {
            int var5 = this.megatileArrays[var3];
            IgnoreException.execute(new Callback[]{() -> GL33C.glDeleteTextures(var5)});
         }

         this.megatileArrayCount = 0;
      }

      if (this.creepEdgeTextures != null) {
         for (int var4 = this.creepEdgeTextures.length - 1; var4 >= 0; var4--) {
            int var6 = this.creepEdgeTextures[var4];
            IgnoreException.execute(new Callback[]{() -> GL33C.glDeleteTextures(var6)});
         }
      }
   }

   private void closePasses() {
      if (this.water != null) {
         IgnoreException.execute(new Callback[]{this.water::close});
      }

      if (this.overlay != null) {
         IgnoreException.execute(new Callback[]{this.overlay::close});
      }

      if (this.lighting != null) {
         IgnoreException.execute(new Callback[]{this.lighting::close});
      }
   }

   private void deleteDrawObjects() {
      if (this.defaultLightingTextures != null) {
         for (int var1 = this.defaultLightingTextures.length - 1; var1 >= 0; var1--) {
            int var2 = this.defaultLightingTextures[var1];
            IgnoreException.execute(new Callback[]{() -> GL33C.glDeleteTextures(var2)});
         }
      }

      IgnoreException.execute(
         new Callback[]{
            () -> GL33C.glDeleteTextures(this.blackTexture),
            () -> MemoryUtil.memFree(this.vertices),
            () -> GL33C.glDeleteBuffers(this.vertexBuffer),
            () -> GL33C.glDeleteVertexArrays(this.vertexArray),
            () -> this.compositeProgram.close(),
            () -> this.program.close()
         }
      );
   }

   private void closeImageSet() {
      if (this.ownsImageSet) {
         this.imageSet.close();
      }
   }
}
