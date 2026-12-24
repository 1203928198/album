package com.example.ht.wechat.security.util;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class WeChatXmlUtil {

    private WeChatXmlUtil() {
    }

    public static Map<String, String> parseToMap(String xml) {
        Map<String, String> map = new HashMap<>();
        if (xml == null) {
            return map;
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setExpandEntityReferences(false);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

            Document doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            Element root = doc.getDocumentElement();
            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node node = children.item(i);
                if (node.getNodeType() != Node.ELEMENT_NODE) {
                    continue;
                }
                String key = node.getNodeName();
                String value = node.getTextContent();
                if (key != null) {
                    map.put(key, value != null ? value.trim() : null);
                    map.put(key.toLowerCase(), value != null ? value.trim() : null);
                }
            }
            return map;
        } catch (Exception e) {
            return map;
        }
    }
}

