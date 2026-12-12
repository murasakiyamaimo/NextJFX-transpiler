package net.murasakiyamaimo.transpiler;

import net.murasakiyamaimo.transpiler.Element.Block;

import java.util.ArrayList;
import java.util.List;

public class JXML {
    public Block block;
    public List<JXML> children = new ArrayList<>();
    public JXML() {
    }
}
