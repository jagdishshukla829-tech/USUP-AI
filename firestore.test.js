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

function pastDate(offsetMs = 10000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated user cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      gradeLevel: "Class 10",
      preferredLanguage: "English",
      explanationStyle: "Step-by-Step",
      subjects: ["Math"],
      dailyGoalMinutes: 30,
      totalQuizzesCompleted: 0,
      totalQuestionsAsked: 0,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("UserProfile: owner create, partial update, shadow update denial, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(20000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      gradeLevel: "Class 11",
      preferredLanguage: "Hinglish",
      explanationStyle: "Step-by-Step",
      subjects: ["Mathematics", "Physics"],
      dailyGoalMinutes: 45,
      totalQuizzesCompleted: 0,
      totalQuestionsAsked: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Sharma",
      totalQuestionsAsked: 3,
      updatedAt: pastDate(1000),
    })
  );

  // Ghost field shadow update must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Immutable createdAt mutation must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(500),
    })
  );

  // Future timestamp must fail
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      gradeLevel: "Class 10",
      preferredLanguage: "English",
      explanationStyle: "Simple & Visual",
      subjects: ["Science"],
      dailyGoalMinutes: 30,
      totalQuizzesCompleted: 0,
      totalQuestionsAsked: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Conversations and Messages: Kotlin create, update, list, @DocumentId guard, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(15000);

  const convRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("conversations")
    .doc("conv_1");

  await assertSucceeds(
    convRef.set({
      userId: ALICE_UID,
      title: "Quadratic Equations Help",
      subject: "Mathematics",
      mode: "Homework",
      lastMessagePreview: "How do I solve x^2 - 5x + 6 = 0?",
      messageCount: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject redundant @DocumentId `id` field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_bad")
      .set({
        id: "conv_bad",
        userId: ALICE_UID,
        title: "Bad Doc",
        subject: "Mathematics",
        mode: "Chat",
        lastMessagePreview: "",
        messageCount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Rename & update preview
  await assertSucceeds(
    convRef.update({
      title: "Quadratic Equations & Roots",
      lastMessagePreview: "x = 2 or x = 3",
      messageCount: 2,
      updatedAt: pastDate(1000),
    })
  );

  // List query matching Kotlin repository
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .get()
  );

  // Message create (without optional attachmentName, and with optional attachmentName)
  await assertSucceeds(
    convRef.collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      text: "Solve x^2 - 5x + 6 = 0",
      hasAttachment: false,
      createdAt: created,
    })
  );

  await assertSucceeds(
    convRef.collection("messages").doc("msg_2").set({
      userId: ALICE_UID,
      role: "model",
      text: "Factor as (x - 2)(x - 3) = 0, so x = 2 or x = 3.",
      hasAttachment: true,
      attachmentName: "textbook_page.jpg",
      createdAt: pastDate(2000),
    })
  );

  // Cross-user access denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("conversations")
      .doc("conv_1")
      .collection("messages")
      .get()
  );
});

test("Quizzes: create, terminal completion lock, Notes, and StudyPlans", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(15000);

  const quizRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("quizzes")
    .doc("quiz_1");

  await assertSucceeds(
    quizRef.set({
      userId: ALICE_UID,
      title: "Laws of Motion",
      subject: "Science",
      gradeLevel: "Class 9",
      difficulty: "Medium",
      totalQuestions: 5,
      score: 0,
      feedbackSummary: "",
      weakTopics: [],
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Submit quiz (sets completed: true)
  await assertSucceeds(
    quizRef.update({
      score: 4,
      feedbackSummary: "Strong understanding of inertia; review momentum conservation.",
      weakTopics: ["Momentum conservation"],
      completed: true,
      updatedAt: pastDate(1000),
    })
  );

  // Terminal state lock: subsequent update after completed == true must fail
  await assertFails(
    quizRef.update({
      score: 5,
      updatedAt: pastDate(500),
    })
  );

  // StudyNote create & update
  const noteRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("notes")
    .doc("note_1");
  await assertSucceeds(
    noteRef.set({
      userId: ALICE_UID,
      title: "Photosynthesis Revision",
      subject: "Biology",
      toolType: "Notes",
      content: "6CO2 + 6H2O -> C6H12O6 + 6O2",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    noteRef.update({
      title: "Photosynthesis & Light Reactions",
      updatedAt: pastDate(1000),
    })
  );

  // StudyPlan create & update
  const planRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("studyPlans")
    .doc("plan_1");
  await assertSucceeds(
    planRef.set({
      userId: ALICE_UID,
      title: "Board Exam 2-Week Sprint",
      examOrGoal: "Class 10 Science & Math",
      dailyHours: 3,
      scheduleText: "Day 1: Algebra; Day 2: Optics",
      completedTasks: 0,
      totalTasks: 10,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    planRef.update({
      completedTasks: 4,
      updatedAt: pastDate(1000),
    })
  );
});
