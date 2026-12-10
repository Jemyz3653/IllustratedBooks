package studio.detemkur.illustratedbooks;

public record Illustration(String id, float x, float y, float width, float height) {
   public static boolean finite(float... var0) {
      for (float var4 : var0) {
         if (!Float.isFinite(var4)) {
            return false;
         }
      }

      return true;
   }

   public Illustration placed(float var1, float var2, float var3, float var4) {
      if (!finite(var1, var2, var3, var4)) {
         throw new IllegalArgumentException("Non-finite image bounds");
      }

      var3 = Math.clamp(var3, 0.02F, 1.0F);
      var4 = Math.clamp(var4, 0.02F, 1.0F);
      return new Illustration(this.id, Math.clamp(var1, 0.0F, 1.0F - var3), Math.clamp(var2, 0.0F, 1.0F - var4), var3, var4);
   }
}
