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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "lawlie147@gmail.com";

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

function nowPast() {
  return new Date(Date.now() - 2000);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(unauthDb.collection("reviews").where("publicVisible", "==", true).get());
  await assertFails(unauthDb.collection("notices").where("active", "==", true).get());
  await assertFails(unauthDb.collection("catalog").where("active", "==", true).get());
});

test("User profile: owner create/update works; role escalation and PII cross-read blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const t = nowPast();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice Otaku",
      email: "alice@example.com",
      role: "user",
      banned: false,
      verified: false,
      animeCount: 0,
      episodes: 0,
      reviews: 0,
      level: 1,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Reject self-promotion to admin on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob Hacker",
      email: "bob@example.com",
      role: "admin",
      banned: false,
      verified: false,
      animeCount: 0,
      episodes: 0,
      reviews: 0,
      level: 1,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Reject cross-user PII read
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Valid partial update of stats
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      animeCount: 5,
      episodes: 48,
      level: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject role escalation on update & ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ghostField: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Email spoofing attack: unverified admin email is rejected", async () => {
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const t = nowPast();

  await assertFails(
    spoofAdminDb.collection("notices").doc("notice_1").set({
      title: "Fake Notice",
      message: "Spoofed email",
      authorEmail: ADMIN_EMAIL,
      active: true,
      createdAt: t,
    })
  );
});

test("Verified admin can broadcast notices, manage catalog, promote/ban users, and delete reviews", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const t = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "user",
      banned: false,
      verified: false,
      animeCount: 1,
      episodes: 12,
      reviews: 0,
      level: 5,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Admin can list users and verify Alice
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      verified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can post notice & catalog pick; non-admin cannot
  await assertFails(
    aliceDb.collection("notices").doc("n1").set({
      title: "User Notice",
      message: "Should fail",
      authorEmail: "alice@example.com",
      active: true,
      createdAt: t,
    })
  );
  await assertSucceeds(
    adminDb.collection("notices").doc("n1").set({
      title: "Season Launch",
      message: "Welcome to AniTrack!",
      authorEmail: ADMIN_EMAIL,
      active: true,
      createdAt: t,
    })
  );
  await assertSucceeds(
    adminDb.collection("catalog").doc("pick_1").set({
      animeId: 16498,
      title: "Attack on Titan",
      channelName: "Muse Asia",
      officialUrl: "https://www.youtube.com/@MuseAsia",
      badgeNote: "Official YouTube",
      active: true,
      createdAt: t,
    })
  );

  // Alice can read active notices & catalog using aligned filters; unfiltered fails
  await assertSucceeds(aliceDb.collection("notices").where("active", "==", true).get());
  await assertFails(aliceDb.collection("notices").get());
  await assertSucceeds(aliceDb.collection("catalog").where("active", "==", true).get());
  await assertFails(aliceDb.collection("catalog").get());
});

test("Watchlist subcollection: owner CRUD succeeds, cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const t = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("21").set({
      userId: ALICE_UID,
      animeId: 21,
      title: "One Piece",
      coverUrl: "https://s4.anilist.co/file/anilistcdn/media/anime/cover/medium/bx21-YCDoj1EkAxFn.jpg",
      status: "WATCHING",
      episodesWatched: 120,
      totalEpisodes: 1100,
      score: 9,
      genres: ["Action", "Adventure"],
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("21").update({
      episodesWatched: 121,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchlist").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("21").delete());
});

test("Leaderboard & Reviews: aligned queries succeed, tampered timestamps/ownership fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const t = nowPast();

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      level: 45,
      rankLabel: "Elite III",
      animeCount: 12,
      episodes: 150,
      reviews: 2,
      verified: false,
      publicVisible: true,
      updatedAt: t,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bobDb.collection("leaderboard").doc(BOB_UID).set({
      uid: BOB_UID,
      displayName: "Bob",
      level: 100,
      rankLabel: "Master III",
      animeCount: 20,
      episodes: 300,
      reviews: 5,
      verified: false,
      publicVisible: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(bobDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(bobDb.collection("leaderboard").get());

  // Review create & admin moderation
  await assertSucceeds(
    aliceDb.collection("reviews").doc("rev_1").set({
      uid: ALICE_UID,
      authorName: "Alice",
      authorLevel: 45,
      authorRankLabel: "Elite III",
      authorVerified: false,
      animeId: 16498,
      animeTitle: "Attack on Titan",
      rating: 10,
      body: "Masterpiece storytelling and incredible animation.",
      publicVisible: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(bobDb.collection("reviews").where("publicVisible", "==", true).get());
  await assertFails(bobDb.collection("reviews").doc("rev_1").delete());
  await assertSucceeds(adminDb.collection("reviews").doc("rev_1").delete());
});
