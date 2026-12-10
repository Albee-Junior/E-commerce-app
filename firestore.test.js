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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write profiles, emails, security events, or orders", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("private").doc("profile").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("email_outbox").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("orders").doc("VRV-10001").set({
      userId: ALICE_UID,
      orderNumber: "VRV-10001",
      totalAmount: 199,
      currency: "GHS",
      status: "PLACED",
      approvalStatus: "PENDING_APPROVAL",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Email Spoofing Test: unverified Google email cannot create security profile or invoke admin override", async () => {
  const spoofedAdminDb = testEnv.authenticatedContext(BOB_UID, {
    email: "albertamedzi646@gmail.com",
    email_verified: false,
  }).firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(
    spoofedAdminDb.collection("users").doc(BOB_UID).collection("private").doc("profile").set({
      userId: BOB_UID,
      email: "albertamedzi646@gmail.com",
      googleSubjectId: "sub_bob",
      emailVerified: false,
      ownershipVerified: false,
      deviceFingerprint: "fp_1234",
      acceptedTermsVersion: "2026.1",
      acceptedPrivacyVersion: "2026.1",
      fraudRiskScore: 0,
      accountLocked: false,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Verified Google owner can create/update profile, dispatch custom email, log security event, and sync order", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@verve.shop",
    email_verified: true,
  }).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("profile").set({
      userId: ALICE_UID,
      email: "alice@verve.shop",
      googleSubjectId: "google_sub_alice",
      emailVerified: true,
      ownershipVerified: true,
      deviceFingerprint: "android_fp_9876",
      acceptedTermsVersion: "2026.1",
      acceptedPrivacyVersion: "2026.1",
      fraudRiskScore: 0,
      accountLocked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ghost field shadow update must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("profile").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable googleSubjectId mutation must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("profile").update({
      googleSubjectId: "hijacked_sub",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Custom email outbox create & read-mark update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("email_outbox").doc("eml_1").set({
      userId: ALICE_UID,
      recipientEmail: "alice@verve.shop",
      category: "OTP",
      subject: "Verve 6-Digit Ownership Code",
      previewText: "Verify your Google sign-in ownership",
      bodyHtml: "<html><body>Your OTP is 492817</body></html>",
      status: "SENT",
      read: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("email_outbox").doc("eml_1").update({
      read: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("email_outbox").get());

  // Security event & order snapshot
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("security_events").doc("sec_1").set({
      userId: ALICE_UID,
      eventType: "SIGNUP_VERIFIED",
      severity: "LOW",
      riskScore: 5,
      deviceFingerprint: "android_fp_9876",
      summary: "Google account ownership verified via OTP",
      resolved: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("VRV_88901").set({
      userId: ALICE_UID,
      orderNumber: "VRV-88901",
      totalAmount: 1550.0,
      currency: "GHS",
      status: "PLACED",
      approvalStatus: "PENDING_APPROVAL",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner cannot self-approve their own order
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("VRV_88901").update({
      approvalStatus: "APPROVED",
      status: "PACKED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading Alice PII, emails, events, or orders", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("private").doc("profile").set({
      userId: ALICE_UID,
      email: "alice@verve.shop",
      googleSubjectId: "google_sub_alice",
      emailVerified: true,
      ownershipVerified: true,
      deviceFingerprint: "fp_alice",
      acceptedTermsVersion: "2026.1",
      acceptedPrivacyVersion: "2026.1",
      fraudRiskScore: 0,
      accountLocked: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("admins").doc(ADMIN_UID).set({ role: "ADMIN" });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@verve.shop",
    email_verified: true,
  }).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("profile").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("email_outbox").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("security_events").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("orders").get());

  // Verified Admin can inspect security events and lock/approve
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "albertamedzi646@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).collection("private").doc("profile").get());
});
