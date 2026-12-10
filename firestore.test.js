const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";
const FIXED_DOC_ID = "MesserHisab_Backup_December_2026";
const FIXED_FILE_NAME = "MesserHisab_Backup_December_2026.json";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function buildValidBackupData(uid, nowDate = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    fileName: FIXED_FILE_NAME,
    appVersion: "1.1",
    schemaVersion: 1,
    memberCount: 6,
    periodCount: 1,
    expenseCount: 21,
    mealEntryCount: 18,
    backupPayload: {
      app: "MesserHisab",
      schemaVersion: 1,
      exportedAt: Date.now(),
      teamMembers: [
        { id: 1, name: "Suraj", initialBalance: "0", isActive: true },
      ],
      mealPeriods: [
        {
          id: 1,
          periodName: "December 2026",
          startDate: 1796083200000,
          endDate: 1798675200000,
        },
      ],
      marketExpenses: [],
      mealEntries: [],
      mealParticipants: [],
      exportedPdfs: [],
      periodSummaries: [
        {
          periodId: 1,
          periodName: "December 2026",
          totalMembers: 6,
          totalMeals: 49,
          totalExpense: "1787.00",
          mealRate: "36.47",
        },
      ],
    },
    createdAt: nowDate,
    updatedAt: nowDate,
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

test("Unauthenticated user: cannot read, list, or write web backups", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const docRef = unauthDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("web_backups")
    .doc(FIXED_DOC_ID);

  await assertFails(docRef.get());
  await assertFails(docRef.set(buildValidBackupData(ALICE_UID)));
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("web_backups").get()
  );
});

test("Authenticated owner: valid Kotlin create & replace update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("web_backups")
    .doc(FIXED_DOC_ID);
  const createdDate = new Date(Date.now() - 10000);

  await assertSucceeds(docRef.set(buildValidBackupData(ALICE_UID, createdDate)));
  await assertSucceeds(docRef.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("web_backups").get()
  );

  // Replace existing document via partial update (preserving userId and createdAt)
  await assertSucceeds(
    docRef.update({
      fileName: FIXED_FILE_NAME,
      appVersion: "1.1",
      schemaVersion: 1,
      memberCount: 7,
      periodCount: 2,
      expenseCount: 25,
      mealEntryCount: 20,
      backupPayload: {
        app: "MesserHisab",
        schemaVersion: 1,
        exportedAt: Date.now(),
        teamMembers: [],
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Enforces single fixed backup document ID and filename", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const wrongIdRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("web_backups")
    .doc("another_backup_id");
  await assertFails(wrongIdRef.set(buildValidBackupData(ALICE_UID)));

  const fixedRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("web_backups")
    .doc(FIXED_DOC_ID);
  await assertFails(
    fixedRef.set({
      ...buildValidBackupData(ALICE_UID),
      fileName: "Different_File.json",
    })
  );
});

test("Cross-user isolation: another user cannot read, list, update, or delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDocRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("web_backups")
    .doc(FIXED_DOC_ID);

  await assertSucceeds(aliceDocRef.set(buildValidBackupData(ALICE_UID)));

  const bobTryingAliceRef = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("web_backups")
    .doc(FIXED_DOC_ID);

  await assertFails(bobTryingAliceRef.get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("web_backups").get()
  );
  await assertFails(bobTryingAliceRef.set(buildValidBackupData(BOB_UID)));
  await assertFails(bobTryingAliceRef.update({ memberCount: 99 }));
  await assertFails(bobTryingAliceRef.delete());
});

test("Rejects extra ghost fields, missing required fields, future timestamps, and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("web_backups")
    .doc(FIXED_DOC_ID);

  // Extra ghost field
  await assertFails(
    docRef.set({ ...buildValidBackupData(ALICE_UID), isAdmin: true })
  );

  // Missing required field
  const missingPayload = buildValidBackupData(ALICE_UID);
  delete missingPayload.backupPayload;
  await assertFails(docRef.set(missingPayload));

  // Future timestamp
  await assertFails(
    docRef.set(buildValidBackupData(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Valid create, then reject immutable mutations
  const created = new Date(Date.now() - 10000);
  await assertSucceeds(docRef.set(buildValidBackupData(ALICE_UID, created)));

  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    docRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    docRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
