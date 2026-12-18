package com.liskovsoft.smartyoutubetv2.tv.ui.mobile;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Density-independent player icons, drawn with the same outline weight. */
final class MobilePlayerIcon extends Drawable {
    private final String name;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int iconColor = Color.WHITE;
    private ColorFilter iconColorFilter;

    MobilePlayerIcon(String name) {
        this.name = name;
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    private void line(Canvas c, float... points) {
        Path p = new Path();
        p.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) p.lineTo(points[i], points[i + 1]);
        c.drawPath(p, paint);
    }

    @Override public void draw(Canvas c) {
        paint.setColor(iconColor);
        paint.setColorFilter(iconColorFilter);
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        paint.setStyle(Paint.Style.STROKE);
        switch (name) {
            case "play":
                paint.setStyle(Paint.Style.FILL);
                line(c, 7, 3, 21, 12, 7, 21, 7, 3);
                break;
            case "pause":
                paint.setStyle(Paint.Style.FILL);
                c.drawRoundRect(5, 3, 10, 21, 1, 1, paint);
                c.drawRoundRect(14, 3, 19, 21, 1, 1, paint);
                break;
            case "previous":
            case "next":
                if ("previous".equals(name)) c.rotate(180, 12, 12);
                paint.setStyle(Paint.Style.FILL);
                line(c, 5, 4, 16, 12, 5, 20, 5, 4);
                c.drawRoundRect(17, 4, 19.5f, 20, 1, 1, paint);
                break;
            case "down": line(c, 4, 8, 12, 16, 20, 8); break;
            case "chevron-right":
                if (getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL) c.scale(-1, 1, 12, 12);
                line(c, 9, 5, 16, 12, 9, 19); break;
            case "expand":
                line(c, 7, 9, 12, 4, 17, 9);
                line(c, 7, 15, 12, 20, 17, 15); break;
            case "close": line(c, 5, 5, 19, 19); line(c, 19, 5, 5, 19); break;
            case "fullscreen":
                line(c, 3, 9, 3, 3, 9, 3); line(c, 15, 3, 21, 3, 21, 9);
                line(c, 3, 15, 3, 21, 9, 21); line(c, 15, 21, 21, 21, 21, 15);
                break;
            case "fullscreen-exit":
                line(c, 3, 9, 9, 9, 9, 3); line(c, 15, 3, 15, 9, 21, 9);
                line(c, 3, 15, 9, 15, 9, 21); line(c, 15, 21, 15, 15, 21, 15);
                break;
            case "download":
                line(c, 12, 3, 12, 16); line(c, 6, 10, 12, 16, 18, 10);
                line(c, 4, 19, 4, 21, 20, 21, 20, 19); break;
            case "save": line(c, 6, 3, 18, 3, 18, 21, 12, 17, 6, 21, 6, 3); break;
            case "share":
                if (getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL) c.scale(-1, 1, 12, 12);
                c.drawPath(sharePath(), paint); break;
            case "link":
                c.rotate(-45, 12, 12);
                c.drawArc(1, 7, 11, 17, 90, 180, false, paint);
                line(c, 6, 7, 10, 7); line(c, 6, 17, 10, 17);
                c.drawArc(13, 7, 23, 17, -90, 180, false, paint);
                line(c, 14, 7, 18, 7); line(c, 14, 17, 18, 17);
                line(c, 7, 12, 17, 12); break;
            case "qr":
                c.drawRect(3, 3, 9, 9, paint); c.drawRect(15, 3, 21, 9, paint);
                c.drawRect(3, 15, 9, 21, paint);
                line(c, 14, 16, 14, 14, 17, 14, 17, 18, 21, 18);
                line(c, 14, 21, 17, 21); c.drawPoint(21, 14, paint); c.drawPoint(21, 21, paint); break;
            case "embed":
                line(c, 7, 6, 1.5f, 12, 7, 18); line(c, 17, 6, 22.5f, 12, 17, 18);
                line(c, 14, 4, 10, 20); break;
            case "queue":
                line(c, 3, 5, 19, 5); line(c, 3, 11, 12, 11); line(c, 3, 17, 11, 17);
                line(c, 16, 11, 22, 15.5f, 16, 20, 16, 11); break;
            case "playlist":
                line(c, 3, 5, 19, 5); line(c, 3, 11, 12, 11); line(c, 3, 17, 10, 17);
                line(c, 17, 12, 17, 21); line(c, 12.5f, 16.5f, 21.5f, 16.5f); break;
            case "block":
                c.drawCircle(12, 12, 9.5f, paint); line(c, 5.5f, 5.5f, 18.5f, 18.5f); break;
            case "clock":
                c.drawCircle(12, 12, 9.5f, paint); line(c, 12, 6, 12, 12, 16, 15); break;
            case "comment":
                line(c, 3, 3, 21, 3, 21, 17, 9, 17, 3, 22, 3, 3);
                line(c, 7, 8, 17, 8); line(c, 7, 12, 14, 12); break;
            case "info":
                c.drawCircle(12, 12, 9.5f, paint); c.drawPoint(12, 7, paint);
                line(c, 12, 11, 12, 17); break;
            case "check":
                line(c, 3, 12, 9, 18, 21, 6); break;
            case "search":
                c.drawCircle(10, 10, 7, paint); line(c, 15, 15, 22, 22); break;
            case "settings":
                Path gear = new Path();
                for (int i = 0; i < 32; i++) {
                    double angle = Math.PI * 2 * i / 32;
                    float radius = i % 4 == 0 || i % 4 == 3 ? 10 : 8;
                    float x = 12 + (float) Math.cos(angle) * radius;
                    float y = 12 + (float) Math.sin(angle) * radius;
                    if (i == 0) gear.moveTo(x, y); else gear.lineTo(x, y);
                }
                gear.close(); c.drawPath(gear, paint);
                c.drawCircle(12, 12, 3, paint); break;
            case "like": case "like-filled": case "dislike":
                if (name.equals("dislike")) c.rotate(180, 12, 12);
                if (name.equals("like-filled")) paint.setStyle(Paint.Style.FILL);
                Path thumb = new Path();
                thumb.moveTo(7, 10); thumb.lineTo(11.5f, 3);
                thumb.cubicTo(12, 1.5f, 15, 2.5f, 14.5f, 5.5f);
                thumb.lineTo(14, 9); thumb.lineTo(19, 9);
                thumb.quadTo(22, 9, 21, 12); thumb.lineTo(19, 19);
                thumb.quadTo(18.5f, 21, 16, 21); thumb.lineTo(7, 21); thumb.close();
                c.drawPath(thumb, paint);
                c.drawRoundRect(2, 10, 5, 21, .75f, .75f, paint); break;
            case "pin":
                line(c, 7, 3, 17, 3, 16, 11, 19, 14, 19, 15, 5, 15, 5, 14, 8, 11, 7, 3);
                line(c, 12, 15, 12, 22); break;
            case "speed":
                c.drawArc(2, 4, 22, 24, 150, 240, false, paint);
                line(c, 3.4f, 19, 20.6f, 19); line(c, 12, 15, 17, 9);
                c.drawCircle(12, 15, 1, paint); break;
            case "video": case "pip": case "captions": case "quality":
                c.drawRoundRect(2, 4, 22, 20, 2, 2, paint);
                if ("quality".equals(name)) {
                    line(c, 6, 9, 6, 15); line(c, 6, 12, 10, 12); line(c, 10, 9, 10, 15);
                    line(c, 14, 9, 14, 15, 16, 15, 18, 13, 18, 11, 16, 9, 14, 9);
                } else if ("captions".equals(name)) {
                    c.drawArc(5.5f, 9, 11, 15, 315, -270, false, paint);
                    c.drawArc(13, 9, 18.5f, 15, 315, -270, false, paint);
                } else {
                    paint.setStyle(Paint.Style.FILL);
                    if ("pip".equals(name)) c.drawRoundRect(11, 11, 19, 17, 1, 1, paint);
                    else line(c, 10, 8, 16, 12, 10, 16, 10, 8);
                }
                break;
            default:
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(12, 4, 1.6f, paint); c.drawCircle(12, 12, 1.6f, paint);
                c.drawCircle(12, 20, 1.6f, paint);
        }
        c.restore();
    }

    private Path sharePath() {
        Path p = new Path();
        p.moveTo(13, 3); p.lineTo(22, 11); p.lineTo(13, 19); p.lineTo(13, 14);
        p.cubicTo(8, 14, 5, 16, 2, 21);
        p.cubicTo(2.5f, 13, 6, 8.5f, 13, 7.5f);
        p.close();
        return p;
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) {
        iconColorFilter = filter;
        invalidateSelf();
    }
    @Override public void setTint(int color) {
        iconColor = color;
        invalidateSelf();
    }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
