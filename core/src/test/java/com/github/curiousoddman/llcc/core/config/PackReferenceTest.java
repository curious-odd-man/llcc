package com.github.curiousoddman.llcc.core.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PackReferenceTest {

    @Test
    void versionIsAbsentWhenOnlyIdIsGiven() {
        PackReference ref = new PackReference("apache-2.0");

        assertThat(ref.getId()).isEqualTo("apache-2.0");
        assertThat(ref.getVersion()).isEmpty();
        assertThat(ref.toString()).isEqualTo("apache-2.0");
    }

    @Test
    void versionIsPresentWhenGiven() {
        PackReference ref = new PackReference("apache-2.0", "1");

        assertThat(ref.getVersion()).contains("1");
        assertThat(ref.toString()).isEqualTo("apache-2.0@1");
    }

    @Test
    void rejectsBlankId() {
        assertThatThrownBy(() -> new PackReference("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void equalsAndHashCodeConsiderBothIdAndVersion() {
        assertThat(new PackReference("mit", "1")).isEqualTo(new PackReference("mit", "1"));
        assertThat(new PackReference("mit")).isEqualTo(new PackReference("mit"));
        assertThat(new PackReference("mit", "1")).isNotEqualTo(new PackReference("mit", "2"));
        assertThat(new PackReference("mit")).isNotEqualTo(new PackReference("mit", "1"));
    }
}
