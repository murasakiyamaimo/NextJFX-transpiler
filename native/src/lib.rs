//! 本家 Taffy を JNA から呼ぶための C ABI ラッパー。
//! 番号の意味は Java 側(TaffyNative / Style)の enum の順番と一致させること。
use std::any::Any;
use std::panic::{catch_unwind, AssertUnwindSafe};
use taffy::prelude::*;
use taffy::{compute_leaf_layout, Point, TaffyError};

/// ノードのコンテキストは Java 側のノードID
pub struct Tree {
    taffy: TaffyTree<u32>,
    error: String,
    /// panic した後のツリーは中途半端な可能性があるので、解放以外の操作を拒否する
    poisoned: bool,
}

/// panic と Err をここで止める。extern "C" の外へ panic が出るとプロセスが終了する。戻り値は成功なら 0
unsafe fn guard(tree: *mut Tree, f: impl FnOnce(&mut TaffyTree<u32>) -> Result<(), TaffyError>) -> i32 {
    let Some(tree) = tree.as_mut() else { return 1 };
    if tree.poisoned {
        return 1;
    }
    match catch_unwind(AssertUnwindSafe(|| f(&mut tree.taffy))) {
        Ok(Ok(())) => return 0,
        Ok(Err(e)) => tree.error = e.to_string(),
        Err(payload) => {
            tree.error = panic_message(payload);
            tree.poisoned = true;
        }
    }
    1
}

fn panic_message(payload: Box<dyn Any + Send>) -> String {
    payload.downcast_ref::<&str>().map(|s| s.to_string())
        .or_else(|| payload.downcast_ref::<String>().cloned())
        .unwrap_or_else(|| "unknown panic".into())
}

/// 直前のエラー文を UTF-8 で書き込み、長さを返す
#[no_mangle]
pub unsafe extern "C" fn tf_last_error(tree: *const Tree, buf: *mut u8, capacity: usize) -> usize {
    let Some(tree) = tree.as_ref() else { return 0 };
    let n = tree.error.len().min(capacity);
    std::ptr::copy_nonoverlapping(tree.error.as_ptr(), buf, n);
    n
}

/// known は NaN が「未定」。avail は 0以上が確定値、-1 が min-content、-2 が max-content
pub type Measure = extern "C" fn(id: u32, known_w: f32, known_h: f32, avail_w: f32, avail_h: f32, out: *mut f32);

#[no_mangle]
pub extern "C" fn tf_tree_new() -> *mut Tree {
    catch_unwind(|| Box::into_raw(Box::new(Tree { taffy: TaffyTree::new(), error: String::new(), poisoned: false })))
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub unsafe extern "C" fn tf_tree_free(tree: *mut Tree) {
    if !tree.is_null() {
        let _ = catch_unwind(AssertUnwindSafe(|| drop(Box::from_raw(tree))));
    }
}

#[no_mangle]
pub unsafe extern "C" fn tf_new_node(tree: *mut Tree, id: u32, out: *mut u64) -> i32 {
    guard(tree, |t| {
        // 既定値は Yoga に合わせる(縦並び、縮まない)。生成コードの前提を変えないため
        let style = Style { flex_direction: FlexDirection::Column, flex_shrink: 0.0, ..Default::default() };
        *out = t.new_leaf_with_context(style, id)?.into();
        Ok(())
    })
}

#[no_mangle]
pub unsafe extern "C" fn tf_add_child(tree: *mut Tree, parent: u64, child: u64) -> i32 {
    guard(tree, |t| t.add_child(parent.into(), child.into()))
}

#[no_mangle]
pub unsafe extern "C" fn tf_mark_dirty(tree: *mut Tree, node: u64) -> i32 {
    guard(tree, |t| t.mark_dirty(node.into()))
}

/// set_style は変更したノードと祖先のキャッシュも破棄する
unsafe fn edit(tree: *mut Tree, node: u64, f: impl FnOnce(&mut Style)) -> i32 {
    guard(tree, |t| {
        let mut style = t.style(node.into())?.clone();
        f(&mut style);
        t.set_style(node.into(), style)
    })
}

/// unit: 0 = px, 1 = %(0..100), 2 = auto
fn dim(unit: i32, v: f32) -> Dimension {
    match unit { 0 => length(v), 1 => percent(v / 100.0), _ => auto() }
}

fn lpa(unit: i32, v: f32) -> LengthPercentageAuto {
    match unit { 0 => length(v), 1 => percent(v / 100.0), _ => auto() }
}

fn lp(unit: i32, v: f32) -> LengthPercentage {
    if unit == 1 { percent(v / 100.0) } else { length(v) }
}

/// edge: 0 left, 1 top, 2 right, 3 bottom, 4 all
fn set_edges<T: Copy>(rect: &mut Rect<T>, edge: i32, v: T) {
    if edge == 0 || edge == 4 { rect.left = v; }
    if edge == 1 || edge == 4 { rect.top = v; }
    if edge == 2 || edge == 4 { rect.right = v; }
    if edge == 3 || edge == 4 { rect.bottom = v; }
}

#[no_mangle]
pub unsafe extern "C" fn tf_set_length(tree: *mut Tree, node: u64, prop: i32, edge: i32, unit: i32, v: f32) -> i32 {
    edit(tree, node, |s| match prop {
        0 => s.size.width = dim(unit, v),
        1 => s.size.height = dim(unit, v),
        2 => s.min_size.width = lpa(unit, v),
        3 => s.min_size.height = lpa(unit, v),
        4 => s.max_size.width = lpa(unit, v),
        5 => s.max_size.height = lpa(unit, v),
        6 => s.flex_basis = dim(unit, v).into(),
        7 => set_edges(&mut s.margin, edge, lpa(unit, v)),
        8 => set_edges(&mut s.padding, edge, lp(unit, v)),
        9 => set_edges(&mut s.border, edge, lp(unit, v)),
        10 => set_edges(&mut s.inset, edge, lpa(unit, v)),
        // edge: 0 column, 1 row, 2 both
        11 => {
            if edge != 1 { s.gap.width = lp(unit, v); }
            if edge != 0 { s.gap.height = lp(unit, v); }
        }
        _ => {}
    })
}

#[no_mangle]
pub unsafe extern "C" fn tf_set_enum(tree: *mut Tree, node: u64, prop: i32, v: i32) -> i32 {
    let align = |v: i32| match v {
        0 => AlignItems::FLEX_START,
        1 => AlignItems::CENTER,
        2 => AlignItems::FLEX_END,
        3 => AlignItems::STRETCH,
        _ => AlignItems::BASELINE,
    };
    edit(tree, node, |s| match prop {
        0 => s.display = [Display::Flex, Display::Grid, Display::Block, Display::None][v as usize],
        1 => s.flex_direction = [FlexDirection::Row, FlexDirection::Column,
                                 FlexDirection::RowReverse, FlexDirection::ColumnReverse][v as usize],
        2 => s.flex_wrap = [FlexWrap::NoWrap, FlexWrap::Wrap, FlexWrap::WrapReverse][v as usize],
        3 => s.align_items = align(v),
        4 => s.align_self = Some(align(v)),
        5 => s.justify_content = [JustifyContent::FLEX_START, JustifyContent::CENTER,
                                       JustifyContent::FLEX_END, JustifyContent::SPACE_BETWEEN,
                                       JustifyContent::SPACE_AROUND, JustifyContent::SPACE_EVENLY][v as usize],
        6 => s.position = [Position::Relative, Position::Absolute][v as usize],
        _ => {}
    })
}

/// prop: 0 flex-grow, 1 flex-shrink
#[no_mangle]
pub unsafe extern "C" fn tf_set_float(tree: *mut Tree, node: u64, prop: i32, v: f32) -> i32 {
    edit(tree, node, |s| if prop == 0 { s.flex_grow = v } else { s.flex_shrink = v })
}

/// kind: 0 px, 1 %, 2 fr, 3 auto, 4 min-content, 5 max-content, 6 minmax(0, fr)
fn track<T: From<TrackSizingFunction>>(kind: i32, v: f32) -> T {
    let t: TrackSizingFunction = match kind {
        0 => length(v),
        1 => percent(v / 100.0),
        2 => fr(v),
        4 => min_content(),
        5 => max_content(),
        6 => minmax(length(0.0), fr(v)),
        _ => auto(),
    };
    t.into()
}

/// axis: 0 列, 1 行
#[no_mangle]
pub unsafe extern "C" fn tf_set_tracks(tree: *mut Tree, node: u64, axis: i32, kinds: *const i32, values: *const f32, n: usize) -> i32 {
    let kinds = std::slice::from_raw_parts(kinds, n);
    let values = std::slice::from_raw_parts(values, n);
    let tracks = kinds.iter().zip(values).map(|(&k, &v)| track(k, v)).collect();
    edit(tree, node, |s| if axis == 0 { s.grid_template_columns = tracks } else { s.grid_template_rows = tracks })
}

/// start は1始まりの線番号(0 は自動)
#[no_mangle]
pub unsafe extern "C" fn tf_set_placement(tree: *mut Tree, node: u64, axis: i32, start: i32, len: i32) -> i32 {
    let placement = Line {
        start: if start == 0 { GridPlacement::Auto } else { line(start as i16) },
        end: span(len.max(1) as u16),
    };
    edit(tree, node, |s| if axis == 0 { s.grid_column = placement } else { s.grid_row = placement })
}

#[no_mangle]
pub unsafe extern "C" fn tf_compute(tree: *mut Tree, root: u64, width: f32, measure: Measure) -> i32 {
    let available = Size { width: AvailableSpace::Definite(width), height: AvailableSpace::MaxContent };
    let encode = |a: AvailableSpace| match a {
        AvailableSpace::Definite(v) => v.max(0.0),
        AvailableSpace::MinContent => -1.0,
        AvailableSpace::MaxContent => -2.0,
    };
    guard(tree, |t| t.compute_layout_with_measure(root.into(), available, |inputs, _, context, style| {
        compute_leaf_layout(inputs, style, |_, _| 0.0, |known, avail| {
            let mut out = [0.0f32; 2];
            if let Some(&mut id) = context {
                measure(id, known.width.unwrap_or(f32::NAN), known.height.unwrap_or(f32::NAN),
                        encode(avail.width), encode(avail.height), out.as_mut_ptr());
            }
            Size { width: known.width.unwrap_or(out[0]), height: known.height.unwrap_or(out[1]) }
        })
    }))
}

/// out: x, y(親からの相対), 幅, 高さ, 内側の余白(padding+border)の 左, 上, 右, 下
#[no_mangle]
pub unsafe extern "C" fn tf_layout(tree: *mut Tree, node: u64, out: *mut f32) -> i32 {
    guard(tree, |t| {
    let l = t.layout(node.into())?;
    let location: Point<f32> = l.location;
    let values = [location.x, location.y, l.size.width, l.size.height,
                  l.padding.left + l.border.left, l.padding.top + l.border.top,
                  l.padding.right + l.border.right, l.padding.bottom + l.border.bottom];
    std::ptr::copy_nonoverlapping(values.as_ptr(), out, values.len());
    Ok(())
    })
}
