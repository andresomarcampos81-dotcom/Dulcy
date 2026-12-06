const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

const ALICE_UID = "alice_owner_uid";
const ALICE_EMAIL = "alice@dulceria.com";
const BOB_UID = "bob_staff_uid";
const BOB_EMAIL = "bob@dulceria.com";
const INTRUDER_UID = "intruder_uid";
const INTRUDER_EMAIL = "intruder@other.com";
const STORE_ID = "store_alice_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureTime() {
  return new Date(Date.now() + 120000);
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

function buildStorePayload(uid, emails, uids) {
  const ts = pastTime();
  return {
    ownerUid: uid,
    storeName: "Mi Dulcería",
    storeAddress: "Av. Central #45",
    storePhone: "555-123-4567",
    currencySymbol: "$",
    taxRatePercent: 0,
    nextInvoiceNumber: 1,
    authorizedEmails: emails,
    authorizedUids: uids,
    pinSalt: "salt_abcdef123456",
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write stores, products, clients, or invoices", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("stores").where("authorizedUids", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("stores").doc(STORE_ID).set(buildStorePayload(ALICE_UID, [ALICE_EMAIL], [ALICE_UID]))
  );
  await assertFails(
    unauthDb.collection("stores").doc(STORE_ID).collection("products").doc("prod_1").set({
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL],
      name: "Chilindrina pequeña",
      presentation: "ARROBA",
      basePrice: 39,
      sortOrder: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Owner can create store, products, clients with customPrices, invoices, and up to 3 staff seats", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).set(buildStorePayload(ALICE_UID, [ALICE_EMAIL, BOB_EMAIL], [ALICE_UID]))
  );

  await assertSucceeds(
    aliceDb.collection("stores").where("authorizedUids", "array-contains", ALICE_UID).get()
  );

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).collection("products").doc("prod_chilindrina").set({
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL, BOB_EMAIL],
      name: "Chilindrina pequeña",
      presentation: "ARROBA",
      basePrice: 39.0,
      imageBase64: "data_base64_stub",
      sortOrder: 1,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).collection("products").where("authorizedEmails", "array-contains", ALICE_EMAIL).get()
  );

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).collection("clients").doc("cli_juanita").set({
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL, BOB_EMAIL],
      name: "Juanita",
      address: "Calle Flores #12",
      phone: "555-0011",
      customPrices: { prod_chilindrina: 39.0 },
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).collection("clients").doc("cli_juanita").update({
      customPrices: { prod_chilindrina: 39.5 },
      updatedAt: pastTime(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).collection("invoices").doc("inv_0001").set({
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL, BOB_EMAIL],
      invoiceNumber: "FAC-0001",
      clientId: "cli_juanita",
      clientName: "Juanita",
      clientAddress: "Calle Flores #12",
      staffName: "Alice",
      currencySymbol: "$",
      taxRatePercent: 0,
      subtotal: 78.0,
      taxAmount: 0.0,
      grandTotal: 78.0,
      items: [
        {
          productId: "prod_chilindrina",
          productName: "Chilindrina pequeña",
          presentation: "ARROBA",
          quantity: 2,
          unitPrice: 39.0,
          lineTotal: 78.0,
        },
      ],
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).collection("staff").doc("seat_1").set({
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL, BOB_EMAIL],
      displayName: "Alice",
      email: ALICE_EMAIL,
      role: "ADMIN",
      pinHash: "a".repeat(64),
      seatNumber: 1,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  // Seat 4 must be rejected
  await assertFails(
    aliceDb.collection("stores").doc(STORE_ID).collection("staff").doc("seat_4").set({
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL, BOB_EMAIL],
      displayName: "Extra",
      role: "OPERADOR",
      pinHash: "b".repeat(64),
      seatNumber: 4,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Max 3 authorized emails/uids enforced, and invited user reads/writes immediately", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(
    aliceDb.collection("stores").doc("store_4").set(
      buildStorePayload(ALICE_UID, ["a@x.com", "b@x.com", "c@x.com", "d@x.com"], [ALICE_UID])
    )
  );

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).set(
      buildStorePayload(ALICE_UID, [ALICE_EMAIL, BOB_EMAIL], [ALICE_UID])
    )
  );

  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).collection("products").doc("prod_1").set({
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL, BOB_EMAIL],
      name: "Cocada",
      presentation: "BOLSA",
      basePrice: 25,
      sortOrder: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: BOB_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    bobDb.collection("stores").where("authorizedEmails", "array-contains", BOB_EMAIL).get()
  );

  await assertSucceeds(
    bobDb.collection("stores").doc(STORE_ID).collection("products").where("authorizedEmails", "array-contains", BOB_EMAIL).get()
  );

  await assertSucceeds(
    bobDb.collection("stores").doc(STORE_ID).update({
      authorizedUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTime(1000),
    })
  );
});

test("Intruder & unverified email spoofing & shadow fields & future timestamps are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: ALICE_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    aliceDb.collection("stores").doc(STORE_ID).set(buildStorePayload(ALICE_UID, [ALICE_EMAIL, BOB_EMAIL], [ALICE_UID]))
  );

  const spoofedBobDb = testEnv.authenticatedContext("spoof_uid", {
    email: BOB_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofedBobDb.collection("stores").doc(STORE_ID).get());
  await assertFails(spoofedBobDb.collection("stores").where("authorizedEmails", "array-contains", BOB_EMAIL).get());

  const intruderDb = testEnv.authenticatedContext(INTRUDER_UID, {
    email: INTRUDER_EMAIL,
    email_verified: true,
  }).firestore();
  await assertFails(intruderDb.collection("stores").doc(STORE_ID).get());
  await assertFails(intruderDb.collection("stores").get());
  await assertFails(
    intruderDb.collection("stores").doc(STORE_ID).collection("products").where("authorizedEmails", "array-contains", ALICE_EMAIL).get()
  );

  await assertFails(
    aliceDb.collection("stores").doc(STORE_ID).collection("products").doc("prod_bad").set({
      id: "prod_bad",
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL],
      name: "Bad",
      presentation: "UNIDAD",
      basePrice: 10,
      sortOrder: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );

  await assertFails(
    aliceDb.collection("stores").doc(STORE_ID).collection("products").doc("prod_future").set({
      storeId: STORE_ID,
      authorizedUids: [ALICE_UID],
      authorizedEmails: [ALICE_EMAIL],
      name: "Future",
      presentation: "UNIDAD",
      basePrice: 10,
      sortOrder: 0,
      createdAt: futureTime(),
      updatedAt: futureTime(),
    })
  );
});
