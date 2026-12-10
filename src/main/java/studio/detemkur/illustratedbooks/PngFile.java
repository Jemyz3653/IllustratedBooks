package studio.detemkur.illustratedbooks;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

public final class PngFile {
   public static final int MAX_EDGE = 4096;
   public static final int MAX_BYTES = 75497472;
   private static final byte[] SIGNATURE = new byte[]{-119, 80, 78, 71, 13, 10, 26, 10};
   private static final int IHDR = 1229472850;
   private static final int IDAT = 1229209940;
   private static final int IEND = 1229278788;
   private static final Pattern ID = Pattern.compile("[a-f0-9]{64}");

   private PngFile() {
   }

   public static boolean isId(String var0) {
      return ID.matcher(var0).matches();
   }

   public static PngFile.Header header(Path var0) throws IOException {
      long var1 = Files.size(var0);
      if (var1 <= 75497472L && var1 >= 45L) {
         try (DataInputStream var3 = new DataInputStream(Files.newInputStream(var0))) {
            return header(var3);
         }
      } else {
         throw new IOException("Invalid PNG file size");
      }
   }

   private static PngFile.Header header(DataInputStream var0) throws IOException {
      if (Arrays.equals(var0.readNBytes(8), SIGNATURE) && var0.readInt() == 13 && var0.readInt() == 1229472850) {
         int var1 = var0.readInt();
         int var2 = var0.readInt();
         if (var1 >= 1 && var2 >= 1 && var1 <= 4096 && var2 <= 4096) {
            return new PngFile.Header(var1, var2);
         } else {
            throw new IOException("PNG exceeds 4096 pixels per side");
         }
      } else {
         throw new IOException("Expected a PNG with IHDR");
      }
   }

   public static String verify(Path var0) throws IOException {
      long var1 = Files.size(var0);
      if (var1 >= 45L && var1 <= 75497472L) {
         MessageDigest var3 = sha256();

         try (
            BufferedInputStream var4 = new BufferedInputStream(Files.newInputStream(var0));
            DigestInputStream var5 = new DigestInputStream(var4, var3);
            DataInputStream var6 = new DataInputStream(var5);
         ) {
            PngFile.Header var7 = header(var6);
            byte[] var8 = var6.readNBytes(5);
            CRC32 var9 = new CRC32();
            update(var9, 1229472850);
            update(var9, var7.width());
            update(var9, var7.height());
            var9.update(var8);
            if (var6.readInt() != (int)var9.getValue()) {
               throw new IOException("Incorrect PNG header checksum");
            }

            long var10 = var1 - 33L;
            byte[] var12 = new byte[32768];
            boolean var13 = false;
            int var14 = 0;

            while (var10 >= 12L && var14++ < 32768) {
               int var15 = var6.readInt();
               int var16 = var6.readInt();
               if (var15 < 0 || var15 > var10 - 12L || var16 == 1229472850) {
                  throw new IOException("Invalid PNG chunk");
               }

               var9.reset();
               update(var9, var16);
               int var17 = var15;

               while (var17 > 0) {
                  int var18 = Math.min(var17, var12.length);
                  var6.readFully(var12, 0, var18);
                  var9.update(var12, 0, var18);
                  var17 -= var18;
               }

               if (var6.readInt() != (int)var9.getValue()) {
                  throw new IOException("Incorrect PNG chunk checksum");
               }

               var10 -= var15 + 12L;
               if (var16 == 1229209940 && var15 > 0) {
                  var13 = true;
               }

               if (var16 == 1229278788 && var13 && var15 == 0 && var10 == 0L) {
                  return HexFormat.of().formatHex(var3.digest());
               }

               if (var16 == 1229278788) {
                  break;
               }
            }

            throw new IOException("Incomplete PNG");
         }
      } else {
         throw new IOException("Invalid PNG file size");
      }
   }

   private static void update(CRC32 var0, int var1) {
      for (byte var2 = 24; var2 >= 0; var2 -= 8) {
         var0.update(var1 >>> var2);
      }
   }

   private static MessageDigest sha256() {
      try {
         return MessageDigest.getInstance("SHA-256");
      } catch (NoSuchAlgorithmException var1) {
         throw new AssertionError(var1);
      }
   }

   public record Header(int width, int height) {
   }
}
