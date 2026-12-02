const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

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

test("Unauthenticated user cannot read or write profiles, conversations, or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Unauth",
      preferredLanguage: "en",
      preferredModel: "gpt-4o-mini",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner can create and update own profile with Kotlin-aligned payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Yuusuf User",
      email: "user@example.com",
      preferredLanguage: "so",
      preferredModel: "gpt-4o",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserves createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "en",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost fields and immutable createdAt tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's profile, conversations, or messages", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      preferredLanguage: "en",
      preferredModel: "gpt-4o-mini",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Somali greeting",
      lastMessagePreview: "Asc Yuusuf AI",
      language: "so",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").doc("msg_1").set({
        userId: ALICE_UID,
        role: "user",
        content: "Asc Yuusuf AI",
        hasImage: false,
        language: "so",
        createdAt: created,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").get()
  );
});

test("Authenticated owner can create conversation + messages atomically, list, update, and delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Batch create conversation + first message (tests existsAfter)
  const batch = aliceDb.batch();
  const convRef = aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_batch_1");
  const msgRef = convRef.collection("messages").doc("msg_batch_1");
  batch.set(convRef, {
    userId: ALICE_UID,
    title: "Image analysis",
    lastMessagePreview: "What is in this photo?",
    language: "en",
    messageCount: 1,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(msgRef, {
    userId: ALICE_UID,
    role: "user",
    content: "What is in this photo?",
    hasImage: true,
    imagePreviewData: "base64sample",
    language: "en",
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // List queries matching ConversationRepository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations")
      .orderBy("updatedAt", "desc")
      .get()
  );
  await assertSucceeds(
    convRef.collection("messages").orderBy("createdAt", "asc").get()
  );

  // Reject orphaned message without parent conversation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("missing_conv")
      .collection("messages").doc("orphan_msg").set({
        userId: ALICE_UID,
        role: "user",
        content: "Orphan",
        hasImage: false,
        language: "en",
        createdAt: now,
      })
  );

  // Reject @DocumentId 'id' leak and future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_bad").set({
      id: "conv_bad",
      userId: ALICE_UID,
      title: "Bad",
      lastMessagePreview: "Bad",
      language: "en",
      messageCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_future").set({
      userId: ALICE_UID,
      title: "Future",
      lastMessagePreview: "Future",
      language: "en",
      messageCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: now,
    })
  );

  // Update conversation metadata & delete message/conversation
  await assertSucceeds(
    convRef.update({
      lastMessagePreview: "It shows a skyline.",
      messageCount: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(msgRef.update({ content: "Edited" }));
  await assertSucceeds(msgRef.delete());
  await assertSucceeds(convRef.delete());
});
