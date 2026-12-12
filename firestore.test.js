const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";
const CONV_ID = `${ALICE_UID}_${BOB_UID}`;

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

test("Unauthenticated users cannot read or write chat collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("chat_users").get());
  await assertFails(unauthDb.collection("conversations").get());
  await assertFails(
    unauthDb.collection("chat_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("ChatUser: owner can create and update public profile; cross-user update and ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("chat_users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Sharma",
      photoUrl: "https://example.com/alice.jpg",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chat_users").doc(ALICE_UID).update({
      displayName: "Alice S.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user update denied
  await assertFails(
    bobDb.collection("chat_users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field denied
  await assertFails(
    bobDb.collection("chat_users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      isAdmin: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Future timestamp denied
  await assertFails(
    bobDb.collection("chat_users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Conversations & messages: participants can chat; outsiders and unfiltered queries fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Alice starts conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).set({
      participantUids: [ALICE_UID, BOB_UID],
      participantNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      lastMessageText: "Namaste Bob!",
      lastSenderId: ALICE_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Alice sends a message
  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .doc(CONV_ID)
      .collection("messages")
      .doc("msg_1")
      .set({
        senderId: ALICE_UID,
        senderName: "Alice",
        text: "Namaste Bob!",
        participantUids: [ALICE_UID, BOB_UID],
        createdAt: past,
      })
  );

  // Filtered Kotlin-aligned queries succeed for Alice & Bob
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(CONV_ID)
      .collection("messages")
      .where("participantUids", "array-contains", BOB_UID)
      .get()
  );

  // Unfiltered query denied
  await assertFails(aliceDb.collection("conversations").get());

  // Bob replies and updates conversation summary
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(CONV_ID)
      .collection("messages")
      .doc("msg_2")
      .set({
        senderId: BOB_UID,
        senderName: "Bob",
        text: "Hi Alice! Kaise ho?",
        participantUids: [ALICE_UID, BOB_UID],
        createdAt: new Date(Date.now() - 1000),
      })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(CONV_ID).update({
      lastMessageText: "Hi Alice! Kaise ho?",
      lastSenderId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Outsider Charlie cannot read conversation or messages
  await assertFails(charlieDb.collection("conversations").doc(CONV_ID).get());
  await assertFails(
    charlieDb
      .collection("conversations")
      .doc(CONV_ID)
      .collection("messages")
      .doc("msg_1")
      .get()
  );
  await assertFails(
    charlieDb
      .collection("conversations")
      .doc(CONV_ID)
      .collection("messages")
      .get()
  );

  // Sender spoofing denied
  await assertFails(
    bobDb
      .collection("conversations")
      .doc(CONV_ID)
      .collection("messages")
      .doc("msg_spoof")
      .set({
        senderId: ALICE_UID,
        senderName: "Alice",
        text: "Spoofed!",
        participantUids: [ALICE_UID, BOB_UID],
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Sender can delete own message; non-sender cannot
  await assertFails(
    bobDb
      .collection("conversations")
      .doc(CONV_ID)
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
  await assertSucceeds(
    aliceDb
      .collection("conversations")
      .doc(CONV_ID)
      .collection("messages")
      .doc("msg_1")
      .delete()
  );
});
