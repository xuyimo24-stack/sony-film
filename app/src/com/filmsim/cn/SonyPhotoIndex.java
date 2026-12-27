package com.filmsim.cn;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.database.Cursor;
import android.net.Uri;
import com.sony.scalar.media.AvindexContentInfo;
import com.sony.scalar.provider.AvindexStore;
import com.sony.scalar.provider.AvindexStore.Images.Media;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One playback entry per Sony shot. DATA is an opaque avindex URI, never a disk path. */
final class SonyPhotoIndex {
    private static final String UNSAFE = "无法核对原片，请用机身回放";
    private static final String UNKNOWN = "请在机身回放核对删除结果";

    static final class Entry {
        final long id;
        final String data;
        private final String card;

        private Entry(long id, String data, String card) {
            this.id = id;
            this.data = data;
            this.card = card;
        }
    }

    private static String singleCard() {
        String[] ids = AvindexStore.getExternalMediaIds();
        return ids != null && ids.length == 1 && ids[0] != null && ids[0].length() != 0 ? ids[0] : null;
    }

    static List<Entry> list(ContentResolver resolver) {
        try {
            String card = singleCard();
            if (card != null) {
                List<Entry> shots = read(resolver, Media.getContentUri(card), card);
                if (!shots.isEmpty()) return shots;
            }
        } catch (RuntimeException ignored) {
            // Older providers may reject _id or the card-specific URI.
        } catch (LinkageError ignored) {
            // Keep the original DATA-only playback on cameras with a smaller API.
        }
        return read(resolver, Media.EXTERNAL_CONTENT_URI, null);
    }

    private static List<Entry> read(ContentResolver resolver, Uri uri, String card) {
        List<Entry> entries = new ArrayList<Entry>();
        String[] columns = card == null ? new String[] {Media.DATA} : new String[] {Media.DATA, Media._ID};
        Cursor c = resolver.query(uri, columns, null, null, Media.CONTENT_CREATED_UTC_DATE_TIME + " DESC");
        if (c == null) return entries;
        try {
            int data = c.getColumnIndexOrThrow(Media.DATA);
            int id = card == null ? -1 : c.getColumnIndex(Media._ID);
            while (c.moveToNext()) {
                String key = c.getString(data);
                if (key == null || key.length() == 0) continue;
                long value = id < 0 || c.isNull(id) ? -1 : c.getLong(id);
                entries.add(new Entry(value, key, card));
            }
        } finally {
            c.close();
        }
        return entries;
    }

    /** Caller confirms the displayed file's snapshot first. Never unlink DCIM files or retry. */
    static String delete(ContentResolver resolver, Entry expected, File original) {
        if (original == null || expected == null || expected.id < 0 || expected.card == null
                || !expected.data.startsWith("avindex://")) return UNSAFE;
        try {
            return Deletion.run(resolver, expected, original);
        } catch (RuntimeException e) {
            return UNKNOWN;
        } catch (LinkageError e) {
            return UNKNOWN;
        }
    }

    /** Keep optional Sony deletion methods out of the class loaded for ordinary playback. */
    private static final class Deletion {
        static String run(ContentResolver cr, Entry shot, File file) {
            if (!shot.card.equals(singleCard()) || !file.isFile() || file.getParentFile() == null) return UNSAFE;
            String name = file.getName();
            String upper = name.toUpperCase(Locale.US);
            boolean jpeg = upper.endsWith(".JPG");
            if (!jpeg && !upper.endsWith(".ARW")) return UNSAFE;
            Uri uri = Media.getContentUri(shot.card);
            String[] cols = {Media._ID, Media.DATA, Media.EXIST_JPEG, Media.EXIST_RAW, Media.EXIST_MPO};
            Cursor c = cr.query(ContentUris.withAppendedId(uri, shot.id), cols, null, null, null);
            if (c == null) return UNSAFE;
            try {
                if (!c.moveToNext()) return UNSAFE;
                for (String column : cols) if (c.isNull(c.getColumnIndexOrThrow(column))) return UNSAFE;
                if (c.getLong(c.getColumnIndexOrThrow(Media._ID)) != shot.id
                        || !shot.data.equals(c.getString(c.getColumnIndexOrThrow(Media.DATA)))) return UNSAFE;
                int jpg = c.getInt(c.getColumnIndexOrThrow(Media.EXIST_JPEG));
                int raw = c.getInt(c.getColumnIndexOrThrow(Media.EXIST_RAW));
                if (jpg == 1 && raw == 1) return "双格式原片请用机身回放删除";
                if (jpg != (jpeg ? 1 : 0) || raw != (jpeg ? 0 : 1)
                        || c.getInt(c.getColumnIndexOrThrow(Media.EXIST_MPO)) != 0 || c.moveToNext()) return UNSAFE;
            } finally {
                c.close();
            }
            AvindexContentInfo info = Media.getImageInfoFull(shot.data);
            if (info == null || !name.equalsIgnoreCase(info.getAttribute(AvindexContentInfo.TAG_DCF_TBL_FILE_NAME))
                    || !file.getParentFile().getName().equalsIgnoreCase(info.getAttribute(AvindexContentInfo.TAG_DCF_TBL_DIR_NAME)))
                return UNSAFE;
            int protect = info.getAttributeInt(AvindexContentInfo.TAG_DCF_TBL_PROTECT_INFO, -1);
            int mode = info.getAttributeInt(AvindexContentInfo.TAG_FILE_SYSTEM_PROTECT_INFO, -1);
            if (protect == AvindexContentInfo.PROTECT_ON || mode == AvindexContentInfo.READ_ONLY) return "原片已保护";
            if (protect != AvindexContentInfo.PROTECT_OFF || mode != AvindexContentInfo.READ_WRITE
                    || !file.canWrite() || !shot.card.equals(singleCard()) || !file.isFile()) return UNSAFE;
            // One call addresses the entire shot, so RAW+JPEG and other compound entries are never submitted.
            if (!Media.deleteImage(cr, uri, shot.id)) return UNKNOWN;
            return shot.card.equals(singleCard()) && !file.exists() ? null : UNKNOWN;
        }
    }
}
