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
  await assertFails(unauthDb.collection("usernames").doc("alice").get());
  await assertFails(unauthDb.collection("leaderboard").where("publicVisible", "==", true).get());
  await assertFails(unauthDb.collection("posts").where("publicVisible", "==", true).get());
  await assertFails(unauthDb.collection("notices").where("active", "==", true).get());
  await assertFails(unauthDb.collection("config").doc("app").get());
});

test("User profile: created without email PII, supports usernameKey & nameSet, and blocks escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const t = nowPast();

  // Creating user doc WITH email is rejected to protect Gmail privacy
  await assertFails(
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
      level: 0,
      prestige: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Creating user doc WITHOUT email succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice Otaku",
      nameSet: false,
      bio: "Shonen & Seinen fan",
      role: "user",
      banned: false,
      verified: false,
      animeCount: 0,
      episodes: 0,
      reviews: 0,
      level: 0,
      prestige: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Reject cross-user profile read
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Valid bio, usernameKey, nameSet, level 1050, rankVersion=2, and prestige update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Chan",
      usernameKey: "alice_chan",
      nameSet: true,
      bio: "Watched 11,500 anime!",
      animeCount: 11500,
      level: 1050,
      prestige: 1,
      rankVersion: 2,
      lastNotifiedLevel: 1050,
      lastNotifiedRank: "otaku_god",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject level > 1050 or role escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      level: 1051,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Unique username reservations: claim, duplicate rejection, and owner release", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("usernames").doc("levi_ackerman").set({ uid: ALICE_UID }));

  // Bob cannot overwrite, update, or delete Alice's username reservation
  await assertFails(bobDb.collection("usernames").doc("levi_ackerman").set({ uid: BOB_UID }));
  await assertFails(bobDb.collection("usernames").doc("levi_ackerman").update({ uid: BOB_UID }));
  await assertFails(bobDb.collection("usernames").doc("levi_ackerman").delete());

  // Spoofed uid or extra fields rejected
  await assertFails(bobDb.collection("usernames").doc("bob_ok").set({ uid: ALICE_UID }));
  await assertFails(bobDb.collection("usernames").doc("bob_ok").set({ uid: BOB_UID, extra: true }));

  // Alice can delete her own old username when renaming
  await assertSucceeds(aliceDb.collection("usernames").doc("levi_ackerman").delete());
});

test("Watchlist supports ON_HOLD status and non-existent doc get() before create", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const t = nowPast();

  // First-time checks before documents exist must succeed (not throw PERMISSION_DENIED)
  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).collection("watchlist").doc("16498").get());

  // Updating profile photo with compact base64 data URI works, while non-image/oversized fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "রাকিব",
      usernameKey: "রাকিব",
      nameSet: true,
      photoUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      role: "user",
      banned: false,
      verified: false,
      animeCount: 0,
      episodes: 0,
      reviews: 0,
      level: 0,
      prestige: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  const entry = {
    userId: ALICE_UID,
    animeId: 16498,
    title: "Attack on Titan",
    status: "ON_HOLD",
    episodesWatched: 12,
    totalEpisodes: 25,
    score: 9,
    genres: ["Action"],
    publicVisible: true,
    createdAt: t,
    updatedAt: t,
  };
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("16498").set(entry));
  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).collection("watchlist").doc("16498").set(entry));
});

test("Email spoofing blocked; verified admin manages config/app and notices without leaking Gmail", async () => {
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const t = nowPast();

  await assertFails(
    spoofAdminDb.collection("config").doc("app").set({
      latestVersion: "2.0.0",
      notes: "Spoof",
      publishedBy: "AniTrack Admin",
      updatedAt: t,
    })
  );

  await assertFails(
    aliceDb.collection("config").doc("app").set({
      latestVersion: "2.0.0",
      notes: "User hack",
      publishedBy: "AniTrack Admin",
      updatedAt: t,
    })
  );

  await assertSucceeds(
    adminDb.collection("config").doc("app").set({
      latestVersion: "2.2.0",
      notes: "Privacy shield, unique usernames & rank animations!",
      publishedBy: "AniTrack Admin",
      updatedAt: t,
    })
  );

  await assertSucceeds(aliceDb.collection("config").doc("app").get());
  await assertSucceeds(
    adminDb.collection("notices").doc("n1").set({
      title: "Season Launch",
      message: "Welcome to AniTrack!",
      authorEmail: "AniTrack Admin",
      active: true,
      createdAt: t,
    })
  );
  await assertSucceeds(aliceDb.collection("notices").where("active", "==", true).get());
});

test("Leaderboard public profile, favorites, and followers subcollections work safely", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const t = nowPast();

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      usernameKey: "alice",
      nameSet: true,
      bio: "Hello",
      level: 52,
      prestige: 0,
      rankLabel: "Elite Otaku I",
      animeCount: 2500,
      episodes: 1500,
      reviews: 4,
      verified: false,
      publicVisible: true,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).collection("favorites").doc("40").set({
      userId: ALICE_UID,
      charId: 40,
      name: "Monkey D. Luffy",
      animeId: 21,
      animeTitle: "One Piece",
      role: "Main",
      publicVisible: true,
      createdAt: t,
    })
  );

  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).collection("favorites").doc("41").set({
      userId: BOB_UID,
      charId: 41,
      name: "Zoro",
      animeId: 21,
      animeTitle: "One Piece",
      publicVisible: true,
      createdAt: t,
    })
  );

  await assertSucceeds(bobDb.collection("leaderboard").doc(ALICE_UID).collection("favorites").where("publicVisible", "==", true).get());
  await assertSucceeds(
    bobDb.collection("leaderboard").doc(ALICE_UID).collection("followers").doc(BOB_UID).set({
      followerUid: BOB_UID,
      followerName: "Bob",
      followerLevel: 12,
      followerPrestige: 0,
      targetUid: ALICE_UID,
      publicVisible: true,
      createdAt: t,
    })
  );
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).collection("followers").doc("fake_uid").set({
      followerUid: "fake_uid",
      followerName: "Fake",
      followerLevel: 12,
      followerPrestige: 0,
      targetUid: ALICE_UID,
      publicVisible: true,
      createdAt: t,
    })
  );
});

test("Community posts, likes, comments, and admin/author moderation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const t = nowPast();

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      uid: ALICE_UID,
      authorName: "Alice",
      authorLevel: 52,
      authorPrestige: 0,
      authorRankLabel: "Elite Otaku I",
      authorVerified: false,
      type: "review",
      text: "Incredible animation and emotional stakes!",
      animeId: 52991,
      animeTitle: "Frieren: Beyond Journey's End",
      rating: 10,
      likesCount: 0,
      commentsCount: 0,
      publicVisible: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID).set({
      uid: BOB_UID,
      createdAt: t,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c1").set({
      uid: BOB_UID,
      authorName: "Bob",
      authorLevel: 12,
      authorPrestige: 0,
      authorVerified: false,
      text: "Totally agree!",
      publicVisible: true,
      createdAt: t,
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      commentsCount: 1,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 11,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
  await assertSucceeds(adminDb.collection("posts").doc("post_1").delete());
});

test("Structured Story/Sound/Art reviews enforce one-review-per-user-per-anime, spoiler edits, and animeId queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const t = nowPast();
  const reviewId = `r_${ALICE_UID}_52991`;

  // Duplicate/non-canonical ID for structured review is rejected
  await assertFails(
    aliceDb.collection("posts").doc("random_dup_review").set({
      uid: ALICE_UID,
      authorName: "Alice",
      authorLevel: 52,
      authorPrestige: 0,
      authorRankLabel: "Elite Otaku I",
      authorVerified: false,
      type: "review",
      text: "Trying to post a second review with random ID.",
      animeId: 52991,
      animeTitle: "Frieren",
      ratings: { story: 9.5, sound: 9, art: 10 },
      score: 9.5,
      spoiler: false,
      likesCount: 0,
      commentsCount: 0,
      publicVisible: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Too-short review text (< 10 chars) is rejected
  await assertFails(
    aliceDb.collection("posts").doc(reviewId).set({
      uid: ALICE_UID,
      authorName: "Alice",
      authorLevel: 52,
      authorPrestige: 0,
      authorRankLabel: "Elite Otaku I",
      authorVerified: false,
      type: "review",
      text: "Too short",
      animeId: 52991,
      animeTitle: "Frieren",
      ratings: { story: 9.5, sound: 9, art: 10 },
      score: 9.5,
      spoiler: false,
      likesCount: 0,
      commentsCount: 0,
      publicVisible: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Valid structured review at deterministic ID succeeds
  await assertSucceeds(
    aliceDb.collection("posts").doc(reviewId).set({
      uid: ALICE_UID,
      authorName: "Alice",
      authorLevel: 52,
      authorPrestige: 0,
      authorRankLabel: "Elite Otaku I",
      authorVerified: false,
      type: "review",
      text: "Emotional pacing and Evan Call soundtrack are unforgettable.",
      animeId: 52991,
      animeTitle: "Frieren: Beyond Journey's End",
      ratings: { story: 9.5, sound: 9, art: 10 },
      score: 9.5,
      spoiler: false,
      likesCount: 0,
      commentsCount: 0,
      publicVisible: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Author can update ratings, text, spoiler flag, and editedAt
  await assertSucceeds(
    aliceDb.collection("posts").doc(reviewId).update({
      text: "Updated review with spoiler warning for the Aura arc!",
      ratings: { story: 10, sound: 9.5, art: 10 },
      score: 9.8,
      spoiler: true,
      editedAt: new Date(Date.now() - 300),
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Another user cannot edit Alice's review
  await assertFails(
    bobDb.collection("posts").doc(reviewId).update({
      text: "Tampered review text by another user!",
      spoiler: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Single-field animeId query works for signed-in users
  await assertSucceeds(bobDb.collection("posts").where("animeId", "==", 52991).get());
});

test("Profile counters (idx, statusCnt, genreCnt, statsMigrated) and Top 5 favAnime bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const t = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      role: "user",
      banned: false,
      verified: false,
      animeCount: 0,
      episodes: 0,
      reviews: 0,
      level: 1,
      prestige: 0,
      idx: {},
      statusCnt: {},
      genreCnt: {},
      favAnime: [],
      statsMigrated: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      level: 1,
      prestige: 0,
      rankLabel: "NEWBIE I",
      animeCount: 0,
      episodes: 0,
      reviews: 0,
      verified: false,
      statusCnt: {},
      genreCnt: {},
      favAnime: [],
      publicVisible: true,
      updatedAt: t,
    })
  );

  // Valid nested counter update + valid 5-item favAnime list
  const fiveFavs = [1, 2, 3, 4, 5].map((id) => ({
    id,
    title: `Anime ${id}`,
    poster: `https://cdn.myanimelist.net/images/${id}.jpg`,
  }));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      "idx.16498": "c",
      "statusCnt.completed": 1,
      "genreCnt.Action": 1,
      "genreCnt.Slice of Life": 1,
      animeCount: 1,
      episodes: 25,
      favAnime: fiveFavs,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      "statusCnt.completed": 1,
      "genreCnt.Action": 1,
      "genreCnt.Slice of Life": 1,
      animeCount: 1,
      episodes: 25,
      favAnime: fiveFavs,
      updatedAt: new Date(Date.now() - 350),
    })
  );

  // Reject 6th Top 5 anime
  const sixFavs = [...fiveFavs, { id: 6, title: "Too Many", poster: "https://cdn.example.com/6.jpg" }];
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      favAnime: sixFavs,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    aliceDb.collection("leaderboard").doc(ALICE_UID).update({
      favAnime: sixFavs,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject invalid favAnime item (ghost field)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      favAnime: [{ id: 1, title: "Valid", ghost: true }],
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // Cross-user counter/favAnime tamper fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      animeCount: 9999,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      favAnime: [],
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Paginated watchlist queries succeed cleanly
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").where("status", "==", "COMPLETED").limit(24).get()
  );
  await assertSucceeds(
    bobDb.collection("leaderboard").doc(ALICE_UID).collection("watchlist").where("publicVisible", "==", true).limit(24).get()
  );
});

test("Wallpapers: upload pending only, admin approval, scoped reads, download +1, atomic reports", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const t = nowPast();
  const wpId = "wp_gojo_1";

  // Unauthenticated cannot read or list wallpapers
  await assertFails(unauthDb.collection("wallpapers").doc(wpId).get());
  await assertFails(unauthDb.collection("wallpapers").where("status", "==", "approved").get());

  // Alice cannot self-approve on create
  await assertFails(
    aliceDb.collection("wallpapers").doc(wpId).set({
      uploaderUid: ALICE_UID,
      uploaderName: "Alice Otaku",
      uploaderLevel: 12,
      title: "Gojo Infinity",
      animeTitle: "Jujutsu Kaisen",
      category: "Mobile",
      imageUrl: "https://example.com/gojo.jpg",
      status: "approved",
      downloadsCount: 0,
      reportsCount: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Alice cannot upload invalid image URL
  await assertFails(
    aliceDb.collection("wallpapers").doc(wpId).set({
      uploaderUid: ALICE_UID,
      uploaderName: "Alice Otaku",
      uploaderLevel: 12,
      title: "Gojo Infinity",
      animeTitle: "Jujutsu Kaisen",
      category: "Mobile",
      imageUrl: "http://insecure.example.com/gojo.jpg",
      status: "pending",
      downloadsCount: 0,
      reportsCount: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Alice creates valid pending wallpaper (data URI JPEG)
  await assertSucceeds(
    aliceDb.collection("wallpapers").doc(wpId).set({
      uploaderUid: ALICE_UID,
      uploaderName: "Alice Otaku",
      uploaderLevel: 12,
      title: "Gojo Infinity",
      animeTitle: "Jujutsu Kaisen",
      category: "Mobile",
      imageUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2wBD",
      status: "pending",
      downloadsCount: 0,
      reportsCount: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Bob cannot view Alice's pending wallpaper or list pending queue
  await assertFails(bobDb.collection("wallpapers").doc(wpId).get());
  await assertFails(bobDb.collection("wallpapers").where("status", "==", "pending").get());

  // Alice can list her own uploads
  await assertSucceeds(
    aliceDb.collection("wallpapers").where("uploaderUid", "==", ALICE_UID).get()
  );

  // Non-admin Bob cannot approve
  await assertFails(
    bobDb.collection("wallpapers").doc(wpId).update({
      status: "approved",
      reviewedBy: "Bob",
      updatedAt: nowPast(),
    })
  );

  // Admin can list pending and approve
  await assertSucceeds(adminDb.collection("wallpapers").where("status", "==", "pending").get());
  await assertSucceeds(
    adminDb.collection("wallpapers").doc(wpId).update({
      status: "approved",
      reviewedBy: "Admin",
      updatedAt: nowPast(),
    })
  );

  // Now Bob can list approved wallpapers & increment download count by +1
  await assertSucceeds(bobDb.collection("wallpapers").where("status", "==", "approved").get());
  await assertSucceeds(
    bobDb.collection("wallpapers").doc(wpId).update({
      downloadsCount: 1,
      updatedAt: nowPast(),
    })
  );

  // Bob cannot jump download count by +2
  await assertFails(
    bobDb.collection("wallpapers").doc(wpId).update({
      downloadsCount: 3,
      updatedAt: nowPast(),
    })
  );

  // Bob cannot increment reportsCount without writing report doc
  await assertFails(
    bobDb.collection("wallpapers").doc(wpId).update({
      reportsCount: 1,
      updatedAt: nowPast(),
    })
  );

  // Bob atomically reports wallpaper + increments reportsCount
  const batch = bobDb.batch();
  batch.set(bobDb.collection("wallpapers").doc(wpId).collection("reports").doc(BOB_UID), {
    wallpaperId: wpId,
    reporterUid: BOB_UID,
    reporterName: "Bob Viewer",
    reason: "Low Quality / Blurry",
    details: "Blurry crop",
    wallpaperTitle: "Gojo Infinity",
    createdAt: nowPast(),
  });
  batch.update(bobDb.collection("wallpapers").doc(wpId), {
    reportsCount: 1,
    updatedAt: nowPast(),
  });
  await assertSucceeds(batch.commit());

  // Admin can view reports list & dismiss reports
  await assertSucceeds(
    adminDb.collection("wallpapers").doc(wpId).collection("reports").get()
  );
  await assertSucceeds(
    adminDb.collection("wallpapers").doc(wpId).update({
      reportsCount: 0,
      updatedAt: nowPast(),
    })
  );

  // Bob cannot delete Alice's wallpaper; Alice can delete her own
  await assertFails(bobDb.collection("wallpapers").doc(wpId).delete());
  await assertSucceeds(aliceDb.collection("wallpapers").doc(wpId).delete());
});



