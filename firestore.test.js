const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_engineer_1";
const BOB_UID = "bob_operator_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function sampleFeederPayload(uid, created = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    code: "205",
    name: "11 kV सफाळा फिडर (205)",
    feederType: "GAOTHAN",
    conductor: "ACSR Rabbit",
    lengthKm: 6.4,
    loadAmps: 48,
    vcbClosed: true,
    relayFlag: "NORMAL",
    faultSectionIndex: -1,
    sections: [
      {
        name: "विभाग १: उपकेंद्र ते बसस्थानक",
        switchName: "AB-1",
        switchClosed: true,
        poles: 18,
        dtcCount: 2,
        spurName: "शाळा टॅपिंग",
        fpiInstalled: true,
        faultHint: "पिन इन्सुलेटर व जंपर तपासणी",
      },
    ],
    createdAt: created,
    updatedAt: created,
  };
}

function sampleDiscussionPayload(uid, created = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    feederCode: "203",
    category: "FAULT_METHOD",
    title: "AB-2 वर अर्ध-विभाजन करून फॉल्ट शोधणे",
    body: "शेती पंप फिडरवर ट्रिप आल्यास प्रथम मध्यवर्ती AB-2 स्विच उघडून ट्रायल चार्ज घ्यावा.",
    authorLabel: "कनिष्ठ अभियंता",
    resolved: false,
    upvotes: 1,
    createdAt: created,
    updatedAt: created,
  };
}

function sampleFaultLogPayload(uid, created = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    feederCode: "204",
    feederName: "11 kV DFCCIL Express (204)",
    relayType: "EF",
    isolatedSection: "विभाग २: AB-1 ते AB-2",
    faultCause: "पिन इन्सुलेटर पंक्चर (खांब क्र. २४)",
    stepsTaken: 2,
    status: "LOCATED",
    notes: "अर्ध-विभाजन पद्धतीने १५ मिनिटांत शोध लागला.",
    createdAt: created,
    updatedAt: created,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("feeders").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("feeders")
      .doc("feeder_1")
      .set(sampleFeederPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("discussions").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("faultLogs").get()
  );
});

test("Owner can create, list, switch, edit, and delete feeders; ghost fields and cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const feederRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("feeders")
    .doc("feeder_1");

  // Valid create
  await assertSucceeds(feederRef.set(sampleFeederPayload(ALICE_UID)));

  // Owner list & get succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("feeders").get()
  );
  await assertSucceeds(feederRef.get());

  // Valid Action 1: live switching update
  await assertSucceeds(
    feederRef.update({
      vcbClosed: false,
      relayFlag: "EF",
      faultSectionIndex: 0,
      loadAmps: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid Action 2: edit metadata
  await assertSucceeds(
    feederRef.update({
      name: "सरतोडी गावठाण सुधारित",
      lengthKm: 7.2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    feederRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject ghost field injection (Shadow Update Test)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("feeders")
      .doc("feeder_2")
      .set({ ...sampleFeederPayload(ALICE_UID), id: "feeder_2" })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("feeders")
      .doc("feeder_3")
      .set(sampleFeederPayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Cross-user read & write denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("feeders")
      .doc("feeder_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("feeders")
      .doc("feeder_1")
      .update({ vcbClosed: false, updatedAt: new Date(Date.now() - 500) })
  );

  // Owner delete succeeds
  await assertSucceeds(feederRef.delete());
});

test("Owner can create, list, resolve, upvote, and delete discussion notes; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const noteRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("discussions")
    .doc("note_1");

  await assertSucceeds(noteRef.set(sampleDiscussionPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("discussions").get()
  );

  // Action: upvote
  await assertSucceeds(
    noteRef.update({
      upvotes: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action: toggle resolved
  await assertSucceeds(
    noteRef.update({
      resolved: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid enum category
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("discussions")
      .doc("note_bad")
      .set({ ...sampleDiscussionPayload(ALICE_UID), category: "UNKNOWN" })
  );

  // Cross-user list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("discussions").get()
  );

  await assertSucceeds(noteRef.delete());
});

test("FaultLog supports lifecycle updates and enforces terminal RESTORED lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const logRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("faultLogs")
    .doc("log_1");

  // Create with optional notes omitted (null filtered out in Kotlin)
  const payloadWithoutNotes = sampleFaultLogPayload(ALICE_UID);
  delete payloadWithoutNotes.notes;
  await assertSucceeds(logRef.set(payloadWithoutNotes));

  // Transition LOCATED -> RESTORED succeeds
  await assertSucceeds(
    logRef.update({
      status: "RESTORED",
      notes: "पुरवठा पूर्ववत केला.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal State Lock: update after RESTORED must FAIL
  await assertFails(
    logRef.update({
      status: "OPEN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner can still list and delete
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("faultLogs").get()
  );
  await assertSucceeds(logRef.delete());
});
