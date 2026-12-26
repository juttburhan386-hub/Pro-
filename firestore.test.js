const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shop_owner";
const BOB_UID = "bob_shop_owner";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated user: denied read and write across all user collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const root = unauth.collection("users").doc(ALICE_UID);

  await assertFails(root.collection("shop_settings").doc("profile").get());
  await assertFails(root.collection("products").get());
  await assertFails(root.collection("sales").get());
  await assertFails(root.collection("expenses").get());
  await assertFails(root.collection("customers").get());
  await assertFails(root.collection("suppliers").get());
  await assertFails(root.collection("purchases").get());
  await assertFails(root.collection("payments").get());
  await assertFails(root.collection("stock_movements").get());

  await assertFails(
    root.collection("products").doc("p1").set({
      userId: ALICE_UID,
      name: "Unauth Item",
      sku: "SKU-1",
      category: "General",
      purchasePrice: 10,
      sellingPrice: 15,
      stockQty: 5,
      minStockLevel: 2,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's shop data", async () => {
  const created = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const aliceRoot = db.collection("users").doc(ALICE_UID);
    await aliceRoot.collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Laptop",
      sku: "LAP-01",
      category: "Electronics",
      purchasePrice: 500,
      sellingPrice: 700,
      stockQty: 10,
      minStockLevel: 2,
      createdAt: created,
      updatedAt: created,
    });
    await aliceRoot.collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Ali Khan",
      phone: "03001234567",
      address: "Lahore",
      totalPurchases: 700,
      totalPaid: 700,
      outstandingBalance: 0,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceFromBob = bobDb.collection("users").doc(ALICE_UID);

  await assertFails(aliceFromBob.collection("products").get());
  await assertFails(aliceFromBob.collection("products").doc("prod_1").get());
  await assertFails(
    aliceFromBob.collection("products").doc("prod_1").update({
      sellingPrice: 1,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(aliceFromBob.collection("products").doc("prod_1").delete());
  await assertFails(aliceFromBob.collection("customers").doc("cust_1").get());
  await assertFails(
    aliceFromBob.collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      category: "Shop Rent",
      description: "Hijack",
      amount: 100,
      paymentMethod: "CASH",
      expenseDateMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("shop_settings: Kotlin create, update, and validation rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("shop_settings")
    .doc("profile");
  const created = pastDate(10000);

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      shopName: "Shop Manager",
      shopAddress: "Main Boulevard",
      shopPhone: "0300-1111111",
      currencyCode: "PKR",
      currencySymbol: "Rs.",
      dateFormat: "dd MMM yyyy",
      darkMode: false,
      taxEnabled: false,
      taxRatePercent: 0,
      invoiceFooter: "Thank you!",
      invoicePaperSize: "A4",
      lowStockAlertsEnabled: true,
      nextInvoiceNumber: 1001,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update matching ShopSettings.toUpdateMap()
  await assertSucceeds(
    ref.update({
      shopName: "Al-Noor Mart",
      darkMode: true,
      nextInvoiceNumber: 1002,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt cannot be overwritten
  await assertFails(
    ref.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Invalid taxRatePercent (> 100) rejected
  await assertFails(
    ref.update({
      taxRatePercent: 150,
      updatedAt: pastDate(500),
    })
  );
});

test("products & stock_movements: create, partial update, negative stock/price guards, immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const root = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastDate(10000);

  // Valid Kotlin Product create payload (no @DocumentId id field)
  await assertSucceeds(
    root.collection("products").doc("prod_1").set({
      userId: ALICE_UID,
      name: "Large Pizza",
      sku: "PIZ-001",
      category: "Food & Beverages",
      purchasePrice: 500,
      sellingPrice: 799,
      stockQty: 50,
      minStockLevel: 10,
      description: "Delicious pizza",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update matching adjustStock / product edit
  await assertSucceeds(
    root.collection("products").doc("prod_1").update({
      stockQty: 45,
      updatedAt: pastDate(1000),
    })
  );

  // Reject @DocumentId `id` field
  await assertFails(
    root.collection("products").doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Invalid",
      sku: "INV-1",
      category: "General",
      purchasePrice: 10,
      sellingPrice: 20,
      stockQty: 5,
      minStockLevel: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject negative stock or negative price
  await assertFails(
    root.collection("products").doc("prod_1").update({
      stockQty: -1,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    root.collection("products").doc("prod_1").update({
      sellingPrice: -50,
      updatedAt: pastDate(500),
    })
  );

  // Stock movement create succeeds, update fails (immutable ledger)
  const movRef = root.collection("stock_movements").doc("mov_1");
  await assertSucceeds(
    movRef.set({
      userId: ALICE_UID,
      productId: "prod_1",
      productName: "Large Pizza",
      productSku: "PIZ-001",
      type: "STOCK_IN",
      quantityDelta: 50,
      previousQty: 0,
      newQty: 50,
      unitCost: 500,
      reason: "Initial opening stock",
      occurredAtMillis: Date.now(),
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(movRef.update({ quantityDelta: 99 }));

  // Future timestamp rejected
  await assertFails(
    root.collection("products").doc("prod_future").set({
      userId: ALICE_UID,
      name: "Future Item",
      sku: "FUT-1",
      category: "General",
      purchasePrice: 10,
      sellingPrice: 20,
      stockQty: 1,
      minStockLevel: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("customers, suppliers, sales, purchases, expenses, payments: Kotlin payloads & queries succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const root = aliceDb.collection("users").doc(ALICE_UID);
  const created = pastDate(10000);
  const now = Date.now();

  await assertSucceeds(
    root.collection("customers").doc("cust_1").set({
      userId: ALICE_UID,
      name: "Ayesha Butt",
      phone: "03027654321",
      address: "Islamabad",
      totalPurchases: 0,
      totalPaid: 0,
      outstandingBalance: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    root.collection("suppliers").doc("sup_1").set({
      userId: ALICE_UID,
      name: "ABC Traders",
      contactNumber: "03001111111",
      address: "Karachi",
      totalPurchaseAmount: 0,
      totalPaid: 0,
      pendingPayment: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    root.collection("sales").doc("sale_1").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-1001",
      customerId: "cust_1",
      customerName: "Ayesha Butt",
      customerPhone: "03027654321",
      customerAddress: "Islamabad",
      items: [
        {
          productId: "prod_1",
          productName: "Large Pizza",
          sku: "PIZ-001",
          quantity: 2,
          unitPrice: 799,
          purchasePrice: 500,
          lineTotal: 1598,
          lineCost: 1000,
        },
      ],
      subtotal: 1598,
      discount: 98,
      taxAmount: 0,
      totalAmount: 1500,
      totalCost: 1000,
      paidAmount: 1000,
      remainingBalance: 500,
      paymentMethod: "BANK_TRANSFER",
      paymentType: "PARTIAL",
      paymentStatus: "PARTIAL",
      notes: "Part payment",
      saleDateMillis: now,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid paymentType
  await assertFails(
    root.collection("sales").doc("sale_bad_type").set({
      userId: ALICE_UID,
      invoiceNumber: "INV-1099",
      customerName: "Walk-in",
      items: [
        {
          productId: "prod_1",
          productName: "Large Pizza",
          sku: "PIZ-001",
          quantity: 1,
          unitPrice: 500,
          purchasePrice: 300,
          lineTotal: 500,
          lineCost: 300,
        },
      ],
      subtotal: 500,
      discount: 0,
      taxAmount: 0,
      totalAmount: 500,
      totalCost: 300,
      paidAmount: 500,
      remainingBalance: 0,
      paymentMethod: "CASH",
      paymentType: "UNKNOWN_TYPE",
      paymentStatus: "PAID",
      saleDateMillis: now,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    root.collection("sales").doc("sale_1").update({
      paidAmount: 1500,
      remainingBalance: 0,
      paymentStatus: "PAID",
      paymentMethod: "BANK_TRANSFER",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    root.collection("purchases").doc("pur_1").set({
      userId: ALICE_UID,
      referenceNumber: "PO-1001",
      supplierId: "sup_1",
      supplierName: "ABC Traders",
      items: [
        {
          productId: "prod_1",
          productName: "Large Pizza",
          sku: "PIZ-001",
          quantity: 10,
          unitCost: 500,
          lineTotal: 5000,
        },
      ],
      totalAmount: 5000,
      paidAmount: 2000,
      pendingAmount: 3000,
      paymentStatus: "PARTIAL",
      notes: "Initial stock batch",
      purchaseDateMillis: now,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    root.collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      category: "Shop Rent",
      description: "December store rent",
      amount: 5000,
      paymentMethod: "CASH",
      expenseDateMillis: now,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject zero or negative expense amount
  await assertFails(
    root.collection("expenses").doc("exp_zero").set({
      userId: ALICE_UID,
      category: "Shop Rent",
      description: "Zero",
      amount: 0,
      paymentMethod: "CASH",
      expenseDateMillis: now,
      createdAt: created,
      updatedAt: created,
    })
  );

  const payRef = root.collection("payments").doc("pay_1");
  await assertSucceeds(
    payRef.set({
      userId: ALICE_UID,
      partyType: "CUSTOMER",
      partyId: "cust_1",
      partyName: "Ayesha Butt",
      referenceId: "sale_1",
      referenceLabel: "INV-1001",
      amount: 500,
      paymentMethod: "CARD",
      notes: "Settled balance",
      paymentDateMillis: now,
      createdAt: created,
      updatedAt: created,
    })
  );
  // Payments ledger is immutable (update forbidden)
  await assertFails(payRef.update({ amount: 9999 }));

  // Replicate exact Kotlin repository orderBy queries
  await assertSucceeds(root.collection("products").orderBy("name", "asc").get());
  await assertSucceeds(root.collection("stock_movements").orderBy("occurredAtMillis", "desc").get());
  await assertSucceeds(root.collection("customers").orderBy("name", "asc").get());
  await assertSucceeds(root.collection("suppliers").orderBy("name", "asc").get());
  await assertSucceeds(root.collection("sales").orderBy("saleDateMillis", "desc").get());
  await assertSucceeds(root.collection("purchases").orderBy("purchaseDateMillis", "desc").get());
  await assertSucceeds(root.collection("expenses").orderBy("expenseDateMillis", "desc").get());
  await assertSucceeds(root.collection("payments").orderBy("paymentDateMillis", "desc").get());
});
