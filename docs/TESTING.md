# Testing

The mod is split into two source sets:

- `src/core/java` – Forge-free logic (task schema, response parsing, prompt construction, provider request/response rules, retry policy, memory, GUI helpers). It is compiled as part of the mod and can also be compiled with plain `javac`.
- `src/test/java` – JUnit 5 tests for the core. No test touches Minecraft, Forge, the network or a real API key.

## Fast core test run (no Forge build)

Use the standalone runner. It compiles `src/core/java` and `src/test/java` with `javac --release 17`, downloads the JUnit console and Gson jars into a temporary directory and runs the tests. Nothing is written into the repository.

Windows PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/run-core-tests.ps1
```

macOS/Linux:

```bash
bash scripts/run-core-tests.sh
```

To use cached jars (for example on a machine without access to Maven Central), set `STEVE_JUNIT_JAR` and `STEVE_GSON_JAR` to local paths before running the script, or pass `-JunitJar` / `-GsonJar` on PowerShell.

Requirements: JDK 17 or newer on `PATH` (the runner uses `--release 17`), `curl` or PowerShell web access for the first download, and Gson 2.10.1 + JUnit Platform Console Standalone 1.11.4.

## Forge build

The full mod still needs Java 17 and the ForgeGradle toolchain:

```bash
./gradlew compileJava
./gradlew test
./gradlew build
```

`test` uses the JUnit 5 dependency configured in `build.gradle` and runs the same pure tests against the project's test classpath. The first Gradle run downloads Gradle, Forge and Minecraft and can take several minutes. `compileJava` is the quickest way to verify Forge-facing edits (commands, actions, GUI, entities) after changing them.

## What the core tests cover

- `ResponseParserCore`, `JsonObjectExtractor`, `JsonRepair` – fenced/prose-wrapped JSON, control characters in strings, missing/trailing commas, malformed shapes, response and task limits, content-free errors.
- `TaskValidator`, `TaskNumbers`, `BuildRequest` – action schema, quantity/coordinate limits, build defaults/dimensions/volume, tower footprint, strict integer coercion.
- `Task`, `PromptTemplate`, `PromptComposer`, `PromptCommand` – parameter accessors, single-pass rendering, missing-variable checks, prompt examples that must parse and validate, command sanitization.
- `ProviderRules`, `ApiKeyRules`, `ModelRules`, `ConfigDiagnostics`, `SecretRedactor`, `ApiErrorInfo` – provider fallback, placeholder-key rejection, model-name safety, credential redaction, bounded error summaries.
- `ChatRequestFactory`, `ChatResponseParser`, `GeminiResponseParser`, `RetryPolicy` – exact provider payload shapes, defensive response decoding, truncation flags, backoff and `Retry-After` handling.
- `TextTokenizer`, `VectorStore`, `ConversationalMemory` – lexical embeddings, ranking, FIFO eviction, token-budget trimming, concurrent access, clearing.
- `AgentCommandRouter`, `CommandHistory`, `SteveNameRules`, `TextWrap` – GUI addressing, history navigation, name validation/quoting, multi-line wrapping.

## What the core tests do not cover

Forge-facing behaviour is verified by `compileJava` and in-game testing, not by JUnit: entity ticks, world edits, GUI rendering, NBT files, commands, and the real HTTP transport of the three provider clients. The response/request/retry rules those clients use are covered here, but a live API call is not part of the test suite.

Do not add real API keys, player names or server logs to tests or fixtures. Tests use values such as `test-key` and made-up player/text data only.
