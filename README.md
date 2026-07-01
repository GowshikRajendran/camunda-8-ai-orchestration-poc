## ⚙️ Detailed Execution Mechanics: How the Agentic Loop Works

This POC showcases a stateful **Reason + Act** pattern where Camunda 8 acts as the **Control Plane (Body)** and the LLM acts as the **Decision Plane (Brain)**. Below is the step-by-step breakdown of how data flows dynamically through the system across all three processing cycles.


### 🔄 Step-by-Step Chronological Lifecycle

#### 🔵 Cycle 1: Context Initialization & Data Fetching
* **Trigger:** The process instance is started with an initial parameter: `{"customerName": "Gowshik"}`. All other state variables (`customerExists`, `isKycCompliant`) default to `null`.
* **Reasoning:** The process hits the `Task_LLM_Orchestrator` node. The Java worker builds a text prompt containing the current `null` variables and the operational evaluation rules.
* **LLM Turn:** The model processes the prompt, recognizes that profile parameters are missing, and returns a single word: `getCustomer`.
* **Action:** Your code commits `nextAction = "getCustomer"` to the engine. Camunda's routing gateway evaluates the condition expression (`=nextAction = "getCustomer"`) and dynamically routes the token into the **Tool: Get Customer** node.
* **Observation:** The `get-customer-tool` worker executes, checks the mock registry, sets `customerExists: true`, and loops back around to the merge gateway.

#### 🔵 Cycle 2: Context Mutation & Compliance Verification
* **Trigger:** The token hits the orchestrator task for the second time.
* **Reasoning:** The orchestrator runs again, but the context has changed. The prompt generator now compiles an updated state string showing `customerExists: true` and `isKycCompliant: null`.
* **LLM Turn:** The LLM evaluates the new conditions against the system rules and dictates the next logical progression: `validateKyc`.
* **Action:** The variable `nextAction` updates to `validateKyc`. The gateway steers the process token downward into the **Tool: Validate KYC** node.
* **Observation:** The `validate-kyc-tool` worker completes compliance validation logic, updates the variable state map with `isKycCompliant: true`, and routes the token back to the merge gateway.

#### 🏁 Cycle 3: Condition Saturation & Graceful Exit
* **Trigger:** The token arrives at the orchestrator for its final evaluation turn.
* **Reasoning:** The context payload reflects that all validation milestones have been reached (`customerExists: true` AND `isKycCompliant: true`).
* **LLM Turn:** The LLM determines that no further structural tools are required and responds with the terminal token: `complete`.
* **Action:** The gateway routes the token to the `Task_LogStatus` service task, breaking the loop.
* **Observation:** The final worker (`log-final-status`) evaluates the global results (`isKycValid: true`) and logs a definitive, auditable confirmation statement to the backend console:
  `🏁 [Loop Finalized] Process completed. Summary result for 'Gowshik' -> Validated Status: true`


  ### 🛠️ Core Components of the Loop

1. **The Process State & Gateways (Camunda 8):** Camunda manages token persistence, state tracking, and process flow boundaries. The loop is anchored by a central convergence gateway (`Gateway_Merge`) and an asymmetric routing gateway (`Gateway_Decision`).
2. **The Dynamic Orchestrator (Java Worker + LLM):** A single Spring Boot worker (`llm-orchestrator`) acts as the intermediary. It extracts current process variables, frames an instructional prompt, queries OpenAI's `gpt-4o` via OpenRouter, and maps the unstructured text response back into a process variable (`nextAction`).
3. **The Decoupled Microservice Tools (Java JobWorkers):** Individual business services (`get-customer-tool` and `validate-kyc-tool`) handle underlying transactional operations (e.g., querying databases, calculating values) and write updated variables back into the Camunda context.

---
