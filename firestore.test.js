const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_EMAIL = "ha2420331@gmail.com";
const OWNER_UID = "owner_uid_1";
const MOD_EMAIL = "mod@example.com";
const MOD_UID = "mod_uid_1";
const ADMIN_EMAIL = "admin@example.com";
const ADMIN_UID = "admin_uid_1";
const USER_UID = "user_uid_1";
const BLOCKED_UID = "blocked_uid_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 2000) {
  return new Date(Date.now() - ms);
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedStaff() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("staff").doc(MOD_EMAIL).set({
      email: MOD_EMAIL,
      role: "moderator",
      active: true,
      canEditContent: true,
      canModerate: true,
      canPublish: false,
      canDelete: false,
      canManageUsers: false,
      canManageAds: false,
      addedBy: OWNER_EMAIL,
      addedAt: nowMinus(10000),
      updatedAt: nowMinus(10000),
    });
    await db.collection("staff").doc(ADMIN_EMAIL).set({
      email: ADMIN_EMAIL,
      role: "admin",
      active: true,
      canEditContent: true,
      canModerate: true,
      canPublish: true,
      canDelete: true,
      canManageUsers: true,
      canManageAds: true,
      addedBy: OWNER_EMAIL,
      addedAt: nowMinus(10000),
      updatedAt: nowMinus(10000),
    });
    await db.collection("users").doc(BLOCKED_UID).set({
      userId: BLOCKED_UID,
      email: "blocked@example.com",
      displayName: "Blocked User",
      blocked: true,
      createdAt: nowMinus(10000),
      updatedAt: nowMinus(10000),
    });
  });
}

test("Owner (verified email) can manage staff and global settings", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    ownerDb.collection("staff").doc("newmod@example.com").set({
      email: "newmod@example.com",
      role: "moderator",
      active: true,
      canEditContent: true,
      canModerate: true,
      canPublish: false,
      canDelete: false,
      canManageUsers: false,
      canManageAds: false,
      addedBy: OWNER_EMAIL,
      addedAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );

  await assertSucceeds(
    ownerDb.collection("settings").doc("public").set({
      appName: "Hossain Sobuj",
      defaultTheme: "green",
      commentsEnabled: true,
      approvalBeforePublish: true,
      adsEnabled: true,
      maintenanceMode: false,
      spamKeywords: "spam,scam",
      updatedAt: nowMinus(),
    })
  );
});

test("Email spoofing attack with unverified owner email is denied", async () => {
  const spoofDb = testEnv
    .authenticatedContext("evil_uid", { email: OWNER_EMAIL, email_verified: false })
    .firestore();

  await assertFails(
    spoofDb.collection("settings").doc("public").set({
      appName: "Hacked",
      defaultTheme: "red",
      commentsEnabled: false,
      approvalBeforePublish: false,
      adsEnabled: false,
      maintenanceMode: true,
      updatedAt: nowMinus(),
    })
  );
});

test("User self-promotion & blocked flag tampering attacks are denied", async () => {
  const userDb = testEnv
    .authenticatedContext(USER_UID, { email: "user@example.com", email_verified: true })
    .firestore();

  // Valid profile create succeeds
  await assertSucceeds(
    userDb.collection("users").doc(USER_UID).set({
      userId: USER_UID,
      email: "user@example.com",
      displayName: "Regular User",
      blocked: false,
      createdAt: nowMinus(5000),
      updatedAt: nowMinus(5000),
    })
  );

  // Self-assigning role or ghost field fails
  await assertFails(
    userDb.collection("users").doc("user_2").set({
      userId: "user_2",
      email: "user@example.com",
      displayName: "Hacker",
      blocked: false,
      role: "owner",
      createdAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );

  // Writing own staff doc fails
  await assertFails(
    userDb.collection("staff").doc("user@example.com").set({
      email: "user@example.com",
      role: "admin",
      active: true,
      addedBy: "user@example.com",
      addedAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );

  // Modifying blocked flag fails
  await assertFails(
    userDb.collection("users").doc(USER_UID).update({
      blocked: true,
      updatedAt: nowMinus(),
    })
  );
});

test("Moderator can draft & moderate, cannot publish, delete, or edit settings", async () => {
  await seedStaff();
  const modDb = testEnv
    .authenticatedContext(MOD_UID, { email: MOD_EMAIL, email_verified: true })
    .firestore();

  // Draft allowed
  await assertSucceeds(
    modDb.collection("chapters").doc("ch_draft").set({
      sectionId: "learning",
      subsectionId: "bangla",
      title: "বাংলা ব্যাকরণ",
      markdownBody: "# অধ্যায় ১",
      tags: ["grammar"],
      order: 1,
      published: false,
      createdAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );

  // Direct publish denied
  await assertFails(
    modDb.collection("chapters").doc("ch_pub").set({
      sectionId: "learning",
      subsectionId: "bangla",
      title: "Published Attack",
      order: 2,
      published: true,
      createdAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );

  // Delete denied
  await assertFails(modDb.collection("chapters").doc("ch_draft").delete());

  // Settings denied
  await assertFails(
    modDb.collection("settings").doc("public").set({
      appName: "Hijacked",
      defaultTheme: "blue",
      commentsEnabled: true,
      approvalBeforePublish: true,
      adsEnabled: true,
      maintenanceMode: false,
      updatedAt: nowMinus(),
    })
  );
});

test("Admin can publish and delete content, cannot manage staff or settings", async () => {
  await seedStaff();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    adminDb.collection("jobs").doc("job_1").set({
      title: "Assistant Teacher",
      organization: "Primary Directorate",
      category: "teacher",
      deadline: "2027-01-31",
      salary: "Scale 13",
      published: true,
      createdAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );
  await assertSucceeds(adminDb.collection("jobs").doc("job_1").delete());

  await assertFails(
    adminDb.collection("staff").doc("hacker@example.com").set({
      email: "hacker@example.com",
      role: "admin",
      active: true,
      addedBy: ADMIN_EMAIL,
      addedAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );
});

test("Public queries require published==true filter; unfiltered list fails", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("jobs").doc("j_pub").set({
      title: "Public Job",
      organization: "Bank",
      category: "bank",
      deadline: "2027-02-01",
      published: true,
      createdAt: nowMinus(5000),
      updatedAt: nowMinus(5000),
    });
    await db.collection("jobs").doc("j_draft").set({
      title: "Draft Job",
      organization: "Bank",
      category: "bank",
      deadline: "2027-02-01",
      published: false,
      createdAt: nowMinus(5000),
      updatedAt: nowMinus(5000),
    });
  });

  const visitorDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(visitorDb.collection("jobs").where("published", "==", true).get());
  await assertFails(visitorDb.collection("jobs").get());
});

test("Blocked user cannot comment or report; normal user gets deterministic id", async () => {
  await seedStaff();
  const blockedDb = testEnv
    .authenticatedContext(BLOCKED_UID, { email: "blocked@example.com", email_verified: true })
    .firestore();

  await assertFails(
    blockedDb.collection("comments").doc(`${BLOCKED_UID}_ch1`).set({
      userId: BLOCKED_UID,
      authorName: "Blocked",
      itemId: "ch1",
      itemType: "chapter",
      body: "Spam link",
      status: "pending",
      createdAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );

  const userDb = testEnv
    .authenticatedContext(USER_UID, { email: "user@example.com", email_verified: true })
    .firestore();

  await assertSucceeds(
    userDb.collection("comments").doc(`${USER_UID}_ch1`).set({
      userId: USER_UID,
      authorName: "Good User",
      itemId: "ch1",
      itemType: "chapter",
      body: "খুব উপকারী পোস্ট!",
      status: "pending",
      createdAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );

  // Wrong doc ID rejected
  await assertFails(
    userDb.collection("comments").doc("random_id").set({
      userId: USER_UID,
      authorName: "Good User",
      itemId: "ch1",
      itemType: "chapter",
      body: "Bypass attempt",
      status: "pending",
      createdAt: nowMinus(),
      updatedAt: nowMinus(),
    })
  );
});

test("Stats counters allow only +1 increment", async () => {
  const userDb = testEnv
    .authenticatedContext(USER_UID, { email: "user@example.com", email_verified: true })
    .firestore();

  await assertSucceeds(
    userDb.collection("stats").doc("ch1").set({
      views: 1,
      downloads: 0,
      clicks: 0,
      copies: 0,
      updatedAt: nowMinus(5000),
    })
  );
  await assertSucceeds(
    userDb.collection("stats").doc("ch1").update({
      views: 2,
      downloads: 0,
      clicks: 0,
      copies: 0,
      updatedAt: nowMinus(1000),
    })
  );
  // Jump by +50 rejected
  await assertFails(
    userDb.collection("stats").doc("ch1").update({
      views: 52,
      downloads: 0,
      clicks: 0,
      copies: 0,
      updatedAt: nowMinus(),
    })
  );
});

test("Daily stats shards allow signed-in get & +1 increment, deny non-staff list & jumps", async () => {
  await seedStaff();
  const userDb = testEnv
    .authenticatedContext(USER_UID, { email: "user@example.com", email_verified: true })
    .firestore();
  const shardRef = userDb
    .collection("statsDaily")
    .doc("2026-12-20")
    .collection("shards")
    .doc("3");

  // Regular signed-in user can check existence of a single shard before incrementing
  await assertSucceeds(shardRef.get());
  await assertSucceeds(
    shardRef.set({
      views: 1,
      downloads: 0,
      clicks: 0,
      copies: 0,
      updatedAt: nowMinus(5000),
    })
  );
  await assertSucceeds(
    shardRef.update({
      views: 2,
      downloads: 0,
      clicks: 0,
      copies: 0,
      updatedAt: nowMinus(1000),
    })
  );
  // Jump rejected
  await assertFails(
    shardRef.update({
      views: 10,
      downloads: 0,
      clicks: 0,
      copies: 0,
      updatedAt: nowMinus(),
    })
  );
  // Regular user cannot list all shards
  await assertFails(
    userDb.collection("statsDaily").doc("2026-12-20").collection("shards").get()
  );
  // Staff can list shards
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    adminDb.collection("statsDaily").doc("2026-12-20").collection("shards").get()
  );
});

test("Moderator can approve comment with official reply; future timestamp rejected", async () => {
  await seedStaff();
  const userDb = testEnv
    .authenticatedContext(USER_UID, { email: "user@example.com", email_verified: true })
    .firestore();
  const commentRef = userDb.collection("comments").doc(`${USER_UID}_job1`);
  await assertSucceeds(
    commentRef.set({
      userId: USER_UID,
      authorName: "Learner",
      itemId: "job1",
      itemType: "job",
      body: "শেষ তারিখ কবে?",
      status: "pending",
      createdAt: nowMinus(5000),
      updatedAt: nowMinus(5000),
    })
  );

  // Moderator approves with replyBody & replyByRole
  const modDb = testEnv
    .authenticatedContext(MOD_UID, { email: MOD_EMAIL, email_verified: true })
    .firestore();
  await assertSucceeds(
    modDb.collection("comments").doc(`${USER_UID}_job1`).update({
      status: "approved",
      replyBody: "৩১ জানুয়ারি ২০২৭ পর্যন্ত।",
      replyByRole: "মডারেটর",
      updatedAt: nowMinus(1000),
    })
  );

  // Public filtered query sees approved comment
  const visitorDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(
    visitorDb.collection("comments").where("status", "==", "approved").where("itemId", "==", "job1").get()
  );

  // Future timestamp attack rejected
  await assertFails(
    userDb.collection("comments").doc(`${USER_UID}_job2`).set({
      userId: USER_UID,
      authorName: "Learner",
      itemId: "job2",
      itemType: "job",
      body: "Time travel",
      status: "pending",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

