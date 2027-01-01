# NextJFX-transpiler

Java の記述スタイルをベースに、Tailwind CSS 風の HTML テンプレートとイベントバインディングを組み合わせて UI コンポーネントを記述できる拡張言語（`.krl`）のトランスパイラです。

`.krl` ファイルから Java ソースコードを生成し、本リポジトリの `generated` ブランチにあるクラス群に配置するだけで動作します。

---

## 特徴

- **Java ライクな構文**: 状態（フィールド）やロジック（メソッド）をそのまま Java の文法で記述可能。
- **宣言的な UI 記述**: `render()` メソッド内にテキストブロック（`""" ... """`）で HTML / Tailwind CSS 風のマークアップを記述できます。
- **データバインディング**: `{String.valueOf(count)}` のように `{}` で囲むことで Java の式をテンプレート内に埋め込めます。
- **イベントハンドリング**: `onClick="plus();"` のように、HTML 要素からクラスのメソッドを直接呼び出せます。

---

## 使い方 (Usage)

### 1. `.krl` ファイルを作成する

コンポーネントのクラス名・パッケージ名・状態・メソッド、そして UI を返す `render()` メソッドを記述した `.krl` ファイル（例: `counter.krl`）を作成します。

```java
package net.murasakiyamaimo.sample;

public class layout {
    public static int count;

    public void plus() {
        count++;
    }

    public void minus() {
        count--;
    }

    public void reset() {
        count = 0;
    }

    public String render() {
        return ("""
                <div class="bg-slate-50 text-slate-900 dark:bg-slate-950 dark:text-slate-100 min-h-screen flex items-center justify-center p-4 antialiased transition-colors duration-200">
                  <div class="w-full max-w-sm bg-white dark:bg-slate-900 rounded-3xl border border-slate-200 dark:border-slate-800 shadow-lg p-8 text-center">
                    <h1 class="text-sm font-semibold tracking-wider text-slate-500 dark:text-slate-400 mb-6">
                      カウンター
                    </h1>

                    <!-- 現在のカウント表示 -->
                    <div class="my-6 py-8 rounded-2xl bg-slate-50 dark:bg-slate-800/60 border border-slate-100 dark:border-slate-800">
                      <div class="block text-6xl font-bold tabular-nums tracking-tight text-slate-900 dark:text-white">{String.valueOf(count)}</div>
                    </div>

                    <!-- 操作ボタン -->
                    <div class="grid grid-cols-3 gap-3 mt-8">
                      <button
                        onClick="minus();"
                        class="py-3.5 px-4 rounded-xl bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-slate-800 dark:text-slate-100 font-semibold text-base transition active:scale-95 cursor-pointer"
                      >
                        -1
                      </button>

                      <button
                        onClick="reset();"
                        class="py-3.5 px-4 rounded-xl bg-white hover:bg-slate-100 dark:bg-slate-900 dark:hover:bg-slate-800 border border-slate-300 dark:border-slate-700 text-slate-600 dark:text-slate-300 font-medium text-sm transition active:scale-95 cursor-pointer"
                      >
                        リセット
                      </button>

                      <button
                        onClick="plus();"
                        class="py-3.5 px-4 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-semibold text-base shadow-sm transition active:scale-95 cursor-pointer"
                      >
                        +1
                      </button>
                    </div>
                  </div>
                </div>
                """);
    }
}
```

### 2. Java コードへトランスパイルする

本リポジトリのトランスパイラを使用して `.krl` ファイルから Java クラスファイルを生成します。

### 3. `generated` ブランチへ配置して実行する

1. 本リポジトリの **`generated` ブランチ** をチェックアウト（または取得）します。
2. 生成された Java クラスファイルを、`generated` ブランチの既存クラス群（対応するパッケージディレクトリ）に配置します。
3. プロジェクトをビルド・実行すると、定義した UI が起動します。

---

## 基本構文リファレンス

| 要素 | 記述例 | 説明 |
| :--- | :--- | :--- |
| **状態 (State)** | `public static int count;` | UI で参照・更新する変数 |
| **メソッド (Action)** | `public void plus() { count++; }` | イベントから呼び出される処理 |
| **UI 定義** | `public String render() { return (""" ... """); }` | 画面に描画する HTML / Tailwind CSS テンプレート |
| **式の埋め込み** | `{String.valueOf(count)}` | テンプレート内に Java の式や変数を展開 |
| **クリックイベント** | `onClick="minus();"` | 要素のクリック時に同クラス内のメソッドを実行 |

---

## リポジトリ構成

- `main` ブランチ: トランスパイラ本体・サンプル `.krl` ファイル
- `generated` ブランチ: トランスパイル後の Java クラスを配置して実行するランタイム環境

---

## License

All rights reserved. 改変・再配布・二次利用はすべて禁止しています。  
[NextJFX-transpiler](https://github.com/murasakiyamaimo/NextJFX-transpiler) への **Pull Request による貢献のみ** 許可します。詳細は [LICENSE](./LICENSE) を参照してください。