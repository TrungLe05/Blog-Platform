package com.example.blogai.storage;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class S3StorageServiceTest {

    @Test
    void chatFileNamesAreUrlSafe() {
        assertThat(S3StorageService.safeFileName("Báo cáo (final).pdf")).isEqualTo("B_o_c_o_final_.pdf");
        assertThat(S3StorageService.safeFileName("../.env")).isEqualTo("env");
        assertThat(S3StorageService.safeFileName(null)).isEqualTo("file");
    }
}
