package com.farika.soundflow;
import android.content.Context;import android.graphics.Bitmap;import android.widget.ImageView;import java.util.function.Consumer;
final class PlayerArtView extends ImageView {
 private final Consumer<Bitmap> loaded;PlayerArtView(Context c,Consumer<Bitmap> loaded){super(c);this.loaded=loaded;}
 @Override public void setImageBitmap(Bitmap bitmap){super.setImageBitmap(bitmap);if(bitmap!=null&&loaded!=null)loaded.accept(bitmap);}
}
