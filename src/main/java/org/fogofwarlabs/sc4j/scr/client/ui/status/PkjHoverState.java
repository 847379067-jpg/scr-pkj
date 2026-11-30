package org.fogofwarlabs.sc4j.scr.client.ui.status;

public final class PkjHoverState {
   private static final long HOVER_TIMEOUT_MILLIS = 250L;
   private static volatile long siegeHoveredAt;

   public static void setSiegeHovered(boolean var0) {
      siegeHoveredAt = var0 ? System.currentTimeMillis() : 0L;
   }

   public static boolean isSiegeHovered() {
      long var0 = siegeHoveredAt;
      return var0 != 0L && System.currentTimeMillis() - var0 < 250L;
   }

   private PkjHoverState() {
   }
}
