package com.github.curiousoddman.llcc.core.resolution;

import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DependencyResolutionRequestTest {

    @Test
    void emptyIncludeScopesMeansAllScopes() {
        DependencyResolutionRequest request = DependencyResolutionRequest.allScopes();

        for (DependencyScope scope : DependencyScope.values()) {
            assertThat(request.includes(scope)).isTrue();
        }
    }

    @Test
    void nonEmptyIncludeScopesRestrictsToThoseScopes() {
        DependencyResolutionRequest request = DependencyResolutionRequest.builder()
                                                                         .includeScopes(List.of(DependencyScope.COMPILE, DependencyScope.RUNTIME))
                                                                         .build();

        assertThat(request.includes(DependencyScope.COMPILE)).isTrue();
        assertThat(request.includes(DependencyScope.RUNTIME)).isTrue();
        assertThat(request.includes(DependencyScope.TEST)).isFalse();
        assertThat(request.includes(DependencyScope.PROVIDED)).isFalse();
    }

    @Test
    void excludeScopesWinsOverIncludeScopes() {
        DependencyResolutionRequest request = DependencyResolutionRequest.builder()
                                                                         .includeScopes(List.of(DependencyScope.COMPILE, DependencyScope.TEST))
                                                                         .excludeScopes(List.of(DependencyScope.TEST))
                                                                         .build();

        assertThat(request.includes(DependencyScope.COMPILE)).isTrue();
        assertThat(request.includes(DependencyScope.TEST)).isFalse();
    }

    @Test
    void excludeScopesAppliesEvenWithEmptyIncludeScopes() {
        DependencyResolutionRequest request = DependencyResolutionRequest.builder()
                                                                         .excludeScopes(List.of(DependencyScope.TEST))
                                                                         .build();

        assertThat(request.includes(DependencyScope.TEST)).isFalse();
        assertThat(request.includes(DependencyScope.COMPILE)).isTrue();
    }

    @Test
    void includesRejectsNullScope() {
        assertThatThrownBy(() -> DependencyResolutionRequest.allScopes()
                                                            .includes(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void equalsAndHashCodeAreValueBased() {
        DependencyResolutionRequest a = DependencyResolutionRequest.builder()
                                                                   .includeScopes(List.of(DependencyScope.COMPILE))
                                                                   .build();
        DependencyResolutionRequest b = DependencyResolutionRequest.builder()
                                                                   .includeScopes(List.of(DependencyScope.COMPILE))
                                                                   .build();
        DependencyResolutionRequest different = DependencyResolutionRequest.allScopes();

        assertThat(a).isEqualTo(b)
                     .hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(different);
    }

    @Test
    void listsAreUnmodifiable() {
        DependencyResolutionRequest request = DependencyResolutionRequest.allScopes();

        assertThatThrownBy(() -> request.getIncludeScopes()
                                        .add(DependencyScope.COMPILE))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
