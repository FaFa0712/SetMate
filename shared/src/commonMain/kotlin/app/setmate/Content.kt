package app.setmate

// The app's fixed content: exercise guides, foods, quotes and terms.

// ---- Exercise guide: tap an exercise for its animation and form tips ----
class Guide(val keys: List<String>, val name: String, val tips: List<String>)

val GUIDES = listOf(
    Guide(listOf("incline dumbbell press"), "Incline dumbbell press", listOf(
        "Set the bench to about 30–45° with your back flat against the pad and feet planted.",
        "Start with the dumbbells over your shoulders, palms facing forward.",
        "Lower until your elbows are just below shoulder height, then press up and slightly together.",
        "Keep your wrists straight and your shoulders down, away from your ears.",
    )),
    Guide(listOf("bench press"), "Bench press", listOf(
        "Lie with your eyes under the bar, feet flat on the floor, shoulder blades pulled back and down.",
        "Grip slightly wider than your shoulders, with wrists stacked over your elbows.",
        "Lower the bar under control to mid-chest, elbows about 45° from your body.",
        "Press up until your arms are straight. Don’t bounce the bar off your chest.",
        "Use a spotter on heavy sets.",
    )),
    Guide(listOf("overhead press", "shoulder press"), "Overhead press", listOf(
        "Stand tall, feet hip-width apart, glutes and abs tight.",
        "Start with the weight at your collarbone and forearms vertical.",
        "Press straight up until your arms are locked out over your shoulders.",
        "Don’t lean back or arch your lower back. Lower the weight if you start to.",
    )),
    Guide(listOf("lateral raise"), "Lateral raise", listOf(
        "Use light weights and keep a soft bend in your elbows.",
        "Lift out to the sides until your arms reach shoulder height, no higher.",
        "Lead with your elbows, not your hands, and don’t shrug.",
        "Lower slowly over about three seconds.",
    )),
    Guide(listOf("triceps pushdown", "tricep pushdown"), "Triceps pushdown", listOf(
        "Pin your elbows to your sides. Only your forearms should move.",
        "Push down until your arms are straight, squeeze, then come back up to a 90° bend.",
        "Stand tall with a slight forward lean and don’t swing your body.",
    )),
    Guide(listOf("goblet squat"), "Goblet squat", listOf(
        "Hold one dumbbell against your chest with your elbows pointing down.",
        "Feet shoulder-width apart, toes slightly out, core braced.",
        "Sit down between your knees, keeping your chest up and heels flat.",
        "Go as deep as you can with a neutral spine, then drive up through your whole foot.",
    )),
    Guide(listOf("romanian deadlift"), "Romanian deadlift", listOf(
        "Keep a soft bend in your knees and the bar close to your legs the whole time.",
        "Push your hips back as if closing a door behind you, with a long, neutral spine.",
        "Lower until you feel a stretch in your hamstrings, then squeeze your glutes to stand.",
        "Don’t round your back. Stop the lowering when it starts to.",
    )),
    Guide(listOf("lunge"), "Lunge", listOf(
        "Take a long step so your front shin stays close to vertical.",
        "Drop straight down until your back knee almost touches the floor.",
        "Keep your torso tall and your front heel planted.",
        "Push through the front foot to bring your back leg forward.",
    )),
    Guide(listOf("leg press"), "Leg press", listOf(
        "Place your feet shoulder-width apart, with your hips and lower back pressed into the seat.",
        "Lower until your knees reach about 90° without letting your hips curl off the seat.",
        "Press through your whole foot and stop just short of locking your knees.",
        "Keep your knees tracking over your toes.",
    )),
    Guide(listOf("calf raise"), "Calf raise", listOf(
        "Stand with the balls of your feet on a step and your heels free.",
        "Rise as high as you can and pause for a moment at the top.",
        "Lower slowly until you feel a stretch, using the full range.",
        "Keep your knees nearly straight.",
    )),
    Guide(listOf("pull-up", "pull up", "chin-up"), "Pull-up", listOf(
        "Start from a full hang with your shoulders pulled down, away from your ears.",
        "Begin by pulling your shoulder blades down, then drive your elbows toward your ribs.",
        "Bring your chin over the bar without swinging.",
        "Lower slowly until your arms are straight again.",
    )),
    Guide(listOf("seated cable row", "cable row"), "Seated cable row", listOf(
        "Sit tall with a slight bend in your knees and your chest proud.",
        "Pull the handle toward your lower ribs, leading with your elbows.",
        "Squeeze your shoulder blades together, pause, then return slowly.",
        "Don’t rock your torso back to move the weight.",
    )),
    Guide(listOf("face pull"), "Face pull", listOf(
        "Set the cable at about face height with a rope attachment.",
        "Pull toward your face, splitting the rope, with your elbows high and wide.",
        "Squeeze your upper back and keep your ribs down.",
        "Use a light weight and keep every rep controlled.",
    )),
    Guide(listOf("dead bug"), "Dead bug", listOf(
        "Lie on your back with your arms straight up and your knees bent at 90° over your hips.",
        "Press your lower back into the floor and keep it there.",
        "Slowly lower the opposite arm and leg, return, then switch sides.",
        "Only go as far as your back stays flat, and breathe out as you extend.",
    )),
    Guide(listOf("plank"), "Plank", listOf(
        "Place your forearms on the floor with your elbows right under your shoulders.",
        "Make one straight line from head to heels, squeezing your glutes and abs.",
        "Don’t let your hips sag or pike up.",
        "Breathe steadily and stop when your form breaks down.",
    )),
)

val GENERAL_TIPS = listOf(
    "Warm up with a lighter set first.",
    "Control the weight on the way down and don’t drop it.",
    "Breathe out as you push or pull, and in as you return.",
    "Stop if you feel sharp pain, and ask a coach to check your form.",
)

val COMMON_EXERCISES = listOf(
    "Back squat", "Front squat", "Bulgarian split squat", "Hack squat", "Deadlift",
    "Sumo deadlift", "Hip thrust", "Glute bridge", "Leg extension", "Lying leg curl",
    "Seated leg curl", "Hip abduction", "Step-up", "Box jump", "Push-up", "Dips",
    "Chest fly", "Cable fly", "Pec deck", "Decline bench press", "Dumbbell bench press",
    "Arnold press", "Front raise", "Reverse fly", "Upright row", "Shrugs", "Barbell row",
    "Dumbbell row", "T-bar row", "Lat pulldown", "Chin-up", "Bicep curl", "Hammer curl",
    "Preacher curl", "Skull crushers", "Overhead triceps extension", "Cable kickback",
    "Kettlebell swing", "Farmer’s walk", "Russian twist", "Crunches", "Hanging leg raise",
    "Side plank", "Mountain climbers", "Burpees", "Battle ropes", "Rowing machine",
    "Treadmill running", "Stationary bike", "Stair climber", "Jump rope",
)

/** Body parts people can tag as "go easy if you have an injury in". */
val BODY_PARTS = listOf("Lower back", "Knees", "Shoulders", "Wrists", "Neck", "Elbows", "Hips", "Ankles")

/** Reactions on posts, stored as these emoji (same as earlier versions). */
enum class Reaction(val emoji: String, val label: String) { Strong("💪", "Strong"), Fire("🔥", "Fire"), Respect("👏", "Respect") }

/** Profile measurements: key, label, unit. */
val MEASUREMENTS = listOf(
    Triple("height", "Height", "cm"), Triple("weight", "Weight", "kg"), Triple("chest", "Chest", "cm"),
    Triple("waist", "Waist", "cm"), Triple("arms", "Arms", "cm"), Triple("thighs", "Thighs", "cm"),
)

// ---- Foods: values per 100 g (or 100 ml); pc = grams in one piece ----
data class Food(val n: String, val kcal: Double, val p: Double, val c: Double, val f: Double, val pc: Int? = null, val pn: String? = null, val u: String = "g")

val FOODS = listOf(
    Food("Chicken breast (cooked)", 165.0, 31.0, 0.0, 3.6),
    Food("Salmon (cooked)", 208.0, 20.0, 0.0, 13.0, 125, "fillet"),
    Food("Lean beef mince 5% (cooked)", 176.0, 26.0, 0.0, 8.0),
    Food("Tuna (canned in water)", 116.0, 26.0, 0.0, 1.0, 112, "can"),
    Food("Eggs", 143.0, 12.6, 0.7, 9.5, 50, "egg"),
    Food("Egg whites", 52.0, 11.0, 0.7, 0.2),
    Food("Greek yogurt 0%", 59.0, 10.0, 3.6, 0.4, 170, "pot"),
    Food("Cottage cheese", 98.0, 11.0, 3.4, 4.3),
    Food("Milk (semi-skimmed)", 46.0, 3.4, 4.8, 1.7, 250, "glass", "ml"),
    Food("Whey protein", 400.0, 80.0, 8.0, 6.0, 30, "scoop"),
    Food("Protein bar", 350.0, 30.0, 35.0, 10.0, 60, "bar"),
    Food("Tofu (firm)", 144.0, 17.0, 3.0, 9.0),
    Food("Lentils (cooked)", 116.0, 9.0, 20.0, 0.4),
    Food("Chickpeas (cooked)", 164.0, 8.9, 27.0, 2.6),
    Food("White rice (cooked)", 130.0, 2.7, 28.0, 0.3),
    Food("Brown rice (cooked)", 123.0, 2.7, 26.0, 1.0),
    Food("Pasta (cooked)", 158.0, 5.8, 31.0, 0.9),
    Food("Quinoa (cooked)", 120.0, 4.4, 21.0, 1.9),
    Food("Oats", 389.0, 17.0, 66.0, 7.0, 40, "bowl"),
    Food("Granola", 471.0, 10.0, 64.0, 20.0),
    Food("Wholegrain bread", 247.0, 13.0, 41.0, 3.4, 35, "slice"),
    Food("Potatoes (boiled)", 87.0, 1.9, 20.0, 0.1),
    Food("Sweet potato (baked)", 90.0, 2.0, 21.0, 0.2, 150, "potato"),
    Food("Banana", 89.0, 1.1, 23.0, 0.3, 120, "banana"),
    Food("Apple", 52.0, 0.3, 14.0, 0.2, 180, "apple"),
    Food("Orange", 47.0, 0.9, 12.0, 0.1, 150, "orange"),
    Food("Blueberries", 57.0, 0.7, 14.0, 0.3),
    Food("Broccoli", 34.0, 2.8, 7.0, 0.4),
    Food("Spinach", 23.0, 2.9, 3.6, 0.4),
    Food("Mixed salad", 17.0, 1.2, 3.0, 0.2),
    Food("Avocado", 160.0, 2.0, 9.0, 15.0, 150, "avocado"),
    Food("Hummus", 166.0, 8.0, 14.0, 10.0),
    Food("Olive oil", 884.0, 0.0, 0.0, 100.0, 14, "tbsp"),
    Food("Peanut butter", 588.0, 25.0, 20.0, 50.0, 16, "tbsp"),
    Food("Almonds", 579.0, 21.0, 22.0, 50.0),
    Food("Cheddar cheese", 403.0, 25.0, 1.3, 33.0),
    Food("Dark chocolate 70%", 598.0, 7.8, 46.0, 43.0),
    Food("Pizza", 266.0, 11.0, 33.0, 10.0, 107, "slice"),
    Food("French fries", 312.0, 3.4, 41.0, 15.0),
    Food("Orange juice", 45.0, 0.7, 10.0, 0.2, 250, "glass", "ml"),
    Food("Cola", 42.0, 0.0, 10.6, 0.0, 330, "can", "ml"),
    Food("Beer", 43.0, 0.5, 3.6, 0.0, 500, "pint", "ml"),
)

val MEALS = listOf("breakfast" to "Breakfast", "lunch" to "Lunch", "dinner" to "Dinner", "snack" to "Snacks")
val WORKOUT_TYPES = listOf("strength" to "Strength", "hiit" to "HIIT", "cardio" to "Cardio", "endurance" to "Endurance", "mixed" to "Mixed")
val GOALS = listOf("lose" to "Lose fat", "maintain" to "Maintain", "gain" to "Build muscle", "perf" to "Performance")
val LIFE = listOf("desk" to "Mostly sitting (desk job)", "feet" to "On my feet a lot", "active" to "Physical job")

val GOAL_WHY = mapOf(
    "lose" to "A moderate deficit so you lose fat while keeping your strength. Extra protein protects muscle.",
    "maintain" to "Matches what you burn, so your weight stays steady while you train.",
    "gain" to "A small surplus for lean muscle gain without too much fat.",
    "perf" to "A little above maintenance with plenty of carbs to fuel hard sessions.",
)

// ---- Motivational quotes ----
val QUOTES = listOf(
    "Strong is built one rep at a time.",
    "You don’t have to be extreme. Just consistent.",
    "The hardest lift of the day is getting out the door.",
    "Progress, not perfection.",
    "Your only competition is who you were yesterday.",
    "Small steps every day add up to big results.",
    "Show up, especially on the days you don’t feel like it.",
    "Motivation starts it. Habit keeps it going.",
    "Earn your rest day.",
    "The weight doesn’t get lighter. You get stronger.",
    "Make your future self proud.",
    "Consistency beats intensity.",
    "Hard sessions build quiet confidence.",
    "Don’t wish for it. Train for it.",
    "Bad days make good stories. Train anyway.",
    "Good form first. Heavy weights later.",
    "Every session is a promise you kept to yourself.",
    "The bar doesn’t care about excuses.",
    "Slow progress is still progress.",
    "Discipline is doing it when nobody is watching.",
)

val FOOD_QUOTES = listOf(
    "Fuel the body, train the mind.",
    "Eat well, lift well, sleep well. Repeat.",
    "You can’t out-train a bad diet.",
    "Abs are built in the gym and revealed in the kitchen.",
    "Food is fuel. Choose premium.",
    "Protein first, excuses never.",
)

// ---- Terms and conditions (plain-language starting point; have it checked by a lawyer before launch) ----
val TERMS = listOf(
    "About Setmate" to "Setmate is an app for sharing workouts, tracking your training and logging what you eat. By creating an account or using the app you agree to these terms.",
    "Your account" to "You need to be at least 16 to use Setmate. Keep your password private and tell us if you think someone else has used your account. You are responsible for what happens on your account.",
    "Health and safety" to "Workouts, exercise tips, calorie targets and macros in Setmate are general information, not medical advice. Calorie targets are estimates based on a standard formula. Talk to a doctor before starting a new training or diet plan, especially if you have an injury, a health condition or are pregnant. Stop any exercise that causes pain. You train at your own risk.",
    "What you post" to "You own the workouts, photos, comments and other content you add. Workouts you post, and your comments and reactions on posts, are visible to everyone using Setmate, together with your name and username. Gym check-ins and their photos are only shared with your buddies. You give Setmate permission to store and show your content in this way. Don’t post anything illegal, hateful, sexual, or that belongs to someone else, and don’t harass other people. We can remove content or close accounts that break these rules.",
    "Your data" to "We store your email, username, profile, measurements, records, check-in photos, food log and any feedback you send. Your password is stored only as a secure hash, so nobody can read it. We use your data only to run the app, and we don’t sell it. You can change your email and password in Settings, and Delete my account removes your account and all of this data for good.",
    "Setmate Pro" to "Pro features (buddies, gym calendar and challenges) are free for everyone for now. If paid plans are added, the price and billing terms will be shown before you pay. Your name and username can be found by other users so they can add you as a buddy; you only become buddies when you accept.",
    "Changes and availability" to "We may update the app and these terms. If the changes are important we’ll tell you in the app. We try to keep Setmate running, but we can’t promise it will always be available or free of errors.",
    "Contact" to "Questions about these terms? Send us a message from Settings › Support the app.",
)
const val TERMS_UPDATED = "Last updated 5 December 2026"
