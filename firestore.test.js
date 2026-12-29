const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_clinical_01";
const BOB_UID = "bob_clinical_02";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write profiles or studies", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("studies").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1").set({
      userId: ALICE_UID,
      title: "Phase II Oncology Trial",
      protocolCode: "ONC-2026-01",
      phase: "Phase II",
      status: "DRAFT",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, and list own studies and subcollections matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const nowish = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Dr. Alice Chen",
      email: "alice@example.org",
      organization: "SyntaxTerrors Clinical",
      role: "Clinical Data Manager",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1").set({
      userId: ALICE_UID,
      title: "Phase II Immunotherapy Study",
      protocolCode: "SYN-ONC-201",
      phase: "Phase II",
      therapeuticArea: "Oncology",
      description: "Randomized multicenter protocol.",
      status: "DRAFT",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1").update({
      status: "IN_REVIEW",
      updatedAt: nowish,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1")
      .collection("documents").doc("doc_1").set({
        userId: ALICE_UID,
        studyId: "study_1",
        fileName: "protocol_v1.pdf",
        mimeType: "application/pdf",
        sizeBytes: 102400,
        pageCount: 12,
        status: "COMPLETED",
        consentGranted: true,
        createdAt: past,
        updatedAt: nowish,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1")
      .collection("concepts").doc("concept_1").set({
        userId: ALICE_UID,
        studyId: "study_1",
        documentId: "doc_1",
        category: "PRIMARY_ENDPOINTS",
        title: "Overall Response Rate",
        valueText: "Confirmed ORR per RECIST v1.1 at Week 24.",
        sourcePage: 4,
        sectionHeading: "4.1 Primary Endpoint",
        sourceExcerpt: "The primary endpoint is confirmed ORR assessed at Week 24.",
        confidence: "HIGH",
        reviewStatus: "PENDING",
        createdAt: past,
        updatedAt: nowish,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1")
      .collection("crfFields").doc("crf_1").set({
        userId: ALICE_UID,
        studyId: "study_1",
        conceptId: "concept_1",
        fieldName: "ORR_WK24",
        fieldLabel: "Week 24 Tumor Response",
        dataType: "CODELIST",
        codelist: "CR|PR|SD|PD",
        visitTimepoint: "Week 24",
        requiredField: true,
        sourcePage: 4,
        sourceExcerpt: "The primary endpoint is confirmed ORR assessed at Week 24.",
        reviewStatus: "PENDING",
        createdAt: past,
        updatedAt: nowish,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1")
      .collection("sdtmMappings").doc("map_1").set({
        userId: ALICE_UID,
        studyId: "study_1",
        crfFieldId: "crf_1",
        conceptId: "concept_1",
        clinicalConcept: "Overall Response Rate",
        sdtmDomain: "RS",
        sdtmVariable: "RSORRES",
        rationale: "Tumor response per RECIST v1.1.",
        sourcePage: 4,
        sourceExcerpt: "The primary endpoint is confirmed ORR assessed at Week 24.",
        mappingStatus: "PROPOSED",
        createdAt: past,
        updatedAt: nowish,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1")
      .collection("auditEvents").doc("evt_1").set({
        userId: ALICE_UID,
        studyId: "study_1",
        actorName: "Dr. Alice Chen",
        actionType: "EXTRACTION_COMPLETED",
        targetType: "DOCUMENT",
        targetId: "doc_1",
        summary: "Extracted 1 concept from protocol_v1.pdf",
        createdAt: nowish,
      })
  );

  // Audit events are immutable on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("study_1")
      .collection("auditEvents").doc("evt_1").update({
        summary: "Tampered audit log",
      })
  );
});

test("Security prevents cross-user access, ghost fields, @DocumentId id writes, and future timestamps", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const past = new Date(Date.now() - 10000);
    await context.firestore().collection("users").doc(BOB_UID).collection("studies").doc("bob_study").set({
      userId: BOB_UID,
      title: "Bob Private Protocol",
      protocolCode: "BOB-001",
      phase: "Phase I",
      status: "DRAFT",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Cross-user isolation
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("studies").doc("bob_study").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("studies").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("studies").doc("bob_study").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & @DocumentId `id` injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("bad_study").set({
      id: "bad_study",
      userId: ALICE_UID,
      title: "Bad Study",
      protocolCode: "BAD-1",
      phase: "Phase I",
      status: "DRAFT",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("studies").doc("future_study").set({
      userId: ALICE_UID,
      title: "Future Study",
      protocolCode: "FUT-1",
      phase: "Phase I",
      status: "DRAFT",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
