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

function validMatchPayload(uid, created) {
  return {
    userId: uid,
    teamAName: "Warriors",
    teamBName: "Kings",
    teamAPlayers: ["Aman", "Raj", "Priya", "Dev", "Kunal", "Sam"],
    teamBPlayers: ["Rohan", "Vikram", "Sid", "Neil", "Arjun", "Kabir"],
    oversPerInnings: 6,
    playersPerTeam: 6,
    wideRuns: 1,
    wideRebowl: true,
    noBallRuns: 1,
    noBallRebowl: true,
    noBallFreeHit: true,
    netHitCountsRuns: true,
    lastManBats: true,
    retireAndReturn: true,
    maxOversPerBowler: 2,
    tossWinner: "A",
    tossChoice: "BAT",
    status: "IN_PROGRESS",
    summaryText: "Warriors 0/0 (0.0)",
    totalBalls: 0,
    createdAt: created,
    updatedAt: created,
  };
}

function validBallPayload(uid, seq, created) {
  return {
    userId: uid,
    seq,
    inningsIndex: 0,
    overIndex: 0,
    ballInOver: 1,
    legal: true,
    strikerId: "p_1",
    nonStrikerId: "p_2",
    bowlerId: "b_1",
    runsBat: 4,
    extraType: "NONE",
    extraRuns: 0,
    netHit: false,
    wicketType: "",
    playerOutId: "",
    fielderId: "",
    nextBatterId: "",
    manualSwapBefore: false,
    deviceId: "dev_alice",
    eventTimestamp: 1700000000,
    createdAt: created,
    updatedAt: created,
  };
}

function validLiveRoomPayload(hostUid, created) {
  return {
    hostUid,
    activeScorerUid: hostUid,
    activeScorerName: "Alice",
    allowCoScoring: false,
    memberUids: [hostUid],
    peers: [{ uid: hostUid, name: "Alice", role: "SCORER" }],
    teamAName: "Warriors",
    teamBName: "Kings",
    teamAPlayers: ["Aman", "Raj"],
    teamBPlayers: ["Rohan", "Vikram"],
    rules: { oversPerInnings: 6, playersPerTeam: 6 },
    tossWinner: "A",
    tossChoice: "BAT",
    matchStatus: "IN_PROGRESS",
    roomStatus: "ACTIVE",
    currentInningsIndex: 0,
    balls: [],
    createdAt: created,
    updatedAt: created,
  };
}

test("Unauthenticated users are denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("matches").get());
  await assertFails(unauthDb.collection("live_rooms").doc("K7F9Q2").get());
  await assertFails(unauthDb.collection("live_rooms").doc("K7F9Q2").set(validLiveRoomPayload(ALICE_UID, now)));
});

test("User profile & matches: owner can CRUD with valid Kotlin-mirrored payloads; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 1000) })
  );

  // Create match (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").set(validMatchPayload(ALICE_UID, created))
  );

  // Ghost field & future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_2").set({
      ...validMatchPayload(ALICE_UID, created),
      id: "match_2",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_3").set(
      validMatchPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Partial update on match
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").update({
      status: "COMPLETED",
      summaryText: "Warriors won by 5 runs",
      totalBalls: 36,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt cannot be overwritten
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List matches
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("matches").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("matches").get());

  // Balls subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1")
      .collection("balls").doc("ball_0").set(validBallPayload(ALICE_UID, 0, created))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").collection("balls").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("matches").doc("match_1").collection("balls").get()
  );
});

test("Live rooms: join by 6-char code, scorer lock enforcement, and filtered list query", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Host creates room K7F9Q2
  await assertSucceeds(
    aliceDb.collection("live_rooms").doc("K7F9Q2").set(validLiveRoomPayload(ALICE_UID, created))
  );

  // Invalid room code rejected
  await assertFails(
    aliceDb.collection("live_rooms").doc("bad").set(validLiveRoomPayload(ALICE_UID, created))
  );

  // Unfiltered list query rejected
  await assertFails(bobDb.collection("live_rooms").get());

  // Bob looks up room by exact 6-char code and joins
  await assertSucceeds(bobDb.collection("live_rooms").doc("K7F9Q2").get());
  await assertSucceeds(
    bobDb.collection("live_rooms").doc("K7F9Q2").update({
      memberUids: [ALICE_UID, BOB_UID],
      peers: [
        { uid: ALICE_UID, name: "Alice", role: "SCORER" },
        { uid: BOB_UID, name: "Bob", role: "CO_SCORER" },
      ],
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob can now list rooms where he is a member
  await assertSucceeds(
    bobDb.collection("live_rooms").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Scorer lock: Bob cannot write balls or claim lock while allowCoScoring is false
  await assertFails(
    bobDb.collection("live_rooms").doc("K7F9Q2").update({
      activeScorerUid: BOB_UID,
      activeScorerName: "Bob",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertFails(
    bobDb.collection("live_rooms").doc("K7F9Q2").update({
      balls: [{ seq: 0, runsBat: 4 }],
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Host enables allowCoScoring
  await assertSucceeds(
    aliceDb.collection("live_rooms").doc("K7F9Q2").update({
      allowCoScoring: true,
      updatedAt: new Date(Date.now() - 1200),
    })
  );

  // Non-member Charlie cannot claim lock even when allowCoScoring is true
  await assertFails(
    charlieDb.collection("live_rooms").doc("K7F9Q2").update({
      activeScorerUid: CHARLIE_UID,
      activeScorerName: "Charlie",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Member Bob claims scorer lock and posts a ball!
  await assertSucceeds(
    bobDb.collection("live_rooms").doc("K7F9Q2").update({
      activeScorerUid: BOB_UID,
      activeScorerName: "Bob",
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertSucceeds(
    bobDb.collection("live_rooms").doc("K7F9Q2").update({
      balls: [{ seq: 0, runsBat: 6 }],
      updatedAt: new Date(Date.now() - 800),
    })
  );
});
