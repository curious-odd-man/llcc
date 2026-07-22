package com.github.curiousoddman.llcc.core.report;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class XmlReportGeneratorTest {

    private final XmlReportGenerator generator = new XmlReportGenerator();

    @Test
    void reportsCorrectFormat() {
        assertThat(generator.getFormat()).isEqualTo(ReportFormat.XML);
    }

    @Test
    void producesWellFormedXmlWithReportRootAndSummary() throws Exception {
        String xml = generator.generate(ReportModelFixtures.sampleModel());

        Document document = parse(xml);
        Element  report   = document.getDocumentElement();

        assertThat(report.getTagName()).isEqualTo("report");
        assertThat(report.getAttribute("status")).isEqualTo("FAIL");

        Element summary = (Element) report.getElementsByTagName("summary")
                                          .item(0);
        assertThat(summary.getAttribute("total")).isEqualTo("4");
        assertThat(summary.getAttribute("fail")).isEqualTo("1");
        assertThat(summary.getAttribute("unknown")).isEqualTo("1");
        assertThat(summary.getAttribute("warning")).isEqualTo("1");
        assertThat(summary.getAttribute("pass")).isEqualTo("1");
    }

    @Test
    void dependencyElementsCarryAttributesAndChildren() throws Exception {
        String   xml      = generator.generate(ReportModelFixtures.sampleModel());
        Document document = parse(xml);

        NodeList dependencies   = document.getElementsByTagName("dependency");
        Element  failDependency = findByGav(dependencies, "org.foo:foo-lib:1.2.3");

        assertThat(failDependency.getAttribute("scope")).isEqualTo("RUNTIME");
        assertThat(failDependency.getAttribute("direct")).isEqualTo("false");
        assertThat(failDependency.getAttribute("status")).isEqualTo("FAIL");

        Element license = (Element) failDependency.getElementsByTagName("license")
                                                  .item(0);
        assertThat(license.getAttribute("identifier")).isEqualTo("GPL-3.0");
        assertThat(license.getAttribute("source")).isEqualTo("MAVEN_POM");

        NodeList pathNodes = failDependency.getElementsByTagName("node");
        assertThat(pathNodes.getLength()).isEqualTo(3);
        assertThat(pathNodes.item(0)
                            .getTextContent()).isEqualTo("com.app:app:1.0.0");
        assertThat(pathNodes.item(2)
                            .getTextContent()).isEqualTo("org.foo:foo-lib:1.2.3");

        NodeList actions = failDependency.getElementsByTagName("action");
        assertThat(actions.getLength()).isEqualTo(2);
    }

    @Test
    void entryWithNoLicenseOmitsLicenseElement() throws Exception {
        String   xml      = generator.generate(ReportModelFixtures.sampleModel());
        Document document = parse(xml);

        Element unknownDependency = findByGav(document.getElementsByTagName("dependency"), "org.sqlite:sqlite-jdbc:3.45.0");

        assertThat(unknownDependency.getElementsByTagName("license")
                                    .getLength()).isZero();
        assertThat(unknownDependency.getElementsByTagName("matchedRule")
                                    .getLength()).isZero();
    }

    @Test
    void emptyModelStillProducesValidRoot() throws Exception {
        String   xml      = generator.generate(ReportModelFixtures.emptyModel());
        Document document = parse(xml);

        assertThat(document.getDocumentElement()
                           .getAttribute("status")).isEqualTo("PASS");
        assertThat(document.getElementsByTagName("dependency")
                           .getLength()).isZero();
    }

    private static Element findByGav(NodeList dependencies, String gav) {
        for (int i = 0; i < dependencies.getLength(); i++) {
            Element element = (Element) dependencies.item(i);
            if (gav.equals(element.getAttribute("gav"))) {
                return element;
            }
        }
        throw new AssertionError("No <dependency gav=\"" + gav + "\"> found");
    }

    private static Document parse(String xml) throws Exception {
        InputStream            in      = new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder()
                      .parse(in);
    }
}
