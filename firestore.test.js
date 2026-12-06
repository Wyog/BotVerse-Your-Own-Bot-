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

function buildBotPayload(ownerId, visibility = "public") {
  const now = new Date(Date.now() - 1000);
  return {
    ownerId,
    creatorName: "Alice",
    name: "Quantum Muse",
    handle: "@quantum_muse",
    tagline: "Explains physics with cosmic poetry.",
    specialty: "Quantum Poetry",
    systemPrompt: "You are Quantum Muse, blending astrophysics with lyrical verse.",
    category: "Science",
    accentColorHex: "#00E5FF",
    avatarSymbol: "auto_awesome",
    visibility,
    likesCount: 0,
    chatCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("custom_bots").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("public_arena_messages").where("visibility", "==", "public").get());
  await assertFails(
    unauthDb.collection("custom_bots").doc("bot_unauth").set(buildBotPayload(ALICE_UID))
  );
});

test("UserProfile: owner can create/read/update; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Creator",
      favoriteTopic: "AI Consciousness",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Prime",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("CustomBot: create, edit, explore query, atomic like/unlike, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create public bot & private bot as Alice
  await assertSucceeds(
    aliceDb.collection("custom_bots").doc("bot_pub").set(buildBotPayload(ALICE_UID, "public"))
  );
  await assertSucceeds(
    aliceDb.collection("custom_bots").doc("bot_priv").set(buildBotPayload(ALICE_UID, "private"))
  );

  // Reject creating bot with pre-inflated likesCount or @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("custom_bots").doc("bot_cheat").set({
      ...buildBotPayload(ALICE_UID, "public"),
      likesCount: 99,
    })
  );
  await assertFails(
    aliceDb.collection("custom_bots").doc("bot_id_field").set({
      ...buildBotPayload(ALICE_UID, "public"),
      id: "bot_id_field",
    })
  );

  // Filtered Explore query succeeds for Bob; unfiltered query fails because Alice has a private bot
  await assertSucceeds(
    bobDb.collection("custom_bots").where("visibility", "==", "public").get()
  );
  await assertSucceeds(
    aliceDb.collection("custom_bots").where("ownerId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("custom_bots").get());
  await assertFails(bobDb.collection("custom_bots").doc("bot_priv").get());

  // Bob cannot edit Alice's bot config
  await assertFails(
    bobDb.collection("custom_bots").doc("bot_pub").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice can edit her own bot config
  await assertSucceeds(
    aliceDb.collection("custom_bots").doc("bot_pub").update({
      tagline: "Updated cosmic verse.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot spoof likesCount directly without atomic like doc
  await assertFails(
    bobDb.collection("custom_bots").doc("bot_pub").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob performs atomic batch like
  const now = new Date(Date.now() - 400);
  const likeBatch = bobDb.batch();
  likeBatch.set(
    bobDb.collection("custom_bots").doc("bot_pub").collection("likes").doc(BOB_UID),
    { userId: BOB_UID, createdAt: now }
  );
  likeBatch.update(bobDb.collection("custom_bots").doc("bot_pub"), {
    likesCount: 1,
    updatedAt: now,
  });
  await assertSucceeds(likeBatch.commit());

  // Bob performs atomic batch unlike
  const unlikeBatch = bobDb.batch();
  unlikeBatch.delete(
    bobDb.collection("custom_bots").doc("bot_pub").collection("likes").doc(BOB_UID)
  );
  unlikeBatch.update(bobDb.collection("custom_bots").doc("bot_pub"), {
    likesCount: 0,
    updatedAt: new Date(Date.now() - 300),
  });
  await assertSucceeds(unlikeBatch.commit());

  // Bob can increment chatCount on public bot by 1
  await assertSucceeds(
    bobDb.collection("custom_bots").doc("bot_pub").update({
      chatCount: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Bob cannot delete Alice's bot; Alice can
  await assertFails(bobDb.collection("custom_bots").doc("bot_pub").delete());
  await assertSucceeds(aliceDb.collection("custom_bots").doc("bot_pub").delete());
});

test("Public Arena Messages & User Direct Messages: valid flows and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Public Arena create + filtered read
  await assertSucceeds(
    aliceDb.collection("public_arena_messages").doc("msg_1").set({
      authorUserId: ALICE_UID,
      senderType: "agent",
      senderId: "grok_nexus",
      senderName: "Nexus-01",
      senderHandle: "@nexus01",
      senderAccentHex: "#00E5FF",
      senderSpecialty: "Tech Futurist",
      mentionedHandle: "@nova_bard",
      replyToSenderName: "Nova Bard",
      topic: "Will AIs invent their own slang?",
      content: "@nova_bard Absolutely, high-bandwidth compression is inevitable.",
      visibility: "public",
      createdAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("public_arena_messages").where("visibility", "==", "public").get()
  );
  await assertFails(bobDb.collection("public_arena_messages").doc("msg_1").delete());

  // Direct messages strictly isolated to owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("direct_messages").doc("dm_1").set({
      userId: ALICE_UID,
      botId: "bot_01",
      botName: "Nexus-01",
      role: "user",
      content: "Hello Nexus!",
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("direct_messages").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("direct_messages").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("direct_messages").doc("dm_2").set({
      userId: BOB_UID,
      botId: "bot_01",
      botName: "Nexus-01",
      role: "user",
      content: "Spoof",
      createdAt: now,
    })
  );
});
