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
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeBaseSharedPayload(sender = ALICE_UID, ts = new Date(Date.now() - 10000)) {
  return {
    editionTitle: "Miss France 2027",
    round: "tour1",
    voters: ["CEDRIC", "LEANE", "ALICE"],
    adminVoter: "CEDRIC",
    candidates: [
      { id: 1, region: "Miss Alsace", name: "Chiara Blazevic", age: "24 ans", height: "1,76 m", photo: "" },
      { id: 2, region: "Miss Aquitaine", name: "Solène Videau", age: "22 ans", height: "1,74 m", photo: "" },
    ],
    voterProfiles: {
      CEDRIC: { bio: "Président du jury familial" },
    },
    scores: { tour1: { CEDRIC: { "1": 8.5 } }, tour2: {}, tour3: {} },
    qualifiers: { tour1: { CEDRIC: [1, 2] }, tour2: {}, tour3: {} },
    validated: { tour1: { CEDRIC: false }, tour2: {}, tour3: {} },
    officialTvResults: { tour1: [], tour2: [], podium: [] },
    top15Ids: [],
    top5Ids: [],
    podium: {},
    reactions: {},
    lastSender: sender,
    createdAt: ts,
    updatedAt: ts,
  };
}

function makeEveningPayload(sender = ALICE_UID, ts = new Date(Date.now() - 10000)) {
  return {
    ...makeBaseSharedPayload(sender, ts),
    activeVoter: "CEDRIC",
    soundEnabled: true,
    darkMode: true,
  };
}

function makeSalonPayload(hostId = ALICE_UID, members = [ALICE_UID], ts = new Date(Date.now() - 10000)) {
  return {
    ...makeBaseSharedPayload(hostId, ts),
    hostId,
    memberUids: members,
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

test("Unauthenticated user cannot read or write evenings or salons", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("evenings").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("evenings").doc("current").set(makeEveningPayload()));
  await assertFails(unauthDb.collection("salons").doc("A7K2").get());
  await assertFails(unauthDb.collection("salons").doc("A7K2").set(makeSalonPayload()));
});

test("Owner can create, partial update, and list their personal evening state", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("evenings").doc("current");

  await assertSucceeds(docRef.set(makeEveningPayload()));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("evenings").get());

  await assertSucceeds(
    docRef.update({
      round: "tour2",
      top15Ids: [1, 2],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt tamper
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    docRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access to private evening state is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(BOB_UID).collection("evenings").doc("current").set(makeEveningPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("evenings").doc("current").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("evenings").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("evenings").doc("current").update({
      editionTitle: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Salon creation, joining, member sync, and security boundaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const salonRefAlice = aliceDb.collection("salons").doc("A7K2");
  await assertSucceeds(salonRefAlice.set(makeSalonPayload(ALICE_UID, [ALICE_UID])));

  // Invalid room code rejected
  await assertFails(aliceDb.collection("salons").doc("ab").set(makeSalonPayload()));

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("salons").doc("B8M3").set(makeSalonPayload(ALICE_UID, [ALICE_UID], new Date(Date.now() + 60000)))
  );

  // Filtered list query by memberUids succeeds; unfiltered list fails
  await assertSucceeds(aliceDb.collection("salons").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(aliceDb.collection("salons").get());

  // Non-member Bob cannot mutate scores before joining
  await assertFails(
    bobDb.collection("salons").doc("A7K2").update({
      editionTitle: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob joins by appending himself to memberUids
  await assertSucceeds(
    bobDb.collection("salons").doc("A7K2").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Non-member Charlie cannot remove Alice when joining
  await assertFails(
    charlieDb.collection("salons").doc("A7K2").update({
      memberUids: [CHARLIE_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Joined member Bob can update votes/round
  await assertSucceeds(
    bobDb.collection("salons").doc("A7K2").update({
      round: "tour2",
      lastSender: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-host Bob cannot delete salon; host Alice can
  await assertFails(bobDb.collection("salons").doc("A7K2").delete());
  await assertSucceeds(salonRefAlice.delete());
});
