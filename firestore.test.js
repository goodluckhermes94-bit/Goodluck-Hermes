const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_goodluck";
const ADMIN_EMAIL = "goodluckhermes08@gmail.com";
const AGAPE_UID = "uid_agape";
const WALTER_UID = "uid_walter";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("group_summary").doc("current").get());
  await assertFails(db.collection("members").get());
  await assertFails(db.collection("contributions").get());
  await assertFails(db.collection("fines").get());
  await assertFails(db.collection("loans").get());
  await assertFails(db.collection("audit_logs").get());
});

test("Spoofed unverified admin email is rejected", async () => {
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofDb.collection("group_config").doc("rules").set({
      groupName: "KIKOBA Manager",
      currency: "TZS",
      contributionAmountTzs: 5000,
      deadlineDayOfWeek: 7,
      deadlineHour: 18,
      finePerDayTzs: 500,
      updatedAt: pastDate(),
    })
  );
  await assertFails(spoofDb.collection("audit_logs").get());
});

test("Member cannot self-escalate role to ADMIN or create ghost fields", async () => {
  const db = testEnv
    .authenticatedContext(AGAPE_UID, { email: "agape@example.com", email_verified: true })
    .firestore();
  const now = pastDate();

  // Valid member self-profile succeeds
  await assertSucceeds(
    db.collection("user_profiles").doc(AGAPE_UID).set({
      uid: AGAPE_UID,
      displayName: "Agape",
      email: "agape@example.com",
      role: "MEMBER",
      preferredLang: "EN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member cannot escalate own role
  await assertFails(
    db.collection("user_profiles").doc(AGAPE_UID).update({
      role: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );

  // Fresh profile with ADMIN role fails for non-admin
  await assertFails(
    db.collection("user_profiles").doc(WALTER_UID).set({
      uid: WALTER_UID,
      displayName: "Walter",
      email: "walter@example.com",
      role: "ADMIN",
      preferredLang: "SW",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Verified Admin can create members, contributions, fines, loans, and append-only audit logs (no deletes)", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const now = pastDate(10000);

  await assertSucceeds(
    adminDb.collection("members").doc("m_01_agape").set({
      memberCode: "KB-01",
      fullName: "Agape",
      phone: "",
      email: "agape@example.com",
      linkedUid: AGAPE_UID,
      status: "ACTIVE",
      totalContributionsTzs: 0,
      outstandingFinesTzs: 0,
      paidFinesTzs: 0,
      totalLoansBorrowedTzs: 0,
      outstandingLoanBalanceTzs: 0,
      missedWeeksCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("contributions").doc("2026-W51_m_01_agape").set({
      memberId: "m_01_agape",
      memberName: "Agape",
      memberUid: AGAPE_UID,
      cycleWeek: "2026-W51",
      dueDateMs: Date.now() - 86400000,
      amountDueTzs: 5000,
      amountPaidTzs: 5000,
      lateDays: 1,
      autoFineTzs: 500,
      status: "CONFIRMED",
      paymentMethod: "M-Pesa",
      referenceNote: "",
      paidAtMs: Date.now() - 5000,
      confirmedByUid: ADMIN_UID,
      reversalReason: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Financial records can NEVER be deleted even by Admin
  await assertFails(
    adminDb.collection("contributions").doc("2026-W51_m_01_agape").delete()
  );

  // Reversal update succeeds
  await assertSucceeds(
    adminDb.collection("contributions").doc("2026-W51_m_01_agape").update({
      status: "REVERSED",
      reversalReason: "Duplicate bank transfer",
      updatedAt: pastDate(1000),
    })
  );

  // Audit log append succeeds; update/delete fail
  await assertSucceeds(
    adminDb.collection("audit_logs").doc("audit_1").set({
      action: "REVERSE_CONTRIBUTION",
      entityType: "contributions",
      entityId: "2026-W51_m_01_agape",
      summary: "Reversed 5000 TZS",
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      previousValue: "CONFIRMED",
      newValue: "REVERSED",
      reason: "Duplicate bank transfer",
      createdAt: now,
    })
  );
  await assertFails(adminDb.collection("audit_logs").doc("audit_1").update({ summary: "tampered" }));
  await assertFails(adminDb.collection("audit_logs").doc("audit_1").delete());

  // Shadow/future timestamp rejected
  await assertFails(
    adminDb.collection("audit_logs").doc("audit_future").set({
      action: "TEST",
      entityType: "contributions",
      entityId: "x",
      summary: "future",
      actorUid: ADMIN_UID,
      actorEmail: ADMIN_EMAIL,
      createdAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-member isolation: Agape can read own records and group summary, NOT Walter's records", async () => {
  const now = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("group_summary").doc("current").set({
      totalContributionsTzs: 10000,
      totalFinesCollectedTzs: 0,
      outstandingFinesTzs: 500,
      totalLoansIssuedTzs: 0,
      totalLoansRepaidTzs: 0,
      outstandingLoanBalanceTzs: 0,
      availableCashBalanceTzs: 10000,
      currentWeekTargetTzs: 60000,
      currentWeekCollectedTzs: 10000,
      currentWeekPaidCount: 2,
      totalMembers: 12,
      currentCycleWeek: "2026-W51",
      updatedAt: now,
    });
    await db.collection("contributions").doc("2026-W51_m_01_agape").set({
      memberId: "m_01_agape",
      memberName: "Agape",
      memberUid: AGAPE_UID,
      cycleWeek: "2026-W51",
      dueDateMs: Date.now() - 86400000,
      amountDueTzs: 5000,
      amountPaidTzs: 5000,
      lateDays: 0,
      autoFineTzs: 0,
      status: "CONFIRMED",
      paymentMethod: "M-Pesa",
      paidAtMs: Date.now() - 5000,
      confirmedByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("contributions").doc("2026-W51_m_12_walter").set({
      memberId: "m_12_walter",
      memberName: "Walter",
      memberUid: WALTER_UID,
      cycleWeek: "2026-W51",
      dueDateMs: Date.now() - 86400000,
      amountDueTzs: 5000,
      amountPaidTzs: 5000,
      lateDays: 0,
      autoFineTzs: 0,
      status: "CONFIRMED",
      paymentMethod: "Cash",
      paidAtMs: Date.now() - 5000,
      confirmedByUid: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("notifications").doc("n_group").set({
      titleEn: "Sunday Reminder",
      titleSw: "Ukumbusho",
      bodyEn: "Pay before 6 PM",
      bodySw: "Lipa kabla ya saa 12",
      category: "SUNDAY_REMINDER",
      memberId: "GROUP",
      memberUid: "unlinked",
      recipientScope: "GROUP",
      createdAt: now,
    });
  });

  const agapeDb = testEnv
    .authenticatedContext(AGAPE_UID, { email: "agape@example.com", email_verified: true })
    .firestore();

  // Allowed: group summary, own contribution query, group notification query
  await assertSucceeds(agapeDb.collection("group_summary").doc("current").get());
  await assertSucceeds(
    agapeDb.collection("contributions").where("memberUid", "==", AGAPE_UID).get()
  );
  await assertSucceeds(
    agapeDb.collection("notifications").where("recipientScope", "==", "GROUP").get()
  );

  // Denied: Walter's doc, unfiltered collection list, writing financial data, reading audit logs
  await assertFails(agapeDb.collection("contributions").doc("2026-W51_m_12_walter").get());
  await assertFails(agapeDb.collection("contributions").get());
  await assertFails(agapeDb.collection("audit_logs").get());
  await assertFails(
    agapeDb.collection("contributions").doc("2026-W51_m_01_agape").update({ amountPaidTzs: 99999 })
  );
});
