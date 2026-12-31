package android.graphics;
import java.awt.image.BufferedImage;
public class Bitmap { public enum Config { ARGB_8888, RGB_565 } public final BufferedImage img;
 Bitmap(BufferedImage i) { img = i; }
 public static Bitmap createBitmap(int w, int h, Config c) { return new Bitmap(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)); }
 public int getWidth() { return img.getWidth(); } public int getHeight() { return img.getHeight(); } public int getByteCount() { return img.getWidth() * img.getHeight() * 4; }
 public void recycle() {} public int getPixel(int x,int y){return img.getRGB(x,y);} }
