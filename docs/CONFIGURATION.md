# Configuration

Steve reads Forge's common config from `config/steve-common.toml`. Copy `config/steve-common.toml.example` to that path and edit it. The real config file is ignored by git; the example contains a placeholder key and safe example values.

All AI providers share **one** key field: `[openai] apiKey`. Pick the provider in `[ai] provider` and put that provider's key into the shared field:

| Provider | Default model | Where to get a key |
| --- | --- | --- |
| `groq` (default) | `llama-3.1-8b-instant` | https://console.groq.com/keys |
| `openai` | `gpt-4-turbo-preview` | https://platform.openai.com/api-keys |
| `gemini` | `gemini-2.5-flash` | https://aistudio.google.com/app/apikey |

## Keys and defaults

| Section | Key | Default | Notes |
| --- | --- | --- | --- |
| `[ai]` | `provider` | `"groq"` | `groq`, `openai` or `gemini` (case/whitespace-insensitive). Unknown values log a warning and fall back to Groq. |
| `[ai]` | `groqModel` | `"llama-3.1-8b-instant"` | Model for the OpenAI-compatible Groq endpoint. |
| `[ai]` | `geminiModel` | `"gemini-2.5-flash"` | Model placed in the Gemini `generateContent` URL path. |
| `[openai]` | `apiKey` | `""` | Shared key. Trimmed; must be at least 8 characters, contain no whitespace/control characters and not be an example placeholder (`your-…`, `changeme`, `replace-me`, …). |
| `[openai]` | `model` | `"gpt-4-turbo-preview"` | OpenAI chat model. |
| `[openai]` | `maxTokens` | `8000` | 100–65536. Used as `max_tokens` for OpenAI/Groq and `maxOutputTokens` for Gemini. |
| `[openai]` | `temperature` | `0.7` | 0.0–2.0. Shared by all three providers. |
| `[behavior]` | `actionTickDelay` | `20` | 1–100 ticks. Minimum ticks between starting queued tasks (20 ticks = 1 second). It only delays when the previous task finished in fewer ticks than this value; a long-running action is followed immediately by the next queued task. |
| `[behavior]` | `enableChatResponses` | `true` | Sends short status lines ("Okay!", "Problem: …") to the GUI message pane. |
| `[behavior]` | `maxActiveSteves` | `10` | 1–50. Maximum simultaneously active Steve agents. |

Notes:

- Existing config files that predate `groqModel`/`geminiModel` keep working; Forge fills in the defaults above.
- The committed example uses illustrative overrides (`model = "gpt-3.5-turbo"`, `maxTokens = 1000`) all within the valid ranges. If a model name is missing, blank or contains unexpected characters, the client logs a warning at startup and uses the provider default.
- `langchain_config.json` and `requirements_agent.txt` at the repository root are design notes, not read by the mod.
- Invalid model names are replaced by the provider default. If the settings cannot be turned into a valid request body (for example a non-finite temperature from code), the client logs a configuration error and skips the request instead of sending an invalid payload.

## Requests and retries

| Provider | Connect timeout | Request timeout | Retries |
| --- | --- | --- | --- |
| OpenAI | 30 s | 60 s | 3 attempts |
| Groq | 10 s | 30 s | 3 attempts |
| Gemini | 30 s | 60 s | 3 attempts |

- Retryable responses: HTTP 408, 429 and 5xx. A numeric `Retry-After` header is honoured (seconds) and capped at 30 seconds; otherwise delays are 1 s, 2 s, … capped at 30 seconds.
- After OpenAI or Gemini still fails (after retries or a non-retryable error), the planner tries Groq once as a fallback. Groq itself is not retried through this fallback path.
- If the selected provider's key is missing or rejected locally, no request is sent and the GUI reports that the command could not be understood.
- OpenAI/Groq send the key in the `Authorization: Bearer` header. Gemini sends it in the `x-goog-api-key` header, never in the URL.

## Startup diagnostics

On common setup the mod logs one warning per detected problem:

- unknown provider (Groq will be used),
- missing/too-short/placeholder API key (AI requests will be skipped),
- invalid model name for the selected provider (provider default will be used).

See [SECURITY.md](SECURITY.md) for how keys are stored, logged and redacted.
