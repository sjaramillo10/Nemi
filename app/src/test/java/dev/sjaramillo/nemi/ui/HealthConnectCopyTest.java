package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.junit.Test;

public class HealthConnectCopyTest {
    @Test
    public void givenHealthConnectCard_whenReadingListing_thenSourceExplanationMatches()
            throws Exception {
        // Given
        var strings =
                DocumentBuilderFactory.newInstance()
                        .newDocumentBuilder()
                        .parse(Path.of("src/main/res/values/strings.xml").toFile());
        var xpath = XPathFactory.newInstance().newXPath();
        String summary =
                xpath.evaluate("/resources/string[@name='health_connect_description']", strings);
        String details =
                xpath.evaluate("/resources/string[@name='health_connect_details']", strings);
        String sourceExplanation = details.split("\\\\n\\\\n", 2)[0];

        // When
        String listing =
                Files.readString(
                        Path.of("../fastlane/metadata/android/en-US/full_description.txt"));

        // Then
        assertTrue(!summary.isBlank() && !sourceExplanation.isBlank());
        assertTrue(listing.contains(summary + " " + sourceExplanation));
    }
}
