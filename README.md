# Steve

https://github.com/user-attachments/assets/23f0ccdd-7a7a-4d49-9dd9-215ebf67265a

We built Cursor for Minecraft. Instead of AI that helps you write code, you get AI agents that play the game with you.

Steve adds commandable Steve agents to Minecraft 1.20.1 (Forge). You describe what you want in natural language; one LLM call turns the request into a short JSON task plan, and the mod executes that plan with the game's movement, block, combat and building APIs.

## What It Does

- **Natural-language commands.** Press `K` to open the side panel, or use `/steve tell <name> <message>`.
- **Runnable actions:** `attack`, `build`, `mine`, `place`, `follow` and `pathfind`. `craft` and `gather` are accepted by the schema but currently return a "not implemented" failure without touching the world.
- **Building.** Procedural structures (`house`, `castle`, `tower`, `barn`, `modern`, `wall`, `platform`, `box` and a few aliases) or NBT templates loaded from `structures/` (`oldhouse`, `powerplant` and any `.nbt` file you add).
- **Multi-Steve coordination.** A command can address one Steve, several (`Bob, Alex …`) or everyone (`all`, `all steves`, `everyone`, `everybody`). Multiple Steves working on the same structure share the build through a server-side planner.
- **Status feedback in the GUI.** The agent's "Okay! …" / "Problem: …" lines are appended to the panel.

## How It Works

1. A command reaches the Steve's `ActionExecutor`.
2. `TaskPlanner` builds a system prompt plus a user prompt containing the player's command and a snapshot of the nearby world (position, nearby player names, nearby entity and block summaries, biome).
3. The prompt goes to the configured provider: Groq (default), OpenAI or Gemini. The reply is expected to be a single JSON object with `reasoning`, `plan` and `tasks`.
4. `ResponseParserCore` extracts and decodes the JSON (it accepts fenced or prose-wrapped output, repairs a few malformed shapes and never throws). `TaskValidator` then filters tasks against the action schema and limits.
5. `ActionExecutor` queues valid tasks and ticks the current action. A failed action's message is shown in the GUI and the remaining tasks continue. There is no automatic replanning loop yet.
6. Actions have their own timeouts and retries (for example pathfinding timeout, mining timeout, combat re-targeting).

The planning HTTP request runs on a worker thread; one command at a time is planned per server, and a newer command supersedes an older plan that finishes late. Executor state is guarded by the executor monitor, which both the tick and command application hold; the blocking planning call happens outside the lock.

## Multi-Agent Coordination

`CollaborativeBuildManager` splits one build plan into four spatial quadrants (NW, NE, SW, SE), each sorted bottom to top. The first Steve that needs work takes an unassigned incomplete quadrant; later Steves take other quadrants or help with unfinished ones. When a Steve's quadrant is exhausted it is reassigned to any remaining incomplete section. The manager's registry methods are synchronized, structure ids include a sequence counter and `findActiveBuild` matches `"<type>_"` rather than a raw prefix.

The build is not a distributed transaction: all work happens in one server process, blocks are placed directly with `setBlock`, and building Steves fly/teleport and are invulnerable. Materials are not consumed.

## Setup

**You need:**
- Minecraft 1.20.1 with Forge 47.2.0
- Java 17
- One API key for the provider you choose: Groq (default), OpenAI or Gemini

**Installation:**
1. Download or build the JAR and put it in your `mods` folder.
2. Launch Minecraft once, or copy `config/steve-common.toml.example` to `config/steve-common.toml`.
3. Set `[ai] provider` and `[openai] apiKey` (one key field is shared by all providers).
4. Launch the game, run `/steve spawn Bob`, press `K` and type a command.

Minimal config:

```toml
[ai]
    provider = "groq"
    groqModel = "llama-3.1-8b-instant"
    geminiModel = "gemini-2.5-flash"

[openai]
    # The same field is used for OpenAI, Groq and Gemini keys.
    apiKey = "your-api-key-here"
    model = "gpt-4-turbo-preview"
    maxTokens = 8000
    temperature = 0.7

[behavior]
    actionTickDelay = 20
    enableChatResponses = true
    maxActiveSteves = 10
```

Every key, default, range, timeout and retry rule is documented in [docs/CONFIGURATION.md](docs/CONFIGURATION.md). Key storage, logging and model-output validation are described in [docs/SECURITY.md](docs/SECURITY.md).

## Commands

| Command | Effect |
| --- | --- |
| `/steve spawn <name>` | Spawn a new Steve (subject to `maxActiveSteves` and name validation). |
| `/steve remove <name>` | Remove a Steve. |
| `/steve list` | List active Steve names. |
| `/steve stop <name>` | Cancel the current action and clear queued tasks. |
| `/steve tell <name> <message…>` | Queue a natural-language command for that Steve. |

GUI addressing examples: `build a house` (first Steve), `Bob build a house`, `Bob, Alex build a tower`, `everyone follow me`. The addressee prefix is stripped before the instruction reaches the agent. Names may contain letters (any script), digits, spaces, `_` and `-`; quotes, backslashes, commas and control characters are rejected.

## Actions and Limits

| Action | Parameters | Notes |
| --- | --- | --- |
| `attack` | `target` (`hostile`, `mob`, `any` or a mob name) | Targets are nearest living non-player/non-Steve entities; 600-tick (30 s) timeout. |
| `build` | `structure`, optional `blocks`, optional `dimensions` | Defaults: house/modern 9×6×9, castle 14×10×14, tower 6×6×16, barn 12×8×14. Max 48×64×48 and 50,000 blocks; tower width must equal depth. |
| `mine` | `block`, `quantity` (1–256) | Mines the named block/ore; aliases such as `iron` → `iron_ore`. |
| `place` | `block`, `x`, `y`, `z` | Places one block near the Steve. |
| `follow` | `player` | Exact name first; placeholder values (`me`, `USE_NEARBY_PLAYER_NAME`, `player`, …) fall back to the nearest player. |
| `pathfind` | `x`, `y`, `z` | Vanilla navigation with a 30-second timeout. |
| `craft` | `item`, `quantity` | Not implemented; fails immediately. |
| `gather` | `resource`, `quantity` | Not implemented; fails immediately. |

Coordinates must be valid world coordinates (`y` within −64…320, horizontal coordinates within ±30,000,000). The system prompt teaches the model the same limits; every example in the prompt is checked by a test through the parser and validator.

## Memory and Persistence

`SteveMemory` stores the current goal and the last 20 action descriptions in the entity's NBT, so those survive a restart. The `ConversationalMemory`/`VectorStore` pair and the `agent` package's ReAct-style classes exist and are unit-tested, but they are **not wired into the current planning loop**: only the prompt built by `PromptComposer` is sent to the LLM. The vector store uses deterministic lexical hashing (content-word unigrams and bigrams, cosine similarity), not a neural embedding model.

## Project Structure

```
src/core/java/com/steve/ai/     Forge-free, unit-tested core
  action/        Task, ActionResult
  agent/         TextTokenizer, VectorStore, ConversationalMemory, PromptTemplate
  ai/            response parsing, task/build validation, prompts, provider rules,
                 request/response builders, retry policy, names and wrapping
  command/       AgentCommandRouter, CommandHistory
  memory/        WorldSummary
  util/          BlockNameResolver, PlayerTargetRules, CombatTargetRules, CombatMath
src/main/java/com/steve/ai/     Forge-facing code (compiled against Minecraft/Forge)
  ai/            TaskPlanner, PromptBuilder, OpenAI/Groq/Gemini clients, ResponseParser adapter
  action/        ActionExecutor, CollaborativeBuildManager, BaseAction and actions
  client/        GUI, key bindings, key handling, renderer registration
  command/       /steve commands
  config/        Forge config definition
  entity/, event/, memory/, structure/, util/
src/test/java/                   JUnit 5 tests for the core
docs/                            CONFIGURATION.md, SECURITY.md, TESTING.md
structures/                      NBT templates loaded by the build action
```

## Building From Source

```bash
git clone https://github.com/YuvDwi/Steve.git
cd Steve
./gradlew build
```

Output JAR is in `build/libs/`. A working Forge toolchain needs Java 17 and network access on the first run; `./gradlew compileJava` is the quickest check after changing Forge-facing code. On macOS or Linux, `./run_steve.sh` launches the Forge development client with Java 17 (it uses `JAVA_HOME` when set and can find Java 17 on `PATH`).

Core tests need no Forge build:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/run-core-tests.ps1
```

```bash
bash scripts/run-core-tests.sh
```

Both scripts download JUnit and Gson into a temporary directory and compile `src/core/java` + `src/test/java` with `javac --release 17`. See [docs/TESTING.md](docs/TESTING.md) for details and for `./gradlew test`.

## Known Limitations

- **One LLM call per command.** The agent does not automatically replan after a failed action, and it does not call the model during multi-step execution.
- **Crafting and gathering are stubs.** They fail without modifying the world.
- **Actions are tick-driven and synchronous per Steve.** A Steve runs one action at a time; planning for new commands happens on a worker thread.
- **Creative-style behaviour.** Building/mining teleports and grants flight, Steves are invulnerable, and no materials or tools are consumed.
- **Conversation memory is not used for planning.** See above.
- **Commands have no explicit permission check.** Anyone who can run `/steve …` can direct agents; restrict it with your server's command/permission layer if needed.
- **The API key is plaintext in the config file.** Do not commit it; see [docs/SECURITY.md](docs/SECURITY.md).
- **The agents are only as smart as the LLM.** Output is validated for safety and limits, but plan quality varies by model and provider.

## Contributing

1. Fork the repository and create a branch.
2. Keep pure logic in `src/core/java` and add JUnit tests under `src/test/java`; run the core test runner.
3. For Forge-facing changes run `./gradlew compileJava` (and `./gradlew test` when your toolchain allows) and describe what was tested in the pull request.
4. If you add or change an action, update `PromptComposer`, `TaskValidator` and the prompt-example tests together.
5. Do not commit API keys, real config files, build outputs or the temporary test jars.

## Why We Made This

We wanted to see if the Cursor model could work outside of coding. Same principles: deep environment integration, clear action primitives, context from the game. Minecraft is a good testbed for agent research — complex enough to be interesting, constrained enough that agents can sometimes succeed.

## Credits

- OpenAI for GPT
- Minecraft Forge for the modding API
- LangChain/AutoGPT for the original agent architecture inspiration

## License

MIT

## Issues

Found a bug? Open an issue: https://github.com/YuvDwi/Steve/issues
