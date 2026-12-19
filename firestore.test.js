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
const ADMIN_EMAIL = "hasnainrazaofficial08@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
}

function makeProfile(uid, username, displayName, overrides = {}) {
  const ts = nowMinus(2000);
  return {
    uid,
    username,
    displayName,
    bio: "Short video creator on Hik Hot",
    avatarKey: "neon",
    verified: false,
    suspended: false,
    sensitiveContentPref: "blur",
    followersCount: 0,
    followingCount: 0,
    likesCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeVideo(creatorId, overrides = {}) {
  const ts = nowMinus(2000);
  return {
    creatorId,
    creatorUsername: "alice_creates",
    creatorDisplayName: "Alice",
    creatorAvatarKey: "neon",
    caption: "Midnight rain choreography in Tokyo #dance #neon",
    hashtags: ["dance", "neon"],
    category: "Dance",
    visibility: "public",
    mimeType: "video/mp4",
    posterKey: "neon",
    audioTitle: "Original Sound - Hik Hot",
    durationSec: 28,
    fileSizeMb: 18.5,
    sensitive: false,
    status: "active",
    likesCount: 0,
    commentsCount: 0,
    sharesCount: 0,
    viewsCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("videos").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(makeProfile(ALICE_UID, "alice", "Alice")));
  await assertFails(unauth.collection("settings").doc("platform").get());
});

test("User profile isolation, self-escalation prevention, and PII protection", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set(makeProfile(ALICE_UID, "alice_x", "Alice"))
  );

  // Cannot self-verify or self-suspend
  await assertFails(
    bob.collection("users").doc(BOB_UID).set(makeProfile(BOB_UID, "bob_x", "Bob", { verified: true }))
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({ verified: true, updatedAt: nowMinus(500) })
  );

  // Private PII doc is owner/admin only
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("private").doc("info").set({
      uid: ALICE_UID,
      email: "alice@example.com",
      emailVerified: true,
      blockedUserIds: [],
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("private").doc("info").get()
  );

  // Filtered public creator list succeeds; unfiltered list fails
  await assertSucceeds(alice.collection("users").where("suspended", "==", false).get());
  await assertFails(bob.collection("users").get());
});

test("Video upload validation, private access control, likes, and comments", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Public video create succeeds
  await assertSucceeds(alice.collection("videos").doc("vid_pub").set(makeVideo(ALICE_UID)));

  // Reject invalid MIME type
  await assertFails(
    alice.collection("videos").doc("vid_bad").set(makeVideo(ALICE_UID, { mimeType: "application/x-msdownload" }))
  );

  // Reject @DocumentId "id" key inside payload
  await assertFails(
    alice.collection("videos").doc("vid_id").set({ id: "vid_id", ...makeVideo(ALICE_UID) })
  );

  // Private video cannot be read by other users
  await assertSucceeds(
    alice.collection("videos").doc("vid_priv").set(makeVideo(ALICE_UID, { visibility: "private" }))
  );
  await assertSucceeds(alice.collection("videos").doc("vid_priv").get());
  await assertFails(bob.collection("videos").doc("vid_priv").get());

  // Filtered public feed query succeeds; unfiltered query fails
  await assertSucceeds(bob.collection("videos").where("visibility", "==", "public").get());
  await assertFails(bob.collection("videos").get());

  // Bob can like & comment on Alice's public video
  await assertSucceeds(
    bob.collection("videos").doc("vid_pub").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      videoId: "vid_pub",
      createdAt: nowMinus(500),
    })
  );
  await assertSucceeds(
    bob.collection("videos").doc("vid_pub").update({ likesCount: 1, updatedAt: nowMinus(500) })
  );
  await assertSucceeds(
    bob.collection("videos").doc("vid_pub").collection("comments").doc("c_1").set({
      videoId: "vid_pub",
      videoVisibility: "public",
      videoCreatorId: ALICE_UID,
      authorId: BOB_UID,
      authorUsername: "bob_x",
      authorDisplayName: "Bob",
      text: "Amazing transitions!",
      createdAt: nowMinus(500),
    })
  );
  await assertSucceeds(
    bob.collection("videos").doc("vid_pub").collection("comments").where("videoVisibility", "==", "public").get()
  );
  await assertFails(
    bob.collection("videos").doc("vid_priv").delete()
  );
});

test("Email spoofing fails admin check; verified admin can moderate and configure settings", async () => {
  const spoofedAdmin = testEnv
    .authenticatedContext(BOB_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const realAdmin = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(alice.collection("videos").doc("vid_1").set(makeVideo(ALICE_UID)));

  // Spoofed unverified email cannot write platform settings or moderate
  await assertFails(
    spoofedAdmin.collection("settings").doc("platform").set({
      maxFileSizeMb: 200,
      maxDurationSec: 180,
      allowedFormats: ["mp4", "webm", "mov"],
      rateLimitPerHour: 20,
      requireReviewForSensitive: true,
      updatedBy: BOB_UID,
      updatedAt: nowMinus(500),
    })
  );

  // Verified admin can configure settings
  await assertSucceeds(
    realAdmin.collection("settings").doc("platform").set({
      maxFileSizeMb: 200,
      maxDurationSec: 180,
      allowedFormats: ["mp4", "webm", "mov"],
      rateLimitPerHour: 20,
      requireReviewForSensitive: true,
      updatedBy: ADMIN_UID,
      updatedAt: nowMinus(500),
    })
  );

  // Alice reports a video
  await assertSucceeds(
    alice.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetType: "video",
      targetId: "vid_1",
      targetCreatorId: ALICE_UID,
      reason: "spam_or_bot",
      details: "Suspected automated upload",
      status: "pending",
      createdAt: nowMinus(500),
      updatedAt: nowMinus(500),
    })
  );

  // Alice cannot update report status
  await assertFails(
    alice.collection("reports").doc("rep_1").update({
      status: "dismissed",
      updatedAt: nowMinus(100),
    })
  );

  // Admin can resolve report and create immutable audit record
  await assertSucceeds(
    realAdmin.collection("reports").doc("rep_1").update({
      status: "resolved_removed",
      resolutionNote: "Removed after review",
      reviewedBy: ADMIN_UID,
      updatedAt: nowMinus(100),
    })
  );
  await assertSucceeds(
    realAdmin.collection("moderation_records").doc("mod_1").set({
      actorId: ADMIN_UID,
      actorRole: "admin",
      targetUserId: ALICE_UID,
      targetVideoId: "vid_1",
      actionType: "video_removed",
      reason: "Confirmed spam policy violation",
      createdAt: nowMinus(100),
    })
  );
  // Audit log is immutable
  await assertFails(realAdmin.collection("moderation_records").doc("mod_1").delete());
});

test("First five accounts claim blue tick verified; sixth account is rejected", async () => {
  const uids = ["u_1", "u_2", "u_3", "u_4", "u_5"];
  const claimed = [];
  for (const uid of uids) {
    claimed.push(uid);
    const db = testEnv.authenticatedContext(uid).firestore();
    const batch = db.batch();
    batch.set(db.collection("settings").doc("early_verified"), {
      verifiedUserIds: [...claimed],
      updatedAt: nowMinus(500),
    });
    batch.set(
      db.collection("users").doc(uid),
      makeProfile(uid, `creator_${uid}`, `Creator ${uid}`, { verified: true })
    );
    await assertSucceeds(batch.commit());
  }

  // Sixth user cannot add themselves to early_verified or self-verify
  const u6 = testEnv.authenticatedContext("u_6").firestore();
  await assertFails(
    u6.collection("settings").doc("early_verified").update({
      verifiedUserIds: [...claimed, "u_6"],
      updatedAt: nowMinus(500),
    })
  );
  await assertFails(
    u6.collection("users").doc("u_6").set(
      makeProfile("u_6", "creator_6", "Creator Six", { verified: true })
    )
  );
  // Sixth user can still register as unverified
  await assertSucceeds(
    u6.collection("users").doc("u_6").set(
      makeProfile("u_6", "creator_6", "Creator Six", { verified: false })
    )
  );
});

test("Live showcase comment threads accept public comments and enforce authorship", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("showcase_comments").doc("showcase_neon_dance").collection("comments").doc("sc_1").set({
      videoId: "showcase_neon_dance",
      videoVisibility: "public",
      videoCreatorId: "hikhot_editorial_1",
      authorId: ALICE_UID,
      authorUsername: "alice_x",
      authorDisplayName: "Alice",
      authorAvatarKey: "neon",
      authorVerified: true,
      text: "This cinematography is unreal!",
      createdAt: nowMinus(500),
    })
  );

  // Filtered public list succeeds
  await assertSucceeds(
    bob.collection("showcase_comments").doc("showcase_neon_dance")
      .collection("comments").where("videoVisibility", "==", "public").get()
  );

  // Bob cannot delete Alice's comment
  await assertFails(
    bob.collection("showcase_comments").doc("showcase_neon_dance")
      .collection("comments").doc("sc_1").delete()
  );

  // Alice can delete her own comment
  await assertSucceeds(
    alice.collection("showcase_comments").doc("showcase_neon_dance")
      .collection("comments").doc("sc_1").delete()
  );
});
