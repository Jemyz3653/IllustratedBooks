package studio.detemkur.illustratedbooks;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents.ModifyOutput;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public final class IllustratedBooks implements ModInitializer {
   public static final String ID = "illustratedbooks";
   public static final int PAGES = 16;
   public static final int IMAGES_PER_PAGE = 3;
   public static Item BOOK;

   public static Identifier id(String var0) {
      return Identifier.fromNamespaceAndPath("illustratedbooks", var0);
   }

   public void onInitialize() {
      ResourceKey var1 = ResourceKey.create(Registries.ITEM, id("illustrated_book"));
      BOOK = Registry.register(BuiltInRegistries.ITEM, var1, new IllustratedBooks.BookItem(new Properties().setId(var1).stacksTo(1)));
      CreativeModeTabEvents.modifyOutputEvent(
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath("minecraft", "tools_and_utilities"))
         )
         .register((ModifyOutput)var0 -> var0.accept(BOOK));
      BookPackets.register();
      BookServer.register();
   }

   public static String picture(ItemStack var0, int var1) {
      Illustration var2 = picture(var0, var1, 0);
      return var2 == null ? "" : var2.id();
   }

   public static Illustration picture(ItemStack var0, int var1, int var2) {
      if (var0.is(BOOK) && var1 >= 0 && var1 < 16 && var2 >= 0 && var2 < 3) {
         CompoundTag var3 = var0.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
         CompoundTag var4 = var3.getCompoundOrEmpty("picture_" + var1 + "_" + var2);
         String var5 = var4.getStringOr("id", var2 == 0 ? var3.getStringOr("image_" + var1, "") : "");
         if (!PngFile.isId(var5)) {
            return null;
         }

         float var6 = var4.getFloatOr("x", 0.1F);
         float var7 = var4.getFloatOr("y", 0.1F);
         float var8 = var4.getFloatOr("width", 0.8F);
         float var9 = var4.getFloatOr("height", 0.4F);
         if (!Illustration.finite(var6, var7, var8, var9)) {
            var6 = 0.1F;
            var7 = 0.1F;
            var8 = 0.8F;
            var9 = 0.4F;
         }

         return new Illustration(var5, 0.0F, 0.0F, 1.0F, 1.0F).placed(var6, var7, var8, var9);
      } else {
         return null;
      }
   }

   public static void picture(ItemStack var0, int var1, int var2, Illustration var3) {
      CompoundTag var4 = var0.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      String var5 = "picture_" + var1 + "_" + var2;
      if (var2 == 0) {
         var4.remove("image_" + var1);
      }

      if (var3 == null) {
         var4.remove(var5);
      } else {
         CompoundTag var6 = new CompoundTag();
         var6.putString("id", var3.id());
         var6.putFloat("x", var3.x());
         var6.putFloat("y", var3.y());
         var6.putFloat("width", var3.width());
         var6.putFloat("height", var3.height());
         var4.put(var5, var6);
      }

      var0.set(DataComponents.CUSTOM_DATA, CustomData.of(var4));
   }

   public static boolean signed(ItemStack var0) {
      return var0.has(DataComponents.WRITTEN_BOOK_CONTENT);
   }

   public static String text(ItemStack var0, int var1) {
      return var0.is(BOOK) && var1 >= 0 && var1 < 16
         ? var0.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("text_" + var1, "")
         : "";
   }

   public static void page(ItemStack var0, int var1, String var2, String var3) {
      CompoundTag var4 = var0.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      if (var2 != null) {
         if (var2.isEmpty()) {
            var4.remove("image_" + var1);
         } else {
            var4.putString("image_" + var1, var2);
         }
      }

      if (var3 != null) {
         var4.putString("text_" + var1, var3);
      }

      var0.set(DataComponents.CUSTOM_DATA, CustomData.of(var4));
   }

   private static final class BookItem extends Item {
      BookItem(Properties var1) {
         super(var1);
      }

      @Override
      public InteractionResult use(Level var1, Player var2, InteractionHand var3) {
         if (var2 instanceof ServerPlayer var4 && ServerPlayNetworking.canSend(var4, BookPackets.Open.TYPE)) {
            int var5 = var3 == InteractionHand.OFF_HAND ? 40 : var2.getInventory().getSelectedSlot();
            ServerPlayNetworking.send(var4, new BookPackets.Open(var5));
         }

         return InteractionResult.SUCCESS;
      }
   }
}
