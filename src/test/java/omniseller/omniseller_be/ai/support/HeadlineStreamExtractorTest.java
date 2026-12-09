package omniseller.omniseller_be.ai.support;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HeadlineStreamExtractorTest {

    @Test
    void emitsHeadlineCharactersAsTheyArriveAcrossChunkBoundaries() {
        List<String> deltas = new ArrayList<>();
        HeadlineStreamExtractor extractor = new HeadlineStreamExtractor(deltas::add);

        for (String chunk : List.of("{\"verdict\":\"ok\",\"head", "line\" : \"Lãi 57.0", "00đ \\\"tốt\\", "\" mỗi \\u0111",
            "ơn\",\"reasons\":[{\"text\":\"x\"}]}")) {
            extractor.accept(chunk);
        }

        assertThat(String.join("", deltas)).isEqualTo("Lãi 57.000đ \"tốt\" mỗi đơn");
        assertThat(deltas).hasSizeGreaterThan(1);
    }

    @Test
    void staysSilentWhenTheHeadlineIsNotAString() {
        List<String> deltas = new ArrayList<>();
        HeadlineStreamExtractor extractor = new HeadlineStreamExtractor(deltas::add);

        extractor.accept("{\"headline\": null, \"reasons\": []}");

        assertThat(deltas).isEmpty();
    }
}
