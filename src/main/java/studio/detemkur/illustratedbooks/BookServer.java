package studio.detemkur.illustratedbooks;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.ServerStopping;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.EndTick;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.Disconnect;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.storage.LevelResource;

final class BookServer {
   private static final Map<ServerPlayer, BookServer.Upload> UPLOADS = new HashMap<>();
   private static final Map<ServerPlayer, BookServer.Download> DOWNLOADS = new HashMap<>();

   static void register() {
      ServerPlayNetworking.registerGlobalReceiver(BookPackets.Start.TYPE, (var0, var1) -> var1.server().execute(() -> start(var1.player(), var0)));
      ServerPlayNetworking.registerGlobalReceiver(BookPackets.Upload.TYPE, (var0, var1) -> var1.server().execute(() -> upload(var1.player(), var0.bytes())));
      ServerPlayNetworking.registerGlobalReceiver(BookPackets.Request.TYPE, (var0, var1) -> var1.server().execute(() -> request(var1.player(), var0)));
      ServerPlayNetworking.registerGlobalReceiver(BookPackets.Place.TYPE, (var0, var1) -> var1.server().execute(() -> place(var1.player(), var0)));
      ServerPlayNetworking.registerGlobalReceiver(BookPackets.Sign.TYPE, (var0, var1) -> var1.server().execute(() -> sign(var1.player(), var0)));
      ServerPlayNetworking.registerGlobalReceiver(BookPackets.Text.TYPE, (var0, var1) -> var1.server().execute(() -> {
         ItemStack var2 = book(var1.player(), var0.slot());
         if (editable(var2) && var0.page() >= 0 && var0.page() < 16 && var0.text().length() <= 2048) {
            IllustratedBooks.page(var2, var0.page(), null, var0.text());
            sync(var1.player());
         }
      }));
      ServerTickEvents.END_SERVER_TICK.register((EndTick)var0 -> {
         UPLOADS.entrySet().removeIf(var0x -> {
            BookServer.Upload var1 = var0x.getValue();
            if (System.nanoTime() - var1.activity < 60000000000L) {
               return false;
            }

            var1.close();
            status(var0x.getKey(), 6);
            return true;
         });
         DOWNLOADS.entrySet().removeIf(var0x -> !send(var0x.getKey(), var0x.getValue()));
      });
      ServerPlayConnectionEvents.DISCONNECT.register((Disconnect)(var0, var1) -> clear(var0.player));
      ServerLifecycleEvents.SERVER_STOPPING.register((ServerStopping)var0 -> {
         UPLOADS.values().forEach(BookServer.Upload::close);
         UPLOADS.clear();
         DOWNLOADS.values().forEach(BookServer.Download::close);
         DOWNLOADS.clear();
      });
   }

   private static void clear(ServerPlayer var0) {
      BookServer.Upload var1 = UPLOADS.remove(var0);
      if (var1 != null) {
         var1.close();
      }

      BookServer.Download var2 = DOWNLOADS.remove(var0);
      if (var2 != null) {
         var2.close();
      }
   }

   static ItemStack book(ServerPlayer var0, int var1) {
      if (var1 >= 0 && var1 < var0.getInventory().getContainerSize() && !var0.isSpectator()) {
         ItemStack var2 = var0.getInventory().getItem(var1);
         return var2.is(IllustratedBooks.BOOK) ? var2 : ItemStack.EMPTY;
      } else {
         return ItemStack.EMPTY;
      }
   }

   private static Path directory(ServerLevel var0) {
      return var0.getServer().getWorldPath(LevelResource.ROOT).resolve("illustratedbooks");
   }

   private static boolean editable(ItemStack var0) {
      return !var0.isEmpty() && !IllustratedBooks.signed(var0);
   }

   private static boolean validPage(int var0, int var1) {
      return var0 >= 0 && var0 < 16 && var1 >= 0 && var1 < 3;
   }

   private static void place(ServerPlayer var0, BookPackets.Place var1) {
      ItemStack var2 = book(var0, var1.slot());
      if (editable(var2) && validPage(var1.page(), var1.index()) && Illustration.finite(var1.x(), var1.y(), var1.width(), var1.height())) {
         Illustration var3 = IllustratedBooks.picture(var2, var1.page(), var1.index());
         if (var3 != null) {
            IllustratedBooks.picture(var2, var1.page(), var1.index(), var1.remove() ? null : var3.placed(var1.x(), var1.y(), var1.width(), var1.height()));
            sync(var0);
         }
      }
   }

   private static void sign(ServerPlayer var0, BookPackets.Sign var1) {
      ItemStack var2 = book(var0, var1.slot());
      String var3 = var1.title().strip();
      if (editable(var2) && !UPLOADS.containsKey(var0) && !var3.isEmpty() && var3.length() <= 32 && !var3.codePoints().anyMatch(Character::isISOControl)) {
         ArrayList var4 = new ArrayList();

         for (int var5 = 0; var5 < 16; var5++) {
            var4.add(Filterable.passThrough(Component.literal(IllustratedBooks.text(var2, var5))));
         }

         var2.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(var3), var0.getGameProfile().name(), 0, var4, true));
         var2.set(DataComponents.CUSTOM_NAME, Component.literal(var3));
         var2.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
         sync(var0);
         status(var0, 7);
      } else {
         status(var0, 3);
      }
   }

   private static void start(ServerPlayer var0, BookPackets.Start var1) {
      if (UPLOADS.containsKey(var0)) {
         status(var0, 5);
      } else {
         ItemStack var2 = book(var0, var1.slot());
         if (!editable(var2) || !validPage(var1.page(), var1.index())) {
            status(var0, 3);
         } else if (var1.size() == 0) {
            IllustratedBooks.picture(var2, var1.page(), var1.index(), null);
            sync(var0);
            status(var0, 2);
         } else if (var1.size() >= 45 && var1.size() <= 75497472) {
            Path var3 = null;

            try {
               var3 = Files.createTempFile(Files.createDirectories(directory(var0.level())), "upload-", ".tmp");
               UPLOADS.put(var0, new BookServer.Upload(var0.level(), var2, var1.slot(), var1.page(), var1.index(), var3, var1.size()));
               status(var0, 0);
            } catch (IOException var5) {
               delete(var3);
               status(var0, 6);
            }
         } else {
            status(var0, 4);
         }
      }
   }

   private static void upload(ServerPlayer var0, byte[] var1) {
      BookServer.Upload var2 = UPLOADS.get(var0);
      if (var2 != null && var2.stream != null) {
         if (book(var0, var2.slot) == var2.book && editable(var2.book) && var0.level() == var2.level && var1.length != 0 && var1.length <= var2.remaining) {
            try {
               var2.stream.write(var1);
               var2.remaining -= var1.length;
               var2.activity = System.nanoTime();
               if (var2.remaining > 0) {
                  return;
               }

               var2.stream.close();
               var2.stream = null;
            } catch (IOException var4) {
               UPLOADS.remove(var0);
               var2.close();
               status(var0, 6);
               return;
            }

            MinecraftServer var3 = var2.level.getServer();
            CompletableFuture.<String>supplyAsync(() -> {
               try {
                  String var1x = PngFile.verify(var2.file);
                  BufferedImage var2x = ImageIO.read(var2.file.toFile());
                  if (var2x == null) {
                     return "";
                  }

                  var2x.flush();
                  return var1x;
               } catch (IOException | RuntimeException var3x) {
                  return "";
               }
            }).whenComplete((var3x, var4x) -> {
               if (var3.isStopped()) {
                  delete(var2.file);
               } else {
                  var3.execute(() -> finish(var0, var2, var4x == null ? var3x : ""));
               }
            });
         } else {
            UPLOADS.remove(var0);
            var2.close();
            status(var0, 3);
         }
      }
   }

   private static void finish(ServerPlayer var0, BookServer.Upload var1, String var2) {
      try {
         if (!UPLOADS.remove(var0, var1)) {
            return;
         }

         if (book(var0, var1.slot) != var1.book || !editable(var1.book) || var0.level() != var1.level) {
            status(var0, 3);
            return;
         }

         if (PngFile.isId(var2)) {
            PngFile.Header var3 = PngFile.header(var1.file);
            Path var4 = directory(var1.level).resolve(var2 + ".png");
            if (!Files.exists(var4)) {
               try {
                  Files.move(var1.file, var4, StandardCopyOption.ATOMIC_MOVE);
               } catch (AtomicMoveNotSupportedException var11) {
                  Files.move(var1.file, var4);
               }
            }

            float var5 = 0.65F;
            float var6 = var5 * 114.0F * var3.height() / (126.0F * var3.width());
            if (var6 > 0.65F) {
               var5 *= 0.65F / var6;
               var6 = 0.65F;
            }

            IllustratedBooks.picture(
               var1.book, var1.page, var1.index, new Illustration(var2, 0.08F + var1.index * 0.05F, 0.08F + var1.index * 0.05F, var5, var6)
            );
            sync(var0);
            status(var0, 1);
            return;
         }

         status(var0, 4);
      } catch (IOException var12) {
         status(var0, 6);
         return;
      } finally {
         delete(var1.file);
      }
   }

   private static boolean contains(ItemStack var0, String var1) {
      for (int var2 = 0; var2 < 16; var2++) {
         for (int var3 = 0; var3 < 3; var3++) {
            Illustration var4 = IllustratedBooks.picture(var0, var2, var3);
            if (var4 != null && var4.id().equals(var1)) {
               return true;
            }
         }
      }

      return false;
   }

   private static void request(ServerPlayer var0, BookPackets.Request var1) {
      ItemStack var2 = book(var0, var1.slot());
      if (!DOWNLOADS.containsKey(var0)
         && PngFile.isId(var1.id())
         && !var2.isEmpty()
         && contains(var2, var1.id())
         && ServerPlayNetworking.canSend(var0, BookPackets.Image.TYPE)) {
         try {
            Path var3 = directory(var0.level()).resolve(var1.id() + ".png");
            long var4 = Files.size(var3);
            if (var4 >= 45L && var4 <= 75497472L) {
               DOWNLOADS.put(var0, new BookServer.Download(var0.level(), var2, var1.slot(), var1.id(), (int)var4, Files.newInputStream(var3)));
            }
         } catch (IOException var6) {
         }
      }
   }

   private static boolean send(ServerPlayer var0, BookServer.Download var1) {
      if (var0.level() == var1.level && book(var0, var1.slot) == var1.book && contains(var1.book, var1.id)) {
         try {
            for (int var2 = 0; var2 < 8 && var1.remaining > 0; var2++) {
               int var3 = Math.min(var1.remaining, 32768);
               byte[] var4 = var1.stream.readNBytes(var3);
               if (var4.length != var3) {
                  break;
               }

               ServerPlayNetworking.send(var0, new BookPackets.Image(var1.id, var1.size, var4));
               var1.remaining -= var3;
            }

            if (var1.remaining > 0 && var1.stream.available() > 0) {
               return true;
            }
         } catch (IOException var5) {
         }
      }

      var1.close();
      return false;
   }

   private static void sync(ServerPlayer var0) {
      var0.inventoryMenu.broadcastChanges();
      var0.containerMenu.broadcastChanges();
   }

   private static void status(ServerPlayer var0, int var1) {
      if (ServerPlayNetworking.canSend(var0, BookPackets.Status.TYPE)) {
         ServerPlayNetworking.send(var0, new BookPackets.Status(var1));
      }
   }

   private static void delete(Path var0) {
      if (var0 != null) {
         try {
            Files.deleteIfExists(var0);
         } catch (IOException var2) {
            var0.toFile().deleteOnExit();
         }
      }
   }

   private static final class Download {
      final ServerLevel level;
      final ItemStack book;
      final int slot;
      final int size;
      final String id;
      final InputStream stream;
      int remaining;

      Download(ServerLevel var1, ItemStack var2, int var3, String var4, int var5, InputStream var6) {
         this.level = var1;
         this.book = var2;
         this.slot = var3;
         this.id = var4;
         this.size = var5;
         this.stream = var6;
         this.remaining = var5;
      }

      void close() {
         try {
            this.stream.close();
         } catch (IOException var2) {
         }
      }
   }

   private static final class Upload {
      final ServerLevel level;
      final ItemStack book;
      final int slot;
      final int page;
      final int index;
      final Path file;
      OutputStream stream;
      int remaining;
      long activity = System.nanoTime();

      Upload(ServerLevel var1, ItemStack var2, int var3, int var4, int var5, Path var6, int var7) throws IOException {
         this.level = var1;
         this.book = var2;
         this.slot = var3;
         this.page = var4;
         this.index = var5;
         this.file = var6;
         this.remaining = var7;
         this.stream = Files.newOutputStream(var6);
      }

      void close() {
         try {
            if (this.stream != null) {
               this.stream.close();
            }
         } catch (IOException var2) {
         }

         BookServer.delete(this.file);
      }
   }
}
