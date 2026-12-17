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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validAccountPayload(uid, now) {
  return {
    userId: uid,
    bankName: "BRAC Bank",
    branch: "Gulshan-1",
    accountType: "DPS",
    nickname: "Future DPS",
    last4Digits: "4821",
    accountHolder: "SELF",
    nomineeName: "Nusrat Jahan",
    interestRate: 8.5,
    startDateMillis: 1700000000000,
    maturityDateMillis: 1850000000000,
    notes: "Monthly DPS",
    sampleAccount: false,
    monthlyInstallment: 10000,
    tenureMonths: 60,
    installmentDay: 10,
    principalAmount: 0,
    autoRenewal: false,
    taxExciseRate: 10,
    pinned: false,
    deleted: false,
    clientUpdatedAt: 1700000001000,
    createdAt: now,
    updatedAt: now,
  };
}

function validTransactionPayload(uid, accountId, now) {
  return {
    userId: uid,
    accountId,
    txType: "DEPOSIT",
    amount: 10000,
    transactionDateMillis: 1700000000000,
    installmentMonthKey: "2026-12",
    notes: "DPS Installment",
    deleted: false,
    clientUpdatedAt: 1700000001000,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write accounts or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1")
      .set(validAccountPayload(ALICE_UID, past))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1")
      .set(validTransactionPayload(ALICE_UID, "acc_1", past))
  );
});

test("Authenticated owner: valid Kotlin account & transaction create, list, update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1")
      .set(validAccountPayload(ALICE_UID, past))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1")
      .update({
        nickname: "Updated DPS",
        pinned: true,
        clientUpdatedAt: 1700000005000,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1")
      .set(validTransactionPayload(ALICE_UID, "acc_1", past))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
});

test("Accepts valid full account numbers (4..32 chars) and rejects invalid numbers, extra @DocumentId id field, future timestamps, and immutable createdAt change", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Full 13-digit & hyphenated account numbers must succeed
  const fullAccPayload = { ...validAccountPayload(ALICE_UID, past), last4Digits: "0101-1210004821" };
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_full1").set(fullAccPayload)
  );

  // Too short (<4 chars) or special characters must be rejected
  const shortAccPayload = { ...validAccountPayload(ALICE_UID, past), last4Digits: "123" };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad_short").set(shortAccPayload)
  );
  const badCharsPayload = { ...validAccountPayload(ALICE_UID, past), last4Digits: "1234!@#$" };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad_chars").set(badCharsPayload)
  );
  const badPinnedPayload = { ...validAccountPayload(ALICE_UID, past), pinned: "yes" };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad_pin").set(badPinnedPayload)
  );

  // Ghost @DocumentId id field must be rejected
  const ghostIdPayload = { ...validAccountPayload(ALICE_UID, past), id: "acc_bad2" };
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad2").set(ghostIdPayload)
  );

  // Future timestamp must be rejected
  const futurePayload = validAccountPayload(ALICE_UID, new Date(Date.now() + 60000));
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_bad3").set(futurePayload)
  );

  // Immutable createdAt mutation must be rejected
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1")
      .set(validAccountPayload(ALICE_UID, past))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1")
      .update({
        createdAt: new Date(Date.now() - 100),
        updatedAt: new Date(Date.now() - 100),
      })
  );
});

test("Cross-user isolation: Bob cannot read or modify Alice's accounts or transactions", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_alice")
      .set(validAccountPayload(ALICE_UID, past));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_alice").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_alice")
      .update({ nickname: "Hijacked" })
  );
});
