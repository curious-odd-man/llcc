package com.github.curiousoddman.llcc.core.resolution;

import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.dependency.DependencyCoordinates;
import com.github.curiousoddman.llcc.core.dependency.DependencyScope;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StaticDependencyResolverTest {

    private static Dependency depOf(String artifactId, DependencyScope scope) {
        return Dependency.builder(new DependencyCoordinates("com.example", artifactId, "1.0.0"), scope)
                         .build();
    }

    @Test
    void resolvesAllDependenciesWithAnUnfilteredRequest() {
        Dependency               compile  = depOf("a", DependencyScope.COMPILE);
        Dependency               test     = depOf("b", DependencyScope.TEST);
        StaticDependencyResolver resolver = new StaticDependencyResolver(List.of(compile, test));

        List<Dependency> resolved = resolver.resolveDependencies(DependencyResolutionRequest.allScopes());

        assertThat(resolved).containsExactly(compile, test);
    }

    @Test
    void defaultNoArgMethodUsesAllScopes() {
        Dependency               compile  = depOf("a", DependencyScope.COMPILE);
        Dependency               test     = depOf("b", DependencyScope.TEST);
        StaticDependencyResolver resolver = new StaticDependencyResolver(List.of(compile, test));

        List<Dependency> resolved = resolver.resolveDependencies();

        assertThat(resolved).containsExactly(compile, test);
    }

    @Test
    void appliesScopeFilteringLikeARealAdapterWould() {
        Dependency               compile  = depOf("a", DependencyScope.COMPILE);
        Dependency               test     = depOf("b", DependencyScope.TEST);
        StaticDependencyResolver resolver = new StaticDependencyResolver(List.of(compile, test));

        DependencyResolutionRequest request = DependencyResolutionRequest.builder()
                                                                         .includeScopes(List.of(DependencyScope.COMPILE))
                                                                         .build();

        assertThat(resolver.resolveDependencies(request)).containsExactly(compile);
    }

    @Test
    void emptyDependencyListResolvesToEmpty() {
        StaticDependencyResolver resolver = new StaticDependencyResolver(List.of());

        assertThat(resolver.resolveDependencies()).isEmpty();
    }

    @Test
    void rejectsNullConstructorArgument() {
        assertThatThrownBy(() -> new StaticDependencyResolver(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsNullRequest() {
        StaticDependencyResolver resolver = new StaticDependencyResolver(List.of());

        assertThatThrownBy(() -> resolver.resolveDependencies(null))
                .isInstanceOf(NullPointerException.class);
    }
}
