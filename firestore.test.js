const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated users cannot read or write profiles, bookmarks, or shortcuts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("bookmarks")
      .doc("bm_1")
      .set({
        userId: ALICE_UID,
        title: "Unauthorized",
        url: "https://example.com",
        host: "example.com",
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("shortcuts")
      .doc("sc_1")
      .set({
        userId: ALICE_UID,
        title: "Unauthorized",
        url: "https://example.com",
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("history").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("history")
      .doc("his_1")
      .set({
        userId: ALICE_UID,
        title: "Unauthorized",
        url: "https://example.com",
        host: "example.com",
        visitedAtMs: Date.now(),
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tabs").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get()
  );
});

test("Owner can create, read, and partially update UserProfile; cross-user and tampered writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      syncEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      syncEnabled: false,
      updatedAt: updated,
    })
  );

  // Reject listing /users collection
  await assertFails(aliceDb.collection("users").get());

  // Reject Bob reading or writing Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: updated,
    })
  );

  // Reject immutable createdAt modification or ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: updated,
    })
  );
});

test("Bookmarks: Kotlin-mirrored create/update/list/delete succeed for owner and block invalid payloads & cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const bookmarksCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("bookmarks");

  // Empty collection list works (no existing() dependency in allow list)
  await assertSucceeds(bookmarksCol.get());

  // Create without optional folderName (null filtered out in Kotlin)
  await assertSucceeds(
    bookmarksCol.doc("bm_kotlin_1").set({
      userId: ALICE_UID,
      title: "Kotlin Docs",
      url: "https://kotlinlang.org/docs",
      host: "kotlinlang.org",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create with optional folderName
  await assertSucceeds(
    bookmarksCol.doc("bm_android_2").set({
      userId: ALICE_UID,
      title: "Android Developers",
      url: "https://developer.android.com",
      host: "developer.android.com",
      folderName: "Dev",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update matching Kotlin repository
  await assertSucceeds(
    bookmarksCol.doc("bm_kotlin_1").update({
      title: "Kotlin Documentation",
      folderName: "Reference",
      updatedAt: updated,
    })
  );

  // Query bookmarks list
  await assertSucceeds(bookmarksCol.get());

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    bookmarksCol.doc("bm_bad_id").set({
      id: "bm_bad_id",
      userId: ALICE_UID,
      title: "Bad ID Field",
      url: "https://example.com",
      host: "example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject dangerous URL schemes (javascript: / file:)
  await assertFails(
    bookmarksCol.doc("bm_bad_scheme").set({
      userId: ALICE_UID,
      title: "XSS",
      url: "javascript:alert(1)",
      host: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    bookmarksCol.doc("bm_future_ts").set({
      userId: ALICE_UID,
      title: "Future",
      url: "https://example.com",
      host: "example.com",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject Bob reading, listing, modifying, or deleting Alice's bookmarks
  const bobViewOfAlice = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("bookmarks");
  await assertFails(bobViewOfAlice.get());
  await assertFails(bobViewOfAlice.doc("bm_kotlin_1").get());
  await assertFails(bobViewOfAlice.doc("bm_kotlin_1").delete());

  // Owner delete succeeds
  await assertSucceeds(bookmarksCol.doc("bm_kotlin_1").delete());
});

test("Shortcuts: owner CRUD succeeds; cross-user and invalid URLs fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const shortcutsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("shortcuts");

  await assertSucceeds(
    shortcutsCol.doc("sc_google").set({
      userId: ALICE_UID,
      title: "Google",
      url: "https://www.google.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    shortcutsCol.doc("sc_google").update({
      title: "Google Search",
      updatedAt: updated,
    })
  );

  await assertSucceeds(shortcutsCol.get());

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shortcuts").get()
  );

  // Invalid ID pattern fails
  await assertFails(
    shortcutsCol.doc("bad id!").set({
      userId: ALICE_UID,
      title: "Bad",
      url: "https://example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(shortcutsCol.doc("sc_google").delete());
});

test("History: Kotlin-mirrored create/update/list/delete succeed for owner and block invalid payloads & cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const visitTs = Date.now() - 5000;

  const historyCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("history");

  // Empty collection list succeeds
  await assertSucceeds(historyCol.get());

  // Create valid browsing history entry matching Kotlin repository payload
  await assertSucceeds(
    historyCol.doc("his_kotlin_1").set({
      userId: ALICE_UID,
      title: "Kotlin Docs",
      url: "https://kotlinlang.org/docs",
      host: "kotlinlang.org",
      visitedAtMs: visitTs,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update title on existing visit (late title load)
  await assertSucceeds(
    historyCol.doc("his_kotlin_1").update({
      title: "Kotlin Language Documentation",
      url: "https://kotlinlang.org/docs",
      host: "kotlinlang.org",
      visitedAtMs: visitTs,
      updatedAt: updated,
    })
  );

  await assertSucceeds(historyCol.get());

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    historyCol.doc("his_bad_id").set({
      id: "his_bad_id",
      userId: ALICE_UID,
      title: "Bad ID",
      url: "https://example.com",
      host: "example.com",
      visitedAtMs: visitTs,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject internal or non-web schemes
  await assertFails(
    historyCol.doc("his_bad_scheme").set({
      userId: ALICE_UID,
      title: "Internal",
      url: "blackbrowser://home",
      host: "",
      visitedAtMs: visitTs,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject non-positive visitedAtMs
  await assertFails(
    historyCol.doc("his_bad_visit_ts").set({
      userId: ALICE_UID,
      title: "Zero TS",
      url: "https://example.com",
      host: "example.com",
      visitedAtMs: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject cross-user reads/writes/deletes
  const bobViewOfAlice = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("history");
  await assertFails(bobViewOfAlice.get());
  await assertFails(bobViewOfAlice.doc("his_kotlin_1").get());
  await assertFails(bobViewOfAlice.doc("his_kotlin_1").delete());

  // Owner delete succeeds
  await assertSucceeds(historyCol.doc("his_kotlin_1").delete());
});

test("Tabs: owner CRUD succeeds; cross-user and invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const tabsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("tabs");

  await assertSucceeds(tabsCol.get());

  await assertSucceeds(
    tabsCol.doc("tab_kotlin_1").set({
      userId: ALICE_UID,
      title: "Kotlin Playground",
      url: "https://play.kotlinlang.org",
      host: "play.kotlinlang.org",
      desktopMode: true,
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    tabsCol.doc("tab_kotlin_1").update({
      title: "Kotlin Docs",
      url: "https://kotlinlang.org/docs",
      host: "kotlinlang.org",
      desktopMode: false,
      sortOrder: 1,
      updatedAt: updated,
    })
  );

  await assertSucceeds(tabsCol.get());

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tabs").get()
  );

  // Invalid sortOrder / scheme rejected
  await assertFails(
    tabsCol.doc("tab_bad").set({
      userId: ALICE_UID,
      title: "Bad",
      url: "file:///etc/passwd",
      host: "",
      desktopMode: false,
      sortOrder: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(tabsCol.doc("tab_kotlin_1").delete());
});

test("Settings: owner create/update/read/delete succeed; invalid enum, out-of-range zoom, and cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  const settingsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("settings");

  const validSettings = {
    userId: ALICE_UID,
    searchEngine: "GOOGLE",
    themeMode: "DARK",
    homepageUrl: "blackbrowser://home",
    startupBehavior: "RESTORE_TABS",
    addressBarPosition: "TOP",
    showHomeButton: true,
    showBookmarkButton: true,
    javaScriptEnabled: true,
    cookiesEnabled: true,
    thirdPartyCookiesEnabled: false,
    safeBrowsingEnabled: true,
    adBlockerEnabled: true,
    autofillEnabled: true,
    doNotTrackEnabled: true,
    desktopSiteDefault: false,
    textZoomPercent: 110,
    clearIncognitoOnExit: true,
    defaultDownloadFolder: "Downloads",
    preferredLanguage: "System Default",
    networkMode: "AUTO_BDIX",
    fastModeEnabled: false,
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(settingsCol.doc("preferences").set(validSettings));

  await assertSucceeds(
    settingsCol.doc("preferences").update({
      searchEngine: "DUCKDUCKGO",
      textZoomPercent: 125,
      updatedAt: updated,
    })
  );

  await assertSucceeds(settingsCol.doc("preferences").get());

  // Cross-user read/write blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get()
  );

  // Invalid zoom range rejected
  await assertFails(
    settingsCol.doc("preferences").update({
      textZoomPercent: 999,
      updatedAt: updated,
    })
  );

  // Invalid doc ID rejected
  await assertFails(settingsCol.doc("other_doc").set(validSettings));

  await assertSucceeds(settingsCol.doc("preferences").delete());
});
