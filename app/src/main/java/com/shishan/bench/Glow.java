package com.shishan.bench;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** 顶部氛围光（纯 Canvas 绘制，兼容低版本）。 */
public class Glow extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color;

    public Glow(Context c, int color) {
        super(c);
        this.color = color;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float r = Math.max(h * 1.1f, w * 0.75f);
        paint.setShader(new RadialGradient(w / 2f, 0f, r,
                new int[]{color, 0x0005070D}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
    }
}
