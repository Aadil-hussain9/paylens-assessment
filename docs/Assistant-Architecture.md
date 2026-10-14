# Assistant Architecture (Ask PayLens)

This document covers the architecture for the Ask PayLens feature, where users can interact with payroll data using natural language.

## Purpose
To provide an AI-driven chat interface that translates plain English questions (e.g., "What is the highest salary in Sales?") into actionable data insights.

## Mapping Frontend to Backend

| Frontend Component / Service | Backend Controller | Endpoint |
| --- | --- | --- |
| `ask.component.ts` (Chat UI) | `AssistantController.java` | `POST /api/assistant/query` |
| `question-input.component.ts` | | |
| `assistant.service.ts` | `AssistantService.java` | |

## How We Code & Why

### 1. Frontend: Chat Interface (`ask.component.ts`)
**What we code:** A messaging UI that pushes user messages into an array of chat bubbles, then sets a loading state, and calls `assistant.service.ts`.
**Why we use this:** To provide a familiar, conversational UX (like ChatGPT or Claude). We decouple the input (`question-input.component`) from the display (`answer-card.component`) to keep the components focused and reusable.

### 2. Backend: `AssistantController.java`
**What we code:** A simple POST endpoint that accepts a JSON payload containing the user's prompt.
**Why we use this POST method:** While it feels like a query (which normally uses GET), chat prompts can be long and often contain special characters, making them unsuitable for URL Query Parameters. A POST body handles complex text cleanly.

*Example:*
```java
@PostMapping("/query")
public AssistantResponse query(@RequestBody AssistantQueryRequest request) {
    // The controller is intentionally thin. 
    // It passes the payload straight to the service layer.
    return assistantService.handleQuery(request);
}
```

### 3. Backend: Separation of Concerns in Service Layer
**What we code:** The `AssistantController` doesn't know anything about LLMs, SQL generation, or AI APIs. It just calls `assistantService.handleQuery()`.
**Why we use this:** If we decide to switch our AI provider from OpenAI to Gemini, or implement a local LLM, we only touch the `AssistantService`. The `AssistantController` and the Angular frontend remain completely untouched and unaware of the architectural shift.
