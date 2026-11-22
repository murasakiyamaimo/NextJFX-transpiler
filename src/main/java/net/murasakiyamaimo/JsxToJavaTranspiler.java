package net.murasakiyamaimo;

import net.murasakiyamaimo.Element.Div;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;

public class JsxToJavaTranspiler {
    public static String transpileJsxToNanoVG(String jsxCode) throws ParserConfigurationException, IOException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(jsxCode);
        Element root = doc.getDocumentElement();
        JXML currentJxmlElement = new JXML();
        transpile(root, currentJxmlElement);
        JXML jxml = new JXML();
        jxml = currentJxmlElement;
        return "aa";
    }

    public static void transpile(Element xml ,JXML jxml) {
        if (xml.getTagName().equals("div")) {
            Div div = new Div();
        } else if (xml.getTagName().equals("Text")) {

        }
    }
}
