const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_enterprise_01";
const BOB_UID = "bob_enterprise_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
  return new Date(Date.now() - msOffset);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user is denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workflows").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("documents").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("approvals").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_1").set({
      userId: ALICE_UID,
      title: "Unauth",
      prompt: "Hack",
      taskCategory: "CUSTOM",
      status: "PENDING",
      activeNode: "request_analyzer",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Workflow create, partial update, terminal lock, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Mirror Kotlin WorkflowRecord.toCreateMap()
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_101").set({
      userId: ALICE_UID,
      title: "Q4 Sales Analysis",
      prompt: "Analyze quarterly sales report and draft email",
      taskCategory: "SALES_ANALYSIS",
      status: "RUNNING",
      activeNode: "supervisor",
      selectedAgents: ["planner", "document", "data_analysis", "action"],
      completedNodes: ["request_analyzer", "task_planner"],
      failedNodes: [],
      planSummary: "Step 1: Read CSV",
      executiveReport: "",
      citations: [],
      chartJson: "",
      errorMessage: "",
      tokenCount: 420,
      estimatedCostUsd: 0.002,
      durationMs: 1200,
      qaVerified: false,
      qaScore: 0,
      retryCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read or mutate Alice's workflow
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("workflows").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_101").update({
      status: "FAILED",
      updatedAt: pastDate(1000),
    })
  );

  // @DocumentId `id` injection rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_bad_id").set({
      id: "wf_bad_id",
      userId: ALICE_UID,
      title: "Bad ID",
      prompt: "Test",
      taskCategory: "CUSTOM",
      status: "PENDING",
      activeNode: "request_analyzer",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Shadow field injection rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_101").update({
      ghostPrivilege: true,
      updatedAt: pastDate(1000),
    })
  );

  // Valid transition to COMPLETED succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_101").update({
      status: "COMPLETED",
      activeNode: "report_generator",
      qaVerified: true,
      qaScore: 96,
      executiveReport: "Q4 revenue rose 32% YoY.",
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state locking: COMPLETED workflow cannot be altered
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("workflows").doc("wf_101").update({
      status: "RUNNING",
      updatedAt: pastDate(500),
    })
  );
});

test("Approval request enforces PENDING on create and terminal lock after decision", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(8000);

  // Cannot pre-create an already-APPROVED request
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("apr_cheat").set({
      userId: ALICE_UID,
      workflowId: "wf_101",
      toolName: "send_email",
      requestingAgent: "Action Agent",
      actionTitle: "Send report",
      actionDetails: "Body",
      riskLevel: "HIGH",
      status: "APPROVED",
      idempotencyKey: "idem_1",
      executed: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid PENDING approval create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("apr_1").set({
      userId: ALICE_UID,
      workflowId: "wf_101",
      toolName: "send_email",
      requestingAgent: "Action / Tool Agent",
      actionTitle: "Send Q4 Executive Summary to Sales Manager",
      actionDetails: "To: sarah.lin@enterprise.io\nSubject: Q4 Sales Summary",
      targetRecipient: "sarah.lin@enterprise.io",
      riskLevel: "HIGH",
      status: "PENDING",
      idempotencyKey: "idem_wf101_email",
      executionResult: "",
      decisionNote: "",
      executed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Approve once succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("apr_1").update({
      status: "APPROVED",
      executed: true,
      decisionNote: "Verified numbers with Finance",
      executionResult: "Dispatched email draft via configured provider",
      updatedAt: pastDate(1000),
    })
  );

  // Re-updating an APPROVED record is blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("approvals").doc("apr_1").update({
      status: "REJECTED",
      executed: false,
      updatedAt: pastDate(500),
    })
  );
});

test("Knowledge documents, agent logs, evaluations, and settings obey rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(8000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").set({
      userId: ALICE_UID,
      title: "Q4_Sales.csv",
      fileType: "CSV",
      department: "Sales",
      accessLevel: "INTERNAL",
      contentHash: "abc123hash",
      contentText: "Product,Q4_Revenue\nNexus,595000",
      keywords: ["sales", "nexus"],
      chunkCount: 1,
      status: "INDEXED",
      sizeBytes: 120,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("agentLogs").doc("log_1").set({
      userId: ALICE_UID,
      workflowId: "wf_101",
      agentId: "supervisor",
      agentName: "Supervisor Agent",
      nodeName: "supervisor",
      status: "COMPLETED",
      summary: "Routed to planner, document, data_analysis, and action agents.",
      toolsUsed: ["route_agents"],
      citations: [],
      latencyMs: 320,
      tokensUsed: 180,
      createdAt: created,
    })
  );

  // Agent logs are immutable (append-only audit trail)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("agentLogs").doc("log_1").update({
      summary: "Tampered audit log",
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("evaluations").doc("eval_1").set({
      userId: ALICE_UID,
      datasetName: "Enterprise RAG Benchmark",
      totalCases: 5,
      passedCases: 5,
      agentSelectionAccuracy: 1.0,
      retrievalPrecision: 0.92,
      retrievalRecall: 0.88,
      faithfulnessScore: 0.95,
      citationCorrectness: 1.0,
      avgLatencyMs: 1450,
      totalTokens: 2100,
      summaryNotes: "All 5 benchmark queries grounded accurately.",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("workspace").set({
      userId: ALICE_UID,
      preferredModel: "gemini-4-hydrogen",
      chunkSize: 450,
      chunkOverlap: 80,
      requireApprovalForEmail: true,
      allowWebResearch: false,
      customInstructions: "Always cite source filename.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("workspace").update({
      chunkSize: 500,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
