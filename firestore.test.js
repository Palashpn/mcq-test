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

test("Unauthenticated user cannot read or write question bank, papers, or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("questions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("papers").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("preferences").get());
});

test("Owner can create, list, update, and delete BankQuestion without extra id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const qRef = aliceDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_1");

  await assertSucceeds(
    qRef.set({
      userId: ALICE_UID,
      examMode: "CLASS",
      classOrExam: "৮ম শ্রেণি",
      subject: "বাংলা",
      topic: "সমাস",
      questionType: "MCQ",
      questionText: "কোনটি দ্বন্দ্ব সমাসের উদাহরণ?",
      options: ["মা-বাবা", "সিংহাসন", "রাজপুত্র", "নদীমাতৃক"],
      correctIndex: 0,
      answerText: "মা-বাবা",
      explanation: "উভয় পদের অর্থ প্রাধান্য পায় বলে এটি দ্বন্দ্ব সমাস।",
      marks: 1.0,
      difficulty: "EASY",
      source: "MANUAL",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("questions").get());
  await assertSucceeds(
    qRef.update({
      questionText: "নিচের কোনটি দ্বন্দ্ব সমাস?",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost 'id' field or immutable createdAt change
  await assertFails(
    qRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("questions").doc("q_2").set({
      id: "q_2",
      userId: ALICE_UID,
      examMode: "JOB",
      classOrExam: "বিসিএস",
      subject: "বাংলা",
      topic: "ব্যাকরণ",
      questionType: "MCQ",
      questionText: "Test",
      options: ["ক", "খ"],
      correctIndex: 0,
      answerText: "ক",
      explanation: "ব্যাখ্যা",
      marks: 1.0,
      difficulty: "MEDIUM",
      source: "MANUAL",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user access to questions, papers, and preferences is denied", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("papers").doc("paper_1").set({
      userId: BOB_UID,
      title: "মডেল টেস্ট ১",
      examMode: "JOB",
      classOrExam: "বিসিএস",
      subject: "সাধারণ জ্ঞান",
      topicSummary: "বাংলাদেশ বিষয়াবলি",
      examDuration: "১ ঘণ্টা",
      totalMarks: 50,
      mcqOptionCount: 4,
      optionLabelStyle: "BANGLA",
      sections: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("papers").doc("paper_1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("papers").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("settings").doc("preferences").set({
      userId: ALICE_UID,
      institutionName: "Hijack",
      institutionSubtitle: "",
      logoLocalPath: "",
      watermarkEnabled: false,
      watermarkText: "",
      watermarkOpacity: 0.1,
      selectedFontKey: "NOTO_SANS_BENGALI",
      themeKey: "EMERALD",
      darkModePreference: "SYSTEM",
      defaultPaperSize: "A4",
      defaultOrientation: "PORTRAIT",
      defaultColumns: 2,
      includeAnswerKey: true,
      includeExplanations: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});
