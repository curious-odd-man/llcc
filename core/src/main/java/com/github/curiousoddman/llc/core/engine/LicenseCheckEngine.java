package com.github.curiousoddman.llc.core.engine;

import com.github.curiousoddman.llc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llc.core.dependency.Dependency;
import com.github.curiousoddman.llc.core.discovery.DefaultLicenseDiscoveryEngine;
import com.github.curiousoddman.llc.core.discovery.DiscoveryResult;
import com.github.curiousoddman.llc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llc.core.discovery.LicenseDiscoveryEngine;
import com.github.curiousoddman.llc.core.evaluation.DefaultPolicyEvaluator;
import com.github.curiousoddman.llc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llc.core.evaluation.PolicyEvaluator;
import com.github.curiousoddman.llc.core.license.License;
import com.github.curiousoddman.llc.core.policy.Policy;
import com.github.curiousoddman.llc.core.policy.PolicyLoader;
import com.github.curiousoddman.llc.core.policy.UnknownLicenseAction;
import com.github.curiousoddman.llc.core.policy.YamlPolicyLoader;
import com.github.curiousoddman.llc.core.report.ReportFormat;
import com.github.curiousoddman.llc.core.report.ReportGenerator;
import com.github.curiousoddman.llc.core.report.ReportGeneratorFactory;
import com.github.curiousoddman.llc.core.report.ReportModel;
import com.github.curiousoddman.llc.core.report.ReportModelFactory;
import com.github.curiousoddman.llc.core.resolution.DependencyResolutionRequest;
import com.github.curiousoddman.llc.core.resolution.DependencyResolver;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * The "shared engine" both plugin adapters call (steps.md Phase 11; referenced by
 * {@code core.config.LicenseCheckerConfig}'s javadoc): resolves dependencies, discovers licenses,
 * evaluates policy, and renders every requested report format, from one
 * {@link LicenseCheckerConfig} — so that Gradle and Maven behave identically by construction
 * (prompt1.md Section 9), with each adapter contributing only the two things that are genuinely
 * build-tool-specific: how to resolve dependencies ({@link DependencyResolver}) and how to build a
 * {@link LicenseDiscoveryContext} for one of them (the {@code discoveryContextFactory}).
 *
 * <p>Deliberately does no filesystem I/O beyond {@link PolicyLoader#load(Path)}: it doesn't write
 * report files, since where those belong (an output directory) is itself a build-tool-specific
 * config concern. Writing {@link EngineResult#getRenderedReports()} to disk and printing the
 * console report are the calling Gradle task / Maven mojo's job.
 */
public final class LicenseCheckEngine {

    private final DependencyResolver dependencyResolver;
    private final Function<Dependency, LicenseDiscoveryContext> discoveryContextFactory;
    private final PolicyLoader policyLoader;
    private final LicenseDiscoveryEngine discoveryEngine;
    private final PolicyEvaluator policyEvaluator;
    private final ReportModelFactory reportModelFactory;

    public LicenseCheckEngine(
            DependencyResolver dependencyResolver,
            Function<Dependency, LicenseDiscoveryContext> discoveryContextFactory
    ) {
        this(dependencyResolver, discoveryContextFactory,
                new YamlPolicyLoader(), new DefaultLicenseDiscoveryEngine(),
                new DefaultPolicyEvaluator(), new ReportModelFactory());
    }

    public LicenseCheckEngine(
            DependencyResolver dependencyResolver,
            Function<Dependency, LicenseDiscoveryContext> discoveryContextFactory,
            PolicyLoader policyLoader,
            LicenseDiscoveryEngine discoveryEngine,
            PolicyEvaluator policyEvaluator,
            ReportModelFactory reportModelFactory
    ) {
        this.dependencyResolver = Objects.requireNonNull(dependencyResolver, "dependencyResolver must not be null");
        this.discoveryContextFactory =
                Objects.requireNonNull(discoveryContextFactory, "discoveryContextFactory must not be null");
        this.policyLoader = Objects.requireNonNull(policyLoader, "policyLoader must not be null");
        this.discoveryEngine = Objects.requireNonNull(discoveryEngine, "discoveryEngine must not be null");
        this.policyEvaluator = Objects.requireNonNull(policyEvaluator, "policyEvaluator must not be null");
        this.reportModelFactory = Objects.requireNonNull(reportModelFactory, "reportModelFactory must not be null");
    }

    /**
     * Runs one full license check.
     *
     * @throws LicenseCheckerConfigurationException if {@code config} has no {@code policyFile},
     *                                               or lists an unrecognized report format
     * @throws com.github.curiousoddman.llc.core.policy.PolicyLoadException       if the policy file can't be read/parsed
     * @throws com.github.curiousoddman.llc.core.policy.PolicyValidationException if the policy file doesn't conform to schema
     * @throws com.github.curiousoddman.llc.core.resolution.DependencyResolutionException if dependency resolution fails
     */
    public EngineResult run(LicenseCheckerConfig config) {
        Objects.requireNonNull(config, "config must not be null");

        Path policyFile = config.getPolicyFile()
                .orElseThrow(() -> new LicenseCheckerConfigurationException(
                        "No policyFile configured. Set licenseChecker.policyFile (Gradle) or "
                                + "<policyFile> (Maven) to a licenses.yml policy document."));
        Policy policy = effectivePolicy(policyLoader.load(policyFile), config);

        DependencyResolutionRequest request = DependencyResolutionRequest.builder()
                .includeScopes(config.getIncludeScopes())
                .excludeScopes(config.getExcludeScopes())
                .build();
        List<Dependency> dependencies = dependencyResolver.resolveDependencies(request);

        Function<Dependency, Optional<License>> licenseResolver = dependency -> {
            LicenseDiscoveryContext context = discoveryContextFactory.apply(dependency);
            DiscoveryResult discoveryResult = discoveryEngine.discover(context, policy);
            return discoveryResult.getResolvedLicense();
        };
        EvaluationResult evaluationResult = policyEvaluator.evaluateAll(dependencies, licenseResolver, policy);

        ReportModel reportModel = reportModelFactory.from(evaluationResult);
        Map<ReportFormat, String> renderedReports = renderReports(reportModel, config.getReportFormats());

        return new EngineResult(evaluationResult, reportModel, renderedReports);
    }

    /**
     * Applies the {@code failOnUnknown} build-tool config flag on top of whatever the policy YAML
     * itself declares (see {@link Policy#withUnknownAction}): an explicit {@code true} forces
     * {@link UnknownLicenseAction#FAIL} regardless of the YAML's {@code unknown:} value, since a
     * user turning this on in their build config is a stronger, more specific signal than
     * whatever a (possibly shared/reused) policy file happens to say. {@code false} — including
     * the default — leaves the policy's own {@code unknown:} action untouched, so a policy that
     * already says {@code warn} or {@code allow} isn't silently overridden by an unset flag.
     */
    private static Policy effectivePolicy(Policy policy, LicenseCheckerConfig config) {
        if (config.isFailOnUnknown()) {
            return policy.withUnknownAction(UnknownLicenseAction.FAIL);
        }
        return policy;
    }

    private Map<ReportFormat, String> renderReports(ReportModel reportModel, List<String> requestedFormats) {
        Map<ReportFormat, String> rendered = new LinkedHashMap<>();
        rendered.put(ReportFormat.CONSOLE, ReportGeneratorFactory.forFormat(ReportFormat.CONSOLE).generate(reportModel));

        for (String raw : requestedFormats) {
            ReportFormat format;
            try {
                format = ReportFormat.fromConfigValue(raw);
            } catch (IllegalArgumentException e) {
                throw new LicenseCheckerConfigurationException(
                        "Invalid entry in reportFormats: " + e.getMessage(), e);
            }
            if (rendered.containsKey(format)) {
                continue; // CONSOLE (always present) or a duplicate entry in reportFormats
            }
            ReportGenerator generator = ReportGeneratorFactory.forFormat(format);
            rendered.put(format, generator.generate(reportModel));
        }
        return rendered;
    }
}
