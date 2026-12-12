package net.murasakiyamaimo.transpiler.Element;

/** div 以外のHTML要素。種類は Block.tag で区別する */
public class HtmlElement extends Block {
    public HtmlElement(Style tailwind) {
        super(tailwind);
    }
}
