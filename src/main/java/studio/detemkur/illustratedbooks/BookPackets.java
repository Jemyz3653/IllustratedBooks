package studio.detemkur.illustratedbooks;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public final class BookPackets {
   public static final int CHUNK = 32768;

   static void register() {
      PayloadTypeRegistry var0 = PayloadTypeRegistry.serverboundPlay();
      var0.register(BookPackets.Start.TYPE, BookPackets.Start.CODEC);
      var0.register(BookPackets.Upload.TYPE, BookPackets.Upload.CODEC);
      var0.register(BookPackets.Request.TYPE, BookPackets.Request.CODEC);
      var0.register(BookPackets.Text.TYPE, BookPackets.Text.CODEC);
      var0.register(BookPackets.Place.TYPE, BookPackets.Place.CODEC);
      var0.register(BookPackets.Sign.TYPE, BookPackets.Sign.CODEC);
      PayloadTypeRegistry var1 = PayloadTypeRegistry.clientboundPlay();
      var1.register(BookPackets.Open.TYPE, BookPackets.Open.CODEC);
      var1.register(BookPackets.Status.TYPE, BookPackets.Status.CODEC);
      var1.register(BookPackets.Image.TYPE, BookPackets.Image.CODEC);
   }

   public record Image(String id, int size, byte[] bytes) implements CustomPacketPayload {
      public static final Type<BookPackets.Image> TYPE = new Type<>(IllustratedBooks.id("image"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Image> CODEC = CustomPacketPayload.codec((var0, var1) -> {
         var1.writeUtf(var0.id, 64);
         var1.writeVarInt(var0.size);
         var1.writeByteArray(var0.bytes);
      }, var0 -> new BookPackets.Image(var0.readUtf(64), var0.readVarInt(), var0.readByteArray(32768)));

      @Override
      public Type<BookPackets.Image> type() {
         return TYPE;
      }
   }

   public record Open(int slot) implements CustomPacketPayload {
      public static final Type<BookPackets.Open> TYPE = new Type<>(IllustratedBooks.id("open"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Open> CODEC = CustomPacketPayload.codec(
         (var0, var1) -> var1.writeVarInt(var0.slot), var0 -> new BookPackets.Open(var0.readVarInt())
      );

      @Override
      public Type<BookPackets.Open> type() {
         return TYPE;
      }
   }

   public record Place(int slot, int page, int index, float x, float y, float width, float height, boolean remove) implements CustomPacketPayload {
      public static final Type<BookPackets.Place> TYPE = new Type<>(IllustratedBooks.id("place"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Place> CODEC = CustomPacketPayload.codec(
         (var0, var1) -> {
            var1.writeVarInt(var0.slot);
            var1.writeVarInt(var0.page);
            var1.writeVarInt(var0.index);
            var1.writeFloat(var0.x);
            var1.writeFloat(var0.y);
            var1.writeFloat(var0.width);
            var1.writeFloat(var0.height);
            var1.writeBoolean(var0.remove);
         },
         var0 -> new BookPackets.Place(
            var0.readVarInt(), var0.readVarInt(), var0.readVarInt(), var0.readFloat(), var0.readFloat(), var0.readFloat(), var0.readFloat(), var0.readBoolean()
         )
      );

      @Override
      public Type<BookPackets.Place> type() {
         return TYPE;
      }
   }

   public record Request(int slot, String id) implements CustomPacketPayload {
      public static final Type<BookPackets.Request> TYPE = new Type<>(IllustratedBooks.id("request"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Request> CODEC = CustomPacketPayload.codec((var0, var1) -> {
         var1.writeVarInt(var0.slot);
         var1.writeUtf(var0.id, 64);
      }, var0 -> new BookPackets.Request(var0.readVarInt(), var0.readUtf(64)));

      @Override
      public Type<BookPackets.Request> type() {
         return TYPE;
      }
   }

   public record Sign(int slot, String title) implements CustomPacketPayload {
      public static final Type<BookPackets.Sign> TYPE = new Type<>(IllustratedBooks.id("sign"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Sign> CODEC = CustomPacketPayload.codec((var0, var1) -> {
         var1.writeVarInt(var0.slot);
         var1.writeUtf(var0.title, 32);
      }, var0 -> new BookPackets.Sign(var0.readVarInt(), var0.readUtf(32)));

      @Override
      public Type<BookPackets.Sign> type() {
         return TYPE;
      }
   }

   public record Start(int slot, int page, int index, int size) implements CustomPacketPayload {
      public static final Type<BookPackets.Start> TYPE = new Type<>(IllustratedBooks.id("start_v2"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Start> CODEC = CustomPacketPayload.codec((var0, var1) -> {
         var1.writeVarInt(var0.slot);
         var1.writeVarInt(var0.page);
         var1.writeVarInt(var0.index);
         var1.writeVarInt(var0.size);
      }, var0 -> new BookPackets.Start(var0.readVarInt(), var0.readVarInt(), var0.readVarInt(), var0.readVarInt()));

      @Override
      public Type<BookPackets.Start> type() {
         return TYPE;
      }
   }

   public record Status(int code) implements CustomPacketPayload {
      public static final int READY = 0;
      public static final int SAVED = 1;
      public static final int CLEARED = 2;
      public static final int DENIED = 3;
      public static final int BAD_PNG = 4;
      public static final int BUSY = 5;
      public static final int IO_ERROR = 6;
      public static final int SIGNED = 7;
      public static final Type<BookPackets.Status> TYPE = new Type<>(IllustratedBooks.id("status"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Status> CODEC = CustomPacketPayload.codec(
         (var0, var1) -> var1.writeVarInt(var0.code), var0 -> new BookPackets.Status(var0.readVarInt())
      );

      @Override
      public Type<BookPackets.Status> type() {
         return TYPE;
      }
   }

   public record Text(int slot, int page, String text) implements CustomPacketPayload {
      public static final Type<BookPackets.Text> TYPE = new Type<>(IllustratedBooks.id("text"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Text> CODEC = CustomPacketPayload.codec((var0, var1) -> {
         var1.writeVarInt(var0.slot);
         var1.writeVarInt(var0.page);
         var1.writeUtf(var0.text, 2048);
      }, var0 -> new BookPackets.Text(var0.readVarInt(), var0.readVarInt(), var0.readUtf(2048)));

      @Override
      public Type<BookPackets.Text> type() {
         return TYPE;
      }
   }

   public record Upload(byte[] bytes) implements CustomPacketPayload {
      public static final Type<BookPackets.Upload> TYPE = new Type<>(IllustratedBooks.id("upload"));
      static final StreamCodec<FriendlyByteBuf, BookPackets.Upload> CODEC = CustomPacketPayload.codec(
         (var0, var1) -> var1.writeByteArray(var0.bytes), var0 -> new BookPackets.Upload(var0.readByteArray(32768))
      );

      @Override
      public Type<BookPackets.Upload> type() {
         return TYPE;
      }
   }
}
