package studio.detemkur.illustratedbooks;

import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class BookScreen extends Screen {
   private static final int PAGE_W = 114;
   private static final int PAGE_H = 126;
   private final int slot;
   private final String[] drafts = new String[16];
   private final String[] saved = new String[16];
   private final Illustration[][] overrides = new Illustration[16][3];
   private int page;
   private int ticks;
   private int selected = -1;
   private int left;
   private int top;
   private int pageX;
   private int pageY;
   private int modal;
   private boolean pictures;
   private boolean locked;
   private boolean dragging;
   private boolean resizing;
   private boolean signing;
   private double grabX;
   private double grabY;
   private Illustration dragStart;
   private MultiLineEditBox text;
   private EditBox input;
   private Button previous;
   private Button next;
   private Button add;
   private Button clear;
   private Button mode;
   private Button sign;
   private Button confirm;
   private Component status = Component.empty();
   private String lastPath = "";
   private String lastTitle = "";

   BookScreen(int var1) {
      super(Component.translatable("item.illustratedbooks.illustrated_book"));
      this.slot = var1;
      this.locked = IllustratedBooks.signed(this.book());

      for (int var2 = 0; var2 < this.drafts.length; var2++) {
         this.drafts[var2] = this.saved[var2] = IllustratedBooks.text(this.book(), var2);
      }
   }

   private ItemStack book() {
      LocalPlayer var1 = Minecraft.getInstance().player;
      return var1 != null && this.slot >= 0 && this.slot < var1.getInventory().getContainerSize() ? var1.getInventory().getItem(this.slot) : ItemStack.EMPTY;
   }

   @Override
   protected void init() {
      if (this.text != null && this.modal == 0) {
         this.drafts[this.page] = this.text.getValue();
      }

      if (this.input != null) {
         if (this.modal == 1) {
            this.lastPath = this.input.getValue();
         } else if (this.modal == 2) {
            this.lastTitle = this.input.getValue();
         }
      }

      this.left = (this.width - 192) / 2;
      this.top = Math.max(0, (this.height - 236) / 2);
      this.pageX = this.left + 36;
      this.pageY = this.top + 30;
      if (this.modal != 0) {
         this.initModal();
      } else {
         this.text = MultiLineEditBox.builder()
            .setX(this.pageX - 4)
            .setY(this.pageY - 4)
            .setTextColor(-16777216)
            .setCursorColor(-16777216)
            .setTextShadow(false)
            .setShowBackground(false)
            .setShowDecorations(false)
            .build(this.font, 122, 134, Component.translatable("illustratedbooks.text"));
         this.text.setCharacterLimit(2048);
         this.text.setLineLimit(126 / 9);
         this.text.setValue(this.drafts[this.page]);
         this.addRenderableWidget(this.text);
         this.previous = this.addRenderableWidget(new PageButton(this.left + 43, this.top + 157, false, var1x -> this.turn(-1), true));
         this.next = this.addRenderableWidget(new PageButton(this.left + 116, this.top + 157, true, var1x -> this.turn(1), true));
         int var1 = this.width / 2 - 150;
         this.add = this.addRenderableWidget(Button.builder(this.label("add"), var1x -> this.openModal(1)).bounds(var1, this.top + 192, 148, 20).build());
         this.sign = this.addRenderableWidget(
            Button.builder(Component.translatable("book.signButton"), var1x -> this.openModal(2)).bounds(var1 + 152, this.top + 192, 148, 20).build()
         );
         this.mode = this.addRenderableWidget(Button.builder(this.label(this.pictures ? "edit_text" : "edit_images"), var1x -> {
            this.saveText();
            this.pictures = !this.pictures;
            this.selected = -1;
            this.updateControls();
         }).bounds(var1, this.top + 214, 112, 20).build());
         this.clear = this.addRenderableWidget(
            Button.builder(this.label("clear"), var1x -> this.removeImage()).bounds(var1 + 116, this.top + 214, 112, 20).build()
         );
         this.addRenderableWidget(
            Button.builder(Component.translatable("gui.done"), var1x -> this.onClose()).bounds(var1 + 232, this.top + 214, 68, 20).build()
         );
         this.updateControls();
      }
   }

   private Component label(String var1) {
      return Component.translatable("illustratedbooks." + var1);
   }

   private void initModal() {
      this.input = new EditBox(this.font, this.pageX, this.top + 61, 114, 20, this.label(this.modal == 1 ? "path" : "title"));
      this.input.setMaxLength(this.modal == 1 ? 4096 : 32);
      this.input.setValue(this.modal == 1 ? this.lastPath : this.lastTitle);
      this.input.setHint(this.label(this.modal == 1 ? "path" : "title"));
      this.addRenderableWidget(this.input);
      this.setInitialFocus(this.input);
      if (this.modal == 1) {
         this.addRenderableWidget(Button.builder(this.label("browse"), var1 -> this.browse()).bounds(this.pageX, this.top + 88, 114, 20).build());
      }

      this.confirm = this.addRenderableWidget(Button.builder(this.label(this.modal == 1 ? "load" : "sign_confirm"), var1 -> {
         if (this.modal == 1) {
            this.loadPath();
         } else {
            this.signBook();
         }
      }).bounds(this.width / 2 - 150, this.top + 192, 148, 20).build());
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.cancel"), var1 -> this.closeModal()).bounds(this.width / 2 + 2, this.top + 192, 148, 20).build()
      );
   }

   private void browse() {
      CompletableFuture.<String>supplyAsync(() -> {
         String[] var0 = new String[]{null};

         try {
            EventQueue.invokeAndWait(() -> {
               FileDialog var1 = new FileDialog((Frame)null, "PNG", 0);

               try {
                  var1.setFile("*.png");
                  var1.setVisible(true);
                  if (var1.getFile() != null) {
                     var0[0] = Path.of(var1.getDirectory(), var1.getFile()).toString();
                  }
               } finally {
                  var1.dispose();
               }
            });
         } catch (Exception var2) {
            return "";
         }

         return var0[0];
      }).thenAccept(var1 -> Minecraft.getInstance().execute(() -> {
         if (Minecraft.getInstance().gui.screen() == this && this.modal == 1) {
            if (var1 != null && !var1.isEmpty()) {
               this.input.setValue(var1);
            } else if (var1 != null) {
               this.status = this.label("use_path");
            }
         }
      }));
   }

   private void openModal(int var1) {
      this.saveText();
      this.modal = var1;
      this.input = null;
      this.status = Component.empty();
      this.rebuildWidgets();
   }

   private void closeModal() {
      this.input = null;
      this.modal = 0;
      this.rebuildWidgets();
   }

   private Illustration image(int var1) {
      return this.overrides[this.page][var1] != null ? this.overrides[this.page][var1] : IllustratedBooks.picture(this.book(), this.page, var1);
   }

   private int freeImage() {
      for (int var1 = 0; var1 < 3; var1++) {
         if (this.image(var1) == null) {
            return var1;
         }
      }

      return -1;
   }

   private void turn(int var1) {
      int var2 = this.page + var1;
      if (var2 >= 0 && var2 < 16 && !IllustratedBooksClient.busy()) {
         this.saveText();
         this.page = var2;
         this.selected = -1;
         this.text.setValue(this.drafts[this.page]);
         this.status = Component.empty();
         this.updateControls();
      }
   }

   private void saveText() {
      if (this.text != null && !this.locked && !this.signing) {
         this.drafts[this.page] = this.text.getValue();
         if (!this.drafts[this.page].equals(this.saved[this.page]) && ClientPlayNetworking.canSend(BookPackets.Text.TYPE)) {
            ClientPlayNetworking.send(new BookPackets.Text(this.slot, this.page, this.drafts[this.page]));
            this.saved[this.page] = this.drafts[this.page];
         }
      }
   }

   @Override
   public void tick() {
      if (!this.book().is(IllustratedBooks.BOOK)) {
         this.onClose();
      } else {
         if (++this.ticks % 20 == 0 && this.modal == 0) {
            this.saveText();
         }

         if (IllustratedBooks.signed(this.book())) {
            this.locked = true;
         }

         this.updateControls();
      }
   }

   @Override
   public void onClose() {
      this.saveText();
      super.onClose();
   }

   private void loadPath() {
      try {
         this.upload(Path.of(this.input.getValue().trim()));
      } catch (InvalidPathException var2) {
         this.status = this.label("bad_png");
      }
   }

   private void upload(Path var1) {
      if (!this.locked && !this.signing && this.freeImage() >= 0) {
         try {
            PngFile.header(var1);
            this.lastPath = var1.toString();
            int var2 = this.freeImage();
            IllustratedBooksClient.start(this, this.slot, this.page, var2, var1);
            if (this.modal != 0) {
               this.closeModal();
            }

            this.pictures = true;
            this.selected = var2;
            this.status = this.label("loading");
            this.updateControls();
         } catch (IOException | IllegalStateException var3) {
            this.status = this.label("bad_png");
         }
      } else {
         this.status = this.label("limit");
      }
   }

   private void signBook() {
      if (!this.locked && !this.signing && !IllustratedBooksClient.busy() && !this.input.getValue().strip().isEmpty()) {
         this.lastTitle = this.input.getValue().strip();
         this.saveText();
         this.signing = true;
         ClientPlayNetworking.send(new BookPackets.Sign(this.slot, this.lastTitle));
         this.status = this.label("signing");
         this.updateControls();
      }
   }

   private void removeImage() {
      if (!this.locked && this.selected >= 0 && this.image(this.selected) != null) {
         Illustration var1 = this.image(this.selected);
         ClientPlayNetworking.send(new BookPackets.Place(this.slot, this.page, this.selected, var1.x(), var1.y(), var1.width(), var1.height(), true));
         this.overrides[this.page][this.selected] = null;
         this.selected = -1;
         this.status = this.label("cleared");
      }
   }

   @Override
   public void onFilesDrop(List<Path> var1) {
      if (var1.size() == 1) {
         this.upload((Path)var1.getFirst());
      } else {
         this.status = this.label("one_png");
      }
   }

   void setStatus(Component var1) {
      this.status = var1;
      this.signing = false;
      this.updateControls();
   }

   void clearPreview() {
      this.status = this.label("cleared");
   }

   void signed() {
      this.locked = true;
      this.signing = false;
      this.onClose();
   }

   private void updateControls() {
      boolean var1 = IllustratedBooksClient.busy();
      boolean var2 = !this.locked && !this.signing;
      if (this.modal != 0) {
         if (this.confirm != null) {
            this.confirm.active = var2 && !var1 && this.input != null && !this.input.getValue().strip().isEmpty();
         }
      } else if (this.text != null && this.add != null) {
         this.text.setVisible(!this.pictures && !this.locked);
         this.text.active = var2 && !this.pictures;
         this.previous.active = this.page > 0 && !var1;
         this.next.active = this.page < 15 && !var1;
         this.add.setVisible(!this.locked); this.sign.setVisible(!this.locked); this.mode.setVisible(!this.locked); this.clear.setVisible(!this.locked);
         this.add.active = var2 && !var1 && this.freeImage() >= 0;
         this.sign.active = this.mode.active = var2 && !var1;
         this.clear.active = var2 && !var1 && this.selected >= 0 && this.image(this.selected) != null;
         this.mode.setMessage(this.label(this.pictures ? "edit_text" : "edit_images"));
      }
   }

   private boolean within(double var1, double var3, Illustration var5) {
      return var1 >= this.pageX + var5.x() * 114.0F
         && var1 <= this.pageX + (var5.x() + var5.width()) * 114.0F
         && var3 >= this.pageY + var5.y() * 126.0F
         && var3 <= this.pageY + (var5.y() + var5.height()) * 126.0F;
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent var1, boolean var2) {
      if (this.modal == 0 && this.pictures && !this.locked && !this.signing && !IllustratedBooksClient.busy() && var1.button() == 0) {
         for (int var3 = 2; var3 >= 0; var3--) {
            Illustration var4 = this.image(var3);
            if (var4 != null && this.within(var1.x(), var1.y(), var4)) {
               this.selected = var3;
               this.dragStart = var4;
               this.grabX = var1.x();
               this.grabY = var1.y();
               this.dragging = true;
               this.resizing = var1.x() >= this.pageX + (var4.x() + var4.width()) * 114.0F - 6.0F
                  && var1.y() >= this.pageY + (var4.y() + var4.height()) * 126.0F - 6.0F;
               this.setFocused(null);
               return true;
            }
         }

         this.selected = -1;
      }

      return super.mouseClicked(var1, var2);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent var1, double var2, double var4) {
      if (this.dragging && this.selected >= 0) {
         float var6 = (float)((var1.x() - this.grabX) / 114.0);
         float var7 = (float)((var1.y() - this.grabY) / 126.0);
         Illustration var8 = this.dragStart;
         if (this.resizing) {
            float var9 = Math.clamp(var8.width() + var6, 0.02F, 1.0F - var8.x());
            float var10 = Math.clamp(var8.height() + var7, 0.02F, 1.0F - var8.y());
            this.overrides[this.page][this.selected] = var8.placed(var8.x(), var8.y(), var9, var10);
         } else {
            this.overrides[this.page][this.selected] = var8.placed(var8.x() + var6, var8.y() + var7, var8.width(), var8.height());
         }

         return true;
      } else {
         return super.mouseDragged(var1, var2, var4);
      }
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent var1) {
      if (this.dragging && this.selected >= 0) {
         this.dragging = false;
         Illustration var2 = this.image(this.selected);
         ClientPlayNetworking.send(new BookPackets.Place(this.slot, this.page, this.selected, var2.x(), var2.y(), var2.width(), var2.height(), false));
         return true;
      } else {
         return super.mouseReleased(var1);
      }
   }

   @Override
   public boolean keyPressed(KeyEvent var1) {
      if (this.modal != 0 && var1.key() == 256) {
         if (!this.signing) {
            this.closeModal();
         }

         return true;
      } else {
         return super.keyPressed(var1);
      }
   }

   public void extractRenderState(GuiGraphicsExtractor var1) {
        int var2=var1.mouseX(), var3=var1.mouseY();
        float var4=var1.partialTicks();
      var1.blit(BookViewScreen.BOOK_LOCATION, this.left, this.top, this.left + 192, this.top + 192, 0.0F, 0.75F, 0.0F, 0.75F);
      if (this.modal != 0) {
         var1.centeredText(this.font, this.label(this.modal == 1 ? "add" : "sign_title"), this.width / 2, this.top + 30, -13621988);
         if (this.modal == 2) {
            var1.textWithWordWrap(this.font, this.label("sign_warning"), this.pageX, this.top + 96, 114, -13621988, false);
         } else {
            var1.textWithWordWrap(this.font, this.label("drop"), this.pageX, this.top + 118, 114, -13621988, false);
         }
      } else {
         var1.centeredText(this.font, Component.translatable("illustratedbooks.page", this.page + 1, 16), this.left + 94, this.top + 16, -13621988);
         if (this.pictures || this.locked) {
            var1.enableScissor(this.pageX, this.pageY, this.pageX + 114, this.pageY + 126);
            var1.textWithWordWrap(this.font, Component.literal(this.drafts[this.page]), this.pageX, this.pageY, 114, -16777216, false);
            var1.disableScissor();
         }
      }

      super.extractRenderState(var1);
      if (this.modal == 0) {
         var1.enableScissor(this.pageX, this.pageY, this.pageX + 114, this.pageY + 126);

         for (int var5 = 0; var5 < 3; var5++) {
            Illustration var6 = this.image(var5);
            if (var6 != null) {
               int var7 = this.pageX + Math.round(var6.x() * 114.0F);
               int var8 = this.pageY + Math.round(var6.y() * 126.0F);
               int var9 = Math.max(1, Math.round(var6.width() * 114.0F));
               int var10 = Math.max(1, Math.round(var6.height() * 126.0F));
               BookTextures.Texture var11 = BookTextures.get(var6.id());
               if (var11 != null) {
                  var1.blit(var11.name(), var7, var8, var7 + var9, var8 + var10, 0.0F, 1.0F, 0.0F, 1.0F);
               } else {
                  BookTextures.request(this.slot, var6.id());
                  var1.outline(var7, var8, var9, var10, -6518946);
               }

               if (this.pictures && !this.locked) {
                  var1.outline(var7, var8, var9, var10, var5 == this.selected ? -13076552 : -4744604);
                  if (var5 == this.selected) {
                     var1.fill(var7 + var9 - 6, var8 + var10 - 6, var7 + var9, var8 + var10, -13076552);
                  }
               }
            }
         }

         var1.disableScissor();
         if (this.pictures && !this.locked && this.status.getString().isEmpty()) {
            this.status = this.label("move_hint");
         }
      }

      int var12 = IllustratedBooksClient.progress(this);
      var1.centeredText(
         this.font, var12 < 0 ? this.status : Component.translatable("illustratedbooks.progress", var12), this.width / 2, this.top + 179, -9875927
      );
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
