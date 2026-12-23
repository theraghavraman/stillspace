package io.github.theraghavraman.stillspace;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Small text files in the app's private folder, which no other app can open.
 * A file is written beside the old one, pushed all the way to storage and only then put in its place. If the app is
 * closed or the battery dies in the middle, the old file is still whole.
 */
final class Saves {
    private final File dir;

    Saves(File dir) {
        this.dir = dir;
    }

    /** Returns false if the text could not be stored, for example because the phone is full. The old text is kept then. */
    synchronized boolean write(String name, String text) {
        File to = file(name);
        if (to == null || text == null || !(dir.isDirectory() || dir.mkdirs())) return false;
        File next = new File(dir, name + ".new");
        try (FileOutputStream out = new FileOutputStream(next)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.flush();
            out.getFD().sync();
        } catch (IOException | SecurityException e) {
            next.delete();
            return false;
        }
        if (next.renameTo(to)) return true;
        next.delete();
        return false;
    }

    /** Returns null if there is nothing to read. */
    synchronized String read(String name) {
        File from = file(name);
        if (from == null || !from.isFile()) return null;
        try (InputStream in = new FileInputStream(from)) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[65536];
            for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
            return new String(all.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    synchronized boolean remove(String name) {
        File f = file(name);
        return f != null && (!f.exists() || f.delete());
    }

    private File file(String name) {
        return name != null && name.matches("[a-z][a-z-]{0,30}") ? new File(dir, name) : null;
    }
}
