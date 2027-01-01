package net.murasakiyamaimo.transpiler;

import java.util.HashMap;
import java.util.Map;

public class ClickableCodeBuilder {
    public Map<Integer, String> clickableCode = new HashMap<>();
    public StringBuilder textSetter = new StringBuilder();
    public void buildExecute(StringBuilder sb) {
        if (!clickableCode.isEmpty()) {
            int counter = 0;
            sb.append("if (key == ").append(counter).append(") {\n")
                    .append(clickableCode.get(counter)).append("} ");
            counter++;
            while (counter < clickableCode.size()) {
                sb.append("else if (key == ").append(counter).append(") {\n")
                        .append(clickableCode.get(counter)).append("} ");
                counter++;
            }
        }
    }
}
