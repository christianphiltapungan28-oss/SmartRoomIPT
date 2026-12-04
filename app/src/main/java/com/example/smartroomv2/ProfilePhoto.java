package com.example.smartroomv2;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.AtomicFile;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

final class ProfilePhoto {
    private static final int PHOTO_SIZE = 256;

    private ProfilePhoto() {}

    static void show(String uid, ImageView photo, TextView initials) {
        Bitmap bitmap = null;
        try (InputStream input = file(photo.getContext(), uid).openRead()) {
            bitmap = BitmapFactory.decodeStream(input);
        } catch (IOException ignored) {
            // An account without a local photo uses its initials.
        }
        photo.setImageBitmap(bitmap);
        photo.setVisibility(bitmap == null ? View.GONE : View.VISIBLE);
        initials.setVisibility(bitmap == null ? View.VISIBLE : View.GONE);
    }

    static void save(Context context, String uid, Uri source) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(source)) {
            BitmapFactory.decodeStream(input, null, options);
        }
        if (options.outWidth < 1 || options.outHeight < 1) throw new IOException("Invalid image");

        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        int longestEdge = Math.max(options.outWidth, options.outHeight);
        while (longestEdge / options.inSampleSize > 2 * PHOTO_SIZE) options.inSampleSize *= 2;
        Bitmap bitmap;
        try (InputStream input = context.getContentResolver().openInputStream(source)) {
            bitmap = BitmapFactory.decodeStream(input, null, options);
        }
        if (bitmap == null) throw new IOException("Invalid image");

        int size = Math.min(bitmap.getWidth(), bitmap.getHeight());
        Bitmap square = Bitmap.createBitmap(bitmap, (bitmap.getWidth() - size) / 2,
                (bitmap.getHeight() - size) / 2, size, size);
        if (size > PHOTO_SIZE) square = Bitmap.createScaledBitmap(square, PHOTO_SIZE, PHOTO_SIZE, true);

        AtomicFile photo = file(context, uid);
        FileOutputStream output = photo.startWrite();
        try {
            if (!square.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw new IOException("Could not save image");
            }
            photo.finishWrite(output);
        } catch (IOException | RuntimeException error) {
            photo.failWrite(output);
            throw error;
        }
    }

    static void delete(Context context, String uid) {
        file(context, uid).delete();
    }

    private static AtomicFile file(Context context, String uid) {
        return new AtomicFile(new File(context.getNoBackupFilesDir(), "profile-" + Uri.encode(uid) + ".png"));
    }
}
