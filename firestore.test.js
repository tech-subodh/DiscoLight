const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeValidPatternPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Club Pulse Drop",
    durationMs: 4000,
    loopPlayback: true,
    tempoMultiplier: 1.0,
    pulses: [
      {
        startMs: 0,
        durationMs: 320,
        colorArgb: -57714, // 0xFFFF1E8E as signed 32-bit int
        intensity: 0.95,
        style: "FLASH",
      },
      {
        startMs: 850,
        durationMs: 500,
        colorArgb: -16715521, // 0xFF00F0FF as signed 32-bit int
        intensity: 0.8,
        style: "WAVE",
      },
    ],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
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

test("Unauthenticated user: cannot list, get, create, update, or delete custom patterns", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("custom_patterns")
      .doc("pat_1")
      .set(makeValidPatternPayload(ALICE_UID));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const col = unauthDb.collection("users").doc(ALICE_UID).collection("custom_patterns");

  await assertFails(col.orderBy("updatedAt", "desc").get());
  await assertFails(col.doc("pat_1").get());
  await assertFails(col.doc("pat_2").set(makeValidPatternPayload(ALICE_UID)));
  await assertFails(col.doc("pat_1").update({ name: "Hacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(col.doc("pat_1").delete());
});

test("Authenticated owner: valid Kotlin create, list, get, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceCol = aliceDb.collection("users").doc(ALICE_UID).collection("custom_patterns");

  // Empty list query succeeds (verifies allow list does not reference existing())
  await assertSucceeds(aliceCol.orderBy("updatedAt", "desc").get());

  // Mirror CustomPatternRepository create payload (NO @DocumentId `id` field)
  const payload = makeValidPatternPayload(ALICE_UID);
  await assertSucceeds(aliceCol.doc("pat_1").set(payload));

  // Read & list
  await assertSucceeds(aliceCol.doc("pat_1").get());
  await assertSucceeds(aliceCol.orderBy("updatedAt", "desc").get());

  // Mirror CustomPatternRepository partial update (mutable fields only; userId & createdAt preserved)
  await assertSucceeds(
    aliceCol.doc("pat_1").update({
      name: "Midnight Laser Pulse",
      durationMs: 6500,
      loopPlayback: false,
      tempoMultiplier: 1.5,
      pulses: [
        {
          startMs: 120,
          durationMs: 420,
          colorArgb: -16711773,
          intensity: 1.0,
          style: "SPARK",
        },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete own pattern
  await assertSucceeds(aliceCol.doc("pat_1").delete());
});

test("Authenticated user: cannot read, list, create, update, or delete another user's patterns", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("custom_patterns")
      .doc("bob_pat_1")
      .set(makeValidPatternPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("custom_patterns");

  await assertFails(bobCol.orderBy("updatedAt", "desc").get());
  await assertFails(bobCol.doc("bob_pat_1").get());
  await assertFails(bobCol.doc("bob_pat_2").set(makeValidPatternPayload(ALICE_UID)));
  await assertFails(bobCol.doc("bob_pat_2").set(makeValidPatternPayload(BOB_UID)));
  await assertFails(
    bobCol.doc("bob_pat_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobCol.doc("bob_pat_1").delete());
});

test("Validation & immutability: rejects extra id key, ghost fields, tampered timestamps, immutable edits, and out-of-bounds data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceCol = aliceDb.collection("users").doc(ALICE_UID).collection("custom_patterns");

  // Seed a valid document for update tests
  await assertSucceeds(aliceCol.doc("pat_valid").set(makeValidPatternPayload(ALICE_UID)));

  // Reject @DocumentId `id` field written inside payload
  await assertFails(
    aliceCol.doc("pat_with_id").set(makeValidPatternPayload(ALICE_UID, { id: "pat_with_id" }))
  );

  // Reject ghost field
  await assertFails(
    aliceCol.doc("pat_ghost").set(makeValidPatternPayload(ALICE_UID, { role: "admin" }))
  );

  // Reject future tampered timestamp
  await assertFails(
    aliceCol
      .doc("pat_future")
      .set(makeValidPatternPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject oversized name (> 60 chars) and blank name
  await assertFails(
    aliceCol.doc("pat_long_name").set(makeValidPatternPayload(ALICE_UID, { name: "x".repeat(61) }))
  );
  await assertFails(
    aliceCol.doc("pat_empty_name").set(makeValidPatternPayload(ALICE_UID, { name: "" }))
  );

  // Reject empty pulses list
  await assertFails(
    aliceCol.doc("pat_no_pulses").set(makeValidPatternPayload(ALICE_UID, { pulses: [] }))
  );

  // Reject invalid pulse style
  await assertFails(
    aliceCol.doc("pat_bad_style").set(
      makeValidPatternPayload(ALICE_UID, {
        pulses: [
          {
            startMs: 0,
            durationMs: 250,
            colorArgb: -1,
            intensity: 0.9,
            style: "INVALID_STYLE",
          },
        ],
      })
    )
  );

  // Reject out-of-bounds tempoMultiplier and durationMs
  await assertFails(
    aliceCol.doc("pat_bad_tempo").set(makeValidPatternPayload(ALICE_UID, { tempoMultiplier: 5.0 }))
  );
  await assertFails(
    aliceCol.doc("pat_short_dur").set(makeValidPatternPayload(ALICE_UID, { durationMs: 100 }))
  );

  // Reject immutable createdAt modification on update
  await assertFails(
    aliceCol.doc("pat_valid").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable userId modification on update
  await assertFails(
    aliceCol.doc("pat_valid").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject global unknown root collections (default deny)
  await assertFails(aliceDb.collection("public_patterns").doc("x").set({ ok: true }));
});
