package org.fogofwarlabs.sc4j.scr.pkj;

import org.fogofwarlabs.sc4j.scr.game.extension.ScrGameExtension;
import org.fogofwarlabs.sc4j.scr.game.extension.ScrGamePlugin;
import org.fogofwarlabs.sc4j.scr.game.state.Game;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PkjIdleWorkerExtension implements ScrGameExtension {
   @Nullable
   @Override
   public ScrGamePlugin createPlugin(@NotNull Game var1) {
      return new PkjIdleWorkerPlugin(var1);
   }
}
