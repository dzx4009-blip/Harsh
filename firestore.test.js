const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "doxzdx@gmail.com";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const APP_ID = "app_notes_01";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function makeAppPayload(overrides = {}) {
  const ts = pastDate(10000);
  return {
    name: "Quick Notes",
    packageName: "com.apphub.quicknotes",
    category: "Productivity",
    developer: "AppHub Studio",
    versionName: "1.2.0",
    versionCode: 12,
    sizeMb: 18.5,
    downloadUrl: "https://example.com/apps/quicknotes.apk",
    accentColorHex: "#4F46E5",
    description: "Fast offline-first notes with instant sync.",
    changelog: "Performance improvements.",
    published: true,
    featured: true,
    installCount: 0,
    createdBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function spoofedAdminContext() {
  return testEnv.authenticatedContext("spoof_999", {
    email: ADMIN_EMAIL,
    email_verified: false,
  });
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

test("Unauthenticated visitors can read public catalog only and cannot read private data or write", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("apps").doc(APP_ID).set(makeAppPayload({ published: true }));
    await adminDb.collection("apps").doc("app_draft").set(makeAppPayload({ published: false }));
    await adminDb.collection("config").doc("store").set({
      storeName: "AppHub",
      tagline: "Live Android App Hub",
      supportEmail: "doxzdx@gmail.com",
      maintenanceMode: false,
      allowReviews: true,
      allowDownloads: true,
      updatedAt: pastDate(1000),
      updatedBy: ADMIN_UID,
    });
  });
  const db = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(db.collection("apps").where("published", "==", true).get());
  await assertSucceeds(db.collection("config").doc("store").get());
  await assertSucceeds(db.collection("announcements").where("active", "==", true).get());
  await assertSucceeds(db.collection("reviews").where("hidden", "==", false).get());
  await assertFails(db.collection("apps").doc("app_draft").get());
  await assertFails(db.collection("apps").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").get());
  await assertFails(db.collection("installs").get());
  await assertFails(db.collection("app_requests").get());
  await assertFails(db.collection("apps").doc("app_hack").set(makeAppPayload()));
});

test("Email spoofing attack with email_verified=false is rejected for admin ops", async () => {
  const db = spoofedAdminContext().firestore();
  await assertFails(db.collection("apps").doc(APP_ID).set(makeAppPayload({ createdBy: "spoof_999" })));
  await assertFails(db.collection("users").get());
  await assertFails(
    db.collection("config").doc("store").set({
      storeName: "Hacked",
      tagline: "Spoofed",
      supportEmail: "a@b.com",
      maintenanceMode: true,
      allowReviews: false,
      allowDownloads: false,
      updatedAt: pastDate(1000),
      updatedBy: "spoof_999",
    })
  );
});

test("Admin can publish app, toggle store config, and broadcast announcement", async () => {
  const db = adminContext().firestore();
  await assertSucceeds(db.collection("apps").doc(APP_ID).set(makeAppPayload()));
  await assertSucceeds(
    db.collection("apps").doc(APP_ID).update({
      featured: false,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    db.collection("config").doc("store").set({
      storeName: "AppHub",
      tagline: "Live Android App Hub",
      supportEmail: "doxzdx@gmail.com",
      maintenanceMode: false,
      allowReviews: true,
      allowDownloads: true,
      telegramUrl: "https://t.me/apphub_official",
      websiteUrl: "https://example.com",
      youtubeUrl: "https://youtube.com/@apphub",
      instagramUrl: "",
      updatedAt: pastDate(500),
      updatedBy: ADMIN_UID,
    })
  );
  await assertFails(
    db.collection("config").doc("store").update({
      telegramUrl: "http://insecure.example.com",
      updatedAt: pastDate(400),
      updatedBy: ADMIN_UID,
    })
  );
  await assertSucceeds(
    db.collection("announcements").doc("ann_1").set({
      title: "Launch",
      message: "Marketplace is now live!",
      severity: "success",
      active: true,
      createdBy: ADMIN_UID,
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  // Reject future timestamp
  await assertFails(
    db.collection("apps").doc("app_future").set(
      makeAppPayload({ createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Regular user sees only published apps and cannot publish or delete apps", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("apps").doc(APP_ID).set(makeAppPayload({ published: true }));
    await db.collection("apps").doc("app_draft").set(makeAppPayload({ published: false }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("apps").where("published", "==", true).get());
  await assertFails(aliceDb.collection("apps").get());
  await assertFails(aliceDb.collection("apps").doc("app_draft").get());
  await assertFails(aliceDb.collection("apps").doc("app_new").set(makeAppPayload({ createdBy: ALICE_UID })));
  await assertFails(aliceDb.collection("apps").doc(APP_ID).delete());

  // User can increment installCount by exactly +1 on published app
  await assertSucceeds(
    aliceDb.collection("apps").doc(APP_ID).update({
      installCount: 1,
      updatedAt: pastDate(500),
    })
  );
  // Reject skipping installCount or modifying name
  await assertFails(
    aliceDb.collection("apps").doc(APP_ID).update({
      installCount: 99,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("apps").doc(APP_ID).update({
      name: "Hijacked",
      installCount: 2,
      updatedAt: pastDate(500),
    })
  );
});

test("User profile PII isolation and RBAC protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(10000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "user",
      blocked: false,
      installsTotal: 0,
      createdAt: ts,
      updatedAt: ts,
      lastSeenAt: ts,
    })
  );
  // Self-assigned admin role blocked
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      role: "admin",
      blocked: false,
      installsTotal: 0,
      createdAt: ts,
      updatedAt: ts,
      lastSeenAt: ts,
    })
  );
  // Role escalation on update blocked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(500),
    })
  );
  // Cannot list all users or read Bob's profile
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  // Admin CAN list all users and update block status
  const admDb = adminContext().firestore();
  await assertSucceeds(admDb.collection("users").get());
  await assertSucceeds(
    admDb.collection("users").doc(ALICE_UID).update({
      blocked: true,
      updatedAt: pastDate(500),
    })
  );
});

test("User installed_apps, saved_apps, reviews, installs, and app_requests work with strict ownership", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("apps").doc(APP_ID).set(makeAppPayload());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  // Installed app
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("installed_apps").doc(APP_ID).set({
      appId: APP_ID,
      appName: "Quick Notes",
      packageName: "com.apphub.quicknotes",
      versionName: "1.2.0",
      accentColorHex: "#4F46E5",
      installedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("installed_apps").get()
  );

  // Saved app
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_apps").doc(APP_ID).set({
      appId: APP_ID,
      savedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("saved_apps").doc(APP_ID).delete()
  );

  // Install event telemetry
  await assertSucceeds(
    aliceDb.collection("installs").doc("inst_01").set({
      appId: APP_ID,
      appName: "Quick Notes",
      packageName: "com.apphub.quicknotes",
      versionName: "1.2.0",
      userId: ALICE_UID,
      userDisplayName: "Alice",
      deviceModel: "Pixel 8",
      createdAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("installs").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("installs").get());
  await assertSucceeds(adminContext().firestore().collection("installs").get());

  // Reviews (deterministic doc id {appId}_{uid})
  const revId = `${APP_ID}_${ALICE_UID}`;
  await assertSucceeds(
    aliceDb.collection("reviews").doc(revId).set({
      appId: APP_ID,
      appName: "Quick Notes",
      userId: ALICE_UID,
      authorName: "Alice",
      rating: 5,
      comment: "Really fast and useful!",
      hidden: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("reviews").where("appId", "==", APP_ID).where("hidden", "==", false).get()
  );
  await assertFails(
    bobDb.collection("reviews").doc(revId).update({
      rating: 1,
      updatedAt: pastDate(500),
    })
  );
  // Admin can moderate (hide) review
  await assertSucceeds(
    adminContext().firestore().collection("reviews").doc(revId).update({
      hidden: true,
      updatedAt: pastDate(500),
    })
  );

  // App Request
  await assertSucceeds(
    aliceDb.collection("app_requests").doc("req_01").set({
      userId: ALICE_UID,
      authorName: "Alice",
      title: "Add Calendar App",
      details: "Please publish a clean calendar app soon.",
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("app_requests").doc("req_02").set({
      userId: ALICE_UID,
      authorName: "Alice",
      title: "Self-approve",
      details: "Trying to skip moderation.",
      status: "approved",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminContext().firestore().collection("app_requests").doc("req_01").update({
      status: "approved",
      adminNote: "Scheduled for next release!",
      updatedAt: pastDate(500),
    })
  );
});
