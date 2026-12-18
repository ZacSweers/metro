# AGENTS.md

See @README.md, @docs, and @.github/CONTRIBUTING.md for project overview.

## Common Commands

### Building and Testing

When running tests, run focused/neighborhood tests primarily while iterating. The test suite is large and expensive to run now.

- `./gradlew :compiler:defaultTest` - Run legacy compiler tests
- `./gradlew :compiler-tests:defaultTest` - Run new compiler tests
- `./gradlew :compiler-tests:defaultTest --tests '*MyTest*'` - Run a focused compiler test
- `./gradlew :compiler-tests:k230Test` - Run compiler tests against a single Kotlin version
- `./gradlew :compiler-tests:defaultTest -Pmetro.compilerTestHeapSize=5g --tests '*JsBoxTestGenerated*MyTest*'` - Run a focused JS box test with more heap, without selecting stress tests
- `./gradlew :gradle-plugin:defaultFunctionalTest` - Run Gradle integration tests
- `./gradlew -p samples check` - Run sample project tests
- `./metrow check` - Runs _all_ validation and tests in the project (tests, linting, API validation). This is expensive.

Generally you should run with `--quiet` to reduce noise. Failures would be reported to the console as needed.

### IDEA Plugin

`idea-plugin/` is a separate Gradle build, not a root subproject. Run commands from the repository root with `./gradlew -p idea-plugin`:

- `./gradlew -p idea-plugin compileKotlin` - Compile the plugin
- `./gradlew -p idea-plugin compileTestKotlin` - Compile its tests without running them
- `./gradlew -p idea-plugin test --tests '*MyTest*'` - Run a focused plugin test

Do not use `:idea-plugin:...` task paths in the root build.

### Code Quality

- Don't bother running code formatting or cleaning up imports, the formatter runs in commit hooks and will handle it.
- Reuse existing infrastructure. When the codebase already has a pattern, utility, or abstraction for something, USE IT. Do not duplicate code, copy patterns into new locations, or reimplement what already exists. If you're unsure whether infra exists, grep first.

### Documentation

- `./gradlew dokkaGenerateHtml` - Generate API documentation
- `docs/` - Contains all Markdown documentation

### Benchmarks

- `cd benchmark && ./run_benchmarks.sh metro` - Run performance benchmarks

## Project Architecture

Metro is a compile-time dependency injection framework implemented as a Kotlin compiler plugin with multiplatform support.

### Core Modules

**compiler/** - Kotlin compiler plugin implementation
- Uses two-phase compilation: FIR (analysis) → IR (code generation)
- `fir/` - Frontend IR extensions for K2 compiler analysis and validation
- `ir/` - IR transformers for code generation
- `graph/` - Dependency graph analysis, validation, and cycle detection
- Entry point: `MetroCompilerPluginRegistrar.kt`

**runtime/** - Multiplatform annotations and runtime support
- Public annotation APIs: `@DependencyGraph`, `@Inject`, `@Provides`, `@Binds`, `@Scope`
- `internal/` - Runtime support classes (factories, providers, double-check)
- Supports JVM, JS, Native, and Wasm targets

**gradle-plugin/** - Gradle integration
- `MetroGradleSubplugin.kt` - Main plugin implementation
- Provides `metro` DSL for configuration
- Automatically wires compiler plugin and runtime dependencies

**runtime/interop-dagger/** - Dagger interoperability
- Bridge functions between Metro and Dagger provider types
- Allows gradual migration from Dagger to Metro

## Testing Strategy

**compiler/src/test** - Legacy compiler tests

**compiler-tests/** - Modern JetBrains compiler testing infrastructure
- Box tests (`data/box/`) - Full compilation and execution validation
- Diagnostic tests (`data/diagnostic/`) - Error reporting and validation
- Dump tests (`data/dump/`) - FIR/IR tree inspection and verification

To create a new test, add a source file under the appropriate directory. The JUnit suites are generated into `compiler-tests/build/test-gen/` on every test run and aren't checked in. `./gradlew :compiler-tests:generateTests` generates them on its own.

For Compose-heavy JS tests that exhaust the default 2g heap, use `-Pmetro.compilerTestHeapSize=5g` with a focused `--tests` filter. Do not use `-Pmetro.enableLargeTests` for this: that property selects only `*StressTest*` tests. See `compiler-tests/README.md` for both workflows.

**samples/** - Real-world integration examples
- `weather-app/` - Basic multiplatform usage
- `android-app/` - Android-specific integration
- `multi-module-test/` - Complex multi-module dependency graph

- Prefer fakes over mocks in tests. Do not use wiremock or mock-based testing approaches unless explicitly asked.
- Scripts can have tests to verify behavior while iterating. These tests should usually stay uncommitted.

## Key Files for Development

**Compiler Plugin Development:**
- `compiler/src/main/kotlin/dev/zacsweers/metro/compiler/fir/` - FIR analysis extensions
- `compiler/src/main/kotlin/dev/zacsweers/metro/compiler/ir/` - Code generation transformers
- `compiler/src/main/kotlin/dev/zacsweers/metro/compiler/graph/` - Dependency graph logic

**API Changes:**
- `runtime/runtime/src/commonMain/kotlin/dev/zacsweers/metro/` - Public annotation APIs
- Update both runtime and samples when changing public APIs

**Build Configuration:**
- `gradle/libs.versions.toml` - Centralized dependency versions
- Each module has `gradle.properties` for module-specific configuration
- Root `build.gradle.kts` contains shared build logic and conventions

## Development Patterns

- **Code Generation**: Uses KotlinPoet for generating factory classes and injection code
- **Graph Analysis**: Topological sorting with cycle detection for dependency resolution
- **Multiplatform**: Maximize shared common code, platform-specific only when necessary
- **Binary Compatibility**: API validation enabled for public modules (excluding compiler internals)
- **Shadow JAR**: Compiler uses shadow JAR to avoid dependency conflicts at runtime

## Testing New Features

Add a separate test for each new behavior or option. Keep existing tests and their fixtures exercising the original behavior independently. Don't repurpose a test by changing its inputs, directives, or expected output to cover a new case. Reuse test helpers where practical.

1. Add compiler tests in `compiler-tests/src/test/data/` using the appropriate test type
2. Run a focused selection with `./gradlew :compiler-tests:defaultTest --tests '*MyTest*'`.
3. Test integration with samples in `samples/` directory

## Important Notes

- Kotlin compiler plugins are not stable APIs – Metro tracks Kotlin releases closely
- Metro's Protocol Buffer schemas do not require backward compatibility currently. Update writers and readers together instead of retaining legacy fields or representations.
- FIR is for analysis/validation, IR is for code generation – don't mix concerns
- Always run API validation (`apiCheck`) when changing public APIs
- Use existing test infrastructure patterns rather than creating new test types
- Don't run Gradle commands with unnecessary flags like `--info`, `--no-daemon`, etc.
- Don't cd into a module directory and run Gradle commands - use `./gradlew` instead from the directory that wrapper is in. For separate builds such as `idea-plugin/`, use the root wrapper with `-p idea-plugin`.

## Git

- Name branches `z/camelCaseTopic`, like `z/diagnosticLevel`. Never commit directly on `main`.
- Create feature branches with `git switch --no-track -c <feature-branch> <base-ref>`. Keep the upstream unset until the feature branch is published.
- Publish feature branches with `git push --set-upstream <remote> HEAD:refs/heads/<feature-branch>`. The local branch and its upstream must have the same name. Feature branches must never track `main`.
- Before any commit or push, verify the current branch, working tree, upstream, push destination, and remote URL. Pushes to `main` require explicit user authorization.

## Working Style

- Don't hard-wrap prose. This covers commit messages, PR descriptions, Markdown docs, and the changelog. Write each paragraph as one line.
- Don't link to issues in changelog entries.
- Preserve existing documentation, KDoc, explanatory comments, diagrams, and examples when refactoring. Update them alongside the implementation so they stay accurate.
- Within each changelog section, order entries by component from core → Compiler → FIR → FIR/IR → IR → Gradle → Runtime → IDEA. Put other components afterward.
- Tag changes shared by the compiler and the IDEA plugin with `**[core]**`. Use `**[IDEA]**` for plugin-specific changes. Plugin release notes include only entries with these exact tags and the Contributors section. EAP snapshots use Unreleased.
- NEVER explore Gradle caches, .gradle directories, or external library internals to understand dependencies. If you need to understand an external API, ask me or check official docs via WebFetch. Do not spelunk.
- When I explicitly tell you to skip something, leave something commented out, or not touch a specific thing - respect that completely. Do not revisit, re-enable, or re-suggest it.
- Avoid dense expression chains with trailing Elvis fallbacks or `?: run { ... }` blocks. Prefer named local values, early returns, or small helpers when fallback logic has multiple steps.
- Avoid large stacked boolean conditions in if statements. Split them into named boolean values that describe the actual state being checked.
  - This applies to `if`, `else if`, `when` branches, and boolean expressions returned from functions or lambdas.
  - Keep each condition to about two terms. Never negate a parenthesized group like `!(a && !b && !c)`. Give that group a name and negate the name.
  - The final check should read like a sentence, like `else if (needsSharedGetter)` or `if (isShared || isReservedByChild)`.
- Always use braces for `if` and `else` branches, including single-statement branches and Kotlin `if` expressions.
- For dense code/logic blocks, use small comments to explain the purpose of the block and improve readability and/or extracting helper functions.
- Separate the steps of a function body with blank lines. Don't write long runs of statements with no blank lines between them.
  - Put a blank line after a guard clause, before a comment that starts a new step, and around a loop or a multi-line `if` or `when`.
  - Keep a value and the check that depends on it together, like `val x = ...` then `if (x == null) { return }`. Put the blank line after the check.
  - Put a blank line before a `return` that follows a block or several statements, and between `when` branches that are blocks.
  - A body of two or three statements doesn't need blank lines.
- Write direct statements. Do not use "X, not Y" framing or variants such as "not X but Y", "this isn't X, it's Y", or "X rather than Y". Omit irrelevant counterpoints. If both facts matter, state them in separate sentences. Example: "The compiler thresholds remain undecided." Check for and remove this framing from documentation, code comments, and assistant responses before delivering them.
- Avoid bullet catalogs made of bold category labels followed by a colon and a one-line description, such as `- **Formatting:** ...`. When explaining use cases or ideas, give each a short section with a concrete example and enough prose to explain it. Use bullets for actual lists, steps, or short items that are easier to read together.
- Avoid needless lists in prose, including comma-separated strings of technical terms. Explain what happens and why. Enumerate details only when each item matters to the reader.
- Write comments and KDocs like you're explaining something to a colleague and use plain language. Use short plain sentences with contractions. Put one fact in each sentence. Don't chain clauses with commas, such as opening with "With a parallelism of one, reads run inline" or trailing ", at most N at a time". Don't overcorrect into terse fragments either. Keep inline comments to one sentence and skip them when the code already says it.
