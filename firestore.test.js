const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_blr_123";
const BOB_UID = "bob_mys_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user: denied on all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeCatalog")
      .get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      defaultCity: "Bengaluru",
      defaultStoreId: "dmart",
      defaultStoreName: "DMart",
      defaultTripBudgetInr: 2500.0,
      monthlyBudgetInr: 15000.0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create & partial update succeed; cross-user, list, and immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Ananya Rao",
      email: "ananya@example.com",
      defaultCity: "Bengaluru",
      defaultStoreId: "dmart",
      defaultStoreName: "DMart",
      defaultTripBudgetInr: 2500.0,
      monthlyBudgetInr: 15000.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      defaultCity: "Mysuru",
      defaultTripBudgetInr: 3000.0,
      updatedAt: pastDate(1000),
    })
  );

  // Reject listing /users
  await assertFails(aliceDb.collection("users").get());

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      defaultCity: "Mandya",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject cross-user read/write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      defaultCity: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("StoreCatalog: owner create, update, list succeed; cross-user & immutable field edits fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const entryId = "dmart_8901436000123";

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeCatalog")
      .doc(entryId)
      .set({
        userId: ALICE_UID,
        barcode: "8901436000123",
        storeId: "dmart",
        storeName: "DMart",
        productName: "Nandini GoodLife Milk",
        packSize: "500 ml",
        category: "Dairy",
        unitPriceInr: 28.0,
        mrpInr: 30.0,
        offerPriceInr: 26.0,
        offerLabel: "DMart Maha Bachat",
        offerValidFrom: "2026-11-27",
        offerValidUntil: "2026-12-03",
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeCatalog")
      .get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeCatalog")
      .doc(entryId)
      .update({
        unitPriceInr: 29.0,
        offerPriceInr: 25.0,
        offerLabel: "Weekend Dairy Deal",
        offerValidFrom: "2026-11-28",
        offerValidUntil: "2026-12-04",
        updatedAt: pastDate(1000),
      })
  );

  // Reject negative offerPriceInr
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeCatalog")
      .doc(entryId)
      .update({
        offerPriceInr: -5.0,
        updatedAt: pastDate(800),
      })
  );

  // Reject changing barcode on update
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeCatalog")
      .doc(entryId)
      .update({
        barcode: "9999999999999",
        updatedAt: pastDate(500),
      })
  );

  // Reject Bob reading/writing Alice's catalog
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeCatalog")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("storeCatalog")
      .doc(entryId)
      .delete()
  );
});

test("ShoppingTrip & TripItem: batch create, quantity updates, terminal completion lock, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const tripRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("trips")
    .doc("trip_001");
  const itemRef = tripRef.collection("items").doc("item_001");

  // Reject creating trip directly in completed status
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_bad")
      .set({
        userId: ALICE_UID,
        storeId: "dmart",
        storeName: "DMart",
        city: "Bengaluru",
        budgetInr: 2000.0,
        totalSpentInr: 0.0,
        itemCount: 0,
        status: "completed",
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject orphaned item when trip does not exist
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("nonexistent_trip")
      .collection("items")
      .doc("orphan_1")
      .set({
        userId: ALICE_UID,
        tripId: "nonexistent_trip",
        name: "MTR Rava Idli",
        category: "Staples",
        unitPriceInr: 110.0,
        quantity: 1,
        lineTotalInr: 110.0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Atomic batch create of trip + initial item (mirrors duplicate/start flow)
  const batch = aliceDb.batch();
  batch.set(tripRef, {
    userId: ALICE_UID,
    storeId: "dmart",
    storeName: "DMart",
    city: "Bengaluru",
    locality: "Indiranagar",
    budgetInr: 2500.0,
    totalSpentInr: 56.0,
    itemCount: 2,
    status: "active",
    createdAt: created,
    updatedAt: created,
  });
  batch.set(itemRef, {
    userId: ALICE_UID,
    tripId: "trip_001",
    barcode: "8901436000123",
    name: "Nandini GoodLife Milk",
    packSize: "500 ml",
    category: "Dairy",
    unitPriceInr: 28.0,
    mrpInr: 30.0,
    offerLabel: "DMart Maha Bachat",
    quantity: 2,
    lineTotalInr: 56.0,
    createdAt: created,
    updatedAt: created,
  });
  await assertSucceeds(batch.commit());

  // Query active/all trips & items
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
  await assertSucceeds(tripRef.collection("items").get());

  // Update item quantity and parent trip totals
  await assertSucceeds(
    itemRef.update({
      quantity: 3,
      lineTotalInr: 84.0,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    tripRef.update({
      totalSpentInr: 84.0,
      itemCount: 3,
      updatedAt: pastDate(2000),
    })
  );

  // Reject invalid item quantity (0 or > 999)
  await assertFails(
    itemRef.update({
      quantity: 0,
      lineTotalInr: 0.0,
      updatedAt: pastDate(1500),
    })
  );

  // Complete trip
  await assertSucceeds(
    tripRef.update({
      status: "completed",
      totalSpentInr: 84.0,
      itemCount: 3,
      completedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: reject modifying a completed trip
  await assertFails(
    tripRef.update({
      budgetInr: 5000.0,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user denial on Bob
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_001")
      .collection("items")
      .get()
  );
});
