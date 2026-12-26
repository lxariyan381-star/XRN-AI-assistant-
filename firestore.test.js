const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauth.collection("conversations").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Hack",
      modelId: "gemini-4-hydrogen",
      messageCount: 0,
      lastMessagePreview: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(unauth.collection("admin_logs").get());
});

test("User profile: owner CRUD works, role escalation and listing blocked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Valid create
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "user",
      preferredModel: "gemini-4-hydrogen",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid partial update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      preferredModel: "gemini-3.5-flash-lite",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Self-privilege escalation must fail
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Creating profile with role admin must fail
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      role: "admin",
      preferredModel: "gemini-4-hydrogen",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read and blanket list denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(alice.collection("users").get());
});

test("Conversations and messages: owner flow succeeds, cross-user and ghost fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Architecture brainstorm",
      modelId: "gemini-4-hydrogen",
      messageCount: 1,
      lastMessagePreview: "Hello XRN AI",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Filtered query matching Kotlin repository succeeds; unfiltered fails
  await assertSucceeds(
    alice.collection("conversations").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(alice.collection("conversations").get());

  // Cross-user read/update/delete denied
  await assertFails(bob.collection("conversations").doc("conv_1").get());
  await assertFails(
    bob.collection("conversations").doc("conv_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    alice.collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Bad id field",
      modelId: "gemini-4-hydrogen",
      messageCount: 0,
      lastMessagePreview: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    alice.collection("conversations").doc("conv_3").set({
      userId: ALICE_UID,
      title: "Future timestamp",
      modelId: "gemini-4-hydrogen",
      messageCount: 0,
      lastMessagePreview: "",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Messages under owned conversation succeed
  await assertSucceeds(
    alice
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "user",
        content: "Hello XRN AI",
        modelId: "gemini-4-hydrogen",
        attachedImage: false,
        stopped: false,
        createdAt: past,
      })
  );

  // Filtered message list succeeds; unfiltered fails
  await assertSucceeds(
    alice
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .where("userId", "==", ALICE_UID)
      .get()
  );
  await assertFails(
    alice.collection("conversations").doc("conv_1").collection("messages").get()
  );

  // Bob cannot inject a message into Alice's conversation
  await assertFails(
    bob
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .doc("msg_evil")
      .set({
        userId: BOB_UID,
        role: "user",
        content: "Spoofed message",
        modelId: "gemini-4-hydrogen",
        attachedImage: false,
        stopped: false,
        createdAt: past,
      })
  );
});

test("Admin logs and system config remain locked against client writes", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(alice.collection("admin_logs").doc("log_1").get());
  await assertFails(
    alice.collection("admin_logs").doc("log_1").set({ action: "spoof", createdAt: past })
  );
  await assertFails(
    alice.collection("system_config").doc("global").set({ maintenance: true })
  );
  await assertSucceeds(alice.collection("system_config").doc("global").get());
});
