# Camunda 8 Agentic AI Orchestration POC

This project demonstrates a production-grade **AI Agentic Loop** built on **Camunda 8.7 (Stable)** and **Spring Boot 3**. Rather than relying on a static, linear workflow path, this Proof of Concept (POC) utilizes a Large Language Model (LLM) as a dynamic "Brain" to reason over changing state variables and coordinate microservice tasks via a **ReAct (Reason + Act)** behavioral design pattern.

---

## 🧠 Architectural Concept: The Agentic Loop

Unlike traditional BPMN processes that rely purely on hardcoded routing conditions, this architecture separates the **Control Plane (Process Body)** from the **Decision Plane (AI Brain)**:

1. **The Body (Camunda 8 BPMN):** Manages state persistence, transaction reliability, visibility via **Camunda Operate**, and loop tracking.
2. **The Brain (LLM Orchestrator via OpenRouter):** Evaluates the operational context in real-time and explicitly dictates the next algorithmic action.
3. **The Hands (Microservice Workers/Tools):** Independent, decoupled Java workers that query core systems and write updated parameters back to the process context.

### The ReAct Flow in Action
* **Reason:** The workflow triggers the `llm-orchestrator` task, sending the current variable landscape to OpenAI's `gpt-4o` via OpenRouter.
* **Act:** The LLM responds with a specific route token (`getCustomer` or `validateKyc`).
* **Observe:** The corresponding microservice tool runs, mutates data state variables, and automatically routes back to the merge gateway for the next thinking cycle.
* **Complete:** Once all evaluation criteria are met, the LLM signs off with a `complete` token to exit the loop.

---

## 🛠️ Tech Stack & Prerequisites

* **Process Orchestration Engine:** Camunda 8 Self-Managed (`c8run` version `8.7.34`)
* **Development Environment:** Camunda Modeler (`5.48.0+`)
* **Backend Framework:** Java 17+, Spring Boot `3.3.4`
* **LLM Core Gateway:** OpenRouter API Layer targeting `openai/gpt-4o`

---

## 🚀 Local Setup Guide

1. **Start Camunda 8:** Extract `camunda8-run-8.7-windows-x86_64`. Open a terminal, set `JAVA_HOME` to JDK 21+, and run `c8run.exe start`.
2. **Deploy the Workflow:** Open `ai_customer_kyc.bpmn` in Camunda Modeler. Set the deployment target to `Local Self-Managed` (`localhost:26500`, No Authentication) and deploy.
3. **Start the Microservice:** Run `CamundaPocApplication.java` to start the Spring Boot workers on port `8090`.
4. **Trigger the Agent:** Start a new process instance from Modeler or Operate with the payload: `{"customerName": "Gowshik"}`.

---

## 📊 Live LLM Interaction Logs (The "Brain" at Work)

The following real execution logs demonstrate the Agent reasoning through the rules, calling tools, and completing the loop dynamically. Notice how the LLM requests a strict 1000-token limit to optimize cost.

### Cycle 1: Evaluating Initial State & Routing to Database
The agent sees missing data and decides it needs to fetch the customer profile first.

```text
🧠 [LLM Orchestrator] Building context payload for evaluation...
🚀 [LLM Request] Sending to OpenRouter: {
  messages=[
    {role=system, content=You are an orchestration router...}, 
    {role=user, content=Current Context Status:
      - customerName: "Gowshik"
      - customerExists: null
      - isKycCompliant: null
      Rules:
      1. If customerExists is missing, respond EXACTLY with 'getCustomer'.
      ...
    }
  ], max_tokens=1000, model=openai/gpt-4o
}
📥 [LLM Response] Received status 200 OK: {... message={role=assistant, content=getCustomer}}
🧠 [LLM Decision Received] Action determined: 'getCustomer'
➔ [Tool Execution] Querying profile registry for: Gowshik


🧠 [LLM Orchestrator] Building context payload for evaluation...
🚀 [LLM Request] Sending to OpenRouter: {
  messages=[..., {role=user, content=Current Context Status:
      - customerName: "Gowshik"
      - customerExists: true
      - isKycCompliant: null
      ...
    }
  ], max_tokens=1000, model=openai/gpt-4o
}
📥 [LLM Response] Received status 200 OK: {... message={role=assistant, content=validateKyc}}
🧠 [LLM Decision Received] Action determined: 'validateKyc'
➔ [Tool Execution] Evaluating compliance validation structures...



🧠 [LLM Orchestrator] Building context payload for evaluation...
🚀 [LLM Request] Sending to OpenRouter: {
  messages=[..., {role=user, content=Current Context Status:
      - customerName: "Gowshik"
      - customerExists: true
      - isKycCompliant: true
      ...
    }
  ], max_tokens=1000, model=openai/gpt-4o
}
📥 [LLM Response] Received status 200 OK: {... message={role=assistant, content=complete}}
🧠 [LLM Decision Received] Action determined: 'complete'
🏁 [Loop Finalized] Process completed. Summary result for 'Gowshik' -> Validated Status: true
