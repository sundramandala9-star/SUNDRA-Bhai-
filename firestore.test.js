const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_itachi_1";
const BOB_UID = "bob_itachi_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(db.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Bad",
      detail: "",
      timeLabel: "9:00 AM",
      sortOrder: 900,
      completed: false,
      priority: "normal",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, update, list, and delete tasks matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1");

  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      title: "Review ITACHI telemetry",
      detail: "Check battery and storage status",
      timeLabel: "5:30 PM",
      sortOrder: 1730,
      completed: false,
      priority: "high",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  await assertSucceeds(
    taskRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    taskRef.update({
      completed: false,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    taskRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject extra @DocumentId 'id' field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Bad id field",
      detail: "",
      timeLabel: "6:00 PM",
      sortOrder: 1800,
      completed: false,
      priority: "normal",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(taskRef.delete());
});

test("Cross-user access is denied across messages, tasks, notes, and memories", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const admin = ctx.firestore();
    await admin.collection("users").doc(BOB_UID).collection("notes").doc("note_b").set({
      userId: BOB_UID,
      title: "Bob Private",
      content: "Secret note",
      createdAt: past,
      updatedAt: past,
    });
    await admin.collection("users").doc(BOB_UID).collection("memories").doc("mem_b").set({
      userId: BOB_UID,
      content: "Prefers Hindi",
      category: "preference",
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("notes").doc("note_b").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("memories").doc("mem_b").delete()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("m_spoof").set({
      userId: BOB_UID,
      role: "user",
      text: "Spoofed owner",
      language: "en",
      createdAt: past,
    })
  );
});

test("Owner can manage messages, notes, and AI memories with valid schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      text: "Namaste ITACHI, battery kitni hai?",
      language: "hi",
      createdAt: past,
    })
  );

  // Messages are immutable (update denied)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").update({
      text: "Tampered",
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_2").set({
      userId: ALICE_UID,
      role: "model",
      text: "Aapki battery 84% charged hai.",
      language: "hi",
      sourceCount: 2,
      createdAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Project Blueprint",
      content: "Keep responses concise and bilingual.",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      content: "User prefers concise bilingual answers.",
      category: "preference",
      createdAt: past,
      updatedAt: past,
    })
  );
});
