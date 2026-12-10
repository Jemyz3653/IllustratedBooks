package studio.detemkur.illustratedbooks;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

final class BookTextures {
   private static final long TEXTURE_BYTES = 100663296L;
   private static final long TIMEOUT = 15000000000L;
   private static final long RETRY = 15000000000L;
   private static final Map<String, BookTextures.Texture> TEXTURES = new LinkedHashMap<>(16, 0.75F, true);
   private static final Map<String, Long> RETRIES = new HashMap<>();
   private static BookTextures.Transfer transfer;
   private static long bytes;

   private BookTextures() {
   }

   static BookTextures.Texture get(String var0) {
      return TEXTURES.get(var0);
   }

   static void request(int var0, String var1) {
      if (transfer == null
         && PngFile.isId(var1)
         && !TEXTURES.containsKey(var1)
         && RETRIES.getOrDefault(var1, 0L) <= System.nanoTime()
         && ClientPlayNetworking.canSend(BookPackets.Request.TYPE)) {
         transfer = new BookTextures.Transfer(var1);
         ClientPlayNetworking.send(new BookPackets.Request(var0, var1));
      }
   }

   static void receive(BookPackets.Image var0) {
      BookTextures.Transfer var1 = transfer;
      if (var1 != null && !var1.decoding && var1.id.equals(var0.id())) {
         try {
            if (var1.stream == null) {
               if (var0.size() < 45 || var0.size() > 75497472) {
                  throw new IOException("Image too large");
               }

               var1.path = Files.createTempFile("cardboard-stand-", ".png");
               var1.stream = new BufferedOutputStream(Files.newOutputStream(var1.path));
               var1.remaining = var0.size();
            }

            if (var0.bytes().length == 0 || var0.bytes().length > var1.remaining) {
               throw new IOException("Unexpected packet size");
            }

            var1.stream.write(var0.bytes());
            var1.remaining = var1.remaining - var0.bytes().length;
            var1.activity = System.nanoTime();
            if (var1.remaining == 0) {
               decode(var1);
            }
         } catch (IOException var3) {
            fail(var1, var3);
         }
      }
   }

   private static void decode(BookTextures.Transfer var0) throws IOException {
      var0.stream.close();
      var0.stream = null;
      var0.decoding = true;
      int var1 = Math.min(2048, RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize());
      CompletableFuture.<NativeImage>supplyAsync(() -> {
         try {
            if (!PngFile.verify(var0.path).equals(var0.id)) {
               throw new IOException("Incorrect image digest");
            } else {
               return read(var0.path, var1);
            }
         } catch (IOException | RuntimeException var6) {
            throw new CompletionException(var6);
         } finally {
            delete(var0.path);
         }
      }).whenComplete((var1x, var2) -> Minecraft.getInstance().execute(() -> {
         if (transfer != var0) {
            if (var1x != null) {
               var1x.close();
            }
         } else if (var2 != null) {
            fail(var0, var2);
         } else {
            try {
               cache(var0.id, var1x);
               transfer = null;
            } catch (RuntimeException var4) {
               var1x.close();
               fail(var0, var4);
            }
         }
      }));
   }

   private static NativeImage read(Path var0, int var1) throws IOException {
      PngFile.Header var2 = PngFile.header(var0);
      if (var2.width() <= var1 && var2.height() <= var1) {
         try (InputStream var23 = Files.newInputStream(var0)) {
            return NativeImage.read(var23);
         }
      } else {
         try (ImageInputStream var3 = ImageIO.createImageInputStream(var0.toFile())) {
            ImageReader var4 = ImageIO.getImageReadersByFormatName("png").next();

            try {
               var4.setInput(var3, true, true);
               int var5 = Math.max(1, Math.ceilDiv(Math.max(var2.width(), var2.height()), var1));
               ImageReadParam var6 = var4.getDefaultReadParam();
               var6.setSourceSubsampling(var5, var5, 0, 0);
               BufferedImage var7 = var4.read(0, var6);
               NativeImage var8 = new NativeImage(var7.getWidth(), var7.getHeight(), false);
               int[] var9 = new int[var7.getWidth()];

               for (int var10 = 0; var10 < var7.getHeight(); var10++) {
                  var7.getRGB(0, var10, var9.length, 1, var9, 0, var9.length);

                  for (int var11 = 0; var11 < var9.length; var11++) {
                     var8.setPixel(var11, var10, var9[var11]);
                  }
               }

               return var8;
            } finally {
               var4.dispose();
            }
         }
      }
   }

   private static void cache(String var0, NativeImage var1) {
      Identifier var2 = IllustratedBooks.id("picture/" + var0);
      BookTextures.Texture var3 = new BookTextures.Texture(var2, var1.getWidth(), var1.getHeight());
      TextureManager var4 = Minecraft.getInstance().getTextureManager();
      Iterator var5 = TEXTURES.values().iterator();

      while ((bytes + var3.bytes() > 100663296L || TEXTURES.size() >= 128) && var5.hasNext()) {
         BookTextures.Texture var6 = (BookTextures.Texture)var5.next();
         var4.release(var6.name());
         bytes = bytes - var6.bytes();
         var5.remove();
      }

      var4.registerProvider(var2, new PictureTextureProvider(var1));
      TEXTURES.put(var0, var3);
      bytes = bytes + var3.bytes();
   }

   static void tick() {
      long var0 = System.nanoTime();
      if (transfer != null && !transfer.decoding && var0 - transfer.activity > 15000000000L) {
         fail(transfer, null);
      }

      RETRIES.values().removeIf(var2 -> var2 < var0);
   }

   static void clear() {
      if (transfer != null && !transfer.decoding) {
         transfer.close();
      }

      transfer = null;
      RETRIES.clear();
      TextureManager var0 = Minecraft.getInstance().getTextureManager();
      TEXTURES.values().forEach(var1 -> var0.release(var1.name()));
      TEXTURES.clear();
      bytes = 0L;
   }

   private static void fail(BookTextures.Transfer var0, Throwable var1) {
      var0.close();
      RETRIES.put(var0.id, System.nanoTime() + 15000000000L);
      transfer = null;
      if (var1 != null) {
         LoggerFactory.getLogger("illustratedbooks").debug("Could not load book image", var1);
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

   record Texture(Identifier name, int width, int height) {
      long bytes() {
         return (long)this.width * this.height * 4L;
      }
   }

   private static final class Transfer {
      final String id;
      Path path;
      OutputStream stream;
      long activity = System.nanoTime();
      int remaining;
      boolean decoding;

      Transfer(String var1) {
         this.id = var1;
      }

      void close() {
         try {
            if (this.stream != null) {
               this.stream.close();
            }
         } catch (IOException var2) {
         }

         BookTextures.delete(this.path);
      }
   }
}
