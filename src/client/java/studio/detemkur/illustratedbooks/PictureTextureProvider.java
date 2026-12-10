package studio.detemkur.illustratedbooks;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

/** Keeps decoded pixels for resource reloads; the vanilla provider owns GPU resources. */
final class PictureTextureProvider extends TextureProvider2d {
    private final NativeImage.Format format;
    private final int width, height;
    private final byte[] pixels;

    PictureTextureProvider(NativeImage image) {
        format=image.format(); width=image.getWidth(); height=image.getHeight();
        var buffer=image.getPixelBytes().duplicate();
        pixels=new byte[buffer.remaining()]; buffer.get(pixels); image.close();
    }

    @Override public TextureContents prepareState(ResourceManager resources, Identifier id) {
        NativeImage image=new NativeImage(format,width,height,false);
        image.getPixelBytes().put(pixels);
        return new TextureContents(image,null);
    }
}
