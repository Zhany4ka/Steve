# Steve AI Agent Architecture

This document describes what the code actually does. Several classes in the `agent` package are scaffolding for ideas that were never wired into the main loop; they are listed separately below so they are not mistaken for active behaviour.

## Overview

The active pipeline is a **plan-and-execute** loop, not a multi-step ReAct loop:

```
GUI panel or /steve tell
        |
        v
ActionExecutor.processNaturalLanguageCommand   (worker thread)
        |
        v
TaskPlanner.planTasks
   |-- PromptBuilder -> PromptComposer: system prompt + Situation snapshot
   |-- provider client: Groq (default), OpenAI or Gemini, with retries/fallback
   |-- ResponseParserCore: extract JSON, decode tasks, report content-free errors
   `-- TaskValidator.filterValid: schema, quantity, coordinate and build limits
        |
        v
ActionExecutor queue (guarded by the executor monitor)
        |
        v  (server thread tick)
BaseAction subclass: start() -> onTick() ... -> result
        |
        v
world mutation (movement, setBlock/destroyBlock, teleport, combat, follow)
```

There is one LLM request per command. A failed action is reported to the GUI; the executor does **not** ask the model to replan and simply continues with the tasks that remain.

## Active components

### ActionExecutor (`src/main/java/com/steve/ai/action/ActionExecutor.java`)
- Holds the task queue, current action, current goal and idle-follow action for one Steve.
- Planning runs on a worker thread outside the state lock. Queue/action state is read and written only while holding the executor monitor.
- `commandSequence` makes a newer command supersede a plan that finishes late. Cancelling a command cancels the current action and clears the old queue immediately.
- Blank commands skip the LLM. Tasks are validated again with `TaskValidator` right before execution.
- When the queue drains, the goal is cleared so the idle-follow behaviour can resume. Every action timeout/retry lives inside its action.

### TaskPlanner (`src/main/java/com/steve/ai/ai/TaskPlanner.java`)
- Builds prompts through `PromptBuilder`, sends them to the selected provider, parses the response and filters invalid tasks. Responses whose every task is rejected are treated as failures.
- Provider selection uses `ProviderRules`: trimmed/lower-cased, unknown values fall back to Groq, OpenAI/Gemini failures fall back to one Groq request.

### PromptComposer (`src/core/java/com/steve/ai/ai/PromptComposer.java`)
- Forge-free owner of the system prompt and the user prompt text.
- The system prompt lists the runnable actions (`attack`, `build`, `mine`, `follow`, `pathfind`, `place`), the supported structures/dimensions, quantity/coordinate/build limits and JSON examples. Tests parse every example through `ResponseParserCore` and validate each task with `TaskValidator`.
- `Situation` normalizes and bounds position, nearby players, nearby entities, nearby blocks and biome before interpolation. Player commands go through `PromptCommand` (single line, escaped quotes/backslashes, length-bounded).

### Response parsing (`src/core/java/com/steve/ai/ai/`)
- `JsonObjectExtractor` finds JSON-object candidates in fenced blocks, prose or bare output without mining objects from a top-level array.
- `JsonRepair` is applied only when strict parsing fails; it escapes control characters inside strings, drops trailing commas and inserts missing commas between adjacent values, string-aware.
- `ResponseParserCore` bounds input to 64 KiB and 64 tasks, normalizes action names, accepts `parameters` encoded as a JSON string, converts numbers to ordinary `Integer`/`Long`/`Double` values, and reports only content-free errors and indexed warnings.
- `ResponseParser` is the thin Forge-facing adapter that logs those reasons and returns the historical `ParsedResponse` type.

### Validation (`src/core/java/com/steve/ai/ai/`)
- `TaskValidator` checks the action allowlist and schema: required text fields (≤64 chars), `mine`/`craft`/`gather` quantities 1–256, coordinates in the world bounds, optional build material lists, build dimensions up to 48×64×48 and 50,000 blocks, and equal tower width/depth.
- `TaskNumbers` provides strict integer coercion (integral numbers or decimal strings; fractional/non-finite/out-of-range rejected).
- `BuildRequest` parses build parameters into a typed request: normalized structure name, materials (up to 16 names, `material`/`oak_planks` fallback), per-structure defaults and explicit `width`/`height`/`depth` overrides.
- `StructureNameRules` and `BlockNameResolver` validate names used for file lookups and resource locations.

### Provider clients (`src/main/java/com/steve/ai/ai/`)
- `OpenAIClient`, `GroqClient`, `GeminiClient` own configuration, HTTP transport and logging. Request bodies, response decoding, retry decisions and error summaries are in the core (`ChatRequestFactory`, `ChatResponseParser`, `GeminiResponseParser`, `RetryPolicy`, `ApiErrorInfo`, `SecretRedactor`).
- OpenAI/Groq use `Authorization: Bearer`; Gemini uses `x-goog-api-key` and sends the system prompt through `systemInstruction`.
- Each client retries HTTP 408/429/5xx up to three attempts with capped exponential backoff and honours a numeric `Retry-After` header. Interrupt status is preserved. All three validate the shared key with `ApiKeyRules` and the selected model with `ModelRules` before sending.
- `ConfigDiagnostics` logs startup warnings for unknown providers, unusable keys and invalid selected-provider models.

### Actions (`src/main/java/com/steve/ai/action/actions/`)
- `BaseAction` defines the lifecycle: `start()` calls `onStart()` once; `tick()` calls `onTick()` only while started and unfinished; `cancel()` sets a failure result and calls `onCancel()` once (it never overwrites a finished result).
- Implemented: `PathfindAction`, `MineBlockAction`, `PlaceBlockAction`, `CombatAction`, `FollowPlayerAction`, `IdleFollowAction` (internal idle behaviour), `BuildStructureAction`.
- `CraftItemAction` and `GatherResourceAction` fail immediately as "not implemented"; they are still accepted by the schema so the model is not asked to use actions that would be filtered silently.
- `BuildStructureAction` parses its task through `BuildRequest`, tries an NBT template first, otherwise calls `StructureGenerators.generate` (the single procedural generator implementation), deduplicates block positions and registers the build with `CollaborativeBuildManager`.

### Multi-agent building (`src/main/java/com/steve/ai/action/CollaborativeBuildManager.java`)
- A `CollaborativeBuild` splits its plan into NW/NE/SW/SE quadrants around the plan's centre and sorts each bottom-to-top.
- Steves take unassigned incomplete quadrants; additional Steves help with incomplete ones. A Steve whose quadrant is exhausted is reassigned to remaining work. Registry methods are synchronized; ids are `<type>_<millis>_<sequence>` and `findActiveBuild` matches `<type>_`.
- `StructureRegistry` records builds and provides conflict-search helpers; the build action registers a build but does not currently relocate a site on conflict.
- Everything is in-process state on the server. It is not persisted across restarts.

### Memory
- **Active:** `SteveMemory` stores the current goal and up to 20 recent action descriptions in the entity's NBT (saved/loaded when the entity is). Access is synchronized and loaded history is capped.
- **Present and tested, but not used by the planner:** `ConversationalMemory` (token-budget trimming of a chat window, 4-token message overhead + one token per four Unicode code points) and `VectorStore` (lexical feature-hashed embeddings of stop-word-filtered unigrams and bigrams with FNV-1a, cosine similarity, minimum-score threshold, FIFO eviction, max 10,000 entries by default). These are used by the ReAct scaffolding below and by tests; the active prompt does not include them.

## Legacy or placeholder components

These exist in the repository but are **not** part of the active command pipeline:

| Class | Status |
| --- | --- |
| `agent/ReActAgent.java` | Scaffolding. Builds a string "thought", picks an action by keyword, calls `AgentExecutor.execute`, which always returns "not implemented". Not constructed by the mod. |
| `agent/AgentChain.java` | Scaffolding. Echoes "Processing: …"; not wired. |
| `agent/AgentExecutor.java` | Metadata/placeholder wrapper; `execute` returns a failure response; not used by `ActionExecutor`. |
| `agent/ToolWrapper.java` | Placeholder description wrapper whose `invoke` returns a string; no real tool calls. |
| `agent/PromptTemplate.java` | Implemented and tested utility, but not used by the active prompt builder (which uses `PromptComposer`). |
| `util/RecipeHelper.java`, `util/InventoryHelper.java`, `integration/BaritoneInterface.java` | Stubs returning false/empty values; Baritone is not integrated. |

`langchain_config.json` and `requirements_agent.txt` are design notes from the original project, not loaded or executed by the mod. The real configuration is Forge's `config/steve-common.toml`; see [docs/CONFIGURATION.md](docs/CONFIGURATION.md).

## Safety and validation flow

1. Player command → `PromptCommand` (one line, bounded, quotes escaped).
2. Provider response → size/task caps → candidate extraction → strict JSON, then string-aware repairs → `ResponseParserCore`.
3. Tasks → `TaskValidator` in the planner and again in `ActionExecutor`.
4. Names used for files or registries → `StructureNameRules` / `BlockNameResolver`.
5. Provider errors and logs → bounded summaries with credential redaction; raw model output is never logged.

See [docs/SECURITY.md](docs/SECURITY.md) for the full description.

## Adding an action

1. Add or update a `BaseAction` subclass and `ActionExecutor.createAction`.
2. Add its schema to `TaskValidator`, and its description/example to `PromptComposer` (the existing test parses every prompt example and validates the tasks).
3. Keep parsing/validation logic Forge-free in `src/core/java` with JUnit tests under `src/test/java`.
4. Run `scripts/run-core-tests.ps1`/`.sh` and `./gradlew compileJava`; update README, docs/TESTING.md and, when relevant, docs/SECURITY.md.

## Verification boundaries

The JUnit suite covers the Forge-free core (parsing, validation, prompts, provider rules/builders/parsers, retry policy, memory/vector store, names, routing, wrapping). Forge-facing classes are verified by `./gradlew compileJava`; entity ticks, world edits, GUI rendering, NBT files and live provider calls require in-game/manual testing.
