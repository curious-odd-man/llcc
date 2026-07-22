package com.github.curiousoddman.llcc.core.engine;

import com.github.curiousoddman.llcc.core.config.LicenseCheckerConfig;
import com.github.curiousoddman.llcc.core.config.PackReference;
import com.github.curiousoddman.llcc.core.dependency.Dependency;
import com.github.curiousoddman.llcc.core.discovery.DefaultLicenseDiscoveryEngine;
import com.github.curiousoddman.llcc.core.discovery.DiscoveryResult;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryContext;
import com.github.curiousoddman.llcc.core.discovery.LicenseDiscoveryEngine;
import com.github.curiousoddman.llcc.core.evaluation.DefaultPolicyEvaluator;
import com.github.curiousoddman.llcc.core.evaluation.EvaluationResult;
import com.github.curiousoddman.llcc.core.evaluation.FlatPolicyDecisionSource;
import com.github.curiousoddman.llcc.core.evaluation.PolicyDecisionSource;
import com.github.curiousoddman.llcc.core.evaluation.PolicyEvaluator;
import com.github.curiousoddman.llcc.core.evaluation.PolicyPackDecisionSource;
import com.github.curiousoddman.llcc.core.knowledgepack.KnowledgePack;
import com.github.curiousoddman.llcc.core.knowledgepack.KnowledgePackRegistry;
import com.github.curiousoddman.llcc.core.knowledgepack.YamlKnowledgePackLoader;
import com.github.curiousoddman.llcc.core.license.License;
import com.github.curiousoddman.llcc.core.pack.ClasspathPackSource;
import com.github.curiousoddman.llcc.core.pack.PackSourceException;
import com.github.curiousoddman.llcc.core.pack.PackVersionResolver;
import com.github.curiousoddman.llcc.core.policy.Policy;
import com.github.curiousoddman.llcc.core.policy.PolicyLoadException;
import com.github.curiousoddman.llcc.core.policy.PolicyLoader;
import com.github.curiousoddman.llcc.core.policy.UnknownLicenseAction;
import com.github.curiousoddman.llcc.core.policy.PolicyValidationException;
import com.github.curiousoddman.llcc.core.policy.YamlPolicyLoader;
import com.github.curiousoddman.llcc.core.policypack.PolicyPack;
import com.github.curiousoddman.llcc.core.policypack.PackIdentity;
import com.github.curiousoddman.llcc.core.policypack.PolicyPackRegistry;
import com.github.curiousoddman.llcc.core.policypack.PolicyPackResolver;
import com.github.curiousoddman.llcc.core.policypack.ResolvedPolicyPack;
import com.github.curiousoddman.llcc.core.report.ReportFormat;
import com.github.curiousoddman.llcc.core.report.ReportGenerator;
import com.github.curiousoddman.llcc.core.report.ReportGeneratorFactory;
import com.github.curiousoddman.llcc.core.report.ReportModel;
import com.github.curiousoddman.llcc.core.report.ReportModelFactory;
import com.github.curiousoddman.llcc.core.report.ReportPolicyPackInfo;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolutionRequest;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolver;
import com.github.curiousoddman.llcc.core.policypack.PolicyPackValidationException;
import com.github.curiousoddman.llcc.core.resolution.DependencyResolutionException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The "shared engine" both plugin adapters call (steps.md Phase 11; referenced by
 * {@code core.config.LicenseCheckerConfig}'s javadoc): resolves dependencies, discovers licenses,
 * evaluates policy, and renders every requested report format, from one
 * {@link LicenseCheckerConfig} — so that Gradle and Maven behave identically by construction
 * (prompt1.md Section 9), with each adapter contributing only the two things that are genuinely
 * build-tool-specific: how to resolve dependencies ({@link DependencyResolver}) and how to build a
 * {@link LicenseDiscoveryContext} for one of them (the {@code discoveryContextFactory}).
 *
 * <p>Since docs/implementation-plan-packs.md Phase 20, this branches on which of
 * {@link LicenseCheckerConfig#getPolicyFile()} / {@link LicenseCheckerConfig#getPolicyPack()} is
 * set — exactly one must be — building either the v1 {@code FlatPolicyDecisionSource} path
 * (unchanged) or resolving and wrapping a {@code PolicyPackDecisionSource} (new path, via
 * {@link PolicyPackRegistry} + {@link PolicyPackResolver}). License-discovery alias resolution
 * (which only ever calls {@code Policy#resolveAlias}, see {@code JarManifestDiscoverySource}/
 * {@code FreeTextLicenseNames}) still goes through a {@link Policy} object either way; for the
 * Policy Pack path this is a purpose-built, evaluation-inert {@code Policy} whose only populated
 * field is a merged alias map (the Policy Pack's own {@code aliases:}, layered over
 * {@link KnowledgePackRegistry#buildIn()} plus any {@link LicenseCheckerConfig#getKnowledgePacks()}).
 *
 * <p>Deliberately does no filesystem I/O beyond {@link PolicyLoader#load(Path)}: it doesn't write
 * report files, since where those belong (an output directory) is itself a build-tool-specific
 * config concern. Writing {@link EngineResult#getRenderedReports()} to disk and printing the
 * console report are the calling Gradle task / Maven mojo's job.
 */
public final class LicenseCheckEngine {

    private final DependencyResolver                            dependencyResolver;
    private final Function<Dependency, LicenseDiscoveryContext> discoveryContextFactory;
    private final PolicyLoader                                  policyLoader;
    private final LicenseDiscoveryEngine                        discoveryEngine;
    private final PolicyEvaluator                               policyEvaluator;
    private final ReportModelFactory                            reportModelFactory;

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
     * @throws LicenseCheckerConfigurationException                                       if {@code config} has neither/both of
     *                                                                                    {@code policyFile}/{@code policyPack} set,
     *                                                                                    references an unknown {@code policyPack} or
     *                                                                                    {@code knowledgePacks} id, or lists an
     *                                                                                    unrecognized report format
     * @throws PolicyLoadException               if the policy file can't be read/parsed
     * @throws PolicyValidationException         if the policy file doesn't conform to schema
     * @throws PolicyPackValidationException if the policy pack's
     *                                                                                    {@code extends} chain has a cycle or missing parent
     * @throws DependencyResolutionException if dependency resolution fails
     */
    public EngineResult run(LicenseCheckerConfig config) {
        Objects.requireNonNull(config, "config must not be null");
        validateMutualExclusivity(config);

        Policy               discoveryAliasPolicy;
        PolicyDecisionSource source;
        ReportPolicyPackInfo policyPackInfo = null;

        if (config.getPolicyFile()
                  .isPresent()) {
            Policy policy = policyLoader.load(config.getPolicyFile()
                                                    .get());
            discoveryAliasPolicy = policy;
            source = new FlatPolicyDecisionSource(policy);
        } else {
            PackReference      policyPackRef      = config.getPolicyPack()
                                                          .get();
            PolicyPackRegistry policyPackRegistry = PolicyPackRegistry.buildIn();
            PolicyPack         policyPack         = resolvePolicyPack(policyPackRegistry, policyPackRef);
            ResolvedPolicyPack resolved           = new PolicyPackResolver().resolve(policyPack, policyPackRegistry::lookup);

            source = new PolicyPackDecisionSource(resolved);
            discoveryAliasPolicy = Policy.builder()
                                         .aliases(mergedAliases(resolved, config))
                                         .build();
            policyPackInfo = toReportPolicyPackInfo(resolved);
        }

        source = effectiveSource(source, config);

        DependencyResolutionRequest request = DependencyResolutionRequest.builder()
                                                                         .includeScopes(config.getIncludeScopes())
                                                                         .excludeScopes(config.getExcludeScopes())
                                                                         .build();
        List<Dependency> dependencies = dependencyResolver.resolveDependencies(request);

        Function<Dependency, Optional<License>> licenseResolver = dependency -> {
            LicenseDiscoveryContext context         = discoveryContextFactory.apply(dependency);
            DiscoveryResult         discoveryResult = discoveryEngine.discover(context, discoveryAliasPolicy);
            return discoveryResult.getResolvedLicense();
        };
        EvaluationResult evaluationResult = policyEvaluator.evaluateAll(dependencies, licenseResolver, source);

        ReportModel               reportModel     = reportModelFactory.from(evaluationResult, policyPackInfo);
        Map<ReportFormat, String> renderedReports = renderReports(reportModel, config.getReportFormats());

        return new EngineResult(evaluationResult, reportModel, renderedReports);
    }

    private static void validateMutualExclusivity(LicenseCheckerConfig config) {
        boolean hasFile = config.getPolicyFile()
                                .isPresent();
        boolean hasPack = config.getPolicyPack()
                                .isPresent();
        if (hasFile && hasPack) {
            throw new LicenseCheckerConfigurationException(
                    "Both policyFile and policyPack are configured; exactly one must be set. Set only one of "
                            + "licenseChecker.policyFile (Gradle) / <policyFile> (Maven), or "
                            + "licenseChecker.policyPack (Gradle) / <policyPack> (Maven).");
        }
        if (!hasFile && !hasPack) {
            throw new LicenseCheckerConfigurationException(
                    "Neither policyFile nor policyPack is configured. Set licenseChecker.policyFile (Gradle) or "
                            + "<policyFile> (Maven) to a licenses.yml policy document, or licenseChecker.policyPack "
                            + "(Gradle) / <policyPack> (Maven) to a Policy Pack id such as \"apache-2.0\".");
        }
    }

    private static PolicyPack resolvePolicyPack(PolicyPackRegistry registry, PackReference ref) {
        Optional<PolicyPack> found;
        if (ref.getVersion()
               .isPresent()) {
            String rawVersion = ref.getVersion()
                                   .get();
            int    version;
            try {
                version = Integer.parseInt(rawVersion.trim());
            } catch (NumberFormatException e) {
                throw new LicenseCheckerConfigurationException(
                        "Invalid policyPack version '" + rawVersion + "' for pack '" + ref.getId()
                                + "': a Policy Pack version must be a plain integer.", e);
            }
            found = registry.lookup(ref.getId(), version);
        } else {
            found = registry.lookup(ref.getId());
        }
        return found.orElseThrow(() -> new LicenseCheckerConfigurationException(
                "Unknown policyPack id '" + ref + "'. Available built-in packs: "
                        + registry.getPacks()
                                  .stream()
                                  .map(p -> p.getId()
                                             .orElse("?"))
                                  .distinct()
                                  .sorted()
                                  .collect(Collectors.joining(", "))));
    }

    /**
     * Builds the {@code KnowledgePackRegistry.buildIn()} + {@code config.getKnowledgePacks()}
     * alias map, with the Policy Pack's own {@code aliases:} taking precedence over anything a
     * Knowledge Pack supplies (see class javadoc).
     */
    private static Map<String, String> mergedAliases(ResolvedPolicyPack resolved, LicenseCheckerConfig config) {
        Map<String, String> merged = new LinkedHashMap<>();
        for (KnowledgePack pack : buildKnowledgePackRegistry(config).getPacks()) {
            for (Map.Entry<String, String> entry : pack.getAliases()
                                                       .entrySet()) {
                merged.putIfAbsent(entry.getKey(), entry.getValue());
            }
        }
        merged.putAll(resolved.getAliases());
        return merged;
    }

    /**
     * The built-in {@code spdx-core} pack plus any {@code config.getKnowledgePacks()}, loaded from
     * the same bundled {@code "knowledge-packs"} classpath resource root Phase 16's built-in pack
     * lives under (i.e. extra Knowledge Packs are distributed as classpath resources - an extra
     * jar on the buildscript/plugin classpath, per requirements-policy-packs.md §12's "Gradle
     * dependency"/"Maven repository" distribution options). Configured packs take precedence over
     * the built-in one.
     */
    private static KnowledgePackRegistry buildKnowledgePackRegistry(LicenseCheckerConfig config) {
        KnowledgePackRegistry builtIn = KnowledgePackRegistry.buildIn();
        if (config.getKnowledgePacks()
                  .isEmpty()) {
            return builtIn;
        }

        ClasspathPackSource     source          = new ClasspathPackSource("knowledge-packs");
        PackVersionResolver     versionResolver = new PackVersionResolver(source);
        YamlKnowledgePackLoader loader          = new YamlKnowledgePackLoader();

        List<KnowledgePack> combined = new ArrayList<>();
        for (PackReference ref : config.getKnowledgePacks()) {
            combined.add(loadKnowledgePack(source, versionResolver, loader, ref));
        }
        combined.addAll(builtIn.getPacks());
        return new KnowledgePackRegistry(combined);
    }

    private static KnowledgePack loadKnowledgePack(
            ClasspathPackSource source, PackVersionResolver versionResolver, YamlKnowledgePackLoader loader, PackReference ref
    ) {
        com.github.curiousoddman.llcc.core.pack.PackIdentity identity = ref.getVersion()
                                                                           .map(v -> new com.github.curiousoddman.llcc.core.pack.PackIdentity(ref.getId(), v))
                                                                           .orElseGet(() -> versionResolver.latest(ref.getId())
                                                                                                          .orElseThrow(() ->
                                                                                                                  new LicenseCheckerConfigurationException("Unknown knowledgePacks id '" + ref + "'.")));
        try (InputStream in = source.open(identity)) {
            String yaml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return loader.loadFromString(yaml, identity.toString());
        } catch (PackSourceException e) {
            throw new LicenseCheckerConfigurationException("Unknown knowledgePacks id '" + ref + "'.", e);
        } catch (IOException e) {
            throw new LicenseCheckerConfigurationException(
                    "Could not read knowledge pack '" + identity + "': " + e.getMessage(), e);
        }
    }

    private static ReportPolicyPackInfo toReportPolicyPackInfo(ResolvedPolicyPack resolved) {
        List<PackIdentity> lineage   = resolved.getLineage();
        PackIdentity       requested = lineage.get(lineage.size() - 1);
        List<String> lineageDisplay = lineage.stream()
                                             .map(PackIdentity::toString)
                                             .collect(Collectors.toList());
        return new ReportPolicyPackInfo(requested.getId(), String.valueOf(requested.getVersion()), lineageDisplay);
    }

    /**
     * Applies the {@code failOnUnknown} build-tool config flag on top of whatever the effective
     * policy source itself declares (see {@code PolicyDecisionSource#withUnknownAction}): an
     * explicit {@code true} forces {@link UnknownLicenseAction#FAIL} regardless of what the
     * source's own {@code unknown} action says, since a user turning this on in their build config
     * is a stronger, more specific signal than whatever a (possibly shared/reused) policy file or
     * pack happens to say. {@code false} — including the default — leaves the source's own
     * {@code unknown} action untouched.
     */
    private static PolicyDecisionSource effectiveSource(PolicyDecisionSource source, LicenseCheckerConfig config) {
        if (config.isFailOnUnknown()) {
            return source.withUnknownAction(UnknownLicenseAction.FAIL);
        }
        return source;
    }

    private Map<ReportFormat, String> renderReports(ReportModel reportModel, List<String> requestedFormats) {
        Map<ReportFormat, String> rendered = new LinkedHashMap<>();
        rendered.put(ReportFormat.CONSOLE, ReportGeneratorFactory.forFormat(ReportFormat.CONSOLE)
                                                                 .generate(reportModel));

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
