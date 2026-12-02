package org.ganimede.fixture;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.res.AssetFileDescriptor;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Serves the voice notes Post wrote, read-only, to whoever the system granted them (the notification listeners).
 * "hang.wav" is a hostile one: a stream that never ends nor sends a byte. "block.wav" opens only after 20 s, far past
 * any copy's time limit, then fails. "slow.wav" is 1 s of silence sent over 5 s, so a copy of it is still running seconds after the post.
 */
public final class Notes extends ContentProvider {
    private static final List<ParcelFileDescriptor> open = new ArrayList<>(); // write ends held: closed, the reader would see the end
    private static final List<OutputStream> gatedStreams = new ArrayList<>();
    private static boolean refuseNext;
    private static boolean ordinaryPipe;

    static synchronized void prepareNote(boolean refuseFirst, boolean ordinary) {
        refuseNext = refuseFirst;
        ordinaryPipe = ordinary;
    }

    private boolean refuse() {
        // Post runs on the main thread; provider opens run on Binder threads.
        synchronized (Notes.class) {
            if (!refuseNext) return false;
            refuseNext = false;
            signal("refused");
            return true;
        }
    }

    @Override public AssetFileDescriptor openTypedAssetFile(Uri uri, String mime, Bundle opts,
                                                            CancellationSignal stop) throws FileNotFoundException {
        if (!uri.getPath().endsWith("/typed.wav")) return super.openTypedAssetFile(uri, mime, opts, stop);
        if (!"*/*".equals(mime) || stop == null) throw new FileNotFoundException("typed open needs */* and cancellation");
        if (refuse()) throw new FileNotFoundException("retry at Play");
        signal("typed");
        File wav = new File(getContext().getFilesDir(), "30.wav");
        return new AssetFileDescriptor(ParcelFileDescriptor.open(wav, ParcelFileDescriptor.MODE_READ_ONLY), 0, wav.length());
    }

    private void signal(String event) {
        getContext().sendBroadcast(new Intent("org.ganimede.fixture.NOTE_EVENT")
                .setPackage("org.ganimede.launcher").putExtra("event", event));
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (uri.getPath().endsWith("/typed.wav")) {
            if (refuse()) throw new FileNotFoundException("retry at Play");
            signal("untyped");
            throw new FileNotFoundException("served only through openTypedAssetFile");
        }
        if (uri.getPath().endsWith("/gated.wav")) {
            if (refuse()) throw new FileNotFoundException("not shared on arrival; retry at Play");
            try {
                boolean ordinary;
                synchronized (Notes.class) { ordinary = ordinaryPipe; }
                ParcelFileDescriptor[] pipe = ordinary
                        ? ParcelFileDescriptor.createPipe() : ParcelFileDescriptor.createReliablePipe();
                OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]);
                synchronized (gatedStreams) { gatedStreams.add(out); }
                new Thread(() -> {
                    try (FileInputStream in = new FileInputStream(new File(getContext().getFilesDir(), ordinary ? "30.wav" : "1.wav"))) {
                        byte[] bytes = new byte[ordinary ? 240044 : 1600];
                        int count = in.read(bytes);
                        // Keep the write end open without completing the WAV: only source death ends this stream.
                        out.write(bytes, 0, count);
                        signal("streaming");
                    } catch (IOException failure) {
                        try { pipe[1].closeWithError(failure.toString()); } catch (IOException ignored) {}
                    }
                }, "gated-note").start();
                return pipe[0];
            } catch (IOException failure) {
                throw new FileNotFoundException(failure.toString());
            }
        }
        if (uri.getPath().endsWith("/block.wav")) {
            signal("blocked");
            SystemClock.sleep(20_000); // ignores any cancellation, as a hostile app would
            Log.i("GanimedeFixture", "block returned"); // the instrumented test waits for it before posting again
            signal("block returned");
            throw new FileNotFoundException("blocked");
        }
        if (uri.getPath().endsWith("/hang.wav") || uri.getPath().endsWith("/slow.wav")) {
            try {
                ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
                if (uri.getPath().endsWith("/hang.wav")) open.add(pipe[1]);
                else trickle(pipe[1]);
                return pipe[0];
            } catch (IOException e) {
                throw new FileNotFoundException(e.getMessage());
            }
        }
        return ParcelFileDescriptor.open(new File(getContext().getFilesDir(), new File(uri.getPath()).getName()),
                ParcelFileDescriptor.MODE_READ_ONLY);
    }

    private void trickle(ParcelFileDescriptor end) {
        File wav = new File(getContext().getFilesDir(), "1.wav");
        new Thread(() -> {
            try (FileInputStream in = new FileInputStream(wav);
                 OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(end)) {
                byte[] buf = new byte[1600];
                for (int n; (n = in.read(buf)) > 0; ) { out.write(buf, 0, n); SystemClock.sleep(500); }
            } catch (IOException ignored) {
                // the reader gave up
            }
        }).start();
    }

    @Override public String getType(Uri uri) { return "audio/wav"; }
    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
