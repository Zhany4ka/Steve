# Security and privacy notes

This document describes how the mod handles API keys, logs, provider traffic and model output. It is a description of the current implementation, not a guarantee against every threat.

## API keys

- The key is stored in plaintext in `config/steve-common.toml` (`[openai] apiKey`). The real config file and `run/config/steve-common.toml` are listed in `.gitignore`. Only `config/steve-common.toml.example` with a placeholder is committed.
- Do not commit the real config, screenshots of it or logs that could contain a key. If a key is exposed, rotate it with the provider.
- On startup and before each request the key is trimmed and validated. Empty, short, whitespace-containing and example-placeholder values are rejected locally with a message that never includes the key.
- The key is never logged or written anywhere by the mod. Startup diagnostics and request errors use fixed, content-free reasons.
- OpenAI and Groq receive the key in the `Authorization: Bearer …` header. Gemini receives it in the `x-goog-api-key` header; it is not placed in the URL query string, so it cannot leak through request URLs in exception messages.
- Exception messages from HTTP calls are not logged (only the exception class name), because they can contain full URLs.

## What is logged

- AI response bodies are never logged verbatim. Provider failures are reduced to a status/message summary of at most 200 characters by `ApiErrorInfo`, and `SecretRedactor` masks the configured key plus common credential shapes (Bearer tokens, `key=`/`api_key=`/`apikey=` query values, `x-goog-api-key` values and OpenAI/Groq/Google key prefixes).
- Model parsing failures log only a content-free reason (for example "no valid JSON object in response"), not the raw model output, which may echo the prompt or player text.
- Player commands are logged at INFO by the planner and executor, together with Steve names and task descriptions. Treat server logs as potentially containing player instructions and names.
- The prompt sent to the provider includes the player's command, the Steve's position, nearby player names, a summary of nearby entities/blocks and the biome. This information leaves the server to the selected provider (and to Groq if an OpenAI/Gemini request fails and the fallback is used). Do not use the mod on a server whose players do not consent to that data being sent to these providers.
- Conversation memory and vector search are not wired into the current planning prompt; only what `PromptComposer` renders is sent.

## Untrusted model output

- Responses are bounded to 64 KiB and at most 64 tasks. Candidates are extracted from fences/prose, strict JSON parsing is tried first and string-aware repairs are applied only to malformed candidates.
- Decoded tasks pass `TaskValidator` before they are queued and are checked again in `ActionExecutor` (defence in depth). The action allowlist is `pathfind`, `mine`, `place`, `craft`, `attack`, `follow`, `gather`, `build`; `craft` and `gather` currently return an "not implemented" failure without touching the world.
- Quantities, coordinates, world height and build dimensions/volume are bounded. Structure names are validated by `StructureNameRules`, so template lookups cannot escape the `structures/` directory and arbitrary files are not read as NBT. Block names are validated as resource locations by `BlockNameResolver`.
- The model cannot execute code or arbitrary shell/file operations. Its only effects are the implemented game actions (movement, teleporting while building/mining, block placement/removal, combat targeting, following players).

## Commands and gameplay authority

- `/steve spawn`, `/steve remove`, `/steve list`, `/steve stop` and `/steve tell` do not add an explicit permission check. Anyone allowed to run them can direct agents. Operators on shared servers should restrict these commands through their permission/command-management layer.
- Steves fly, teleport and are made invulnerable while building or attacking, and mining/placing does not consume materials or require tools. Treat the mod as a creative-style assistant, not a survival-balanced one.
- The GUI sends commands to the server through the local player's connection and validates names/targets; command arguments are quoted when necessary.

## Prompt handling

- Player commands and world summary fields are reduced to a single line, have control characters and quotes escaped or removed, and are length-bounded before interpolation. This keeps the prompt structure intact and limits accidental prompt injection through newlines.
- It does not make the model immune to social engineering by the player who issued the command. Output validation is the enforcement layer, not the prompt wording.

## Reporting

Please do not paste API keys, real player names or full server logs into issue reports. Report suspected key leaks by rotating the key first, then describing the affected component without including the secret.
