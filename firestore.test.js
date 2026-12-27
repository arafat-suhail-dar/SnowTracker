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
const ADMIN_EMAIL = "yasmeenasuhail0@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("weather_status").doc("current").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("journal_entries").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("snow_records").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get());
  await assertFails(unauthDb.collection("admin_reports").get());
});

test("Signed-in non-admin can read weather_status/current but cannot write or spoof admin email", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("weather_status").doc("current").set({
      mode: "MANUAL",
      condition: "SNOWING",
      snowfallIntensity: "MODERATE",
      snowAccumulationCm: 14.5,
      temperatureC: -1.5,
      locationName: "Sopore, Jammu and Kashmir, India",
      notes: "Fresh powder accumulating near Wular road.",
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(aliceDb.collection("weather_status").doc("current").get());
  await assertFails(aliceDb.collection("weather_status").get());
  await assertFails(
    aliceDb.collection("weather_status").doc("current").update({
      mode: "AUTOMATIC",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Email spoof test: unverified matching email MUST fail
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("weather_status").doc("current").update({
      mode: "AUTOMATIC",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verified admin can write weather_status/current and manage admin_reports", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 2000);
  await assertSucceeds(
    adminDb.collection("weather_status").doc("current").set({
      mode: "MANUAL",
      condition: "HEAVY_SNOW",
      snowfallIntensity: "HEAVY",
      snowAccumulationCm: 22.0,
      temperatureC: -3.0,
      locationName: "Sopore, Jammu and Kashmir, India",
      snowfallStartTime: "2026-12-26 04:00",
      notes: "Heavy flakes across Sopore town.",
      updatedByEmail: ADMIN_EMAIL,
      updatedAt: now,
    })
  );

  await assertFails(
    adminDb.collection("weather_status").doc("current").set({
      mode: "MANUAL",
      condition: "INVALID_COND",
      snowfallIntensity: "HEAVY",
      snowAccumulationCm: 22.0,
      temperatureC: -3.0,
      locationName: "Sopore",
      updatedAt: now,
    })
  );

  // Ghost field rejection
  await assertFails(
    adminDb.collection("weather_status").doc("current").update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    adminDb.collection("admin_reports").doc("rep_1").set({
      authorUid: ADMIN_UID,
      locationName: "Sopore, Jammu and Kashmir, India",
      condition: "SNOWING",
      snowfallIntensity: "MODERATE",
      snowAccumulationCm: 10.5,
      temperatureC: -2.0,
      notes: "Morning observation",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(adminDb.collection("admin_reports").get());
});

test("Journal entries enforce owner isolation, valid schema, and immutable fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("entry_1").set({
      userId: ALICE_UID,
      locationName: "Sopore, Jammu and Kashmir, India",
      dateLabel: "2026-12-26",
      timeLabel: "05:10",
      accumulationCm: 8.5,
      intensity: "MODERATE",
      notes: "Steady snowfall along Jhelum bank.",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("entry_future").set({
      userId: ALICE_UID,
      locationName: "Sopore",
      dateLabel: "2026-12-26",
      timeLabel: "05:10",
      accumulationCm: 8.5,
      intensity: "MODERATE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("entry_id_field").set({
      id: "entry_id_field",
      userId: ALICE_UID,
      locationName: "Sopore",
      dateLabel: "2026-12-26",
      timeLabel: "05:10",
      accumulationCm: 8.5,
      intensity: "MODERATE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("entry_1").update({
      accumulationCm: 11.0,
      notes: "Accumulated another 2.5 cm.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("entry_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner list succeeds; cross-user get/list/delete denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("journal_entries").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("entry_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("journal_entries").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("journal_entries").doc("entry_1").delete()
  );
});

test("Snow records and user settings enforce owner isolation and validation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("snow_records").doc("rec_1").set({
      userId: ALICE_UID,
      locationName: "Sopore, Jammu and Kashmir, India",
      accumulationCm: 12.0,
      intensity: "HEAVY",
      dateKey: "2026-12-26",
      snowfallStartLabel: "02:30",
      durationMinutes: 165,
      notes: "Measured on flat courtyard board.",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("snow_records").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("snow_records").get()
  );

  // Invalid negative accumulation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("snow_records").doc("rec_bad").set({
      userId: ALICE_UID,
      locationName: "Sopore",
      accumulationCm: -5.0,
      intensity: "LIGHT",
      dateKey: "2026-12-26",
      durationMinutes: 30,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Settings create + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      selectedLocation: "Sopore, Jammu and Kashmir, India",
      themeMode: "DARK",
      alarmEnabled: true,
      minIntensity: "MODERATE",
      notificationSound: "WINTER_CHIME",
      snowStartAlert: true,
      manualOverrideAlert: true,
      lastAlertedEventKey: "",
      updatedAt: created,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").get()
  );
});
