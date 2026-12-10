package studio.detemkur.illustratedbooks;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class IllustratedBooksClient implements ClientModInitializer {
   private static IllustratedBooksClient.Upload active;

   public void onInitializeClient() {
      ClientPlayNetworking.registerGlobalReceiver(BookPackets.Open.TYPE, (var0, var1) -> {
         if (active == null) {
            var1.client().gui.setScreen(new BookScreen(var0.slot()));
         }
      });
      ClientPlayNetworking.registerGlobalReceiver(BookPackets.Status.TYPE, (var0, var1) -> onStatus(var0));
      ClientPlayNetworking.registerGlobalReceiver(BookPackets.Image.TYPE, (var0, var1) -> BookTextures.receive(var0));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)var0 -> {
         uploadTick();
         BookTextures.tick();
      });
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(var0, var1) -> var1.execute(() -> {
         reset();
         BookTextures.clear();
      }));
   }

   static boolean busy() {
      return active != null;
   }

   static int progress(BookScreen var0) {
      return active != null && active.screen == var0 && active.total != 0 ? (int)(((long)active.total - active.remaining) * 100L / active.total) : -1;
   }

   static void start(BookScreen var0, int var1, int var2, int var3, Path var4) throws IOException {
      long var5 = var4 == null ? 0L : Files.size(var4);
      if (active == null && (var4 == null || var5 >= 45L) && var5 <= 75497472L && ClientPlayNetworking.canSend(BookPackets.Start.TYPE)) {
         active = new IllustratedBooksClient.Upload(var0, var4 == null ? null : Files.newInputStream(var4), (int)var5);
         ClientPlayNetworking.send(new BookPackets.Start(var1, var2, var3, (int)var5));
      } else {
         throw new IOException("Unable to start upload");
      }
   }

   private static void onStatus(BookPackets.Status var0) {
      if (active == null) {
         if (Minecraft.getInstance().gui.screen() instanceof BookScreen var1) {
            if (var0.code() == 7) {
               var1.signed();
            } else if (var0.code() == 3) {
               var1.setStatus(Component.translatable("illustratedbooks.denied"));
            }
         }
      } else if (var0.code() == 0) {
         active.ready = true;
      } else {
         switch (var0.code()) {
            case 1:
               finish("saved");
               break;
            case 2:
               active.screen.clearPreview();
               finish("cleared");
               break;
            case 3:
               finish("denied");
               break;
            case 4:
               finish("bad_png");
               break;
            case 5:
               finish("busy");
               break;
            default:
               finish("io_error");
         }
      }
   }

   private static void uploadTick() {
      if (active != null) {
         if (System.nanoTime() - active.lastActivity > 60000000000L) {
            finish("io_error");
         } else if (active.ready && active.stream != null && active.remaining != 0) {
            try {
               for (int var0 = 0; var0 < 8 && active.remaining > 0; var0++) {
                  int var1 = Math.min(active.remaining, 32768);
                  byte[] var2 = active.stream.readNBytes(var1);
                  if (var2.length != var1) {
                     throw new IOException("File changed during upload");
                  }

                  ClientPlayNetworking.send(new BookPackets.Upload(var2));
                  active.remaining -= var2.length;
                  active.lastActivity = System.nanoTime();
               }

               if (active.remaining == 0) {
                  active.stream.close();
               }
            } catch (IOException | IllegalStateException var3) {
               finish("io_error");
            }
         }
      }
   }

   private static void finish(String var0) {
      BookScreen var1 = active.screen;
      reset();
      MutableComponent var2 = Component.translatable("illustratedbooks." + var0);
      if (Minecraft.getInstance().gui.screen() == var1) {
         var1.setStatus(var2);
      } else if (Minecraft.getInstance().player != null) {
         Minecraft.getInstance().player.sendOverlayMessage(var2);
      }
   }

   private static void reset() {
      if (active != null && active.stream != null) {
         try {
            active.stream.close();
         } catch (IOException var1) {
         }
      }

      active = null;
   }

   private static final class Upload {
      final BookScreen screen;
      final InputStream stream;
      final int total;
      int remaining;
      boolean ready;
      long lastActivity = System.nanoTime();

      Upload(BookScreen var1, InputStream var2, int var3) {
         this.screen = var1;
         this.stream = var2;
         this.total = var3;
         this.remaining = var3;
      }
   }
}
