const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trader_1";
const BOB_UID = "bob_trader_2";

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

test("Unauthenticated users cannot read or write any ApexChart collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("trades").get());
  await assertFails(db.collection("ideas").where("visibility", "==", "public").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      handle: "anon",
      themePreset: "OLED_BLACK",
      virtualBalance: 100000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Owner can manage profile, drawings, paper trades, alerts, and watchlist", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Quant",
      handle: "alice_quant",
      bio: "Orderflow scalper",
      themePreset: "TV_DARK",
      virtualBalance: 100000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      virtualBalance: 101250.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("drawings").doc("drw_1").set({
      symbol: "BTCUSDT",
      toolType: "Trend Line",
      category: "Trend Lines & Channels",
      label: "BOS Support",
      colorHex: "#00E5FF",
      p1Time: 1735000000000,
      p1Price: 92500.0,
      p2Time: 1735003600000,
      p2Price: 94200.0,
      showMidline: false,
      locked: false,
      visible: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("trd_1").set({
      symbol: "BTCUSDT",
      side: "LONG",
      status: "OPEN",
      entryPrice: 95000,
      stopLoss: 93800,
      takeProfit: 98500,
      quantity: 0.25,
      leverage: 10,
      realizedPnl: 0,
      dayKey: "2026-12-25",
      notes: "FVG mitigation",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("trd_1").update({
      status: "CLOSED",
      exitPrice: 97000,
      realizedPnl: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Closed trade is terminally locked
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("trd_1").update({
      realizedPnl: 99999,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("alerts").doc("alt_1").set({
      symbol: "ETHUSDT",
      condition: "ABOVE",
      targetPrice: 3600,
      note: "Breakout level",
      active: true,
      triggered: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watchlist").doc("wl_1").set({
      symbol: "BTCUSDT",
      displayName: "BTC / USDT",
      category: "CRYPTO",
      sortOrder: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Cross-user access to private user records is rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const ts = new Date(Date.now() - 5000);
    await context.firestore().collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      handle: "bob_fx",
      themePreset: "OLED_BLACK",
      virtualBalance: 100000,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("trades").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ virtualBalance: 0 }));
});

test("Community ideas require public visibility filter, valid author, and block spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("ideas").doc("idea_1").set({
      authorId: ALICE_UID,
      authorName: "Alice Quant",
      authorHandle: "alice_quant",
      visibility: "public",
      symbol: "BTCUSDT",
      timeframe: "1H",
      bias: "BULLISH",
      entryPrice: 95000,
      targetPrice: 99200,
      stopLoss: 93600,
      thesis: "Order block sweep + heavy bid wall absorption on Hyperliquid.",
      likesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query succeeds, unfiltered fails
  await assertSucceeds(bobDb.collection("ideas").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("ideas").get());

  // Bob can like (+1 only), cannot edit thesis or delete
  await assertSucceeds(
    bobDb.collection("ideas").doc("idea_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("ideas").doc("idea_1").update({
      thesis: "Hijacked thesis",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(bobDb.collection("ideas").doc("idea_1").delete());

  // Author spoofing rejected
  await assertFails(
    bobDb.collection("ideas").doc("idea_2").set({
      authorId: ALICE_UID,
      authorName: "Spoof",
      authorHandle: "spoof",
      visibility: "public",
      symbol: "SOLUSDT",
      timeframe: "15m",
      bias: "BEARISH",
      entryPrice: 190,
      targetPrice: 175,
      stopLoss: 198,
      thesis: "Trying to spoof author ID.",
      likesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Tampered future timestamp and ghost fields are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      handle: "alice",
      themePreset: "OLED_BLACK",
      virtualBalance: 100000,
      isAdmin: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      handle: "alice",
      themePreset: "OLED_BLACK",
      virtualBalance: 100000,
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});
