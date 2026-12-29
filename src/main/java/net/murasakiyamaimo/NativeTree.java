package net.murasakiyamaimo;

import com.sun.jna.Pointer;

import java.lang.ref.Cleaner;
import java.nio.charset.StandardCharsets;
import java.util.function.ToIntFunction;

/**
 * Rust のツリーの保護者。ポインタはこのクラスの外に出さない。
 * <ul>
 * <li>解放後の操作と、作成元以外のスレッドからの操作を拒否する</li>
 * <li>Rust 側の失敗と、計測コールバック内の例外を Java の例外にする</li>
 * <li>close し忘れても GC 時に解放する</li>
 * </ul>
 */
final class NativeTree implements AutoCloseable {
    interface LeafCallback {
        void measure(int id, float knownW, float knownH, float availW, float availH, Pointer out);
    }

    private static final TaffyNative LIB = TaffyNative.INSTANCE;
    private static final Cleaner CLEANER = Cleaner.create();

    private final Thread owner = Thread.currentThread();
    private final Cleaner.Cleanable cleanable;
    private Pointer pointer;
    private boolean computing;

    NativeTree() {
        Pointer created = LIB.tf_tree_new();
        if (created == null) throw new IllegalStateException("Could not create Taffy tree");
        pointer = created;
        // this を参照すると GC されなくなるので、ローカル変数だけを捕まえる
        cleanable = CLEANER.register(this, () -> LIB.tf_tree_free(created));
    }

    private Pointer pointer() {
        if (Thread.currentThread() != owner) throw new IllegalStateException("Taffy tree used from another thread");
        if (pointer == null) throw new IllegalStateException("Taffy tree is already closed");
        // Rust がツリーを借りている間に書き換えさせない
        if (computing) throw new IllegalStateException("Taffy tree is being computed");
        return pointer;
    }

    private void check(ToIntFunction<Pointer> call) {
        Pointer p = pointer();
        if (call.applyAsInt(p) != 0) throw error(p);
    }

    private IllegalStateException error(Pointer p) {
        byte[] buf = new byte[512];
        int length = (int) LIB.tf_last_error(p, buf, buf.length);
        return new IllegalStateException("Taffy: " + new String(buf, 0, length, StandardCharsets.UTF_8));
    }

    long newNode(int id) {
        long[] out = new long[1];
        check(p -> LIB.tf_new_node(p, id, out));
        return out[0];
    }

    void addChild(long parent, long child) { check(p -> LIB.tf_add_child(p, parent, child)); }

    void markDirty(long node) { check(p -> LIB.tf_mark_dirty(p, node)); }

    void setLength(long node, int prop, int edge, int unit, float v) {
        check(p -> LIB.tf_set_length(p, node, prop, edge, unit, v));
    }

    void setEnum(long node, int prop, int v) { check(p -> LIB.tf_set_enum(p, node, prop, v)); }

    void setFloat(long node, int prop, float v) { check(p -> LIB.tf_set_float(p, node, prop, v)); }

    void setTracks(long node, int axis, int[] kinds, float[] values) {
        if (kinds.length != values.length) throw new IllegalArgumentException("Track length mismatch");
        check(p -> LIB.tf_set_tracks(p, node, axis, kinds, values, kinds.length));
    }

    void setPlacement(long node, int axis, int start, int span) {
        check(p -> LIB.tf_set_placement(p, node, axis, start, span));
    }

    void layout(long node, float[] out) {
        if (out.length < 8) throw new IllegalArgumentException("Layout buffer too small");
        check(p -> LIB.tf_layout(p, node, out));
    }

    void compute(long root, float width, LeafCallback callback) {
        Pointer p = pointer();
        // コールバックの例外は Rust を通り抜けられないので、控えておいて戻ってから投げ直す
        Throwable[] failure = new Throwable[1];
        TaffyNative.Measure measure = (id, knownW, knownH, availW, availH, out) -> {
            if (failure[0] != null) return;
            try {
                callback.measure(id, knownW, knownH, availW, availH, out);
            } catch (Throwable t) {
                failure[0] = t;
            }
        };
        computing = true;
        int status;
        try {
            status = LIB.tf_compute(p, root, width, measure);
        } finally {
            computing = false;
        }
        if (failure[0] != null) {
            // 仮の値(0)で計算した結果がキャッシュに残るので、このツリーは捨てる
            close();
            throw new IllegalStateException("Measure failed", failure[0]);
        }
        if (status != 0) throw error(p);
    }

    @Override
    public void close() {
        if (pointer == null) return;
        pointer();
        pointer = null;
        cleanable.clean();
    }
}
