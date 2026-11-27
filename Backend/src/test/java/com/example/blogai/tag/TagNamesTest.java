package com.example.blogai.tag;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class TagNamesTest {

    @ParameterizedTest(name = "\"{0}\" → \"{1}\"")
    @CsvSource(delimiter = '|', value = {
            "Spring Boot|spring-boot",
            "  REACT |react",
            "react|react",
            "CI/CD|ci-cd",
            "C++|c++",
            "C#|c#",
            ".NET|net",
            "node_js|node-js",
            "Work-Life  Balance|work-life-balance",
            "Design & UX|design-ux",
            "lập trình|lap-trinh",
            "Đồ án|do-an",
            "--hello--|hello",
    })
    void normalizesToOneSpelling(String raw, String expected) {
        assertThat(TagNames.normalize(raw)).isEqualTo(expected);
    }

    @Test
    void nothingUsableIsInvalid() {
        assertThat(TagNames.normalize("!!! ")).isEmpty();
        assertThat(TagNames.isValid(TagNames.normalize("!!!"))).isFalse();
        assertThat(TagNames.isValid(TagNames.normalize(null))).isFalse();
    }

    @Test
    void longNamesAreInvalid() {
        assertThat(TagNames.isValid("a".repeat(TagNames.MAX_LENGTH))).isTrue();
        assertThat(TagNames.isValid("a".repeat(TagNames.MAX_LENGTH + 1))).isFalse();
    }
}
