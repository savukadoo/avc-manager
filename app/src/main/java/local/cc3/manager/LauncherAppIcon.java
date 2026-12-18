package local.cc3.manager;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import java.util.Locale;

/** Shared presentation for installed apps in the launcher and its pickers. */
final class LauncherAppIcon extends Drawable {
    private final Drawable artwork;
    private final boolean symbol;
    private final String initials;
    private final int size;
    private final int fill;
    private final int outline;
    private final int ink;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF plate = new RectF();
    private final RectF frame = new RectF();
    private final Path mask = new Path();
    private int alpha = 255;

    static Drawable forApp(Screen screen, String packageName, ComponentName activity, String label) {
        int glyph = customGlyph(packageName, label);
        Drawable icon = glyph == 0 ? installedArtwork(screen.getPackageManager(), packageName, activity)
                : screen.getDrawable(glyph);
        return new LauncherAppIcon(screen, icon, glyph != 0, label);
    }

    private LauncherAppIcon(Screen screen, Drawable artwork, boolean symbol, String label) {
        this.artwork = artwork == null ? null : artwork.mutate();
        this.symbol = symbol;
        initials = artwork == null ? initials(label) : "";
        size = screen.dp(64);
        Screen.Palette colors = screen.colors;
        fill = Screen.blend(colors.surface, colors.accent, .13f);
        outline = Screen.blend(fill, colors.ink, .17f);
        ink = colors.isMidnightBlue() ? colors.ink : colors.accent;
        if (this.artwork != null && symbol) this.artwork.setTint(ink);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, 650, false));
    }

    private static int customGlyph(String packageName, String label) {
        for (DashboardApps.App app : DashboardApps.App.values()) {
            if (app.packageName.equals(packageName)) return app.glyph;
        }
        switch (packageName) {
            case "com.syu.settings": return R.drawable.ic_nav_controls;
            case "com.android.settings": return R.drawable.ic_settings_cog;
            case "com.android.documentsui":
            case "com.google.android.documentsui": return R.drawable.ic_app_files;
            case "com.android.calculator2":
            case "com.google.android.calculator": return R.drawable.ic_app_calculator;
            default: break;
        }
        if (packageName.startsWith("com.syu.")) {
            switch (label.trim().toLowerCase(Locale.ROOT)) {
                case "aux": return R.drawable.ic_app_aux;
                case "cam rec": return R.drawable.ic_app_recorder;
                case "video":
                case "video player": return R.drawable.ic_media_video;
                default: break;
            }
        }
        return 0;
    }

    private static Drawable installedArtwork(PackageManager packages, String packageName, ComponentName activity) {
        try {
            if (activity == null) {
                Intent launch = packages.getLaunchIntentForPackage(packageName);
                if (launch != null) activity = launch.getComponent();
            }
            if (activity != null) {
                ActivityInfo info = packages.getActivityInfo(activity, 0);
                int resource = info.getIconResource();
                if (resource != 0) {
                    Drawable icon = packages.getDrawable(packageName, resource, info.applicationInfo);
                    if (icon != null) return icon;
                }
            }
            ApplicationInfo info = packages.getApplicationInfo(packageName, 0);
            return info.icon == 0 ? null : packages.getDrawable(packageName, info.icon, info);
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            // An app can be removed or its icon resource can fail to load while the picker is open.
            return null;
        }
    }

    private static String initials(String label) {
        String[] words = label.trim().split("\\s+", 3);
        if (words[0].isEmpty()) return "?";
        String mark = firstCharacter(words[0]);
        if (words.length > 1) mark += firstCharacter(words[1]);
        return mark.toUpperCase(Locale.ROOT);
    }

    private static String firstCharacter(String word) {
        return word.substring(0, word.offsetByCodePoints(0, 1));
    }

    @Override protected void onBoundsChange(Rect bounds) {
        float half = Math.min(bounds.width(), bounds.height()) / 2f;
        plate.set(bounds.exactCenterX() - half, bounds.exactCenterY() - half,
                bounds.exactCenterX() + half, bounds.exactCenterY() + half);
        if (artwork == null) return;
        frame.set(plate);
        float inset = plate.width() * (symbol ? .18f : .085f);
        frame.inset(inset, inset);
        float width = frame.width();
        float height = frame.height();
        int sourceWidth = artwork.getIntrinsicWidth();
        int sourceHeight = artwork.getIntrinsicHeight();
        if (sourceWidth > 0 && sourceHeight > 0) {
            float scale = Math.min(width / sourceWidth, height / sourceHeight);
            width = sourceWidth * scale;
            height = sourceHeight * scale;
        }
        artwork.setBounds(Math.round(frame.centerX() - width / 2f), Math.round(frame.centerY() - height / 2f),
                Math.round(frame.centerX() + width / 2f), Math.round(frame.centerY() + height / 2f));
        mask.reset();
        float radius = frame.width() * .22f;
        mask.addRoundRect(frame, radius, radius, Path.Direction.CW);
    }

    @Override public void draw(Canvas canvas) {
        if (plate.isEmpty()) return;
        float width = plate.width();
        float radius = width * .25f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(outline);
        paint.setAlpha(alpha);
        canvas.drawRoundRect(plate, radius, radius, paint);
        float edge = width * .018f;
        paint.setColor(fill);
        paint.setAlpha(alpha);
        canvas.drawRoundRect(plate.left + edge, plate.top + edge, plate.right - edge, plate.bottom - edge,
                radius - edge, radius - edge, paint);
        if (artwork != null) {
            int save = canvas.save();
            if (!symbol) canvas.clipPath(mask);
            artwork.draw(canvas);
            canvas.restoreToCount(save);
        } else {
            paint.setColor(ink);
            paint.setAlpha(alpha);
            paint.setTextSize(width * .42f);
            float measured = paint.measureText(initials);
            if (measured > width * .72f) paint.setTextSize(paint.getTextSize() * width * .72f / measured);
            canvas.drawText(initials, plate.centerX(), plate.centerY() - (paint.ascent() + paint.descent()) / 2f, paint);
        }
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public int getAlpha() { return alpha; }
    @Override public void setAlpha(int alpha) {
        this.alpha = alpha;
        if (artwork != null) artwork.setAlpha(alpha);
        invalidateSelf();
    }
    @Override public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        if (artwork != null) artwork.setColorFilter(colorFilter);
        invalidateSelf();
    }
    @Override @SuppressWarnings("deprecation") public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
