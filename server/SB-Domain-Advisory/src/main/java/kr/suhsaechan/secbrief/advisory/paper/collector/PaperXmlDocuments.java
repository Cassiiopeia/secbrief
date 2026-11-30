package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * 논문 출처 XML 공통: 안전한 파싱(DOCTYPE·외부 엔티티 거부), 이름(접두사 무시)으로 요소·글 찾기
 * arXiv RSS, IACR OAI-PMH, KCI 응답이 씀
 */
final class PaperXmlDocuments {

    private PaperXmlDocuments() {
    }

    /** 응답 바이트 > DOM (형식 오류는 FEED_PARSE_ERROR) */
    static Document parse(byte[] xmlBody) {
        try {
            return newSecureFactory().newDocumentBuilder().parse(new ByteArrayInputStream(xmlBody));
        } catch (ParserConfigurationException | SAXException | IOException exception) {
            throw new CustomException(ErrorCode.FEED_PARSE_ERROR, exception);
        }
    }

    // XXE 차단 (DOCTYPE 금지, 외부 엔티티·DTD 읽기 끔)
    private static DocumentBuilderFactory newSecureFactory() throws ParserConfigurationException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        return factory;
    }

    /** 문서 어디서든 이름(접두사 제외)이 같은 요소 전부 */
    static List<Element> findElementsAnywhere(Node root, String localName) {
        NodeList nodes = root instanceof Document document
                ? document.getElementsByTagNameNS("*", localName)
                : ((Element) root).getElementsByTagNameNS("*", localName);
        List<Element> elements = new ArrayList<>(nodes.getLength());
        for (int index = 0; index < nodes.getLength(); index++) {
            elements.add((Element) nodes.item(index));
        }
        return elements;
    }

    /** 바로 아래 자식 중 이름이 같은 요소들의 글 (순서대로) */
    static List<String> findChildTexts(Element parent, String localName) {
        List<String> texts = new ArrayList<>();
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && localName.equals(toLocalName(element))) {
                texts.add(element.getTextContent());
            }
        }
        return texts;
    }

    /** 바로 아래 첫 자식 요소 (없으면 null) */
    static Element findFirstChild(Element parent, String localName) {
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && localName.equals(toLocalName(element))) {
                return element;
            }
        }
        return null;
    }

    /** 바로 아래 첫 자식의 글 (없으면 null) */
    static String findFirstChildText(Element parent, String localName) {
        Element child = findFirstChild(parent, localName);
        return child == null ? null : child.getTextContent();
    }

    // 이름공간 없이 만든 요소는 localName 이 null 이라 태그 이름으로
    private static String toLocalName(Element element) {
        return element.getLocalName() != null ? element.getLocalName() : element.getTagName();
    }
}
