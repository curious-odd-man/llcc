package com.github.curiousoddman.llcc.core.dependency;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DependencyTest {

    private final DependencyCoordinates fooBar = new DependencyCoordinates("com.example", "foo-bar", "1.2.3");

    @Test
    void coordinatesFormatGaAndGav() {
        assertThat(fooBar.toGa()).isEqualTo("com.example:foo-bar");
        assertThat(fooBar.toGav()).isEqualTo("com.example:foo-bar:1.2.3");
        assertThat(fooBar.toString()).isEqualTo("com.example:foo-bar:1.2.3");
    }

    @Test
    void coordinatesEqualityIsValueBased() {
        DependencyCoordinates same             = new DependencyCoordinates("com.example", "foo-bar", "1.2.3");
        DependencyCoordinates differentVersion = new DependencyCoordinates("com.example", "foo-bar", "1.2.4");

        assertThat(fooBar).isEqualTo(same)
                          .hasSameHashCodeAs(same);
        assertThat(fooBar).isNotEqualTo(differentVersion);
    }

    @Test
    void coordinatesRejectNullComponents() {
        assertThatThrownBy(() -> new DependencyCoordinates(null, "foo-bar", "1.2.3"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void builderDefaultsToDirectWithNoExclusionsOrPath() {
        Dependency dependency = Dependency.builder(fooBar, DependencyScope.COMPILE)
                                          .build();

        assertThat(dependency.getCoordinates()).isEqualTo(fooBar);
        assertThat(dependency.getScope()).isEqualTo(DependencyScope.COMPILE);
        assertThat(dependency.isDirect()).isTrue();
        assertThat(dependency.getExclusions()).isEmpty();
        assertThat(dependency.getPath()).isEmpty();
    }

    @Test
    void builderCapturesTransitiveDependencyWithPathAndExclusions() {
        DependencyCoordinates app      = new DependencyCoordinates("com.example", "app", "1.0.0");
        DependencyCoordinates spring   = new DependencyCoordinates("org.springframework", "spring-core", "6.0.0");
        DependencyCoordinates excluded = new DependencyCoordinates("commons-logging", "commons-logging", "1.2");

        Dependency dependency = Dependency.builder(fooBar, DependencyScope.RUNTIME)
                                          .direct(false)
                                          .path(List.of(app, spring))
                                          .exclusions(List.of(excluded))
                                          .build();

        assertThat(dependency.isDirect()).isFalse();
        assertThat(dependency.getPath()).containsExactly(app, spring);
        assertThat(dependency.getExclusions()).containsExactly(excluded);
    }

    @Test
    void exposedListsAreUnmodifiable() {
        Dependency dependency = Dependency.builder(fooBar, DependencyScope.TEST)
                                          .build();

        assertThatThrownBy(() -> dependency.getExclusions()
                                           .add(fooBar))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> dependency.getPath()
                                           .add(fooBar))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void mutatingCallerListAfterBuildDoesNotAffectDependency() {
        List<DependencyCoordinates> mutablePath = new java.util.ArrayList<>(Collections.singletonList(fooBar));
        Dependency                  dependency  = Dependency.builder(fooBar, DependencyScope.TEST)
                                                            .path(mutablePath)
                                                            .build();

        mutablePath.clear();

        assertThat(dependency.getPath()).containsExactly(fooBar);
    }

    @Test
    void equalsAndHashCodeAreValueBased() {
        Dependency a              = Dependency.builder(fooBar, DependencyScope.COMPILE)
                                              .build();
        Dependency b              = Dependency.builder(fooBar, DependencyScope.COMPILE)
                                              .build();
        Dependency differentScope = Dependency.builder(fooBar, DependencyScope.TEST)
                                              .build();

        assertThat(a).isEqualTo(b)
                     .hasSameHashCodeAs(b);
        assertThat(a).isNotEqualTo(differentScope);
    }
}
