package net.murasakiyamaimo;

import com.sun.jna.Callback;
import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;

/** Rust の C ABI ラッパー(libtaffy_ffi)。ノードは long のハンドル */
interface TaffyNative extends Library {
    TaffyNative INSTANCE = Native.load("taffy_ffi", TaffyNative.class);

    interface Measure extends Callback {
        void invoke(int id, float knownW, float knownH, float availW, float availH, Pointer out);
    }

    // int の戻り値は 0 が成功。直接呼ばず、必ず NativeTree を通すこと
    Pointer tf_tree_new();
    void tf_tree_free(Pointer tree);
    long tf_last_error(Pointer tree, byte[] buf, long capacity);
    int tf_new_node(Pointer tree, int id, long[] out);
    int tf_add_child(Pointer tree, long parent, long child);
    int tf_mark_dirty(Pointer tree, long node);
    int tf_set_length(Pointer tree, long node, int prop, int edge, int unit, float value);
    int tf_set_enum(Pointer tree, long node, int prop, int value);
    int tf_set_float(Pointer tree, long node, int prop, float value);
    int tf_set_tracks(Pointer tree, long node, int axis, int[] kinds, float[] values, long n); // n は usize(64bit 環境)
    int tf_set_placement(Pointer tree, long node, int axis, int start, int span);
    int tf_compute(Pointer tree, long root, float width, Measure measure);
    int tf_layout(Pointer tree, long node, float[] out);
}
