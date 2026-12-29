package net.murasakiyamaimo;

import java.util.ArrayList;

public class EventManager {
    ArrayList<ClickableRegion> clickableRegions = new ArrayList<>();


    public int check(float x, float y) {
        int key = -1;
        for (ClickableRegion region : clickableRegions) {
            if (region.contains(x, y)) {
                key = clickableRegions.indexOf(region);
                break;
            }
        }
        return key;
    }
}
