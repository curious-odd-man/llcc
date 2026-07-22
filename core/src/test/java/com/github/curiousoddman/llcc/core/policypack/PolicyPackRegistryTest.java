package com.github.curiousoddman.llcc.core.policypack;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyPackRegistryTest {

    @Test
    void lookupReturnsEmptyForUnknownId() {
        PolicyPackRegistry registry = new PolicyPackRegistry(List.of());

        assertThat(registry.lookup("nonexistent")).isEmpty();
    }

    @Test
    void lookupReturnsTheLatestVersionByDefault() {
        PolicyPack         v1       = PolicyPack.builder()
                                                .id("acme")
                                                .version(1)
                                                .build();
        PolicyPack         v2       = PolicyPack.builder()
                                                .id("acme")
                                                .version(2)
                                                .build();
        PolicyPackRegistry registry = new PolicyPackRegistry(List.of(v1, v2));

        assertThat(registry.lookup("acme")).contains(v2);
    }

    @Test
    void lookupWithExplicitVersionReturnsThatVersion() {
        PolicyPack         v1       = PolicyPack.builder()
                                                .id("acme")
                                                .version(1)
                                                .build();
        PolicyPack         v2       = PolicyPack.builder()
                                                .id("acme")
                                                .version(2)
                                                .build();
        PolicyPackRegistry registry = new PolicyPackRegistry(List.of(v1, v2));

        assertThat(registry.lookup("acme", 1)).contains(v1);
        assertThat(registry.lookup("acme", 2)).contains(v2);
        assertThat(registry.lookup("acme", 3)).isEmpty();
    }

    @Test
    void constructorRejectsPackWithoutId() {
        PolicyPack noId = PolicyPack.builder()
                                    .version(1)
                                    .build();

        assertThatThrownBy(() -> new PolicyPackRegistry(List.of(noId)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("id");
    }

    @Test
    void constructorRejectsPackWithoutVersion() {
        PolicyPack noVersion = PolicyPack.builder()
                                         .id("acme")
                                         .build();

        assertThatThrownBy(() -> new PolicyPackRegistry(List.of(noVersion)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("version");
    }

    @Test
    void withAdditionalOverridesSameIdAndVersion() {
        PolicyPack original = PolicyPack.builder()
                                        .id("acme")
                                        .version(1)
                                        .description("original")
                                        .build();
        PolicyPack override = PolicyPack.builder()
                                        .id("acme")
                                        .version(1)
                                        .description("overridden")
                                        .build();

        PolicyPackRegistry registry = new PolicyPackRegistry(List.of(original)).withAdditional(List.of(override));

        assertThat(registry.lookup("acme", 1)).contains(override);
    }

    @Test
    void withAdditionalKeepsUnrelatedExistingPacks() {
        PolicyPack acme  = PolicyPack.builder()
                                     .id("acme")
                                     .version(1)
                                     .build();
        PolicyPack other = PolicyPack.builder()
                                     .id("other")
                                     .version(1)
                                     .build();

        PolicyPackRegistry registry = new PolicyPackRegistry(List.of(acme)).withAdditional(List.of(other));

        assertThat(registry.lookup("acme")).contains(acme);
        assertThat(registry.lookup("other")).contains(other);
    }

    @Test
    void nullIdLookupReturnsEmpty() {
        PolicyPackRegistry registry = new PolicyPackRegistry(List.of());

        assertThat(registry.lookup(null)).isEmpty();
        assertThat(registry.lookup(null, 1)).isEmpty();
    }
}
